package com.josprox.kms.repository

import com.josprox.kms.model.Activation
import com.josprox.kms.model.ApiCredential
import com.josprox.kms.model.AdminUser
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

@Repository
interface ActivationRepository : JpaRepository<Activation, Long>, JpaSpecificationExecutor<Activation> {
    fun countByExpiryDateBefore(moment: LocalDateTime): Long
    fun countByExpiryDateBetween(start: LocalDateTime, end: LocalDateTime): Long
    fun findTopByOrderByActivationDateDesc(): Activation?
    fun findByActivationDateGreaterThanEqualOrderByActivationDateAsc(start: LocalDateTime): List<Activation>

    @Query("select count(distinct lower(a.machineName)) from Activation a")
    fun countDistinctMachines(): Long

    @Query(
        """select a.softwareName as softwareName, count(a) as total
           from Activation a
           group by a.softwareName
           order by count(a) desc"""
    )
    fun countBySoftware(): List<SoftwareCountProjection>

    @Query("select distinct a.softwareName from Activation a order by a.softwareName")
    fun findDistinctSoftwareNames(): List<String>
}

interface SoftwareCountProjection {
    fun getSoftwareName(): String
    fun getTotal(): Long
}

@Repository
interface AdminUserRepository : org.springframework.data.jpa.repository.JpaRepository<com.josprox.kms.model.AdminUser, Long> {
    fun findByUsername(username: String): AdminUser?
    fun existsByUsername(username: String): Boolean
    fun countByRoleAndEnabledTrue(role: String): Long
}

@Repository
interface ApiCredentialRepository : JpaRepository<ApiCredential, Long> {
    fun findByTokenId(tokenId: String): ApiCredential?
    fun findAllByOrderByCreatedAtDesc(): List<ApiCredential>
}
