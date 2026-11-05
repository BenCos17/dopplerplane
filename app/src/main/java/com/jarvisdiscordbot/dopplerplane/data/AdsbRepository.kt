package com.jarvisdiscordbot.dopplerplane.data

import com.google.gson.GsonBuilder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class AdsbRepository(
    initialBaseUrl: String = "http://10.0.2.2:8000/"
) {
    private var currentBaseUrl: String = sanitizeUrl(initialBaseUrl) ?: "http://10.0.2.2:8000/"
    private var apiService: AdsbApiService = createApiService(currentBaseUrl)

    fun updateBaseUrl(newUrl: String) {
        val sanitized = sanitizeUrl(newUrl) ?: return
        if (sanitized != currentBaseUrl) {
            try {
                val newService = createApiService(sanitized)
                apiService = newService
                currentBaseUrl = sanitized
            } catch (_: Exception) {
                // Ignore temporary invalid URL states while typing
            }
        }
    }

    fun getBaseUrl(): String = currentBaseUrl

    suspend fun fetchAircraft(lat: Double, lon: Double, radiusNm: Double): Result<List<Aircraft>> {
        return try {
            val response = apiService.getAircraftAtPoint(lat, lon, radiusNm)
            val list = response.aircraft?.filter { it.isValidPosition } ?: emptyList()
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sanitizeUrl(url: String): String? {
        var trimmed = url.trim()
        if (trimmed.isEmpty()) return null

        // Replace 'localhost' or '127.0.0.1' with host machine alias '10.0.2.2' for Android emulator
        trimmed = trimmed
            .replace("localhost", "10.0.2.2")
            .replace("127.0.0.1", "10.0.2.2")

        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "http://$trimmed"
        }
        if (!trimmed.endsWith("/")) {
            trimmed = "$trimmed/"
        }

        val parsed = trimmed.toHttpUrlOrNull() ?: return null

        if (parsed.host.isEmpty() || parsed.host.contains("http")) {
            return null
        }

        return parsed.toString()
    }

    private fun createApiService(baseUrl: String): AdsbApiService {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        val gson = GsonBuilder()
            .registerTypeAdapter(Int::class.java, FlexibleIntAdapter())
            .registerTypeAdapter(Int::class.javaObjectType, FlexibleIntAdapter())
            .registerTypeAdapter(Double::class.java, FlexibleDoubleAdapter())
            .registerTypeAdapter(Double::class.javaObjectType, FlexibleDoubleAdapter())
            .create()

        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()

        return retrofit.create(AdsbApiService::class.java)
    }
}
