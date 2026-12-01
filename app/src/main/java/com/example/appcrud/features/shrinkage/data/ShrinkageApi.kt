package com.example.appcrud.features.shrinkage.data

import com.example.appcrud.core.storage.ShrinkageEntity
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReport
import com.example.appcrud.features.shrinkage.domain.model.ShrinkageReviewStatus
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ShrinkageApi {
    @GET("mermas")
    suspend fun getReports(): List<ShrinkageDto>

    @POST("mermas")
    suspend fun submitReport(@Body report: ShrinkageDto): ShrinkageDto

    @PATCH("mermas/{id}")
    suspend fun reviewReport(
        @Path("id") reportId: String,
        @Body request: ReviewShrinkageRequestDto,
    ): ShrinkageDto
}

@Serializable
data class ShrinkageDto(
    val id: String,
    val batchId: String,
    val batchLabel: String,
    val reason: String,
    val notes: String = "",
    val audioFilePath: String,
    val photoUri: String,
    val reviewStatus: String = "PENDING",
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
data class ReviewShrinkageRequestDto(val reviewStatus: String)

fun ShrinkageDto.toDomain(): ShrinkageReport = ShrinkageReport(
    id = id,
    batchId = batchId,
    batchLabel = batchLabel,
    reason = reason,
    notes = notes,
    audioFilePath = audioFilePath,
    photoUri = photoUri,
    reviewStatus = reviewStatus.toReviewStatus(),
    isSynced = true,
    createdAt = createdAt,
)

fun ShrinkageReport.toDto(): ShrinkageDto = ShrinkageDto(
    id = id,
    batchId = batchId,
    batchLabel = batchLabel,
    reason = reason,
    notes = notes,
    audioFilePath = audioFilePath,
    photoUri = photoUri,
    reviewStatus = reviewStatus.name,
    createdAt = createdAt,
)

fun ShrinkageReport.toEntity(syncStatus: String = if (isSynced) "SYNCED" else "PENDING") =
    ShrinkageEntity(
        id = id,
        batchId = batchId,
        batchLabel = batchLabel,
        reason = reason,
        notes = notes,
        audioFilePath = audioFilePath,
        photoUri = photoUri,
        reviewStatus = reviewStatus.name,
        syncStatus = syncStatus,
        createdAt = createdAt,
    )

fun ShrinkageEntity.toDomain(): ShrinkageReport = ShrinkageReport(
    id = id,
    batchId = batchId,
    batchLabel = batchLabel,
    reason = reason,
    notes = notes,
    audioFilePath = audioFilePath,
    photoUri = photoUri,
    reviewStatus = reviewStatus.toReviewStatus(),
    isSynced = syncStatus == "SYNCED",
    createdAt = createdAt,
)

private fun String.toReviewStatus(): ShrinkageReviewStatus = when (uppercase()) {
    "APPROVED" -> ShrinkageReviewStatus.APPROVED
    "REJECTED" -> ShrinkageReviewStatus.REJECTED
    else -> ShrinkageReviewStatus.PENDING
}
