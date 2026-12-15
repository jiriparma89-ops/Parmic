package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class EveningCoachTest {
    private val day = LocalDate.of(2026, 12, 16)
    private val evening = LocalTime.of(21, 0)
    private val fresh = CoachActivity(evening, false, CoachSleep(455, "watch"))
    private fun plan(shift: String = "V", previous: String = "V",
                     now: LocalTime = evening, bedtime: LocalDateTime? = null,
                     tired: Boolean = false, data: CoachActivity? = fresh) =
        dailyAdvice(now, shift, previous, GoalKind.FITNESS, data, false, false,
            CoachRecovery(tired=tired, bedtime=bedtime), today=day)

    @Test fun freeEveningKeepsOneRunnablePlanWithoutSettings() {
        for (time in listOf("20:00","21:30","23:55")) {
            val light = plan(now=LocalTime.parse(time), data=null)
            assertEquals(480, light.totalSeconds)
            assertEquals(3, light.steps.size)
            assertTrue(light.note.contains("není zadaný"))
            assertTrue(light.steps[1].description.contains("velmi lehce"))
        }
        assertTrue(plan("SD").title.contains("Kolo"))
        assertTrue(plan("R").title.contains("Posilování"))
        assertTrue(plan("D").title.contains("Pás"))
    }

    @Test fun timeBeforeBedMattersInsteadOfClockHour() {
        val now = day.atTime(evening)
        assertEquals(720, plan(bedtime=now.plusMinutes(91)).totalSeconds)
        assertEquals(480, plan(bedtime=now.plusMinutes(90)).totalSeconds)
        assertEquals(480, plan(bedtime=now.plusMinutes(31)).totalSeconds)
        assertTrue(plan(bedtime=now.plusMinutes(30)).steps.isEmpty())
        assertTrue(plan("R", now=LocalTime.NOON, bedtime=day.atTime(19,20)).steps.isEmpty())
        assertEquals(plan(), plan(bedtime=now.minusDays(1)))
    }

    @Test fun bedtimeAfterMidnightIsNextOccurrence() {
        val night = LocalTime.of(23, 45)
        val bed = nextBedtime(day.atTime(night), LocalTime.of(0, 10))
        assertEquals(day.plusDays(1).atTime(0,10), bed)
        assertTrue(plan(now=night, bedtime=bed).steps.isEmpty())
        assertEquals(480, plan(now=night, bedtime=bed.plusMinutes(35)).totalSeconds)
        assertEquals(day.atTime(23,45), nextBedtime(day.atTime(23,45,20), night))
    }

    @Test fun fatigueAndNightRecoveryOverrideFreeEvening() {
        assertTrue(plan(tired=true).steps.isEmpty())
        assertTrue(plan(previous="N2",data=null).note.contains("Po noční"))
        assertTrue(plan(previous="N",bedtime=day.atTime(23,30)).steps.isEmpty())
        assertTrue(plan(shift="N").steps.isEmpty())
        assertTrue(plan(data=fresh.copy(hasActivity=true)).steps.isEmpty())
    }

    @Test fun heldWorkoutDoesNotChangeWhenBedtimeApproaches() {
        val bedtime = day.atTime(23,0)
        val start = plan(bedtime=bedtime)
        val saved = GuidedSession.start(start,day,0L).encode()
        assertTrue(plan(now=LocalTime.of(22,35), bedtime=bedtime).steps.isEmpty())
        assertEquals(start, GuidedSession.decode(saved)?.plan)
    }
}
