package com.jarvisdiscordbot.dopplerplane.data

import retrofit2.http.GET
import retrofit2.http.Path

interface AdsbApiService {

    @GET("v2/point/{lat}/{lon}/{radius}")
    suspend fun getAircraftAtPoint(
        @Path("lat") lat: Double,
        @Path("lon") lon: Double,
        @Path("radius") radius: Double
    ): AdsbResponse

}
