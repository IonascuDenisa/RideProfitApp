package com.example.rideprofitapp
import java.math.BigDecimal


data class RideScore(
    val leiPerKm: BigDecimal,
    val leiPerHour: BigDecimal,
    val kmLevel: ScoreLevel,
    val hourLevel: ScoreLevel,
    val level: ScoreLevel
)

enum class ScoreLevel {
    GOOD,
    MEDIUM,
    BAD
}