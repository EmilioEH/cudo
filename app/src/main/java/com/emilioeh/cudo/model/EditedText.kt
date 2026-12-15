package com.emilioeh.cudo.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "Edited just now", "Edited 5 min ago", "Edited 3 hours ago", "Edited yesterday", "Edited Dec 3". */
fun editedText(updatedAt: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val minutes = ((now - updatedAt).coerceAtLeast(0L)) / 60_000L
    return when {
        minutes < 1 -> "Edited just now"
        minutes < 60 -> "Edited $minutes min ago"
        minutes < 24 * 60 -> {
            val hours = minutes / 60
            if (hours == 1L) "Edited 1 hour ago" else "Edited $hours hours ago"
        }
        else -> {
            val then = Instant.ofEpochMilli(updatedAt).atZone(zone).toLocalDate()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            when {
                then == today.minusDays(1) -> "Edited yesterday"
                then.year == today.year -> "Edited " + then.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
                else -> "Edited " + then.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
            }
        }
    }
}
