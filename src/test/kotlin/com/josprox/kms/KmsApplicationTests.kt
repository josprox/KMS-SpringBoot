package com.josprox.kms

import com.josprox.kms.model.Activation
import com.josprox.kms.repository.ActivationRepository
import com.josprox.kms.service.DashboardService
import com.josprox.kms.service.ActivationAccessService
import com.josprox.kms.service.AccessDeniedException
import org.flywaydb.core.Flyway
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.time.LocalDateTime
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest

@SpringBootTest
class KmsApplicationTests @Autowired constructor(
    private val activationRepository: ActivationRepository,
    private val dashboardService: DashboardService,
    private val activationAccessService: ActivationAccessService
) {
    @BeforeEach
    fun cleanActivations() {
        activationRepository.deleteAll()
    }

    @Test
    fun contextLoads() {
    }

    @Test
    fun `MySQL migration is accepted in H2 compatibility mode`() {
        val result = Flyway.configure()
            .dataSource("jdbc:h2:mem:flyway-mysql;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "")
            .locations("classpath:db/migration")
            .load()
            .migrate()

        assertThat(result.migrationsExecuted).isEqualTo(1)
    }

    @Test
    fun `KMS access requires a valid one-time password proof`() {
        val clientIp = "198.51.100.25"
        val nonce = activationAccessService.createChallenge(clientIp)
        val key = MessageDigest.getInstance("SHA-256")
            .digest("test-password".toByteArray())
        val mac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(key, "HmacSHA256"))
        }
        val proof = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(mac.doFinal(nonce.toByteArray()))

        activationAccessService.authorize(clientIp, nonce, proof)

        assertThat(activationAccessService.isAuthorized(clientIp)).isTrue()
        org.junit.jupiter.api.assertThrows<AccessDeniedException> {
            activationAccessService.authorize(clientIp, nonce, proof)
        }
    }

    @Test
    fun `dashboard data is filtered and paginated in the database`() {
        val now = LocalDateTime.now()
        activationRepository.saveAll((1..31).map { index ->
            Activation(
                machineName = "equipo-$index",
                ipAddress = "10.0.0.$index",
                softwareName = if (index % 2 == 0) "Windows" else "Office",
                activationDate = now.minusMinutes(index.toLong()),
                expiryDate = if (index == 1) now.minusDays(1) else now.plusDays(180)
            )
        })

        val firstPage = dashboardService.search(0, 10, null, "Windows", "active")
        val searched = dashboardService.search(0, 25, "equipo-7", null, null)
        val summary = dashboardService.summary()

        assertThat(firstPage.items).hasSize(10)
        assertThat(firstPage.totalElements).isEqualTo(15)
        assertThat(firstPage.hasNext).isTrue()
        assertThat(searched.items).hasSize(1)
        assertThat(summary.totalActivations).isEqualTo(31)
        assertThat(summary.expiredActivations).isEqualTo(1)
        assertThat(summary.uniqueMachines).isEqualTo(31)
    }
}
