package com.example.rideprofitapp

import java.math.BigDecimal
import java.math.RoundingMode

object RideProfitCalculator {

    fun evaluate(
        data: RideData,
        thresholds: RideThresholds
    ): RideScore? {

        val fare = data.fareRon ?: return null
        val pickupMinutes = data.pickupMinutes ?: return null
        val pickupKm = data.pickupKm ?: return null
        val tripMinutes = data.tripMinutes ?: return null
        val tripKm = data.tripKm ?: return null

        val totalMinutes = pickupMinutes + tripMinutes
        val totalKm = pickupKm.add(tripKm)

        if (totalMinutes <= 0 || totalKm.compareTo(BigDecimal.ZERO) <= 0) return null

        val totalMinutesBd = BigDecimal(totalMinutes.toString())

        val hours = totalMinutesBd.divide(BigDecimal("60"), 6, RoundingMode.HALF_UP)

        val leiPerKm = fare.divide(totalKm, 2, RoundingMode.HALF_UP)
        val leiPerHour = fare.divide(hours, 2, RoundingMode.HALF_UP)

        val kmScore = when {
            leiPerKm.compareTo(thresholds.leiPerKmGood) >= 0 -> ScoreLevel.GOOD
            leiPerKm.compareTo(thresholds.leiPerKmMedium) >= 0 -> ScoreLevel.MEDIUM
            else -> ScoreLevel.BAD
        }

        val hourScore = when {
            leiPerHour.compareTo(thresholds.leiPerHourGood) >= 0 -> ScoreLevel.GOOD
            leiPerHour.compareTo(thresholds.leiPerHourMedium) >= 0 -> ScoreLevel.MEDIUM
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