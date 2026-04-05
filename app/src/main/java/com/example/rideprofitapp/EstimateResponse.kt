package com.example.rideprofitapp.api

data class EstimateResponse(
    val trip_km: Double,
    val trip_min: Int,
    val total_km: Double,
    val total_min: Int,
    val lei_per_km: Double,
    val lei_per_hour: Double,
    val decision: String
)