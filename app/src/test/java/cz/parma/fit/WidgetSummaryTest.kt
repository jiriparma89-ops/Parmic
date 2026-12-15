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
}
