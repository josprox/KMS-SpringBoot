package com.josprox.kms.controller

import com.josprox.kms.service.AccessDeniedException
import com.josprox.kms.service.ActivationAccessService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

data class KmsAuthorizationRequest(val tokenId: String = "", val nonce: String = "", val proof: String = "")
data class KmsAuthorizationResponse(val authorized: Boolean, val expiresAt: Instant)

@RestController
@RequestMapping("/api/v1/kms-access")
class KmsAccessController(private val activationAccessService: ActivationAccessService) {
    @GetMapping("/challenge")
    fun challenge(request: HttpServletRequest) = mapOf(
        "nonce" to activationAccessService.createChallenge(clientIp(request))
    )

    @PostMapping("/authorize")
    fun authorize(
        request: HttpServletRequest,
        @RequestBody body: KmsAuthorizationRequest
    ) = KmsAuthorizationResponse(
        authorized = true,
        expiresAt = activationAccessService.authorize(clientIp(request), body.tokenId, body.nonce, body.proof)
    )

    @ExceptionHandler(AccessDeniedException::class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    fun denied(error: AccessDeniedException) = mapOf("error" to (error.message ?: "Acceso denegado"))

    private fun clientIp(request: HttpServletRequest): String {
        val forwarded = request.getHeader("X-Requiem-Client-IP")
        return if (request.remoteAddr in setOf("127.0.0.1", "0:0:0:0:0:0:0:1", "::1") && !forwarded.isNullOrBlank()) {
            forwarded.trim()
        } else {
            request.remoteAddr
        }
    }
}
