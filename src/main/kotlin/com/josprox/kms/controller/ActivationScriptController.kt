package com.josprox.kms.controller

import com.josprox.kms.service.PublicEndpointService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.io.ClassPathResource
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.nio.charset.StandardCharsets

@RestController
class ActivationScriptController(private val publicEndpoints: PublicEndpointService) {
    @GetMapping("/activate.ps1", produces = ["text/plain;charset=UTF-8"])
    fun download(request: HttpServletRequest): ResponseEntity<String> {
        val endpoint = publicEndpoints.from(request)
        val template = ClassPathResource("static/activate.ps1").inputStream
            .bufferedReader(StandardCharsets.UTF_8)
            .use { it.readText() }
        val script = template
            .replace("__KMS_HOST__", endpoint.host)
            .replace("__KMS_PORT__", endpoint.kmsPort.toString())

        return ResponseEntity.ok()
            .header(
                HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename("activate.ps1").build().toString(),
            )
            .contentType(MediaType.parseMediaType("text/plain;charset=UTF-8"))
            .body(script)
    }
}
