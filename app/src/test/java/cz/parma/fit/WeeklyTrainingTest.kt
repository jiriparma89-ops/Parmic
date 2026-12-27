package cz.parma.fit

import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class WeeklyTrainingTest {
    private val start = LocalDate.of(2027,1,1)
    private val profile = CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet(),manual=2482)
    private val log = listOf(4L,9L).flatMap {
        val date = start.minusDays(it)
        listOf("completed.$date" to "BIKE:60","mix.$date" to "40:20:1","effort.$date" to "RIGHT")
    }.toMap()

    private fun month(free:Boolean = false, days:Int = 31):List<TrainingDay> {
        val roster = JSONObject()
        for (i in 1..31) roster.put(start.withDayOfMonth(i).toString(), if (free) "V" else when(i) {
            8,9,10,18,19,27,28 -> "R"
            4,5,14,15 -> "N"
            23,24 -> "D"
            else -> "V"
        })
        val settings = log + mapOf("shifts" to roster.toString(),"profile.$start" to profile.encode())
        val today = coachForToday(start,LocalTime.of(9,0),ZoneId.of("Europe/Prague"),"V","V",
            DailyGoal.on(start,settings)?.kind,CoachActivity(LocalTime.of(9,0),false,CoachSleep(480,"test")),
            false,CoachRecovery(target=105..125),null,emptyList(),profile=trainingProfile(start,settings),decision=log::get)
        return trainingWeek(start,today.plan,settings,days=days)
    }

    @Test fun januaryRosterAndRollingBudget() {
        val rows=month()
        assertEquals(month(days=30),rows.take(30))
        assertEquals(14,rows.take(30).count { it.plan.totalSeconds == 3600 })
        assertEquals(15,rows.count { it.plan.totalSeconds == 3600 })
        assertEquals(7,rows.count { !it.plan.easy })
        assertEquals(4,rows.count { it.plan.activeRecovery })
        assertEquals(12,rows.count { it.plan.steps.isEmpty() })
        assertEquals(18,rows.count { it.shift == "V" })
        for (i in listOf(4,5,6,14,15,16)) assertTrue(rows[i-1].plan.steps.isEmpty())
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
}
