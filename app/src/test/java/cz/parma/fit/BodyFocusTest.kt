package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class BodyFocusTest {
    private val date=LocalDate.of(2028,2,10)
    private val zone=ZoneId.of("Europe/Prague")
    private val time=date.atTime(8,0).atZone(zone).toInstant().toEpochMilli()
    private val plan=GuidedPlan("Test",listOf(
        GuidedStep("A",30,"","shoulder-rolls"), GuidedStep("B",30,"","elbow-arom")
    ),"")

    @Test fun skippedOrUnconfirmedWorkIsNotEvidence() {
        val session=GuidedSession.start(plan,date,0,startedAt=time).skipMove(0)
        val pending=mapOf("session.$time" to session.encode(),"completed.$date" to "WALK:40")
        assertTrue(bodyFocus(plan,pending,date,zone).recorded.isEmpty())
        val done=pending+("ended.$time" to time+30000)
        val focus=bodyFocus(null,done,date,zone)
        assertEquals(2,focus.planned.size)
        assertEquals(listOf("elbow-arom"),focus.recorded.map { it.id })
        assertEquals(setOf(ZoneBody.ARM),focus.regions(focus.recorded))
        val next=bodyFocus(null,done,date.plusDays(1),zone)
        assertTrue(next.recorded.isEmpty())
        assertTrue(next.details(done,date.plusDays(1),zone).contains(focus.recorded.single().name))
    }

    @Test fun datedGoalAndMissingReadingsAreNotBackfilled() {
        val old=date.minusDays(1)
        val person=CoreProfile(92.0,86.0,date.plusDays(200),43,175,true,1,60,emptySet())
        val settings=mapOf("profile.$old" to person.encode(),"profile.$date" to person.copy(targetKg=85.0).encode())
        val log=weightLog(2,date,settings,mapOf("$old" to "89.2","$date" to "89.5"))
        assertTrue(log.contains("3,2 kg"))
        assertTrue(log.contains("4,5 kg"))
        assertFalse(weightLog(0,date,settings,emptyMap<String,String>()).contains("kg"))
    }
}
