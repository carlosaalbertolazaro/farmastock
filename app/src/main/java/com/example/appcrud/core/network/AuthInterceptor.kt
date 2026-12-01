package com.example.appcrud.core.network

import com.example.appcrud.core.storage.SessionStorage
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val sessionStorage: SessionStorage,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = sessionStorage.getToken()
        val request = if (token.isNullOrBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }
        return chain.proceed(request).also { response ->
            if (response.code == 401) sessionStorage.clearSession()
        }
    }
}
