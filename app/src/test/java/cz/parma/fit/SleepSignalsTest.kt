package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

class SleepSignalsTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2026,12,24)
    private val now = day.atTime(19,0).atZone(zone).toInstant()
    private fun night(age: Long, hour: Int = 7, minute: Int = 0): SleepEntry {
        val end = day.minusDays(age).atTime(hour,minute).atZone(zone).toInstant()
        return SleepEntry(end.minusSeconds(28800), end, "watch", end)
    }

    @Test fun missingPhasesAndInsufficientHistoryStayUnknown() {
        val history = listOf(night(1), night(2), night(3))
        assertEquals(SleepSignals(),sleepSignals(history + night(0,21),now,zone))
        val copies = List(5) { night(1) } + night(0,13) + night(2) + night(7)
        assertEquals(SleepSignals(),sleepSignals(copies,now,zone))
    }

    @Test fun midpointWrapsAcrossMidnightAndIgnoresNaps() {
        val history = listOf(night(1,3,50), night(2,4,10), night(3,3,55))
        val nap = night(0,17).let { it.copy(start = it.end.minusSeconds(1800)) }
        assertEquals(false,sleepSignals(history + night(0,4,5) + nap,now,zone).irregular)
        val changed = history + night(0,13) + nap
        assertEquals(true,sleepSignals(changed,now,zone).irregular)
        assertEquals(sleepSignals(changed,now,zone),sleepSignals(changed.reversed() + changed,now,zone))
    }

    @Test fun longMeasuredWakefulnessWarnsWithoutAssumingUnclassifiedTimeWasSleep() {
        val row = night(0)
        val hour = Duration.ofHours(1)
        val partial = row.copy(awake = hour, phases = mapOf("Bdění" to hour))
        assertEquals(SleepSignals(60,null,true),sleepSignals(listOf(partial,partial),now,zone))
        val short = row.copy(awake = Duration.ofMinutes(5),phases = mapOf("Bdění" to Duration.ofMinutes(5)))
        assertNull(sleepSignals(listOf(short),now,zone).disrupted)
        val full = short.copy(phases = short.phases + ("Lehký" to Duration.ofMinutes(475)))
        assertEquals(SleepSignals(5,null,false),sleepSignals(listOf(full),now,zone))
    }
}
