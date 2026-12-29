package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ActivityIntegrationTest {
    private val zone=ZoneOffset.UTC
    private val day=LocalDate.of(2028,6,15)
    private val now=day.atTime(12,0).toInstant(zone)
    private val start=now.minusSeconds(2400)
    private val walk=WorkoutSession(start,start.plusSeconds(1200),Session.EXERCISE_TYPE_WALKING,GARMIN_ORIGIN)
    private val profile=CoreProfile(95.0,85.0,day.plusDays(200),40,180,true,1,60,emptySet())
    private val sleep=SleepEntry(now.minusSeconds(13*3600),now.minusSeconds(5*3600),"model",now)
    private fun snapshot(rows:List<WorkoutSession>,bpm:Long=105)=coachWeekSnapshot(now,zone,listOf(sleep),rows,
        (0L..19L).map { GARMIN_ORIGIN to WorkoutPulse(start.plusSeconds(it*60),bpm) })!!
    private fun propose(data:CoachActivity,settings:Map<String,*>) :CoachResult {
        val daily=coachForToday(day,LocalTime.NOON,zone,"V","V",GoalKind.LOSE,data,false,
            CoachRecovery(target=95..120),null,emptyList(),profile=profile){null}
        return trainingLoad(daily,day,settings,Movement(5800),garminMovement(data,day,zone,now),null)
    }
    private val diary=mapOf("profile.$day" to profile.encode())
    @Test fun walkChangesFutureOnlyAndReimportDoesNotDoubleStepsOrFood() {
        val initial=propose(snapshot(emptyList()),diary)
        assertEquals(3600,initial.plan.totalSeconds)
        val session=GuidedSession.start(initial.plan,day,0,1).encode()
        val imported=snapshot(listOf(walk,walk))
        val next=propose(imported,diary)
        assertEquals(next,propose(snapshot(listOf(walk)),diary))
        assertEquals(20L,next.credit)
        assertEquals(20,next.plan.mix?.cardio)
        assertEquals(8,next.plan.mix?.strength)
        assertTrue("kroky" in next.plan.note)
        assertEquals(95..120,next.plan.target)
        assertEquals(20L,observedTrainingMinutes(imported,day,zone,now)[day])
        assertEquals(initial.plan,GuidedSession.decode(session,1)?.plan)
        assertTrue(propose(snapshot(listOf(walk),135),diary).plan.steps.isEmpty())
        val month=combinedMonth(day,next.plan,diary,emptyMap<String,String>(),emptyMap<String,String>(),null,mapOf(day to 20L))
        assertEquals(30,month.size)
        assertEquals(next.plan,month.first().training.plan)
        assertEquals(DailyGoal.on(day,diary)?.kcal,month.first().goal?.kcal)
        println(next.plan.summary)
    }
    @Test fun unknownAndOverlappingSportsAreLoadWithoutFabricatedCredit() {
        val yoga=walk.copy(type=Session.EXERCISE_TYPE_YOGA)
        val data=snapshot(listOf(yoga,walk,yoga))
        assertEquals(20L,garminMovement(data,day,zone,now))
        assertEquals(20L,garminMovement(snapshot(listOf(yoga)),day,zone,now))
        assertEquals(0L,propose(data,diary).credit)
        assertEquals(0L,propose(snapshot(listOf(walk.copy(source="other"))),diary).credit)
        assertEquals(0L,propose(snapshot(emptyList()),diary).credit)
    }
    @Test fun untrackedWorkIsAQualitativeFlagAndDoesNotMutateDiary(){
        val key="extraLoad.$day"
        val garden=diary+(key to ExtraLoad(OtherActivity.GARDEN,true).encode())
        val family=diary+(key to ExtraLoad(OtherActivity.FAMILY,false).encode())
        val data=snapshot(emptyList())
        assertTrue(propose(data,garden).plan.steps.isEmpty())
        val light=propose(data,family)
        assertTrue(light.plan.easy)
        assertEquals(0L,light.credit)
        assertTrue("Hry s dětmi" in light.plan.note)
        assertFalse(family.heavyDay(day))
        assertTrue(garden.heavyDay(day))
        assertFalse(garden.heavyDay(day.plusDays(1)))
        assertNull(diary.extraLoad(day))
        assertEquals(20L,propose(snapshot(listOf(walk)),garden).credit)
    }
}
