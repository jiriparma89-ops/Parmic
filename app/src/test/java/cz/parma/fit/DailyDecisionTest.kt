package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class DailyDecisionTest {
    private val day=LocalDate.of(2028,6,12)
    private val time=LocalTime.NOON
    private val p=CoreProfile(95.0,85.0,day.plusDays(200),40,180,true,1,60,emptySet())
    private val settings=mapOf("profile.${day.minusDays(20)}" to p.encode())
    private fun advice(data:CoachActivity?=null, state:CoachRecovery=CoachRecovery(),previous:String="V",
                       skip:Boolean=false)=coachForToday(day,time,ZoneOffset.UTC,"V",previous,
        GoalKind.LOSE,data,skip,state,null,emptyList(),profile=trainingProfile(day,settings)){null}
    private fun sleep(min:Long)=CoachActivity(time,false,CoachSleep(min,"model"),
        history=CoachHistory(emptyMap(),mapOf(day to min)))

    @Test fun noManualRowsStillShowsTodaysProposalAndRefreshesOnlyBeforeStart(){
        val light=advice().plan
        val old=settings.toMap()
        val session=GuidedSession.start(light,day,10,1)
        val rows=trainingWeek(day,light,settings)
        val updated=advice(sleep(465)).plan
        val label=plannedTrainingText(day,day,day.plusDays(1),updated,rows,false)
        assertTrue("PLÁN TRENÉRA" in label && updated.title in label)
        assertFalse(light.title in label)
        assertEquals(3600,updated.totalSeconds)
        assertEquals(1200,session.plan.totalSeconds)
        assertEquals(old,settings)
        assertTrue(rows[1].plan.steps.isNotEmpty())
        assertTrue(rows[1].plan.activeRecovery)
        assertFalse(updated.title in plannedTrainingText(day,day.minusDays(1),day,updated,rows,false))
    }

    @Test fun missingOrZeroAndModeratelyShortSleepDoNotCancelTheDay(){
        assertEquals(1200,advice().plan.totalSeconds)
        assertEquals(1200,advice(sleep(0)).plan.totalSeconds)
        assertTrue("neúplná" in advice(sleep(0)).readiness)
        assertEquals(720,advice(sleep(345)).plan.totalSeconds)
        val repeated=CoachHistory(emptyMap(),(1L..5L).associate { day.minusDays(it) to 380L })
        assertEquals(960,advice(sleep(470).copy(history=repeated)).plan.totalSeconds)
    }

    @Test fun distinctSafetyReasonsAndLocalDiagnostics(){
        assertTrue(advice(sleep(300)).plan.activeRecovery)
        for((r,key) in listOf(advice(previous="N") to "Po noční",
            advice(skip=true) to "zvolil",advice(state=CoachRecovery(pain=true)) to "kolene")){
            assertTrue(r.plan.steps.isEmpty())
            assertTrue(key in r.plan.note)
        }
        val high=advice(sleep(470).copy(history=CoachHistory(mapOf(day.minusDays(1) to 80L),emptyMap())),
            CoachRecovery(lowEnergy=true))
        assertTrue(high.plan.steps.isEmpty())
        assertTrue("hodina" in high.plan.note && "energie" in high.plan.note)
        val info=decisionDetails("test (38)",day,high.plan,null,"V","V",p,CoachRecovery(lowEnergy=true),
            null,null,null,"Kolo 25 min",false,false,false,false)
        for(label in listOf("test (38)","Kolo 25 min","Spánek • bez měření","Výdrž v profilu • 60 min","hodina"))
            assertTrue(label,label in info)
    }

    @Test fun profileNeverHidesManualReservationOrConfirmedNight(){
        val tomorrow=day.plusDays(1)
        val prefs=settings+mapOf("workouts" to """[{"day":"$tomorrow","minutes":25}]""",
            "shifts" to """{"${day.plusDays(2)}":"N"}""")
        val rows=trainingWeek(day,advice().plan,prefs)
        assertTrue("Vlastní plán" in rows[1].plan.title)
        assertTrue(rows[2].plan.steps.isEmpty() && rows[3].plan.steps.isEmpty())
    }
}
