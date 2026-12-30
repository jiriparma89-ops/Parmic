package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class ShiftSleepMonthTest {
    private val first=LocalDate.of(2028,6,1)
    private val zone=ZoneOffset.UTC
    private val profile=CoreProfile(95.0,85.0,first.plusDays(200),40,180,true,1,60,emptySet())
    @Test fun rollingShortSleepWithShiftsAndCompletedMovement()=month(false)
    @Test fun replayIncludingPreviouslyCompletedRecommendations()=month(true)

    private fun month(replay:Boolean){
        val shifts=(-29L..60L).associate { first.plusDays(it) to
            listOf("V","R","N","V","SD","V","V","R","N","V")[Math.floorMod(it,10L).toInt()] }
        val diary=mapOf("profile.${first.minusDays(29)}" to profile.encode(),
            "shifts" to JSONObject().apply { shifts.forEach { (k,v)->put(k.toString(),v) } }.toString())
        val nights=mutableListOf<SleepEntry>()
        val workouts=mutableListOf<WorkoutSession>()
        val log=mutableMapOf<String,String>()
        var circuits=0
        var recoveries=0
        var stopped=0
        for(i in -28L..29L){
            val day=first.plusDays(i)
            val prev=day.minusDays(1)
            val after=shifts[prev]=="N"
            val shift=shifts.getValue(day)
            val hour=if(shift=="R") 19 else 16
            val now=day.atTime(hour,0).toInstant(zone)
            fun sleep(end:Int,length:Long){
                val stop=day.atTime(end,0).toInstant(zone)
                nights+=SleepEntry(stop.minusSeconds(length*60),stop,"model",stop)
            }
            val main=if(after) 315L else listOf(305L,325L,345L,310L,335L)[Math.floorMod(i,5L).toInt()]
            sleep(if(after) 13 else if(shift=="R") 5 else 7,main)
            val nap=when {
                shift=="R" -> 0L
                i in listOf(5L,15L,25L) -> 135L
                i%4L==0L -> 60L
                else -> 0L
            }
            if(nap>0) sleep(15,nap)
            val done=when(i){
                4L,14L,24L -> 20L
                6L,16L,26L -> 45L
                else -> 0L
            }
            if(done>0){
                val end=now.minusSeconds(3600)
                workouts+=WorkoutSession(end.minusSeconds(done*60),end,
                    if(done==20L) Session.EXERCISE_TYPE_WALKING else Session.EXERCISE_TYPE_BIKING,GARMIN_ORIGIN)
                if(done==20L) log["completed.$day"]="WALK:20"
                if(done==20L) log["mix.$day"]="16:4:0"
            }
            if(i<0) continue
            val data=coachWeekSnapshot(now,zone,nights+nights,workouts+workouts,emptyList())!!
            val recovery=CoachRecovery(pain=i==10L,tired=i==19L,lowEnergy=i==21L)
            val move=Movement(when(i){1L,11L->13500L;20L->18600L;else->4700L},raised=i==7L)
            val coach=coachForToday(day,LocalTime.of(hour,0),zone,shift,shifts.getValue(prev),
                GoalKind.LOSE,data,false,recovery,null,emptyList(),shifts,profile,log::get)
            val sport=garminMovement(data,day,zone,now)
            val timed=trainingLoad(coach,day,diary,move,sport,null)
            val result=personalPlan(timed,day,PersonalHistory(day,sleep=data.history!!.sleep),
                move,sport,data,diary)
            val p=result.plan
            val total=data.coachSleep(day)!!.upperMinutes
            assertEquals(main+nap,total)
            if(done>0) assertEquals(done,sport)
            assertTrue(p.easy)
            assertFalse(p.steps.any { it.cardio==CardioPhase.TEMPO })
            when {
                p.steps.isEmpty()->stopped++
                p.activeRecovery->recoveries++
                else->circuits++
            }
            if(done>0) assertTrue(p.steps.isEmpty())
            if(!replay && (i==2L || i==3L)) assertTrue(p.activeRecovery)
            if(!replay && i==5L) assertTrue(!p.activeRecovery && p.steps.any { it.moveId!=null })
            if(!replay && i in listOf(5L,15L,25L)) {
                assertEquals(20+2*(i/10).toInt(),p.totalSeconds/60)
                assertEquals(4,p.mix?.strength)
            }
            if(i==21L) assertTrue(p.steps.isEmpty())
            if(i==3L) assertEquals(315L,data.afterShiftSleep)
            if(!replay && i==1L) assertEquals(720,p.totalSeconds)
            if(i==0L) assertTrue(REST_TIP in p.note)
            if(i==2L && !replay){
                val agenda=dailyAgenda(day,LocalTime.of(hour,0),shift,shifts.getValue(prev),result,data,
                    diary,log,false,move.steps,null,zone=zone)
                assertTrue(p.title in agenda.headline)
                assertTrue("16:00" in agenda.detail)
            }
            // Only the second synthetic run assumes completion. The first run
            // retains the exact same observed inputs as the baseline.
            if(replay && p.steps.isNotEmpty() && p.mode!=null){
                log["completed.$day"]="${p.mode.name}:${p.totalSeconds/60}"
                p.mix?.let { log["mix.$day"]=it.encode() }
                log["activeRecovery.$day"]=p.activeRecovery.toString()
            }
            val run=if(replay) "replay" else "shift"
            java.io.File("build/reports/$run-$i.txt").apply {
                parentFile?.mkdirs()
                writeText(p.summary)
            }
            if(recovery.pain || recovery.tired || move.raised || move.steps!!>=18000) assertTrue(p.steps.isEmpty())
            val why=if(p.steps.isEmpty()) p.note else result.explanation ?: p.note
            assertTrue(why.isNotBlank())
            val flags=when { recovery.pain->"bolest kolene"; recovery.tired->"únava"; recovery.lowEnergy->"málo energie"
                move.raised->"zvýšený tep"; done>0->"pohyb $done min";else->"–" }
            println("$run|"+listOf(day,shift,main,nap,total,move.steps,flags,p.totalSeconds/60,p.activeRecovery,p.title,
                why.lineSequence().first()).joinToString("|"))
        }
        assertEquals(30,circuits+recoveries+stopped)
        assertTrue(recoveries>0 && (replay || circuits>0) && stopped>0)
    }

    @Test fun noPostNightExerciseFromPreShiftSleepOrDuringDuty(){
        fun check(hour:Int,wake:Int,shift:String,prev:String):GuidedPlan {
            val end=first.atTime(wake,0).toInstant(zone)
            val row=SleepEntry(end.minusSeconds(315*60),end,"model",end)
            val data=coachWeekSnapshot(first.atTime(hour,0).toInstant(zone),zone,listOf(row,row),emptyList(),emptyList())
            return coachForToday(first,LocalTime.of(hour,0),zone,shift,prev,GoalKind.LOSE,data,false,
                CoachRecovery(),null,emptyList(),profile=profile){null}.plan
        }
        assertTrue(check(16,6,"V","N").steps.isEmpty())
        assertTrue(check(16,13,"V","N").activeRecovery)
        assertTrue(check(18,6,"N","V").steps.isEmpty())
        assertTrue(check(16,13,"N","N").steps.isEmpty())
    }
}
