package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FitnessTimelineTest {
    private val today=LocalDate.of(2028,1,18)
    @Test fun rollingPeriodsHaveNoOverlapAndUnknownWeeksAreNotAnActivityDrop(){
        val log=listOf(0L,7,27,28,55,56,-1).associate { "completed.${today.minusDays(it)}" to "WALK:12" }
        val blocks=fitnessTimeline(today,log)
        assertEquals(8,blocks.size)
        assertEquals(listOf(12,0,0,12,12,0,12,12),blocks.map { it.minutes })
        assertTrue(blocks.volumeChange().contains("12 min více"))
        val none=fitnessTimeline(today,log.filterKeys { it=="completed.$today" })
        assertTrue(none.volumeChange().contains("potřebuji"))
        assertTrue(none.first().details().contains("Bez potvrzené"))
    }

    @Test fun twoSessionsOneDayAndNoDoubleCountingOfLegacyOrSkippedMinutes(){
        val plan=mixedPlan("Teď",CoachMode.BIKE,Mix(40,20,1),false,"")
        fun session(id:Long)=GuidedSession.start(plan,today,0,startedAt=id)
        val log=mapOf("completed.$today" to "BIKE:60","mix.$today" to "40:20:1","effort.$today" to "RIGHT",
            "session.1" to session(1).encode(),"session.2" to session(2).encode(),
            "session.3" to org.json.JSONObject(session(3).encode()).put("skipped",org.json.JSONArray().put(1)).toString(),
            "session.4" to session(1).encode(),"running" to session(5).encode(),
            "completed.${today.minusDays(1)}" to "WALK:10","activeRecovery.${today.minusDays(1)}" to "true")
        val block=fitnessTimeline(today,log).last()
        assertEquals(2,block.days)
        assertEquals(130,block.minutes)
        assertEquals(80,block.cardio)
        assertEquals(40,block.strength)
        assertEquals(10,block.recovery)
        assertFalse("Akorát" in block.details())
    }
}
