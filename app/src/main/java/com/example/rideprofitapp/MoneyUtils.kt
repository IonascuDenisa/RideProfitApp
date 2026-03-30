package com.example.rideprofitapp

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyUtils {

    fun toMoney(value: Double): BigDecimal {
        return BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_UP)
    }

    fun fromString(value: String): BigDecimal? {
        return try {
            BigDecimal(value.replace(",", ".")).setScale(2, RoundingMode.HALF_UP)
        } catch (_: Exception) {
            null
        }
    }

    fun format(value: BigDecimal): String {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString()
    }
}