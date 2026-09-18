package com.josprox.kms.controller

import com.josprox.kms.model.Activation
import com.josprox.kms.repository.ActivationRepository
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import java.time.LocalDateTime

@RestController
@RequestMapping("/api/v1")
class ActivationApiController(private val activationRepository: ActivationRepository) {

    @PostMapping("/register-activation")
    fun register(
        @RequestParam machineName: String,
        @RequestParam ipAddress: String,
        @RequestParam softwareName: String
    ): Activation {
        val safeMachineName = requiredField("machineName", machineName)
        val safeIpAddress = requiredField("ipAddress", ipAddress)
        val safeSoftwareName = requiredField("softwareName", softwareName)
        val activation = Activation(
            machineName = safeMachineName,
            ipAddress = safeIpAddress,
            softwareName = safeSoftwareName,
            activationDate = LocalDateTime.now(),
            expiryDate = LocalDateTime.now().plusDays(180)
        )
        return activationRepository.save(activation)
    }

    @GetMapping("/status")
    fun status() = mapOf("status" to "OK", "timestamp" to LocalDateTime.now())

    private fun requiredField(name: String, value: String): String {
        val normalized = value.trim()
        if (normalized.isEmpty() || normalized.length > 255) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "$name debe contener entre 1 y 255 caracteres")
        }
        return normalized
    }
}
