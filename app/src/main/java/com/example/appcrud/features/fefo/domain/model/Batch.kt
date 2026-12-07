package com.example.appcrud.features.fefo.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Batch(
    val id: String,
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
    val branchName: String,
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isWithdrawn: Boolean = false,
    val isSynced: Boolean = false,
)

data class BatchDraft(
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
    val photoUri: String?,
    val latitude: Double?,
    val longitude: Double?,
)

data class BatchEditDraft(
    val id: String,
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
)

enum class FefoStatus { GREEN, AMBER, RED }

data class FefoBatch(
    val batch: Batch,
    val daysRemaining: Int,
    val status: FefoStatus,
)

object FefoPolicy {
    const val EXPIRING_SOON_DAYS = 30

    fun evaluate(batch: Batch, today: LocalDate = LocalDate.now()): FefoBatch {
        val days = ChronoUnit.DAYS.between(today, LocalDate.parse(batch.expirationDate)).toInt()
        val status = when {
            days < 0 -> FefoStatus.RED
            days <= EXPIRING_SOON_DAYS -> FefoStatus.AMBER
            else -> FefoStatus.GREEN
        }
        return FefoBatch(batch, days, status)
    }
}
