package cz.parma.fit

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class FatigueLevelTest {
    private val date = LocalDate.of(2026,12,25)
    private val profile = CoreProfile(95.0,85.0,date.plusDays(200),40,180,true,1,60,emptySet())
    private val history = listOf(4L,9L).flatMap {
        val day = date.minusDays(it)
        listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
    }.toMap()

    private fun session(mildOn: LocalDate = date, recovery: CoachRecovery = CoachRecovery(),
        sleep: Long? = 480, skipped: Boolean = false): CoachResult {
        val data = CoachActivity(LocalTime.NOON,false,sleep?.let { CoachSleep(it,"test") })
        val log = history + ("response.$mildOn.fatigue" to "MILD")
        return coachForToday(date,LocalTime.NOON,ZoneId.of("Europe/Prague"),"V","V",profile.kind,
            data,skipped,recovery,null,emptyList(),profile=profile,decision=log::get)
    }

    @Test fun mildFatigueReducesIntensityForTodayOnly() {
        val regular = session(date.minusDays(1))
        val light = session()
        assertFalse(regular.plan.easy)
        assertTrue(light.plan.easy)
        assertEquals(3600, light.plan.totalSeconds)
        assertEquals(40, light.plan.mix?.cardio)
        assertEquals(20, light.plan.mix?.strength)
        assertTrue(light.plan.steps.none { it.cardio == CardioPhase.TEMPO })
        assertEquals(18,light.plan.steps.count { it.moveId != null && it.seconds == 20 })
        assertEquals(18,light.plan.steps.count { it.title.startsWith("Pauza") && it.seconds == 40 })
        assertTrue("Mírná únava" in light.explanation.orEmpty())
        assertTrue("snížená" in light.readiness)
    }

    @Test fun mildFlagCannotOverrideRestOrMissingEvidence() {
        assertTrue(session(recovery=CoachRecovery(tired=true)).plan.steps.isEmpty())
        assertTrue(session(recovery=CoachRecovery(pain=true)).plan.steps.isEmpty())
        assertTrue(session(skipped=true).plan.steps.isEmpty())
        assertTrue(session(recovery=CoachRecovery(lowEnergy=true),sleep=310).plan.steps.isEmpty())
        val missing = session(sleep=null)
        assertTrue("neúplná" in missing.readiness)
        assertTrue(missing.plan.totalSeconds < 3600)
    }
}
