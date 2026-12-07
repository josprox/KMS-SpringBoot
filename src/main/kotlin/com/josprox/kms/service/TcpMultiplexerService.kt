package com.josprox.kms.service

import jakarta.annotation.PostConstruct
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.io.InputStream
import java.io.OutputStream
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

internal fun forwardedHttpHeaders(rawHeaders: String, clientIp: String): String {
    val sanitized = rawHeaders.split("\r\n")
        .filterNot {
            it.startsWith("X-Requiem-Client-IP:", ignoreCase = true) ||
                it.startsWith("Connection:", ignoreCase = true) ||
                it.startsWith("Proxy-Connection:", ignoreCase = true)
        }
        .filter { it.isNotEmpty() }
        .joinToString("\r\n")

    // El multiplexor inspecciona e inyecta la IP por conexión. Cerrar la
    // respuesta evita que una segunda petición keep-alive eluda esta etapa.
    return "$sanitized\r\nX-Requiem-Client-IP: $clientIp\r\nConnection: close\r\n\r\n"
}

@Service
class TcpMultiplexerService(private val activationAccessService: ActivationAccessService) {
    private val logger = LoggerFactory.getLogger(TcpMultiplexerService::class.java)
    private val executor = Executors.newCachedThreadPool()
    private var serverSocket: ServerSocket? = null

    fun isListening(): Boolean = serverSocket?.let { it.isBound && !it.isClosed } == true

    @Value("\${kms.public-port:80}")
    private var publicPort: Int = 80

    @Value("\${server.port:8081}")
    private var webPort: Int = 8081

    @Value("\${kms.internal-kms-port:1688}")
    private var kmsPort: Int = 1688

    @PostConstruct
    fun startMultiplexer() {
        Thread {
            try {
                serverSocket = ServerSocket(publicPort)
                logger.info("TCP Multiplexer started on port $publicPort")
                logger.info("Forwarding HTTP to $webPort and KMS to $kmsPort")

                while (!serverSocket!!.isClosed) {
                    val clientSocket = serverSocket!!.accept()
                    executor.execute { handleConnection(clientSocket) }
                }
            } catch (e: Exception) {
                if (serverSocket?.isClosed == false) {
                    logger.error("Multiplexer error: ${e.message}")
                }
            }
        }.apply {
            isDaemon = true
            name = "KMS-Multiplexer"
            start()
        }
    }

    private fun handleConnection(clientSocket: Socket) {
        try {
            val inputStream = clientSocket.getInputStream()
            val peekBuffer = ByteArray(4)
            val bytesRead = inputStream.read(peekBuffer)

            if (bytesRead <= 0) {
                clientSocket.close()
                return
            }

            val firstBytes = String(peekBuffer, 0, bytesRead)
            // HTTP methods usually start with these letters: G(ET), P(OST), H(EAD), O(PTIONS), D(ELETE), C(ONNECT), T(RACE), P(ATCH)
            val isHttp = firstBytes.startsWith("GET") || 
                         firstBytes.startsWith("POS") || 
                         firstBytes.startsWith("HEA") || 
                         firstBytes.startsWith("PUT") ||
                         firstBytes.startsWith("DEL")

            if (isHttp) {
                forwardHttp(clientSocket, inputStream, peekBuffer, bytesRead)
                return
            }

            if (!activationAccessService.isAuthorized(clientSocket.inetAddress.hostAddress)) {
                logger.warn("Rejected unauthorized KMS connection from ${clientSocket.inetAddress.hostAddress}")
                clientSocket.close()
                return
            }

            val targetSocket = Socket("localhost", kmsPort)
            
            // Send the peeked bytes to the target first
            targetSocket.getOutputStream().write(peekBuffer, 0, bytesRead)
            
            // Start bi-directional copy
            executor.execute { bridge(clientSocket.getInputStream(), targetSocket.getOutputStream()) }
            bridge(targetSocket.getInputStream(), clientSocket.getOutputStream())
            
        } catch (e: Exception) {
            // Quietly close on errors
            try { clientSocket.close() } catch (ex: Exception) {}
        }
    }

    private fun forwardHttp(clientSocket: Socket, input: InputStream, prefix: ByteArray, prefixLength: Int) {
        val headerBytes = ByteArrayOutputStream()
        headerBytes.write(prefix, 0, prefixLength)
        var state = 0
        while (headerBytes.size() < 65_536 && state < 4) {
            val next = input.read()
            if (next == -1) break
            headerBytes.write(next)
            state = when {
                state == 0 && next == '\r'.code -> 1
                state == 1 && next == '\n'.code -> 2
                state == 2 && next == '\r'.code -> 3
                state == 3 && next == '\n'.code -> 4
                next == '\r'.code -> 1
                else -> 0
            }
        }
        if (state < 4) {
            clientSocket.close()
            return
        }

        val rawHeaders = headerBytes.toString(Charsets.ISO_8859_1)
        val forwardedHeaders = forwardedHttpHeaders(rawHeaders, clientSocket.inetAddress.hostAddress)
        val targetSocket = Socket("localhost", webPort)
        targetSocket.getOutputStream().write(forwardedHeaders.toByteArray(Charsets.ISO_8859_1))
        executor.execute { bridge(input, targetSocket.getOutputStream()) }
        bridge(targetSocket.getInputStream(), clientSocket.getOutputStream())
    }

    private fun bridge(input: InputStream, output: OutputStream) {
        try {
            val buffer = ByteArray(8192)
            var length: Int
            while (input.read(buffer).also { length = it } != -1) {
                output.write(buffer, 0, length)
                output.flush()
            }
        } catch (e: Exception) {
            // Connection closed
        } finally {
            try { input.close() } catch (ex: Exception) {}
            try { output.close() } catch (ex: Exception) {}
        }
    }

    @PreDestroy
    fun stopMultiplexer() {
        logger.info("Stopping TCP Multiplexer...")
        serverSocket?.close()
        executor.shutdownNow()
    }
}
