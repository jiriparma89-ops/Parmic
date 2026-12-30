package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class SleepAdaptationTest {
    private val first=LocalDate.of(2028,4,10)
    private val zone=ZoneOffset.UTC
    private val profile=CoreProfile(95.0,85.0,first.plusDays(200),40,180,true,1,60,emptySet())
    private fun plan(night:Long,nap:Long=0,prior:Long=0,state:CoachRecovery=CoachRecovery(),
        day:LocalDate=first,shifts:Map<LocalDate,String> = emptyMap(),past:Map<LocalDate,Long> = emptyMap()):CoachResult {
        val now=day.atTime(16,0).toInstant(zone)
        fun record(date:LocalDate,time:Int,length:Long):SleepEntry {
            val end=date.atTime(time,0).toInstant(zone)
            return SleepEntry(end.minusSeconds(length*60),end,"model",end)
        }
        val nights=past.map { record(it.key,7,it.value) }+listOf(record(day,7,night))+
            if(nap>0) List(2){record(day,14,nap)} else emptyList()
        val data=coachWeekSnapshot(now,zone,nights,emptyList(),emptyList())!!
        val history=data.history!!.copy(minutes=if(prior>0) mapOf(day.minusDays(1) to prior) else emptyMap())
        val result=coachForToday(day,LocalTime.of(16,0),zone,shifts[day]?:"V",shifts[day.minusDays(1)]?:"V",
            GoalKind.LOSE,data.copy(history=history),false,state,null,emptyList(),shifts,profile){null}
        return personalPlan(lifePlan(result,Movement(),null,false,false,null),day,
            PersonalHistory(day,sleep=past),Movement(),null,data,emptyMap<String,String>())
    }

    @Test fun splitSleepLoadAndSafety(){
        assertEquals(60,plan(460).plan.totalSeconds/60)
        assertEquals(12,plan(345).plan.totalSeconds/60)
        assertEquals(22,plan(400).plan.totalSeconds/60)
        assertEquals(16,plan(400,prior=50).plan.totalSeconds/60)
        assertEquals(12,plan(345,90,state=CoachRecovery(lowEnergy=true)).plan.totalSeconds/60)
        val split=plan(345,90).plan
        assertEquals(24,split.totalSeconds/60)
        assertTrue("435" in split.note)
        assertEquals(5,split.steps.size)
        assertEquals(split,GuidedSession.decode(GuidedSession.start(split,first,0,1).encode(),1)?.plan)
        assertEquals(13,lifePlan(CoachResult(split),Movement(),null,false,false,13).plan.totalSeconds/60)
        assertTrue(plan(300).plan.activeRecovery)
        assertTrue(plan(345,90,state=CoachRecovery(tired=true)).plan.steps.isEmpty())
        assertTrue(plan(345,90,state=CoachRecovery(pain=true)).plan.steps.isEmpty())
    }

    @Test fun fourWeeksOfShiftsAndLongTermShortSleep(){
        val shifts=(-1L..27L).associate { first.plusDays(it) to listOf("V","R","SD","N","V","V","V")[(it+7).toInt()%7] }
        val past=mutableMapOf<LocalDate,Long>()
        for(i in 0L..27L){
            val day=first.plusDays(i)
            val minutes=if(i<19) 405L else 465L
            val result=plan(minutes,day=day,shifts=shifts,past=past)
            val p=result.plan
            println("$day ${shifts[day]} $minutes min sleep → ${p.title} • ${p.note.substringBefore('\n')}")
            if(shifts[day.minusDays(1)]=="N") assertTrue(p.steps.isEmpty())
            else if(shifts[day]=="N") assertTrue(p.activeRecovery && p.totalSeconds<=960)
            else {
                assertTrue(p.title,p.totalSeconds/60 in 12..24)
                assertTrue(p.activeRecovery)
            }
            if(i>=14) assertTrue(p.note,REST_TIP in p.note)
            past[day]=minutes
        }
        assertEquals(16,plan(465,day=first.plusDays(28),past=past).plan.totalSeconds/60)
        val severe=plan(345,past=(1L..5L).associate { first.minusDays(it) to 345L }).plan
        assertTrue(severe.activeRecovery && severe.totalSeconds<=960 && REST_TIP in severe.note)
    }

    @Test fun delayedNapAndChangesInYesterdayLoadCannotRewriteStartedRecovery(){
        val before=plan(345).plan
        val started=GuidedSession.start(before,first,0,1).encode()
        val updated=plan(345,90).plan
        assertEquals(24,updated.totalSeconds/60)
        assertEquals(16,plan(345,90,prior=55).plan.totalSeconds/60)
        assertEquals(12,plan(345,90,state=CoachRecovery(lowEnergy=true)).plan.totalSeconds/60)
        assertEquals(before,GuidedSession.decode(started,1)?.plan)
        assertEquals(12,before.totalSeconds/60)
    }
}
