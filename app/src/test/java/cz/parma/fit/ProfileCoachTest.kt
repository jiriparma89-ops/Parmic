package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ProfileCoachTest {
    private val date=LocalDate.of(2026,12,30)
    private val zone=ZoneId.of("Europe/Prague")
    private val profile=CoreProfile(95.0,85.0,date.plusDays(200),40,180,true,1,60,setOf(PantryItem.YOGURT))
    private val good=CoachActivity(LocalTime.NOON,false,CoachSleep(480,"test"))
    private fun recommendation(data: CoachActivity?=good, shift:String="V", previous:String="V",
        recovery:CoachRecovery=CoachRecovery(target=96..117), person:CoreProfile=profile)=
        coachForToday(date,LocalTime.NOON,zone,shift,previous,person.kind,data,false,recovery,null,
            emptyList(),profile=person) { null }

    @Test fun familiarHourHasTimedCardioAndIntervalsAndSurvivesRestore() {
        val plan=recommendation().plan
        assertEquals(3600,plan.totalSeconds)
        assertEquals(listOf(300,1920,180),plan.steps.take(3).map { it.seconds })
        assertEquals(20,plan.mix?.strength)
        assertEquals(18,plan.steps.count { it.moveId!=null })
        val ids=plan.steps.mapNotNull { it.moveId }
        assertEquals(6,ids.distinct().size)
        assertTrue(moves.any { it.id in ids && it.focus == 1 })
        assertTrue(plan.steps.last().title.contains("Zklidnění"))
        assertEquals(96..117,plan.target)
        assertEquals(plan,GuidedSession.decode(GuidedSession.start(plan,date,0,1).encode(),1)?.plan)
        assertEquals(3600,recommendation(shift="SD").plan.totalSeconds)
        assertEquals(3600,recommendation(shift="R2").plan.totalSeconds)
        assertEquals(1800,recommendation(person=profile.copy(capacity=30)).plan.totalSeconds)
    }

    @Test fun warningsAndMissingDataOverrideSelfReportedCapacity() {
        assertTrue(recommendation(recovery=CoachRecovery(pain=true)).plan.steps.isEmpty())
        assertTrue(recommendation(previous="N2").plan.steps.isEmpty())
        assertTrue(recommendation(shift="N").plan.steps.isEmpty())
        assertTrue(recommendation(good.copy(sleep=CoachSleep(300,"test"))).plan.steps.isEmpty())
        assertTrue(recommendation(null).explanation.orEmpty().contains("měření"))
        assertTrue(recommendation(previous="").explanation.orEmpty().contains("směna"))
        assertTrue(recommendation(person=profile.copy(rapidChange=true)).explanation.orEmpty().contains("váhy"))
        val yesterday=CoachHistory(mapOf(date.minusDays(1) to 95L),emptyMap())
        assertTrue(recommendation(good.copy(history=yesterday)).plan.totalSeconds<3600)
    }

    @Test fun realRecordShapeReconcilesExactlyOnceAndDoesNotMutateSnapshot() {
        val active=GuidedSession.start(recommendation().plan,date,10)
        val live=LivePulse()
        live.accept(105,1,100,true,false)
        assertNull(live.sample(5100))
        assertEquals(5,active.elapsed(5100))
        val start=date.atTime(10,0).atZone(zone).toInstant()
        val treadmill=WorkoutSession(start,start.plusSeconds(2880),Session.EXERCISE_TYPE_RUNNING_TREADMILL,GARMIN_ORIGIN)
        val record=CoachRecord(treadmill,emptyList(),true)
        fun sync(n:Int)=recommendation(good.copy(hasActivity=true,records=List(n){record}))
        assertEquals(sync(1),sync(2))
        assertEquals(40L,sync(2).credit)
        assertTrue(sync(2).plan.steps.isEmpty())
        assertEquals(3600,active.plan.totalSeconds)
    }

    @Test fun reproduceShortLegacyWeekThenProjectThirtyDaysFromOneProfile() {
        val codes=listOf("N2","V","R2","V","N2","V","D")
        val shifts=JSONObject().apply {
            repeat(30){put(date.plusDays(it.toLong()).toString(),codes.getOrElse(it){"V"})}
        }
        val today=recommendation(shift="N2").plan
        val old=trainingWeek(date,today,mapOf("shifts" to shifts.toString()))
        assertEquals(28,old.sumOf { it.plan.mix?.cardio ?: 0 })
        assertEquals(12,old.sumOf { it.plan.mix?.strength ?: 0 })
        val settings=mapOf("shifts" to shifts.toString(),"profile.$date" to profile.encode())
        val month=trainingWeek(date,today,settings,days=30)
        assertEquals(date.plusDays(29),month.last().day)
        assertSame(today,month.first().plan)
        assertTrue(month[1].plan.steps.isEmpty())
        assertEquals(3600,month[3].plan.totalSeconds)
        assertTrue(month[7].plan.steps.isEmpty())
        val updated=settings+("shifts" to shifts.put(date.plusDays(3).toString(),"N2").toString())
        val changed=trainingWeek(date,today,updated,days=30)
        assertEquals(month.take(3),changed.take(3))
        assertTrue(changed[3].plan.steps.isEmpty())
    }

    @Test fun recentHoursAlternateDeviceAndReduceIntensityWithoutCuttingTime() {
        val log=listOf(4L,9L).flatMap {
            val day=date.minusDays(it)
            listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
        }.toMap()
        val result=coachForToday(date,LocalTime.NOON,zone,"V","V",profile.kind,good,false,
            CoachRecovery(target=96..117),null,emptyList(),profile=profile,decision=log::get)
        val plan=result.plan
        assertEquals(CoachMode.WALK,plan.mode)
        assertEquals(4,plan.steps.count { it.title.startsWith("Tempo") })
        val reduced=lifePlan(result,Movement(13500),null,false,false,null).plan
        assertEquals(3600,reduced.totalSeconds)
        assertTrue(reduced.easy)
        assertEquals(3480,compactSession(plan,58)!!.totalSeconds)
        assertEquals(Mix(48,12,0),Mix.parse("48:12:0"))
    }

    @Test fun goalChangeOnlyReplansFutureDays() {
        val shifts=JSONObject().apply { repeat(30) { put(date.plusDays(it.toLong()).toString(),"V") } }
        val original=mapOf("profile.$date" to profile.encode(),"shifts" to shifts.toString())
        val changed=original+("profile.${date.plusDays(4)}" to profile.copy(capacity=30,targetKg=90.0).encode())
        val today=recommendation().plan
        val before=trainingWeek(date,today,original,days=30)
        val after=trainingWeek(date,today,changed,days=30)
        assertEquals(before.take(4),after.take(4))
        assertEquals(1800,after[4].plan.totalSeconds)
        assertEquals(3600,before[4].plan.totalSeconds)
    }

    private val trainingLog = listOf(4L,9L).flatMap {
        val day = date.minusDays(it)
        listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
    }.toMap()

    private fun sameShift(sleep: Long, steps: Long, tired: Boolean = false, window: Int? = null): CoachResult {
        val result = coachForToday(date,LocalTime.NOON,zone,"V","V",profile.kind,
            good.copy(sleep=CoachSleep(sleep,"test")),false,CoachRecovery(tired=tired),null,
            emptyList(),profile=profile,decision=trainingLog::get)
        return lifePlan(result,Movement(steps),null,false,false,window)
    }

    @Test fun sameShiftDifferentRecoveryAndAvailableTime() {
        val rested = sameShift(480,3500)
        assertFalse(rested.plan.easy)
        assertTrue(rested.plan.steps.any { "gumou" in it.description })
        assertEquals(3600,rested.plan.totalSeconds)
        val shortSleep = sameShift(405,3500)
        val longWalk = sameShift(480,13500)
        for (result in listOf(shortSleep,longWalk)) {
            assertTrue(result.plan.easy)
            assertEquals(3600,result.plan.totalSeconds)
            assertTrue(result.plan.steps.none { it.title.startsWith("Tempo") })
            assertTrue(result.plan.steps.filter { it.moveId!=null }.all { it.seconds==20 })
        }
        assertTrue("Spánek" in shortSleep.explanation.orEmpty())
        assertTrue("13500" in longWalk.explanation.orEmpty())
        val limited = sameShift(480,13500,window=40)
        assertEquals(2400,limited.plan.totalSeconds)
        assertTrue("40 min" in limited.explanation.orEmpty())
        assertTrue("13500" in limited.explanation.orEmpty())
        assertTrue(sameShift(300,3500).plan.steps.isEmpty())
        assertTrue(sameShift(480,3500,true).plan.steps.isEmpty())
        assertTrue(sameShift(480,18500).plan.steps.isEmpty())
    }

    @Test fun thirteenIsNotAQuota() {
        fun count(pattern:List<String>):Int {
            val shifts=JSONObject().apply {
                repeat(30) { put(date.plusDays(it.toLong()).toString(),pattern[it % pattern.size]) }
            }
            val settings=trainingLog + mapOf("shifts" to shifts.toString(),"profile.$date" to profile.encode())
            val rows=trainingWeek(date,sameShift(480,3500).plan,settings,days=30)
            val work=rows.map { it.plan }.filter { it.steps.isNotEmpty() }
            assertTrue(work.all { it.totalSeconds == 3600 })
            assertTrue(work.zipWithNext().all { (a,b) -> a.mode != b.mode })
            assertTrue(work.map { it.focus }.distinct().size > 1)
            assertTrue(rows.filter { it.plan.steps.isEmpty() }.all { it.plan.title.isNotBlank() })
            return work.size
        }
        assertEquals(15,count(listOf("V")))
        assertEquals(13,count(listOf("V","R","N","V","SD","D","V")))
        assertEquals(10,count(listOf("V","N","V")))
    }
}
