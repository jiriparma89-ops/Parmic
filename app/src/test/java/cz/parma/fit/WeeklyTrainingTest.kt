package cz.parma.fit

import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WeeklyTrainingTest {
    private val start = LocalDate.of(2030,5,1)
    private val profile = CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet(),manual=2200)
    private val log = listOf(4L,9L).flatMap {
        val date = start.minusDays(it)
        listOf("completed.$date" to "BIKE:60","mix.$date" to "40:20:1","effort.$date" to "RIGHT")
    }.toMap()

    private fun month(free:Boolean = false, days:Int = 31):List<TrainingDay> {
        val roster = JSONObject()
        for(i in 1..31) roster.put(start.withDayOfMonth(i).toString(), if (free) "V" else
            when(i % 7) { 3 -> "N"; 1,2 -> "R"; else -> "V" })
        val settings = log + mapOf("shifts" to roster.toString(),"profile.$start" to profile.encode())
        val today = coachForToday(start,LocalTime.of(9,0),ZoneId.of("Europe/Prague"),"V","V",
            DailyGoal.on(start,settings)?.kind,CoachActivity(LocalTime.of(9,0),false,CoachSleep(480,"test")),
            false,CoachRecovery(target=105..125),null,emptyList(),profile=trainingProfile(start,settings),decision=log::get)
        return trainingWeek(start,today.plan,settings,days=days)
    }

    @Test fun syntheticPatternAndRollingBudget() {
        val rows=month()
        assertEquals(month(days=30),rows.take(30))
        assertTrue(rows.count { it.plan.totalSeconds == 3600 } >= 8)
        rows.filter { it.shift=="N" }.forEach { night ->
            assertTrue(night.plan.steps.isEmpty())
            assertTrue(rows.none { it.day==night.day.plusDays(1) && it.plan.steps.isNotEmpty() })
        }
        val active=rows.map { it.plan }.filter { it.steps.isNotEmpty() }
        assertTrue(active.zipWithNext().all { (a,b) -> a.mode != b.mode })
        assertTrue(active.any { it.activeRecovery })
        assertTrue(active.any { !it.easy })
        assertTrue(active.any { it.easy && !it.activeRecovery })
        assertTrue(active.all { it.totalSeconds == if (it.activeRecovery) 1200 else 3600 })
        assertTrue(rows.windowed(7).all { week -> week.sumOf { it.plan.totalSeconds } <= 260*60 })
        val free=month(true).map { it.plan }
        assertEquals(18,free.take(30).count { it.totalSeconds == 3600 })
        assertTrue(free.zipWithNext().any { (a,b) -> a.totalSeconds==3600 && b.totalSeconds==3600 })
        val recovery=active.first { it.activeRecovery }
        assertEquals(recovery,GuidedSession.decode(GuidedSession.start(recovery,start,0).encode())?.plan)
    }

    @Test fun onlyConfirmedToleranceRaisesTheLimit() {
        fun capacity(vararg ages:Long):WeeklyTraining = WeeklyTraining(start,ages.map {
            Completion(start.minusDays(it),CoachMode.BIKE,60,Effort.RIGHT,Mix(40,20,0))
        })
        fun WeeklyTraining.limit() = choose(start,"V",profile).limit
        val base=capacity()
        assertEquals(220,base.limit())
        month().forEach { base.reserve(it.day,it.plan) }
        assertEquals(220,base.limit())
        assertEquals(260,capacity(4,9).limit())
        assertEquals(280,capacity(1,3,6,9,12).limit())
        val trained=capacity(1,3,5,7,9,11,13)
        assertEquals(300,trained.limit())
        assertEquals(180,trained.choose(start,"V",profile.copy(deadline=start.plusDays(10))).limit)
        val settings=mapOf("profile.${start.minusDays(30)}" to profile.encode(),"profileTrend.$start" to "85.4|85.1")
        assertEquals(180,trained.choose(start,"V",trainingProfile(start,settings)!!).limit)
    }

    @Test fun afterTwoCompletedHoursDailyRecoveryDoesNotBecomeStrengthOrOverridePain() {
        val history = listOf(1L,2L).flatMap {
            val day=start.minusDays(it)
            listOf("completed.$day" to "WALK:60","mix.$day" to "40:20:0","effort.$day" to "RIGHT")
        }.toMap()
        fun result(pain:Boolean) = coachForToday(start,LocalTime.NOON,ZoneId.of("Europe/Prague"),
            "V","V",profile.kind,CoachActivity(LocalTime.NOON,false,CoachSleep(480,"test")),
            false,CoachRecovery(pain=pain),null,emptyList(),profile=profile,decision=history::get)
        val active = result(false)
        assertTrue(active.plan.activeRecovery)
        assertEquals(1200,active.plan.totalSeconds)
        assertFalse(active.plan.steps.any { it.moveId!=null })
        assertTrue(result(true).plan.steps.isEmpty())
        assertTrue(lifePlan(active,Movement(19000),null,false,false,null).plan.steps.isEmpty())
        assertTrue(lifePlan(active,Movement(),null,false,false,10).plan.steps.isEmpty())
    }

    @Test fun completedCardAndDelayedWatchImportReserveOneHour() {
        val yesterday=start.minusDays(1)
        val shifts=JSONObject().apply { repeat(7) { put(start.plusDays(it.toLong()).toString(),"V") } }
        val settings=mapOf("shifts" to shifts.toString(), "profile.$start" to profile.encode(),
            "completed.$start" to "WALK:60","mix.$start" to "40:20:0","effort.$start" to "RIGHT",
            "completed.$yesterday" to "BIKE:60","mix.$yesterday" to "40:20:1","effort.$yesterday" to "RIGHT")
        val done=GuidedPlan("Dokončeno",emptyList(),"")
        fun outlook(observed:Map<LocalDate,Long>) = trainingWeek(start,done,settings,true,observed=observed)
        val timer=outlook(emptyMap())
        assertSame(done,timer.first().plan)
        assertTrue(timer[1].plan.activeRecovery)
        assertEquals(CoachMode.BIKE,timer[1].plan.mode)
        assertEquals(timer,outlook(mapOf(yesterday to 60L,start to 60L)))
        val extra=outlook(mapOf(start.minusDays(2) to 90L))
        assertTrue(extra[1].plan.steps.isEmpty())
        assertTrue(extra[1].plan.note.contains("210 min"))
        assertEquals(timer,outlook(emptyMap()))
    }

    @Test fun importedActivityAloneCannotIncreaseFitnessOrReplaceRunningSession() {
        val today=month().first().plan
        val shifts=JSONObject().apply { repeat(7) { put(start.plusDays(it.toLong()).toString(),"V") } }
        val settings=mapOf("shifts" to shifts.toString(),"profile.$start" to profile.encode())
        val watch=mapOf(start.minusDays(1) to 160L,start to 40L)
        val rows=trainingWeek(start,today,settings,observed=watch)
        assertSame(today,rows.first().plan)
        assertTrue(rows[1].plan.steps.isEmpty())
        assertTrue(rows[1].plan.note.contains("220 min"))
        assertEquals(220,WeeklyTraining(start,emptyList(),watch).choose(start,"V",profile).limit)
    }

    @Test fun delayedRideAndSeparateGardenWorkHaveOneTimeline() {
        val zone=ZoneId.of("Europe/Prague")
        val begin=start.atTime(9,0).atZone(zone).toInstant()
        val end=begin.plusSeconds(3600)
        val session=GuidedSession.start(month().first().plan,start,0,startedAt=begin.toEpochMilli())
        val window=TrainingWindow(session,begin,end)
        fun record(offset:Long,minutes:Long)=CoachRecord(
            WorkoutSession(begin.plusSeconds(offset*60),begin.plusSeconds((offset+minutes)*60),0,GARMIN_ORIGIN),
            emptyList(),true)
        val cardio=record(0,40)
        val work=record(120,30)
        fun minutes(vararg rows:CoachRecord):Long? {
            val data=CoachActivity(LocalTime.NOON,true,records=rows.toList(),completedRecords=rows.toList(),
                confirmedWindows=listOf(window))
            return observedTrainingMinutes(data,start,zone,end.plusSeconds(7200))[start]
        }
        assertEquals(60L,minutes(cardio,cardio))
        assertEquals(90L,minutes(cardio,work,work))
        assertEquals(90L,minutes(work))
        assertEquals(100L,minutes(cardio,work,record(140,20)))
        assertEquals(65L,minutes(cardio,record(50,15)))
        assertEquals(80L,minutes(record(-10,80),cardio))
    }

    @Test fun confirmedGentleDaysKeepTheirMinutesWithoutForcingRest(){
        val recent=(1L..3L).map { Completion(start.minusDays(it),CoachMode.BIKE,12,null,recovery=true) }
        val choice=WeeklyTraining(start,recent).choose(start,"V",profile)
        assertEquals(36,choice.used)
        assertTrue(choice.lightStreak)
        assertEquals(TrainingLoad.RECOVERY,choice.kind)
        val loaded=WeeklyTraining(start,recent,mapOf(start.minusDays(1) to 60L)).choose(start,"V",profile)
        assertEquals(84,loaded.used)
        assertEquals(TrainingLoad.REST,loaded.kind)
        assertEquals(TrainingLoad.REST,WeeklyTraining(start,recent.map { it.copy(recovery=false) }).choose(start,"V",profile).kind)
    }
}
