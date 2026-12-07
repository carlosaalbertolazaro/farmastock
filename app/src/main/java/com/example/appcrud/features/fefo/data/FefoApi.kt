package com.example.appcrud.features.fefo.data

import com.example.appcrud.core.storage.BatchEntity
import com.example.appcrud.features.fefo.domain.model.Batch
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface FefoApi {
    @GET("lotes")
    suspend fun getBatches(): List<BatchDto>

    @POST("lotes")
    suspend fun receiveBatch(@Body batch: BatchDto): BatchDto

    @PATCH("lotes/{id}")
    suspend fun withdrawBatch(
        @Path("id") batchId: String,
        @Body request: WithdrawBatchRequestDto = WithdrawBatchRequestDto(),
    ): BatchDto

    @PATCH("lotes/{id}")
    suspend fun updateBatch(
        @Path("id") batchId: String,
        @Body request: BatchUpdateRequestDto,
    ): BatchDto
}

@Serializable
data class BatchDto(
    val id: String,
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
    val branchName: String = "Sucursal Centro",
    val photoUri: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isWithdrawn: Boolean = false,
)

@Serializable
data class WithdrawBatchRequestDto(val isWithdrawn: Boolean = true)

@Serializable
data class BatchUpdateRequestDto(
    val productName: String,
    val batchCode: String,
    val expirationDate: String,
    val quantity: Int,
)

fun BatchDto.toDomain(): Batch = Batch(
    id = id,
    productName = productName,
    batchCode = batchCode,
    expirationDate = expirationDate,
    quantity = quantity,
    branchName = branchName,
    photoUri = photoUri,
    latitude = latitude,
    longitude = longitude,
    isWithdrawn = isWithdrawn,
    isSynced = true,
)

fun Batch.toDto(): BatchDto = BatchDto(
    id = id,
    productName = productName,
    batchCode = batchCode,
    expirationDate = expirationDate,
    quantity = quantity,
    branchName = branchName,
    photoUri = photoUri,
    latitude = latitude,
    longitude = longitude,
    isWithdrawn = isWithdrawn,
)

fun Batch.toEntity(syncStatus: String = if (isSynced) "SYNCED" else "PENDING"): BatchEntity =
    BatchEntity(
        id = id,
        productName = productName,
        batchCode = batchCode,
        expirationDate = expirationDate,
        quantity = quantity,
        branchName = branchName,
        photoUri = photoUri,
        latitude = latitude,
        longitude = longitude,
        isWithdrawn = isWithdrawn,
        syncStatus = syncStatus,
    )

fun BatchEntity.toDomain(): Batch = Batch(
    id = id,
    productName = productName,
    batchCode = batchCode,
    expirationDate = expirationDate,
    quantity = quantity,
    branchName = branchName,
    photoUri = photoUri,
    latitude = latitude,
    longitude = longitude,
    isWithdrawn = isWithdrawn,
    isSynced = syncStatus == "SYNCED",
)
