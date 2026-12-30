package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class TrainingWindowPlanTest {
    private val day = LocalDate.of(2026,12,26)
    private val noon = day.atTime(12,0)
    private val now = noon.toInstant(ZoneOffset.UTC)
    private val plan = adaptRoutine(mixedPlan("Teď",CoachMode.BIKE,Mix(40,12,1),false,""),day) {
        if (it == "tabata") "true" else null
    }.copy(target=85..120)

    @Test fun shorterPlanRetainsApprovedPairWarmupRecoveryAndNoTabata() {
        val selected = plan.steps.mapNotNull { it.moveId }.toSet()
        assertTrue(plan.steps.any { "Tabata" in it.title })
        for (limit in 8..51) {
            val result = lifePlan(CoachResult(plan),Movement(),null,false,false,limit)
            val short = result.plan
            assertTrue(short.totalSeconds in 480..limit * 60)
            assertEquals(selected,short.steps.mapNotNull { it.moveId }.toSet())
            assertFalse(short.steps.any { "Tabata" in it.title })
            assertTrue(short.steps.any { "Zahřátí" in it.title })
            assertTrue("Zklidnění" in short.steps.last().title)
            assertEquals(short,GuidedSession.decode(GuidedSession.start(short,day,0L).encode())?.plan)
            if (limit < 12) {
                assertEquals(limit*60,short.totalSeconds)
                val log=mapOf("completed.$day" to "STRENGTH:$limit")
                assertEquals(limit,recentCompletions(day.plusDays(1),log::get).single().minutes)
                assertNull(short.target)
                assertEquals(CoachMode.STRENGTH,short.mode)
            } else {
                assertEquals(short.totalSeconds,short.mix!!.total * 60)
                assertEquals(plan.target,short.target)
            }
        }
        assertTrue(lifePlan(CoachResult(plan),Movement(),null,true,false,30).plan.steps.isEmpty())
        val reduced=lifePlan(CoachResult(plan),Movement(13000),null,false,false,30).plan
        assertTrue(reduced.activeRecovery)
        assertEquals(1200,reduced.totalSeconds)
        assertFalse(reduced.steps.any { it.moveId!=null })
    }

    @Test fun shiftAndBedtimeUseTheSameStartForDisplayAndBudget() {
        val bed = day.atTime(19,50)
        val budget = availableMinutes(day,noon.toLocalTime(),"R2",bed,null)
        assertEquals(20,budget)
        val shortened = lifePlan(CoachResult(plan),Movement(),null,false,false,budget).plan
        assertTrue("19:00–19:20" in trainingWindow(day,LocalTime.NOON,"R2",shortened,budget)!!)
        assertNull(trainingWindow(day,LocalTime.NOON,"N",shortened,budget))
        assertNull(trainingWindow(day,LocalTime.NOON,"SD",plan,12))
        assertEquals(15,availableMinutes(day,LocalTime.of(7,0),"D",null,615))
    }

    @Test fun splitGarminCardioCountsOnceButCompetitionOrRefusalStopsAutoCredit() {
        val a = WorkoutSession(now.minusSeconds(3600),now.minusSeconds(2400),
            Session.EXERCISE_TYPE_BIKING_STATIONARY,GARMIN_ORIGIN)
        val b = a.copy(start=now.minusSeconds(1500),end=now)
        fun result(vararg rows: WorkoutSession,choice: String? = null): CoachResult =
            reconcileToday(plan,day,ZoneOffset.UTC,CoachMode.BIKE,
                coachSnapshot(now,ZoneOffset.UTC,null,rows.toList(),emptyList()),CoachRecovery()) { choice }
        val split = result(a,b)
        assertEquals(40L,split.credit)
        assertTrue(split.plan.steps.isEmpty())
        assertEquals(split,result(b,a,b,a))
        assertEquals(20L,result(a,a).credit)
        assertEquals(0L,result(a,b.copy(start=a.end.minusSeconds(60))).credit)
        assertEquals(0L,result(a,b.copy(source="other")).credit)
        assertEquals(0L,result(a,b,choice=split.options.declineKey()).credit)
    }
}
