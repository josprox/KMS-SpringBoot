package com.josprox.kms.service

import com.josprox.kms.repository.ApiCredentialRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Service
class ActivationAccessService(
    private val apiCredentials: ApiCredentialRepository,
    @Value("\${kms.access.authorization-minutes:10}") authorizationMinutes: Long
) {
    private data class Challenge(val clientIp: String, val expiresAt: Instant)
    private data class Failures(val count: Int, val expiresAt: Instant)

    private val authorizationDuration = Duration.ofMinutes(authorizationMinutes.coerceIn(1, 1440))
    private val random = SecureRandom()
    private val challenges = ConcurrentHashMap<String, Challenge>()
    private val authorizations = ConcurrentHashMap<String, Instant>()
    private val failures = ConcurrentHashMap<String, Failures>()

    fun createChallenge(clientIp: String): String {
        cleanExpired()
        if (isBlocked(clientIp)) throw AccessDeniedException("Demasiados intentos. Intenta de nuevo en 15 minutos.")
        val nonce = ByteArray(32).also(random::nextBytes)
        val value = Base64.getUrlEncoder().withoutPadding().encodeToString(nonce)
        challenges[value] = Challenge(clientIp, Instant.now().plusSeconds(60))
        return value
    }

    @Transactional
    fun authorize(clientIp: String, tokenId: String, nonce: String, proof: String): Instant {
        cleanExpired()
        if (isBlocked(clientIp)) throw AccessDeniedException("Demasiados intentos. Intenta de nuevo en 15 minutos.")
        val credential = apiCredentials.findByTokenId(tokenId)
        if (credential == null || !credential.enabled || !credential.user.enabled) {
            recordFailure(clientIp)
            throw AccessDeniedException("Clave API inválida o revocada.")
        }
        val key = credential.tokenHash.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val challenge = challenges.remove(nonce)
        if (challenge == null || challenge.expiresAt.isBefore(Instant.now()) || challenge.clientIp != clientIp) {
            recordFailure(clientIp)
            throw AccessDeniedException("Reto inválido o vencido.")
        }

        val expected = hmac(key, nonce)
        val supplied = try {
            Base64.getUrlDecoder().decode(proof)
        } catch (_: IllegalArgumentException) {
            ByteArray(0)
        }
        if (!MessageDigest.isEqual(expected, supplied)) {
            recordFailure(clientIp)
            throw AccessDeniedException("Clave API incorrecta.")
        }

        failures.remove(clientIp)
        apiCredentials.save(credential.copy(lastUsedAt = java.time.LocalDateTime.now()))
        return Instant.now().plus(authorizationDuration).also { authorizations[clientIp] = it }
    }

    fun isAuthorized(clientIp: String): Boolean {
        val expiresAt = authorizations[clientIp] ?: return false
        if (expiresAt.isAfter(Instant.now())) return true
        authorizations.remove(clientIp, expiresAt)
        return false
    }

    private fun hmac(key: ByteArray, nonce: String): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256"))
        doFinal(nonce.toByteArray(Charsets.UTF_8))
    }

    private fun recordFailure(clientIp: String) {
        val now = Instant.now()
        failures.compute(clientIp) { _, current ->
            if (current == null || current.expiresAt.isBefore(now)) Failures(1, now.plusSeconds(900))
            else current.copy(count = current.count + 1)
        }
    }

    private fun isBlocked(clientIp: String): Boolean = failures[clientIp]?.let {
        it.expiresAt.isAfter(Instant.now()) && it.count >= 5
    } == true

    private fun cleanExpired() {
        val now = Instant.now()
        challenges.entries.removeIf { it.value.expiresAt.isBefore(now) }
        authorizations.entries.removeIf { it.value.isBefore(now) }
        failures.entries.removeIf { it.value.expiresAt.isBefore(now) }
    }
}

class AccessDeniedException(message: String) : RuntimeException(message)
