package com.example.rideprofitapp.api

data class EstimateRequest(
    val pickup_address: String,
    val destination_address: String,
    val driver_to_pickup_km: Double,
    val driver_to_pickup_min: Int,
    val fare_lei: Double
)