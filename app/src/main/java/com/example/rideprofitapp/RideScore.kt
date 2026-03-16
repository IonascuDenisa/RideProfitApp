package com.example.rideprofitapp

data class RideScore(
    val leiPerKm: Double,
    val leiPerHour: Double,
    val kmLevel: ScoreLevel,
    val hourLevel: ScoreLevel,
    val level: ScoreLevel
)

enum class ScoreLevel {
    GOOD,
    MEDIUM,
    BAD
}