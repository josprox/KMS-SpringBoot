package com.josprox.kms.service

import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service

data class PublicEndpoint(
    val host: String,
    val kmsPort: Int,
    val kmsAddress: String,
    val panelUrl: String,
)

@Service
class PublicEndpointService(
    @Value("\${kms.external-port:1688}") private val externalKmsPort: Int,
) {
    private val safeAuthority = Regex("^[A-Za-z0-9.\\-:\\[\\]]+$")

    fun from(request: HttpServletRequest): PublicEndpoint {
        val forwardedAuthority = firstHeaderValue(request.getHeader("X-Forwarded-Host"))
        val requestAuthority = request.serverName.let { host ->
            if (request.serverPort in listOf(80, 443)) host else "$host:${request.serverPort}"
        }
        val authority = forwardedAuthority
            ?.takeIf { safeAuthority.matches(it) }
            ?: requestAuthority.takeIf { safeAuthority.matches(it) }
            ?: "localhost"
        val host = hostWithoutPort(authority)
        val endpointHost = if (host.contains(':') && !host.startsWith('[')) "[$host]" else host
        val scheme = firstHeaderValue(request.getHeader("X-Forwarded-Proto"))
            ?.lowercase()
            ?.takeIf { it == "http" || it == "https" }
            ?: request.scheme.takeIf { it == "http" || it == "https" }
            ?: "https"

        return PublicEndpoint(
            host = host,
            kmsPort = externalKmsPort,
            kmsAddress = "$endpointHost:$externalKmsPort",
            panelUrl = "$scheme://$authority",
        )
    }

    private fun firstHeaderValue(value: String?): String? = value
        ?.substringBefore(',')
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    private fun hostWithoutPort(authority: String): String {
        if (authority.startsWith('[')) {
            return authority.substringAfter('[').substringBefore(']')
        }
        return if (authority.count { it == ':' } == 1) authority.substringBefore(':') else authority
    }
}
