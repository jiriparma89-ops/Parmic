package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Sport
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ReactionTrendTest {
    private val date=LocalDate.of(2028,4,8)
    private val zone=ZoneOffset.UTC
    private val now=date.atTime(12,0).toInstant(zone)
    private val ages=listOf(3L,6L,14L,20L,27L)
    private val walks=ages.map { age ->
        val start=now.minusSeconds(age*86400)
        WorkoutSession(start,start.plusSeconds(600),Sport.EXERCISE_TYPE_WALKING,GARMIN_ORIGIN)
    }
    private val nights=walks.map {
        val end=it.start.plusSeconds(20*3600)
        SleepEntry(end.minusSeconds(8*3600),end,GARMIN_ORIGIN,end)
    }
    private val fatigue=ages.take(2).associate { "response.${date.minusDays(it-1)}.fatigue" to "MILD" }

    @Test fun missingOrMixedDataAndOneIsolatedReportDoNotEstablishATrend() {
        val rows=observedResponses(now,zone,walks+walks,nights+nights)
        assertEquals(5,rows.size)
        assertNull(reactionTrend(date,rows+rows){ null })
        assertNull(reactionTrend(date,rows,fatigue.toList().take(1).toMap()::get))
        assertNull(reactionTrend(date,rows+rows.first().copy(mode=CoachMode.BIKE),fatigue::get))
        assertNull(reactionTrend(date,rows.dropLast(1)+rows.last().copy(shortSleep=null),fatigue::get))
        assertNull(reactionTrend(date,rows.map { it.copy(shortSleep=true) },fatigue::get))
        assertNotNull(reactionTrend(date,rows.map { if(it.day>=date.minusDays(7)) it.copy(shortSleep=true) else it }){ null })
        assertNull(reactionTrend(date.plusDays(5),rows,fatigue::get))
    }

    @Test fun repeatedNewReactionsEaseTheHourWithoutRewritingTheSession(){
        val profile=CoreProfile(92.0,83.0,date.plusDays(200),43,175,true,1,60,emptySet())
        val history=listOf(7L,12L).flatMap {
            val day=date.minusDays(it)
            listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
        }.toMap()
        val activity=coachWeekSnapshot(now,zone,null,walks+walks,emptyList())!!.copy(
            responses=observedResponses(now,zone,walks+walks,nights),sleep=CoachSleep(480,"model"))
        fun plan(log:Map<String,String>,pain:Boolean=false)=coachForToday(date,LocalTime.NOON,zone,
            "V","V",profile.kind,activity,false,CoachRecovery(pain=pain),null,emptyList(),
            profile=profile,decision=log::get)
        val ordinary=plan(history)
        val started=GuidedSession.start(ordinary.plan,date,0)
        val eased=plan(history+fatigue)
        assertFalse(ordinary.plan.easy)
        assertTrue(eased.plan.easy)
        assertEquals(3600,eased.plan.totalSeconds)
        assertTrue(eased.plan.steps.none { it.cardio==CardioPhase.TEMPO })
        assertTrue("2/2" in eased.explanation.orEmpty() && "0/3" in eased.explanation.orEmpty())
        assertEquals(ordinary.plan,started.plan)
        assertTrue(plan(history+fatigue,true).plan.steps.isEmpty())
    }

    @Test fun voiceChecksBreathingBeforeAnotherIntervalAndAnticipatesCooldown(){
        for(mode in listOf(CoachMode.WALK,CoachMode.BIKE)){
            val plan=adaptRoutine(mixedPlan("Dnes",mode,Mix(40,20,1),false,""),date){ null }
            val session=GuidedSession.start(plan,date,0)
            val recovery=plan.steps.indices.filter { plan.steps[it].cardio==CardioPhase.FLOAT }
            assertEquals(4,recovery.size)
            fun cue(index:Int,late:Int=0)=trainingCue(session,1000L*(plan.steps.take(index).sumOf {it.seconds}+late))!!.speech
            val first=recovery.first()
            assertTrue("celých větách" in cue(first))
            assertFalse("celých větách" in cue(first,plan.steps[first].seconds-25))
            assertTrue("zklidnění" in cue(recovery.last()))
        }
    }
}
