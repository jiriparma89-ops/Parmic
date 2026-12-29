package cz.parma.fit

import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PresetUpgradeTest {
    private val today=LocalDate.of(2030,3,7)
    private val old=today.minusDays(3)
    private val saved=mapOf(
        "profile.${today.minusDays(20)}" to "1|95.0|85.0|${today.plusDays(200)}|40|180|true|1|60||2200|LOSE|false",
        "shifts" to JSONObject().apply { for(i in -1L..29L) put(today.plusDays(i).toString(),"V") }.toString(),
        "completed.$old" to "WALK:12", "mix.$old" to "8:4:0"
    )
    private val profile=requireNotNull(trainingProfile(today,saved))
    private fun recommendation(log:Map<String,String> = saved, minutes:Int=60, sleep:Long=480, pain:Boolean=false) =
        coachForToday(today,LocalTime.NOON,ZoneId.of("Europe/Prague"),"V","V",profile.kind,
            CoachActivity(LocalTime.NOON,false,CoachSleep(sleep,"test")),false,
            CoachRecovery(bikeTarget=101..121,pain=pain),null,emptyList(),
            profile=profile.copy(capacity=minutes),decision=log::get)

    @Test fun unratedTwelveMinutesAreNotTheNewCapacity(){
        val before=saved.toMap()
        val result=recommendation()
        assertTrue(result.explanation.orEmpty().contains("neurčuje strop"))
        assertEquals(Mix(40,20,1),result.plan.mix)
        assertEquals(CoachMode.BIKE,result.plan.mode)
        assertEquals(101..121,result.plan.target)
        assertTrue(result.plan.easy)
        val rows=trainingWeek(today,result.plan,saved,days=30)
        val workouts=rows.map { it.plan }.filter { !it.activeRecovery && it.steps.isNotEmpty() }
        assertTrue(workouts.size>7)
        assertTrue(workouts.all { it.totalSeconds==3600 && it.steps.filter { s -> s.cardio!=null }.sumOf { s -> s.seconds }==2400 })
        assertTrue(workouts.any { it.steps.count { step -> step.title.startsWith("Technika") }==4 })
        assertTrue(workouts.none { it.steps.any { step -> step.cardio==CardioPhase.TEMPO } })
        assertEquals(before,saved)
    }

    @Test fun actualLimitsAndAdverseResponsesStillApply(){
        assertEquals(720,recommendation(minutes=12).plan.totalSeconds)
        assertTrue(recommendation(minutes=0).plan.totalSeconds<3600)
        assertTrue(recommendation(saved+("effort.$old" to "HARD")).plan.totalSeconds<3600)
        assertTrue(recommendation(saved+("response.${old.plusDays(1)}.knee" to "PAIN")).plan.totalSeconds<3600)
        assertTrue(recommendation(pain=true).plan.steps.isEmpty())
        assertTrue(recommendation(sleep=300).plan.steps.isEmpty())
    }
}
