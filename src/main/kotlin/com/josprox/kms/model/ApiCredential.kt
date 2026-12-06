package com.josprox.kms.model

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "api_credentials")
data class ApiCredential(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "token_id", unique = true, nullable = false, length = 24)
    val tokenId: String = "",

    @Column(name = "token_hash", nullable = false, length = 64)
    val tokenHash: String = "",

    @Column(nullable = false, length = 120)
    val label: String = "Requiem",

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    val user: AdminUser = AdminUser(),

    @Column(nullable = false)
    val enabled: Boolean = true,

    @Column(name = "created_at", nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @Column(name = "last_used_at")
    val lastUsedAt: LocalDateTime? = null
)
