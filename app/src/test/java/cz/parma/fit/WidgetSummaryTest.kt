package cz.parma.fit

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WidgetSummaryTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val now = Instant.parse("2026-12-13T23:10:00Z")

    private fun summary(code: String?, total: Long = 123, at: Instant = now, source: String? = zone.id) =
        widgetSummary(now, zone, code, total, at, source)

    @Test fun distinguishesRecordedZeroAndMissingData() {
        assertEquals("0 kroků", summary(null, 0).steps)
        assertEquals("Načteno 00:10", summary(null, 0).time)
        assertEquals("Kroky bez údajů", summary(null, -1).steps)
    }

    @Test fun rejectsPreviousDayFutureTimeOrOtherZone() {
        assertEquals("Kroky bez údajů", summary("R", at = now.minusSeconds(601)).steps)
        assertEquals("Kroky bez údajů", summary("R", at = now.plusSeconds(1)).steps)
        assertEquals("Kroky bez údajů", summary("R", source = "UTC").steps)
        assertEquals("123 kroků", summary("R", at = now.minusSeconds(600)).steps)
    }

    @Test fun missingShiftIsNotAnAssumedDayOff() {
        assertEquals("Směna nezadaná", summary(null).shift)
        assertEquals("Dovolená", summary("D").shift)
        assertEquals("Volno", summary("V").shift)
        assertEquals("Krátká 06–14", summary("SD").shift)
        assertEquals("Noční 18–06", summary("N").shift)
    }

    @Test fun invalidFutureAndNegativeReadCannotOverwriteCurrentWidget() {
        val current = WidgetSteps(680L, now, zone.id)
        assertEquals(current, current.refreshedBy(current.copy(readAt = now.plusSeconds(1)), now))
        assertEquals(current, current.refreshedBy(current.copy(total = -1L), now))
        val next = current.copy(total = 0L, readAt = now.plusSeconds(1))
        assertEquals(next, current.refreshedBy(next, next.readAt))
    }

    @Test fun delayedReadFromPriorTimezoneCannotUndoNewerWidget() {
        val current = WidgetSteps(680L, now, zone.id)
        val oldZone = current.copy(total = 900L, zone = "UTC", readAt = now.minusSeconds(1))
        assertEquals(current, current.refreshedBy(oldZone, now))
        val newZone = current.copy(total = 42L, zone = "UTC", readAt = now.plusSeconds(1))
        assertEquals(newZone, current.refreshedBy(newZone, newZone.readAt))
    }

    @Test fun repeatedRefreshReplacesTotalAndLateResponseCannotUndoCorrection() {
        val first = WidgetSteps(800L, now.minusSeconds(2), zone.id)
        val repeat = first.copy(readAt = now.minusSeconds(1))
        val corrected = first.copy(total = 680L, readAt = now)
        assertEquals(repeat, first.refreshedBy(repeat, now))
        assertEquals(corrected, repeat.refreshedBy(corrected, now))
        assertEquals(corrected, corrected.refreshedBy(first, now))
        assertNull(first.refreshedBy(corrected.copy(total = null), now).total)
        assertEquals(first, corrected.refreshedBy(first, first.readAt))
    }
}
