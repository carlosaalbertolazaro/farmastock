package com.example.appcrud.features.shrinkage.domain.model

enum class ShrinkageReviewStatus { PENDING, APPROVED, REJECTED }

data class ShrinkageReport(
    val id: String,
    val batchId: String,
    val batchLabel: String,
    val reason: String,
    val notes: String,
    val audioFilePath: String,
    val photoUri: String,
    val reviewStatus: ShrinkageReviewStatus = ShrinkageReviewStatus.PENDING,
    val isSynced: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class ShrinkageDraft(
    val batchId: String,
    val batchLabel: String,
    val reason: String,
    val notes: String,
    val audioFilePath: String?,
    val photoUri: String?,
)
