package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class SleepWindowTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val day = LocalDate.of(2028,3,26) // DST, 23 h day
    private val now = day.atTime(17,0).atZone(zone).toInstant()
    private fun row(start: Long, end: Long, awake: Long = 0, origin: String = "watch") =
        SleepEntry(now.plusSeconds(start*60),now.plusSeconds(end*60),origin,now,awake=Duration.ofMinutes(awake))

    @Test fun splitSleepAndRepeatedImportsKeepPrimaryAndDailyMeasuresSeparate() {
        val main = row(-960,-600,30)
        val nap = row(-180,-90,10)
        val rows = listOf(main,nap,main,nap.copy(origin="phone",awake=Duration.ZERO),row(-60,10))
        fun read(data:List<SleepEntry>) = coachWeekSnapshot(now,zone,data,emptyList(),emptyList())!!
        val result = read(rows)
        assertEquals(330L,result.sleep?.upperMinutes)
        assertEquals(CoachSleep(410,"phone, watch"),result.sleep24)
        assertEquals(result.sleep24,read(rows.reversed()).sleep24)
        assertEquals(mapOf(day to 410L),result.history?.sleep)
    }

    @Test fun cutoffUsesElapsedHoursAndYesterdayIsNotTodaysRecovery() {
        val prior = row(-1500,-1400,10)
        assertNull(sleepLast24(listOf(prior),now,zone))
        val data = listOf(prior,row(-800,-500))
        assertEquals(340L,sleepLast24(data,now,zone)?.upperMinutes)
        assertEquals(300L,dailyCoachSleep(data,now,zone)[day])
        assertNull(sleepLast24(listOf(row(-45,0,45),row(-90,5)),now,zone))
    }

    @Test fun overlappingSourcesAcrossMidnightClaimMinutesOnlyOnce() {
        val records = listOf(row(-1140,-965),row(-1130,-930,15,"phone"))
        assertEquals(mapOf(day to 195L),dailyCoachSleep(records,now,zone))
        assertEquals(195L,sleepLast24(records,now,zone)?.upperMinutes)
    }
}
