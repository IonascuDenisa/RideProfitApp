package com.example.rideprofitapp

import android.content.Context
import java.math.BigDecimal

object ThresholdsRepository {
    private const val PREFS_NAME = "ride_thresholds"

    private const val KEY_LEI_PER_HOUR_GOOD = "lei_per_hour_good"
    private const val KEY_LEI_PER_HOUR_MEDIUM = "lei_per_hour_medium"
    private const val KEY_LEI_PER_KM_GOOD = "lei_per_km_good"
    private const val KEY_LEI_PER_KM_MEDIUM = "lei_per_km_medium"

    fun load(context: Context): RideThresholds {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        return RideThresholds(
            leiPerHourGood = prefs.getString(KEY_LEI_PER_HOUR_GOOD, "60.00")!!.toBigDecimal(),
            leiPerHourMedium = prefs.getString(KEY_LEI_PER_HOUR_MEDIUM, "50.00")!!.toBigDecimal(),
            leiPerKmGood = prefs.getString(KEY_LEI_PER_KM_GOOD, "3.20")!!.toBigDecimal(),
            leiPerKmMedium = prefs.getString(KEY_LEI_PER_KM_MEDIUM, "2.50")!!.toBigDecimal()
        )
    }

    fun save(context: Context, thresholds: RideThresholds) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        prefs.edit()
            .putString(KEY_LEI_PER_HOUR_GOOD, thresholds.leiPerHourGood.toPlainString())
            .putString(KEY_LEI_PER_HOUR_MEDIUM, thresholds.leiPerHourMedium.toPlainString())
            .putString(KEY_LEI_PER_KM_GOOD, thresholds.leiPerKmGood.toPlainString())
            .putString(KEY_LEI_PER_KM_MEDIUM, thresholds.leiPerKmMedium.toPlainString())
            .apply()
    }
}