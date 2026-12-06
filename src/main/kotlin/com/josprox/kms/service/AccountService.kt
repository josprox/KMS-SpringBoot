package com.josprox.kms.service

import com.josprox.kms.model.AdminUser
import com.josprox.kms.model.ApiCredential
import com.josprox.kms.repository.AdminUserRepository
import com.josprox.kms.repository.ApiCredentialRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDateTime
import java.util.Base64

data class IssuedApiKey(val credential: ApiCredential, val plainText: String)

@Service
class AccountService(
    private val users: AdminUserRepository,
    private val credentials: ApiCredentialRepository,
    private val passwordEncoder: PasswordEncoder
) {
    private val random = SecureRandom()

    fun requiresInitialSetup(): Boolean = users.countByRoleAndEnabledTrue("ROLE_ADMIN") == 0L

    @Transactional
    @Synchronized
    fun createInitialAdmin(displayName: String, username: String, password: String, confirmation: String): AdminUser {
        if (!requiresInitialSetup()) throw IllegalStateException("La configuración inicial ya fue completada.")
        return createUser(displayName, username, password, confirmation, "ROLE_ADMIN")
    }

    @Transactional
    fun createCorporateUser(
        displayName: String,
        username: String,
        password: String,
        confirmation: String,
        administrator: Boolean
    ): AdminUser = createUser(
        displayName,
        username,
        password,
        confirmation,
        if (administrator) "ROLE_ADMIN" else "ROLE_USER"
    )

    @Transactional
    fun issueApiKey(userId: Long, label: String): IssuedApiKey {
        val user = users.findById(userId).orElseThrow { IllegalArgumentException("Usuario no encontrado.") }
        if (!user.enabled) throw IllegalArgumentException("No se pueden emitir claves para un usuario deshabilitado.")
        val tokenId = randomHex(12)
        val token = "rq_${tokenId}_${randomToken(32)}"
        val credential = credentials.save(
            ApiCredential(
                tokenId = tokenId,
                tokenHash = sha256Hex(token),
                label = normalize(label, "label", 120),
                user = user
            )
        )
        return IssuedApiKey(credential, token)
    }

    @Transactional
    fun toggleUser(userId: Long, currentUsername: String) {
        val user = users.findById(userId).orElseThrow { IllegalArgumentException("Usuario no encontrado.") }
        if (user.username == currentUsername) throw IllegalArgumentException("No puedes deshabilitar tu propia cuenta.")
        if (user.role == "ROLE_ADMIN" && user.enabled && users.countByRoleAndEnabledTrue("ROLE_ADMIN") <= 1) {
            throw IllegalArgumentException("Debe permanecer al menos un administrador.")
        }
        users.save(user.copy(enabled = !user.enabled))
    }

    @Transactional
    fun toggleApiKey(id: Long) {
        val credential = credentials.findById(id).orElseThrow { IllegalArgumentException("Clave API no encontrada.") }
        credentials.save(credential.copy(enabled = !credential.enabled))
    }

    fun allUsers(): List<AdminUser> = users.findAll().sortedBy { it.username.lowercase() }
    fun allCredentials(): List<ApiCredential> = credentials.findAllByOrderByCreatedAtDesc()

    private fun createUser(
        displayName: String,
        username: String,
        password: String,
        confirmation: String,
        role: String
    ): AdminUser {
        val safeUsername = normalize(username, "usuario", 80).lowercase()
        if (!safeUsername.matches(Regex("[a-z0-9._-]{3,80}"))) {
            throw IllegalArgumentException("El usuario sólo puede usar letras, números, punto, guion y guion bajo.")
        }
        if (users.existsByUsername(safeUsername)) throw IllegalArgumentException("Ese usuario ya existe.")
        validatePassword(password, confirmation)
        return users.save(
            AdminUser(
                username = safeUsername,
                displayName = normalize(displayName, "nombre", 120),
                passwordHash = requireNotNull(passwordEncoder.encode(password)) {
                    "No se pudo proteger la contraseña."
                },
                role = role,
                createdAt = LocalDateTime.now()
            )
        )
    }

    private fun validatePassword(password: String, confirmation: String) {
        if (password != confirmation) throw IllegalArgumentException("Las contraseñas no coinciden.")
        if (password.length < 12 || !password.any(Char::isUpperCase) || !password.any(Char::isLowerCase) ||
            !password.any(Char::isDigit) || password.all(Char::isLetterOrDigit)
        ) {
            throw IllegalArgumentException("Usa al menos 12 caracteres con mayúscula, minúscula, número y símbolo.")
        }
    }

    private fun normalize(value: String, field: String, max: Int): String {
        val safe = value.trim()
        if (safe.isEmpty() || safe.length > max) throw IllegalArgumentException("El campo $field no es válido.")
        return safe
    }

    private fun randomToken(bytes: Int): String = ByteArray(bytes).also(random::nextBytes).let {
        Base64.getUrlEncoder().withoutPadding().encodeToString(it)
    }

    private fun randomHex(bytes: Int): String = ByteArray(bytes).also(random::nextBytes)
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun sha256Hex(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray())
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }
}
