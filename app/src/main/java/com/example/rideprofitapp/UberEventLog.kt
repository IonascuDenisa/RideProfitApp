package com.example.rideprofitapp

data class UberEventLog(
    val timestamp: Long,
    val eventType: Int,
    val packageName: String,
    val className: String,
    val contentChangeTypes: Int,
    val eventText: String,
    val eventContentDescription: String,
    val sourceClassName: String,
    val sourceViewId: String,
    val sourceText: String,
    val sourceContentDescription: String,
    val sourceBounds: String,
    val rootTextSnippet: String,
    val rootFingerprint: Int,
    val textNodeCount: Int
)