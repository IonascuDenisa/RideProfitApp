package com.example.rideprofitapp

object RideProfitCalculator {

    fun evaluate(data: RideData): RideScore? {
        val fare = data.fareRon ?: return null
        val pickupMinutes = data.pickupMinutes ?: return null
        val pickupKm = data.pickupKm ?: return null
        val tripMinutes = data.tripMinutes ?: return null
        val tripKm = data.tripKm ?: return null

        val totalMinutes = pickupMinutes + tripMinutes
        val totalKm = pickupKm + tripKm

        if (totalMinutes <= 0 || totalKm <= 0.0) return null

        val leiPerKm = fare / totalKm
        val leiPerHour = fare / (totalMinutes / 60.0)

        val kmScore = when {
            leiPerKm >= 3.2 -> ScoreLevel.GOOD
            leiPerKm >= 2.5 -> ScoreLevel.MEDIUM
            else -> ScoreLevel.BAD
        }

        val hourScore = when {
            leiPerHour >= 60.0 -> ScoreLevel.GOOD
            leiPerHour >= 50.0 -> ScoreLevel.MEDIUM
            else -> ScoreLevel.BAD
        }

        val finalLevel = worst(kmScore, hourScore)

        return RideScore(
            leiPerKm = leiPerKm,
            leiPerHour = leiPerHour,
            kmLevel = kmScore,
            hourLevel = hourScore,
            level = finalLevel
        )
    }

    private fun worst(a: ScoreLevel, b: ScoreLevel): ScoreLevel {
        return when {
            a == ScoreLevel.BAD || b == ScoreLevel.BAD -> ScoreLevel.BAD
            a == ScoreLevel.MEDIUM || b == ScoreLevel.MEDIUM -> ScoreLevel.MEDIUM
            else -> ScoreLevel.GOOD
        }
    }
}