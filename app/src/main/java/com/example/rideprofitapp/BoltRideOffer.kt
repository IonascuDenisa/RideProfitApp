package com.example.rideprofitapp

data class BoltRideOffer(
    val fareLei: Double?,
    val pickupMinutes: Int?,
    val pickupKm: Double?,
    val pickupAddress: String?,
    val destinationAddress: String?
)