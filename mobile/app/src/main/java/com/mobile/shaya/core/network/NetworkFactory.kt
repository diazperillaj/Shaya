package com.mobile.shaya.core.network

import com.mobile.shaya.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

/**
 * Agrega `Authorization: Bearer` a cada petición y avisa cuando el servidor
 * rechaza la sesión (401), salvo en el propio login.
 */
class AuthInterceptor(
    private val tokenProvider: () -> String?,
    private val onUnauthorized: () -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenProvider()
        val request = chain.request().newBuilder().apply {
            if (token != null) header("Authorization", "Bearer $token")
        }.build()

        val response = chain.proceed(request)
        val isLogin = request.url.encodedPath.contains("/auth/")
        if (response.code == 401 && token != null && !isLogin) onUnauthorized()
        return response
    }
}

object NetworkFactory {

    fun okHttp(authInterceptor: AuthInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC)
                    )
                }
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

    fun retrofit(client: OkHttpClient, json: Json, baseUrl: String = BuildConfig.API_BASE_URL): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory(JSON_MEDIA_TYPE))
            .build()

    /**
     * El asistente vive en otro servicio, detrás del mismo dominio en `/chat/`
     * (como en la web): `https://host/api/v1/` → `https://host/chat/api/v1/`.
     */
    fun chatBaseUrl(apiBaseUrl: String = BuildConfig.API_BASE_URL): String =
        apiBaseUrl.removeSuffix("/").removeSuffix("api/v1") + "chat/api/v1/"
}
