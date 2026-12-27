package cz.parma.fit

import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReductionMonthTest {
    private val date = LocalDate.of(2026,12,25)
    private val person = CoreProfile(95.0,85.0,date.plusDays(200),40,180,true,1,60,emptySet())
    private fun today(log:Map<String,String>, history:CoachHistory? = null, capacity:Int = 60) =
        coachForToday(date,LocalTime.NOON,ZoneId.of("Europe/Prague"),"V","V",person.kind,
            CoachActivity(LocalTime.NOON,false,CoachSleep(480,"test"),history=history),false,
            CoachRecovery(target=105..125),null,emptyList(),profile=person.copy(capacity=capacity),decision=log::get)

    @Test fun oldTimerDoesNotBecomeACeilingOrProofOfFitness() {
        val old = date.minusDays(3)
        val log = mapOf("completed.$old" to "WALK:8", "effort.$old" to "RIGHT")
        assertEquals(3600,today(log).plan.totalSeconds)
        assertTrue(today(log,capacity=0).plan.totalSeconds < 3600)
        assertTrue(today(log + ("effort.$old" to "HARD")).plan.totalSeconds < 3600)
    }

    @Test fun familiarHourLowersIntensityButStillRespectsOverload() {
        val log = listOf(2L,5L).flatMap {
            val day=date.minusDays(it)
            listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
        }.toMap()
        val result=today(log)
        assertEquals(3600,result.plan.totalSeconds)
        assertTrue(result.plan.easy)
        assertTrue(result.explanation.orEmpty().contains("zátěži"))
        val strenuous=CoachHistory(mapOf(date.minusDays(1) to 95L),emptyMap())
        assertTrue(today(log,strenuous).plan.totalSeconds < 3600)
    }

    @Test fun alternatesDevicesAcrossRestDaysAndUsesActualCardioBoundary() {
        val prefs = mapOf("shifts" to JSONObject().apply {
            repeat(30) { put(date.plusDays(it.toLong()).toString(),listOf("V","R","N","V","SD","D","V")[it%7]) }
        }.toString(), "profile.$date" to person.encode())
        val rows=trainingWeek(date,today(emptyMap()).plan,prefs,days=30)
        val sessions=rows.map { it.plan }.filter { it.steps.isNotEmpty() }
        assertTrue(sessions.size >= 8)
        assertTrue(sessions.zipWithNext().all { (a,b) -> a.mode != b.mode })
        assertTrue(sessions.all { if (it.activeRecovery) it.totalSeconds == 1200 else it.totalSeconds == 3600 && it.current(2400)!!.first.title.contains("Přechod") })
        assertTrue(rows.slice(2..3).all { it.plan.steps.isEmpty() })
    }

    @Test fun phoneRosterDoesNotImposeThirteenWorkoutsOrPrescribeAnUnverifiedHour() {
        val start = LocalDate.of(2026,12,27)
        val phone = listOf("N","V","V","R","R","V","V","V")
        val night = GuidedPlan("Odpočinek před noční",emptyList(),"Noční")
        fun month(remaining:String, capacity:Int):List<TrainingDay> {
            val shifts = JSONObject().apply {
                repeat(30) { put(start.plusDays(it.toLong()).toString(),phone.getOrElse(it) { remaining }) }
            }
            val settings = mapOf("shifts" to shifts.toString(),
                "profile.$start" to person.copy(capacity=capacity, manual=2482).encode())
            assertEquals(2482,DailyGoal.on(start,settings)?.kcal)
            return trainingWeek(start,night,settings,days=30)
        }
        val available = month("V",60)
        val active = available.filter { it.plan.steps.isNotEmpty() }
        val workouts = active.filterNot { it.plan.activeRecovery }
        assertEquals(12,workouts.size)
        assertEquals(8,active.count { it.plan.activeRecovery })
        assertEquals(3,month("N",60).count { it.plan.totalSeconds==3600 })
        assertTrue(workouts.all { it.plan.totalSeconds == 3600 })
        assertTrue(active.zipWithNext().all { (a,b) -> a.plan.mode != b.plan.mode })
        assertTrue(workouts.map { it.plan.steps.mapNotNull { step -> step.moveId } }.distinct().size > 1)
        assertTrue(workouts.any { it.plan.instructions.contains("lehkou gumu") })
        val target = month("V",0)[2].plan
        assertTrue(target.title.contains("Cíl po ověření výdrže"))
        assertTrue(target.note.contains("Výdrž zatím neznám"))
        val safeStart=today(emptyMap(),capacity=0)
        assertTrue(safeStart.plan.totalSeconds < 3600)
        assertTrue(safeStart.explanation.orEmpty().contains("40 + 20"))
    }

    @Test fun sameShiftRecoveryChangesIntensityAndRest() {
        val history = listOf(4L,9L).flatMap {
            val day=date.minusDays(it)
            listOf("completed.$day" to "BIKE:60","mix.$day" to "40:20:1","effort.$day" to "RIGHT")
        }.toMap()
        fun session(minutes:Long, steps:Long, tired:Boolean=false):CoachResult {
            val activity = CoachActivity(LocalTime.NOON,false,CoachSleep(minutes,"test"))
            val result = coachForToday(date,LocalTime.NOON,ZoneId.of("Europe/Prague"),"V","V",person.kind,
                activity,false,CoachRecovery(tired=tired),null,emptyList(),profile=person,decision=history::get)
            return lifePlan(result,Movement(steps),null,false,false,null)
        }
        val active = session(480,3500)
        val light = session(480,13500)
        assertEquals(3600,active.plan.totalSeconds)
        assertEquals(3600,light.plan.totalSeconds)
        assertFalse(active.plan.easy)
        assertTrue(light.plan.easy)
        assertTrue(light.explanation.orEmpty().contains("13500"))
        assertTrue(session(300,3500).plan.note.contains("pod 6 h"))
        assertTrue(session(480,3500,true).plan.note.contains("únavu"))
    }
}
