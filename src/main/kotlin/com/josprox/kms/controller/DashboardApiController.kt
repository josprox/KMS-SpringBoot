package com.josprox.kms.controller

import com.josprox.kms.service.DashboardService
import com.josprox.kms.service.KmsEmulatorService
import com.josprox.kms.service.TcpMultiplexerService
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.lang.management.ManagementFactory
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@RestController
@RequestMapping("/api/v1/admin")
class DashboardApiController(
    private val dashboardService: DashboardService,
    private val kmsEmulatorService: KmsEmulatorService,
    private val tcpMultiplexerService: TcpMultiplexerService
) {
    @GetMapping("/summary")
    fun summary() = dashboardService.summary()

    @GetMapping("/activations")
    fun activations(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "25") size: Int,
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) software: String?,
        @RequestParam(required = false) status: String?
    ) = dashboardService.search(page, size, query, software, status)

    @GetMapping("/system")
    fun systemStatus() = mapOf(
        "status" to if (kmsEmulatorService.isRunning() && tcpMultiplexerService.isListening()) "healthy" else "degraded",
        "kmsRunning" to kmsEmulatorService.isRunning(),
        "gatewayListening" to tcpMultiplexerService.isListening(),
        "uptimeSeconds" to ManagementFactory.getRuntimeMXBean().uptime / 1000,
        "checkedAt" to LocalDateTime.now()
    )

    @GetMapping("/activations.csv", produces = ["text/csv"])
    fun exportActivations(
        response: HttpServletResponse,
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) software: String?,
        @RequestParam(required = false) status: String?
    ) {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        response.contentType = "text/csv;charset=UTF-8"
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=activaciones-$timestamp.csv")
        response.characterEncoding = Charsets.UTF_8.name()
        response.writer.use { writer ->
            writer.appendLine("ID,Equipo,IP,Software,Activacion,Expiracion,Estado")
            var page = 0
            do {
                val result = dashboardService.search(page, 100, query, software, status)
                result.items.forEach { item ->
                    writer.appendLine(
                        listOf(
                            item.id.toString(), item.machineName, item.ipAddress, item.softwareName,
                            item.activationDate.toString(), item.expiryDate.toString(), item.status
                        ).joinToString(",") { csv(it) }
                    )
                }
                page++
            } while (result.hasNext)
        }
    }

    private fun csv(value: String): String {
        val safeValue = if (value.firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value
        return "\"${safeValue.replace("\"", "\"\"")}\""
    }
}
