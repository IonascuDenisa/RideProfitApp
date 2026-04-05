package com.example.rideprofitapp.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface RideApi {

    @POST("estimate")
    suspend fun estimate(
        @Body request: EstimateRequest
    ): Response<EstimateResponse>
}