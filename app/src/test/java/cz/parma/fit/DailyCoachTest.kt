package cz.parma.fit

import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class DailyCoachTest {
    private val morning = LocalTime.of(8, 0)
    private fun advice(shift: String = "V", previous: String = "R", goal: GoalKind? = null,
                       activity: CoachActivity? = CoachActivity(morning, false, CoachSleep(460,"watch")), skipped: Boolean = false,
                       manual: Boolean = false, now: LocalTime = morning) =
        dailyAdvice(now, shift, previous, goal, activity, skipped, manual).summary

    @Test fun shiftControlsAvailability() {
        assertTrue(advice("SD").contains("15:00"))
        assertTrue(advice("R").contains("19:00"))
        assertEquals(advice("V"), advice("D"))
        assertTrue(advice("D", goal=GoalKind.FITNESS).contains("12 min"))
        assertTrue(advice("V").contains("10 min"))
    }

    @Test fun legacyShiftCodesRespectRestAndWorkTimes() {
        assertEquals(advice("N"), advice("N2"))
        assertEquals(advice("R"), advice("R2"))
        assertEquals(advice("V", "N"), advice("V", "N2"))
    }

    @Test fun nightShiftFavorsRestButFreeEveningRemainsAvailable() {
        assertTrue(advice("N").startsWith("Regenerační"))
        assertTrue(advice("D", "N", manual=true).contains("Po noční"))
        assertTrue(advice(now=LocalTime.of(20,0)).contains("Pás"))
    }

    @Test fun activityMeansRestAndMissingInputsGiveLightPlan() {
        assertTrue(advice(activity=CoachActivity(morning,true)).contains("další trénink nepřidávám"))
        assertTrue(advice(activity=null).contains("velmi lehce"))
        assertTrue(advice("").contains("směna chybí"))
    }

    @Test fun explicitChoiceAndManualPlanTakePrecedence() {
        assertTrue(advice(manual=true).contains("vlastní plán"))
        assertTrue(advice(skipped=true,manual=true).contains("zvolil odpočinek"))
    }
}
