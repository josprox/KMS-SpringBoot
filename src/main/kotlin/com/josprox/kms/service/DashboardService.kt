package com.josprox.kms.service

import com.josprox.kms.model.Activation
import com.josprox.kms.repository.ActivationRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class ActivationView(
    val id: Long,
    val machineName: String,
    val ipAddress: String,
    val softwareName: String,
    val activationDate: LocalDateTime,
    val expiryDate: LocalDateTime,
    val status: String
)

data class ActivationPage(
    val items: List<ActivationView>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)

data class ChartSeries(val labels: List<String>, val values: List<Long>)

data class DashboardSummary(
    val totalActivations: Long,
    val activeActivations: Long,
    val expiringSoon: Long,
    val expiredActivations: Long,
    val uniqueMachines: Long,
    val lastActivationAt: LocalDateTime?,
    val software: ChartSeries,
    val daily: ChartSeries,
    val softwareOptions: List<String>
)

@Service
class DashboardService(private val activationRepository: ActivationRepository) {
    private val expiringWindowDays = 30L

    fun search(
        page: Int,
        size: Int,
        query: String?,
        software: String?,
        status: String?
    ): ActivationPage {
        val now = LocalDateTime.now()
        val expiringBefore = now.plusDays(expiringWindowDays)
        var specification: Specification<Activation> = Specification { _, _, cb -> cb.conjunction() }

        query?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()?.take(100)?.let { term ->
            specification = specification.and { root, _, cb ->
                val pattern = "%$term%"
                cb.or(
                    cb.like(cb.lower(root.get("machineName")), pattern),
                    cb.like(cb.lower(root.get("ipAddress")), pattern),
                    cb.like(cb.lower(root.get("softwareName")), pattern)
                )
            }
        }

        software?.trim()?.takeIf { it.isNotEmpty() }?.take(120)?.let { selected ->
            specification = specification.and { root, _, cb ->
                cb.equal(root.get<String>("softwareName"), selected)
            }
        }

        when (status?.lowercase()) {
            "active" -> specification = specification.and { root, _, cb ->
                cb.greaterThan(root.get("expiryDate"), expiringBefore)
            }
            "expiring" -> specification = specification.and { root, _, cb ->
                cb.between(root.get("expiryDate"), now, expiringBefore)
            }
            "expired" -> specification = specification.and { root, _, cb ->
                cb.lessThan(root.get("expiryDate"), now)
            }
        }

        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(10, 100)
        val result = activationRepository.findAll(
            specification,
            PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "activationDate"))
        )
        return result.toResponse(now, expiringBefore)
    }

    fun summary(): DashboardSummary {
        val now = LocalDateTime.now()
        val expiringBefore = now.plusDays(expiringWindowDays)
        val total = activationRepository.count()
        val expired = activationRepository.countByExpiryDateBefore(now)
        val expiring = activationRepository.countByExpiryDateBetween(now, expiringBefore)

        val softwareCounts = activationRepository.countBySoftware()
        val chartStart = LocalDate.now().minusDays(13)
        val activationsByDay = activationRepository
            .findByActivationDateGreaterThanEqualOrderByActivationDateAsc(chartStart.atStartOfDay())
            .groupingBy { it.activationDate.toLocalDate() }
            .eachCount()
        val days = (0L..13L).map { chartStart.plusDays(it) }
        val dateFormatter = DateTimeFormatter.ofPattern("dd MMM")

        return DashboardSummary(
            totalActivations = total,
            activeActivations = total - expired,
            expiringSoon = expiring,
            expiredActivations = expired,
            uniqueMachines = activationRepository.countDistinctMachines(),
            lastActivationAt = activationRepository.findTopByOrderByActivationDateDesc()?.activationDate,
            software = ChartSeries(
                labels = softwareCounts.map { it.getSoftwareName() },
                values = softwareCounts.map { it.getTotal() }
            ),
            daily = ChartSeries(
                labels = days.map { it.format(dateFormatter) },
                values = days.map { (activationsByDay[it] ?: 0).toLong() }
            ),
            softwareOptions = activationRepository.findDistinctSoftwareNames()
        )
    }

    private fun Page<Activation>.toResponse(now: LocalDateTime, expiringBefore: LocalDateTime) =
        ActivationPage(
            items = content.map { activation ->
                ActivationView(
                    id = activation.id ?: 0,
                    machineName = activation.machineName,
                    ipAddress = activation.ipAddress,
                    softwareName = activation.softwareName,
                    activationDate = activation.activationDate,
                    expiryDate = activation.expiryDate,
                    status = when {
                        activation.expiryDate.isBefore(now) -> "expired"
                        !activation.expiryDate.isAfter(expiringBefore) -> "expiring"
                        else -> "active"
                    }
                )
            },
            page = number,
            size = size,
            totalElements = totalElements,
            totalPages = totalPages,
            hasNext = hasNext()
        )
}
