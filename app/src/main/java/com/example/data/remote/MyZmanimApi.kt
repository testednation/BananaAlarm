package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query
import retrofit2.http.Url
import java.net.InetAddress
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class MyZmanimProxyResponse(
    @Json(name = "ErrMsg") val errMsg: String? = null,
    @Json(name = "LocationID") val locationId: String? = null,
    @Json(name = "Time") val time: Map<String, Any?>? = null,
    @Json(name = "Place") val place: Map<String, Any?>? = null,
    @Json(name = "Zman") val zman: Map<String, Any?>? = null
)

interface MyZmanimProxyService {
    @Headers("Accept: application/json")
    @GET
    suspend fun fetchZmanimFromProxy(
        @Url fullEndpointUrl: String,
        @Query("lat") latitude: Double? = null,
        @Query("lon") longitude: Double? = null,
        @Query("postal") postal: String? = null,
        @Query("date") date: String
    ): MyZmanimProxyResponse
}

object ProxyUrlValidator {
    /**
     * Validates a user-configured MyZmanim proxy base URL:
     * - Must use HTTPS (blocks cleartext HTTP, javascript:, file:, etc.)
     * - Blocks loopback, link-local, and private RFC-1918 host literals
     * - Returns normalized endpoint ending with /api/zmanim
     */
    fun validateAndNormalizeEndpoint(rawBaseUrl: String): Result<String> {
        val trimmed = rawBaseUrl.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Proxy URL is empty"))
        }
        val parsed = trimmed.toHttpUrlOrNull()
            ?: return Result.failure(IllegalArgumentException("Enter a valid HTTPS proxy URL"))

        if (!parsed.isHttps) {
            return Result.failure(IllegalArgumentException("Proxy URL must use HTTPS"))
        }

        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) {
            return Result.failure(IllegalArgumentException("Proxy URL must not contain embedded credentials"))
        }

        val host = parsed.host.lowercase()
        if (host == "localhost" ||
            host.endsWith(".local") ||
            host.endsWith(".internal") ||
            isPrivateOrLoopbackLiteral(host)
        ) {
            return Result.failure(IllegalArgumentException("Private or local network hosts are not allowed"))
        }

        val sanitizedBase = parsed.newBuilder()
            .query(null)
            .fragment(null)
            .build()
            .toString()
            .trimEnd('/')
        val fullEndpoint = if (sanitizedBase.endsWith("/api/zmanim")) {
            sanitizedBase
        } else {
            "$sanitizedBase/api/zmanim"
        }
        return Result.success(fullEndpoint)
    }

    private fun isPrivateOrLoopbackLiteral(host: String): Boolean {
        val cleanHost = host.removePrefix("[").removeSuffix("]")
        val looksLikeIp = cleanHost.all { it.isDigit() || it == '.' } || cleanHost.contains(':')
        if (!looksLikeIp) return false
        return try {
            val addr = InetAddress.getByName(cleanHost)
            addr.isAnyLocalAddress ||
                addr.isLoopbackAddress ||
                addr.isLinkLocalAddress ||
                addr.isSiteLocalAddress ||
                addr.isMulticastAddress
        } catch (_: Throwable) {
            true
        }
    }
}

object MyZmanimProxyClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    val api: MyZmanimProxyService by lazy {
        Retrofit.Builder()
            .baseUrl("https://localhost/") // Overridden per request via validated @Url
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(MyZmanimProxyService::class.java)
    }
}
