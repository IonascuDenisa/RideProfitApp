package com.example.rideprofitapp

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object UberEventStore {
    private val events = mutableListOf<UberEventLog>()

    fun addEvent(event: UberEventLog) {
        events.add(0, event)
        if (events.size > 800) {
            events.removeAt(events.lastIndex)
        }
    }

    fun getEvents(): List<UberEventLog> = events.toList()

    fun clear() {
        events.clear()
    }

    fun formatEvent(event: UberEventLog): String {
        val formatter = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        val time = formatter.format(Date(event.timestamp))

        return buildString {
            append("$time | ${eventTypeToName(event.eventType)}")
            append(" | class=${event.className}")
            append(" | change=${event.contentChangeTypes}")
            if (event.sourceClassName.isNotBlank()) {
                append(" | sourceClass=${event.sourceClassName}")
            }
            if (event.sourceViewId.isNotBlank()) {
                append(" | sourceId=${event.sourceViewId}")
            }
            if (event.sourceText.isNotBlank()) {
                append(" | sourceText=${event.sourceText}")
            }
            if (event.eventText.isNotBlank()) {
                append(" | eventText=${event.eventText}")
            }
            if (event.rootTextSnippet.isNotBlank()) {
                append(" | root=${event.rootTextSnippet}")
            }
        }
    }

    private fun eventTypeToName(eventType: Int): String {
        return when (eventType) {
            32 -> "TYPE_WINDOW_STATE_CHANGED"
            2048 -> "TYPE_WINDOW_CONTENT_CHANGED"
            16 -> "TYPE_VIEW_TEXT_CHANGED"
            4096 -> "TYPE_VIEW_SCROLLED"
            8 -> "TYPE_VIEW_FOCUSED"
            1 -> "TYPE_VIEW_CLICKED"
            else -> "TYPE_$eventType"
        }
    }
}