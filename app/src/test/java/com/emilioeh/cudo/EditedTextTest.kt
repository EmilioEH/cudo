package com.emilioeh.cudo

import com.emilioeh.cudo.model.editedText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class EditedTextTest {
    private val zone = ZoneId.of("America/Chicago")
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()

    private val now = at(2026, 12, 15, 14, 0)

    @Test fun recentEdits() {
        assertEquals("Edited just now", editedText(now - 20_000, now, zone))
        assertEquals("Edited 5 min ago", editedText(now - 5 * 60_000, now, zone))
        assertEquals("Edited 1 hour ago", editedText(now - 61 * 60_000, now, zone))
        assertEquals("Edited 3 hours ago", editedText(now - 3 * 3_600_000, now, zone))
        assertEquals("Edited just now", editedText(now + 60_000, now, zone))
    }

    @Test fun olderEdits() {
        assertEquals("Edited yesterday", editedText(at(2026, 12, 14, 9, 0), now, zone))
        assertEquals("Edited Dec 3", editedText(at(2026, 12, 3, 9, 0), now, zone))
        assertEquals("Edited Nov 2, 2025", editedText(at(2025, 11, 2, 9, 0), now, zone))
    }
}
