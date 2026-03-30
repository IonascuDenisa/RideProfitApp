package com.example.rideprofitapp
import java.math.BigDecimal


data class RideThresholds(
    val leiPerHourGood: BigDecimal = BigDecimal("60.00"),
    val leiPerHourMedium: BigDecimal = BigDecimal("50.00"),
    val leiPerKmGood: BigDecimal = BigDecimal("3.20"),
    val leiPerKmMedium: BigDecimal = BigDecimal("2.50")
)