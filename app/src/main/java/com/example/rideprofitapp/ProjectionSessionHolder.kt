package com.example.rideprofitapp

import android.content.Intent

object ProjectionSessionHolder {
    var resultCode: Int? = null
    var resultData: Intent? = null

    fun isAuthorized(): Boolean {
        return resultCode != null && resultData != null
    }

    fun clear() {
        resultCode = null
        resultData = null
    }
}
