package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ShiftMonthAuditTest {
    @Test fun existingProfileAndRollingMonth(){
        val first=LocalDate.of(2028,4,10)
        val zone=ZoneOffset.UTC
        val shifts=(-1L..60L).associate { first.plusDays(it) to listOf("V","R","SD","V","N","V","D","V")[Math.floorMod(it,8L).toInt()] }
        val profile=CoreProfile(95.0,85.0,first.plusDays(200),40,180,true,1,60,emptySet())
        val settings=mapOf("profile.${first.minusDays(21)}" to profile.encode(),
            "shifts" to JSONObject().apply { shifts.forEach { (k,v)->put(k.toString(),v) } }.toString())
        val old=first.minusDays(5)
        val guided=mapOf("completed.$old" to "WALK:12","mix.$old" to "8:4:0")
        val workouts=mutableListOf<WorkoutSession>()
        val nights=mutableListOf<SleepEntry>()
        val empty=emptyMap<String,String>()
        for(i in 0L..29L){
            val day=first.plusDays(i)
            val now=day.atTime(16,0).toInstant(zone)
            fun sleep(hour:Int,minutes:Long){
                val end=day.atTime(hour,0).toInstant(zone)
                nights+=SleepEntry(end.minusSeconds(minutes*60),end,"model",end)
            }
            val label=when(i%10){
                0L -> "chybí"
                1L,7L -> { sleep(7,375); "375" }
                2L -> { sleep(7,345);sleep(14,90); "345+90" }
                8L -> { sleep(7,300); "300" }
                else -> { sleep(7,460); "460" }
            }
            if(i%10==3L || i%10==6L){
                val type=if(i%10==3L) Session.EXERCISE_TYPE_WALKING else Session.EXERCISE_TYPE_BIKING
                workouts+=WorkoutSession(now.minusSeconds(7200),now.minusSeconds(6000),type,GARMIN_ORIGIN)
            }
            val data=if(i==0L) null else coachWeekSnapshot(now,zone,nights,workouts+workouts,emptyList())
            val result=coachForToday(day,LocalTime.of(16,0),zone,shifts.getValue(day),shifts.getValue(day.minusDays(1)),
                GoalKind.LOSE,data,false,CoachRecovery(),null,emptyList(),shifts,trainingProfile(day,settings)){guided[it]}
            val sport=garminMovement(data,day,zone,now)
            val timed=trainingLoad(result,day,settings,Movement(),sport,null)
            val plan=personalPlan(timed,day,PersonalHistory(day,sleep=data?.history?.sleep.orEmpty()),Movement(),sport,data,settings).plan
            val observed=observedTrainingMinutes(data,day,zone,now)
            val month=combinedMonth(day,plan,settings,guided,empty,null,observed)
            assertTrue(month.none { it.training.plan.totalSeconds==480 })
            if(i==0L) {
                assertEquals(1200,plan.totalSeconds)
                assertTrue(plan.activeRecovery)
                assertTrue("neúplná" in result.readiness)
            }
            if(i==15L) {
                assertTrue(plan.easy && !plan.activeRecovery)
                assertEquals(24*60,plan.totalSeconds)
                assertEquals(6,plan.mix?.strength)
                assertTrue(plan.steps.any { it.moveId!=null })
                assertTrue(plan.steps.none { it.cardio==CardioPhase.TEMPO })
            }
            if(i==2L) assertEquals(1440,plan.totalSeconds)
            if(label=="300" || shifts[day]=="N" || shifts[day.minusDays(1)]=="N") assertTrue(plan.steps.isEmpty() || plan.activeRecovery)
            assertEquals(30,month.size)
            assertSame(plan,month.first().training.plan)
            assertTrue(month.all { it.meals.size==4 && it.meals.values.sumOf { meal->meal.kcal }<=requireNotNull(it.goal?.kcal) })
            if(i%10 in listOf(3L,6L)) assertEquals(20L,observed[day])
            java.io.File("build/reports/Day-$i.md").apply {
                parentFile.mkdirs()
                writeText(month.first().detail())
            }
            println("$day|${shifts[day]}|$label|${sport?:"–"}|${plan.totalSeconds/60}|${plan.title}|${result.explanation?:plan.note.lineSequence().first()}".lineSequence().first())
            if(i==0L) java.io.File("build/reports/AdaptMonth.md").apply {
                parentFile.mkdirs()
                writeText("# Modelový výhled na 30 dní\n"+month.joinToString("\n\n"){it.detail()})
            }
        }
        assertEquals("8:4:0",guided["mix.$old"])
    }
    @Test fun limitsOutageLoadAndActualSymptoms(){
        val day=LocalDate.of(2028,4,10)
        val profile=CoreProfile(95.0,85.0,day.plusDays(200),40,180,true,1,60,emptySet())
        val rested=CoachActivity(LocalTime.NOON,false,CoachSleep(460,"model"))
        fun plan(cap:Int=60,data:CoachActivity?=null,shift:String="V",state:CoachRecovery=CoachRecovery())=
            coachForToday(day,LocalTime.NOON,ZoneOffset.UTC,shift,"V",GoalKind.LOSE,data,false,
                state,null,emptyList(),profile=profile.copy(capacity=cap)){null}
        for(cap in 1..60) for(data in listOf(null,rested)) {
            val p=plan(cap,data).plan
            assertTrue(p.totalSeconds<=cap*60)
            if(cap>=10) assertNotEquals(480,p.totalSeconds)
        }
        assertEquals(480,plan(state=CoachRecovery(shorter=true)).plan.totalSeconds)
        assertEquals(480,plan(8,rested).plan.totalSeconds)
        assertEquals(960,plan(shift="R").plan.totalSeconds)
        assertEquals(720,plan(30).plan.totalSeconds)
        assertEquals(3600,plan(data=rested).plan.totalSeconds)
        val loaded=rested.copy(history=CoachHistory(mapOf(day.minusDays(1) to 70L),emptyMap()))
        assertEquals(720,plan(data=loaded).plan.totalSeconds)
        for(s in listOf(CoachRecovery(pain=true),CoachRecovery(tired=true)))
            assertTrue(plan(state=s).plan.steps.isEmpty())
        val running=GuidedSession.start(plan().plan,day,0,1).encode()
        assertTrue(plan(data=rested).plan.totalSeconds>plan().plan.totalSeconds)
        assertEquals(plan().plan,GuidedSession.decode(running,1)?.plan)
    }
}
