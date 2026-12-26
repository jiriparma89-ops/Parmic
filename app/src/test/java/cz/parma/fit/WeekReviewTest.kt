package cz.parma.fit

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WeekReviewTest {
    private val zone = ZoneId.of("Europe/Prague")
    private val monday = LocalDate.of(2026, 3, 30)
    private val now = monday.atTime(12, 0).atZone(zone).toInstant()
    private fun at(offset: Long, hour: Int) = monday.minusDays(offset).atTime(hour, 30).atZone(zone).toInstant()

    @Test fun mondayClosesCalendarWeekAndCountsActualElapsedMinutesAcrossDst() {
        val ride = WorkoutSession(at(1, 0), at(1, 4), 1, "watch")
        val night = SleepEntry(at(3, 23), at(2, 6), "watch", at(2, 6), awake = Duration.ofMinutes(30))
        val data = mapOf("response.2026-03-28" to "TIRED", "response.2026-03-28.knee" to "PAIN",
            "response.2026-03-28.energy" to "LOW")
        val report = progressReport(now, zone, listOf(ride, ride, ride.copy(source = "phone"),
            ride.copy(start = at(0, 0), end = at(0, 4))), listOf(night, night), data)
            .substringBefore("PŘEDCHOZÍ TÝDEN")
        assertTrue(report.contains("23. 3. – 29. 3."))
        assertTrue(report.contains("180 min tréninku (1/7 dní)"))
        assertTrue(report.contains("nejvýše 6 h 30 min (1/7 dní)"))
        assertTrue(report.contains("pod 7 h v 1/1"))
        assertTrue(report.contains("bolesti kolene • 1"))
    }

    @Test fun withoutHealthOrGoalUsesOnlyRecordedDaysAndNeverRewritesHistory() {
        val settings = mutableMapOf("foods" to """[{"day":"2026-03-23","kcal":100},
            {"day":"2026-03-23","kcal":200},{"day":"2026-03-24","kcal":"?"},
            {"day":"2026-03-24","kcal":700},{"day":"2026-03-29","kcal":500},
            {"day":"2026-03-22","kcal":850}]""")
        val weights = mutableMapOf("2026-03-23" to "84,5", "2026-03-28" to "83.5",
            "2026-03-29" to "?", "2026-03-22" to "85", "2026-03-30" to "80")
        val original = settings.toMap() to weights.toMap()
        val report = progressReport(now, zone, null, null, settings, weights)
        val week = report.substringBefore("PŘEDCHOZÍ TÝDEN")
        assertTrue(week.contains("průměr 84,0 kg (2/7 dní)"))
        assertTrue(week.contains("400 kcal (2/7 dní)"))
        assertTrue(week.contains("Hlavní spánek • –"))
        assertTrue(week.contains("Regenerace • –"))
        assertTrue(week.contains("Kondice • –"))
        assertTrue(report.substringAfter("PŘEDCHOZÍ TÝDEN").contains("850 kcal (1/7 dní)"))
        assertEquals(original, settings to weights)
    }

    @Test fun currentPartialWeekNeverPollutesClosedWeeksEvenOnSunday() {
        val report = progressReport(now.minusSeconds(86400), zone, null, null,
            mapOf("foods" to """[{"day":"2026-03-23","kcal":100}]"""),
            mapOf("2026-03-23" to "87.5"))
        val week = report.substringBefore("PŘEDCHOZÍ TÝDEN")
        assertTrue(week.contains("16. 3. – 22. 3."))
        assertTrue(week.contains("Jídlo • –"))
        assertTrue(week.contains("Hmotnost • –"))
        assertTrue(report.contains("průměr 87,5 kg (1/7 dní)"))
    }
}
