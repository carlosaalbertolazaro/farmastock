package com.example.appcrud.features.notifications.data

import android.os.Build
import com.example.appcrud.core.network.apiCall
import com.example.appcrud.features.notifications.domain.repository.DeviceRepository
import javax.inject.Inject

class DeviceRepositoryImpl @Inject constructor(
    private val api: NotificationApi,
) : DeviceRepository {
    override suspend fun registerToken(token: String): Result<Unit> = apiCall {
        api.registerToken(DeviceTokenRequestDto(token = token, deviceName = Build.MODEL))
    }

    override suspend fun unregisterToken(token: String): Result<Unit> = apiCall {
        api.unregisterToken(token)
    }
}
