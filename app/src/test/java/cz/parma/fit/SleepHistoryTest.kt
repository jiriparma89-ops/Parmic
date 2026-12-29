package cz.parma.fit

import androidx.health.connect.client.records.SleepSessionRecord
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class SleepHistoryTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.parse("2026-12-14")
    private val midnight = day.atStartOfDay(zone).toInstant()
    private fun entry(from: Long, until: Long) = SleepEntry(
        midnight.plusSeconds(from*3600), midnight.plusSeconds(until*3600), "phone", Instant.EPOCH)
    private fun report(vararg records: SleepEntry) =
        sleepHistory(records.toList(), day, day, zone, midnight.plusSeconds(18*3600))

    @Test fun previousNightAndPostShiftNapCountByWakeDay() {
        val text = report(entry(-2,6), entry(10,12), entry(-24,-16), entry(17,21))
        assertTrue(text.contains("včetně bdění: 10 h 0 min"))
        assertTrue(text.contains("13.12. 8:00"))
        assertTrue(text.contains("14.12. 10:00"))
        assertFalse(text.contains("Garmin"))
    }

    @Test fun thirtyDayHistoryUsesOnlyAvailableWakeDays() {
        val text = report(entry(-29*24-2, -29*24+6), entry(-2,6), entry(-30*24-2,-30*24+6))
        assertTrue(text.contains("dostupné dny: 2/30"))
        assertTrue(text.contains("Průměr dostupných dnů (včetně bdění): 8 h 0 min"))
        assertTrue(text.contains("15.11. 8:00"))
        assertFalse(text.contains("14.11. 8:00"))
        assertTrue(report().contains("dostupné dny: 0/30"))
        assertFalse(report().contains("Průměr dostupných dnů"))
    }

    @Test fun exactMidnightBelongsToNewDay() {
        assertTrue(report(entry(-4,0)).contains("14.12. 4:00"))
    }

    @Test fun repeatedAndOverlappingSourcesAreNotAddedTwice() {
        assertEquals(480L, sessionMinutes(listOf(entry(-2,4),entry(-2,4),entry(3,6))))
        assertNull(sessionMinutes(emptyList()))
    }

    @Test fun invalidIntervalsDoNotCreateNegativeOrZeroSleep() {
        assertNull(sessionMinutes(listOf(entry(6, 2), entry(3, 3))))
        assertEquals(120L, sessionMinutes(listOf(entry(-5, -6), entry(2, 4), entry(9, 8))))
        assertTrue(report(entry(6, 2), entry(3, 3)).contains("bez údajů"))
    }

    @Test fun stageAndOriginComeFromActualRecord() {
        val garmin = entry(-1,6).copy(origin = "com.garmin.android.apps.connectmobile",
            phases = mapOf("REM" to Duration.ofMinutes(43)))
        assertTrue(report(garmin).contains("Garmin Connect"))
        assertTrue(report(garmin).contains("REM 43 min"))
        assertTrue(report(entry(-2,6)).contains("Fáze spánku nejsou dostupné"))
        assertTrue(report().contains("bez údajů"))
    }

    @Test fun impossiblePhaseTotalsAreNotDisplayedAsMeasuredSleep() {
        val session = entry(-2,6)
        for (phases in listOf(
            mapOf("REM" to Duration.ofMinutes(-1)),
            mapOf("REM" to Duration.ofHours(5), "Lehký" to Duration.ofHours(4))
        )) {
            val text = report(session.copy(phases = phases))
            assertTrue(text.contains("Fáze spánku nejsou dostupné"))
            assertTrue(text.contains("8 h 0 min"))
            assertFalse(text.contains("REM "))
        }
    }

    @Test fun actualElapsedTimeAcrossSpringClockChange() {
        val start = Instant.parse("2026-03-28T21:00:00Z")
        val end = Instant.parse("2026-03-29T04:00:00Z")
        val date = end.atZone(zone).toLocalDate()
        assertTrue(sleepHistory(listOf(SleepEntry(start,end,"phone",end)), date,date,zone,end)
            .contains("29.3. 7:00"))
    }

    @Test fun missingOrBrokenSleepNeverAppearsAsZeroOnCardOrChart() {
        val fragment = entry(0,1).copy(end=midnight.plusSeconds(45))
        val impossible = entry(2,3).copy(awake=java.time.Duration.ofHours(2))
        val now = midnight.plusSeconds(18*3600)
        for (records in listOf(emptyList(), listOf(fragment, impossible), listOf(entry(-24,-18)))) {
            val history = sleepHistory(records,day,day,zone,now)
            assertTrue(history.contains("bez údajů"))
            assertFalse(history.contains("0 h 0 min"))
            assertFalse(history.contains("14.12. 0:00"))
            assertNull(mainSleep(records,now,zone))
        }
        assertEquals(420L, sessionMinutes(listOf(entry(-1,6),fragment,impossible)))
    }

    @Test fun repeatedAwakeStageIsDiscountedOnceAndUnknownGapsStayUnknown() {
        val record = entry(-2,6)
        val awake = SleepSegment(midnight, midnight.plusSeconds(600), SleepSessionRecord.STAGE_TYPE_AWAKE)
        val rem = SleepSegment(midnight.plusSeconds(600), midnight.plusSeconds(620), SleepSessionRecord.STAGE_TYPE_REM)
        val result = record.withStages(listOf(rem, awake, awake))
        assertEquals(Duration.ofMinutes(10), result.awake)
        assertEquals(470L, mainSleep(listOf(result), record.end, zone)!!.upperMinutes)
        assertTrue(report(result).contains("REM <1 min"))
        assertEquals(2, result.phases.size)
    }

    @Test fun crossedOrMalformedStagesDoNotSupplyPhaseOrAwakeTotals() {
        val record = entry(-2,6)
        val rem = SleepSegment(midnight, midnight.plusSeconds(600), SleepSessionRecord.STAGE_TYPE_REM)
        for (invalid in listOf(rem.copy(stage = SleepSessionRecord.STAGE_TYPE_AWAKE),
            rem.copy(start = record.start.minusSeconds(1)), rem.copy(end = record.end.plusSeconds(1)),
            rem.copy(end = midnight))) {
            val result = record.withStages(listOf(rem, invalid))
            assertTrue(result.phases.isEmpty())
            assertEquals(Duration.ZERO, result.awake)
            assertTrue(report(result).contains("Fáze spánku nejsou dostupné"))
        }
    }

    @Test fun wakeDayChartUnionsOverlapsAcrossMidnightAndRejectsFutureRecords() {
        val earlier = entry(-6, -1)
        val later = entry(-5, 1).copy(origin = "watch")
        val rows = listOf(earlier, later, later, entry(14, 21), entry(3, 3))
        val now = midnight.plusSeconds(18*3600)
        assertEquals(mapOf(day to 420L), wakeDayMinutes(rows, zone, now))
        assertEquals(report(*rows.toTypedArray()), report(*rows.reversed().toTypedArray()))
        assertTrue(report(*rows.toTypedArray()).contains("včetně bdění: 7 h 0 min"))
        assertTrue(report(*rows.toTypedArray()).contains("dostupné dny: 1/30"))
    }

    @Test fun mergedWakeDayIncludesAllContributingSources() {
        val garmin = entry(-6, -1).copy(origin = "com.garmin.android.apps.connectmobile")
        val watch = entry(-5, 1).copy(origin = "watch")
        val unrelated = entry(-20, -18).copy(origin = "unrelated")
        val text = report(garmin, watch, unrelated)
        assertTrue(text.contains("Zdroje: Garmin Connect, watch"))
        assertFalse(text.contains("unrelated"))
        assertTrue(text.contains("včetně bdění: 7 h 0 min"))
        assertTrue(text.contains("Poslední záznam (watch)"))
    }

    @Test fun freshnessUsesWakeDayNotTimeOfImport() {
        assertTrue(report(entry(-10,-2).copy(modified = midnight)).contains("Starší záznam"))
        assertTrue(report(entry(-4, 1)).contains("Dnešní probuzení"))
        assertTrue(report(entry(16, 23)).contains("Poslední probuzení není dostupné"))
    }
}
