package com.josprox.kms

import com.josprox.kms.model.Activation
import com.josprox.kms.repository.ActivationRepository
import com.josprox.kms.service.DashboardService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.time.LocalDateTime

@SpringBootTest
class KmsApplicationTests @Autowired constructor(
    private val activationRepository: ActivationRepository,
    private val dashboardService: DashboardService
) {
    @BeforeEach
    fun cleanActivations() {
        activationRepository.deleteAll()
    }

    @Test
    fun contextLoads() {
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
