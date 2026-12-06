package com.josprox.kms.model

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "admin_users")
data class AdminUser(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(unique = true, nullable = false)
    val username: String = "",

    @Column(nullable = false)
    val passwordHash: String = "",

    @Column(name = "user_role", nullable = false)
    val role: String = "ROLE_USER",

    @Column(name = "display_name", nullable = false)
    val displayName: String = "",

    @Column(nullable = false)
    val enabled: Boolean = true,

    @Column(name = "created_at", nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now()
)
