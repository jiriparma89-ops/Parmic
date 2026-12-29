package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ActivityHistoryTest {
    private val zone=ZoneOffset.UTC
    private val day=LocalDate.of(2028,4,8)
    private val now=day.atTime(19,0).toInstant(zone)
    private val start=now.minusSeconds(28800)
    private val walk=WorkoutSession(start,start.plusSeconds(1200),Session.EXERCISE_TYPE_WALKING,GARMIN_ORIGIN)
    private val bike=WorkoutSession(start.plusSeconds(7200),start.plusSeconds(9600),Session.EXERCISE_TYPE_BIKING,GARMIN_ORIGIN)
    private val metrics=mapOf(walk to ActivityMetrics(ActivityValue(1600.0,false),ActivityValue(100.0,false)),
        bike to ActivityMetrics(ActivityValue(12000.0,false),ActivityValue(250.0,false)))
    private val profile=mapOf("coachLow" to "90","coachHigh" to "115")
    private val readings=listOf(WorkoutPulse(start,100),WorkoutPulse(start.plusSeconds(60),110))
    private fun history(rows:List<WorkoutSession>,timers:Map<String,Any> = emptyMap(),prefs:Map<String,Any> = profile)=
        sportEntries(now,zone,day.minusDays(29),day,rows,metrics,mapOf(GARMIN_ORIGIN to readings+readings),prefs,timers)
    @Test fun walkBikeDuplicateEnergyAndMissingSamples(){
        val rows=history(listOf(walk,bike,walk,walk.copy(source="phone"),bike))
        assertEquals(history(listOf(bike,walk)),rows)
        assertEquals(listOf("Venkovní cyklistika","Chůze"),rows.map { it.kind })
        assertEquals(SportTotals(3600L,13600.0,350.0,false),sportTotals(rows))
        assertEquals(90..115,rows.last().target)
        assertNull(rows.first().target)
        assertTrue("Ø 105" in rows.last().card(zone))
        assertTrue("max 110" in rows.last().card(zone))
        assertTrue("Ø –" in rows.first().card(zone))
        assertTrue("418 kJ • 100 kcal" in rows.last().card(zone))
        assertTrue("12:30 min/km" in rows.last().pace())
        assertTrue("18,0 km/h" in rows.first().pace())
        println(rows.joinToString("\n\n"){ it.kind+"\n"+it.card(zone)+"\n"+it.pace() })
        println(sportTotals(rows).label())
    }
    @Test fun delayedWatchAndLocalWorkoutShareOneCardAndOneEnergyValue(){
        val stamp=bike.start.toEpochMilli()
        val plan=mixedPlan("Teď",CoachMode.BIKE,Mix(40,20,0),true,"").copy(target=93..112)
        val session=GuidedSession.start(plan,day,0,1,stamp)
        val log=mapOf("session.$stamp" to session.encode(),"ended.$stamp" to stamp+3600000,
            "completed.$day" to "BIKE:60")
        assertEquals("Parmic",history(emptyList(),log).single().source)
        val rows=history(listOf(bike,bike),log)
        assertEquals("Garmin + Parmic",rows.single().source)
        assertEquals(93..112,rows.single().target)
        assertEquals(3600L,sportTotals(rows).seconds)
        assertEquals(250.0,sportTotals(rows).kcal)
        assertEquals(2,history(listOf(bike,walk),log).size)
        assertEquals(log["session.$stamp"],session.encode())
    }
    @Test fun unrecordedMovementAndOlderProfileCannotCreateSportOrEnergy(){
        val flags=mapOf("extraLoad.$day" to "FAMILY.moderate","heavy.$day" to true)
        val manual=history(emptyList(),prefs=flags)
        assertEquals("Hry s dětmi",manual.single().kind)
        assertNull(sportTotals(manual).seconds)
        assertNull(sportTotals(manual).kcal)
        val legacy=mapOf("completed.$day" to "WALK:12","running" to "unchanged")
        assertEquals(1200L,sportTotals(history(listOf(walk),legacy,flags)).seconds)
        val missing=history(listOf(walk.copy(type=Session.EXERCISE_TYPE_STRENGTH_TRAINING))).single()
        assertTrue("– kJ" in missing.card(zone))
        assertTrue(missing.pulse.isNotEmpty())
        assertTrue(history(listOf(walk.copy(end=now.plusSeconds(1)))).isEmpty())
    }
    @Test fun conflictingCopiesAreNotAdditionalExpenditure(){
        val rows=history(listOf(walk))
        val shadow=rows.single().copy(source="jiný zdroj",start=start.plusSeconds(20))
        assertEquals(100.0,sportTotals(rows+shadow).kcal)
        assertEquals(1200L,sportTotals(rows+shadow).seconds)
        assertTrue(sportTotals(rows+shadow).partial)
        assertFalse(rows.single().copy(metrics=ActivityMetrics(ActivityValue(123.0,true),null)).pace().contains("km/h"))
    }
    @Test fun calendarPeriodsAcrossNewYear(){
        val anchor=LocalDate.of(2028,1,1)
        val entry=history(listOf(walk)).single()
        val days=listOf(1L,0L,-1L,-5L,-6L,-29L,-30L).map { entry.copy(day=anchor.plusDays(it)) }
        assertEquals(days.slice(1..1),days.sportPeriod(anchor,0))
        assertEquals(days.take(4),days.sportPeriod(anchor,1))
        assertEquals(days.take(2),days.sportPeriod(anchor,2))
        assertEquals(days.slice(1..5),days.sportPeriod(anchor,3))
    }
}
