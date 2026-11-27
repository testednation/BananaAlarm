package com.example.data.remote

import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface HebcalZmanimService {
    @Headers("Accept: application/json")
    @GET("zmanim")
    suspend fun getZmanimRange(
        @Query("cfg") cfg: String = "json",
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("tzid") tzid: String,
        @Query("start") startDate: String,
        @Query("end") endDate: String
    ): ResponseBody
}

object HebcalClient {
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val api: HebcalZmanimService by lazy {
        Retrofit.Builder()
            .baseUrl("https://www.hebcal.com/")
            .client(okHttpClient)
            .build()
            .create(HebcalZmanimService::class.java)
    }
}
