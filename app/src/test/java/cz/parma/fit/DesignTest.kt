package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class DesignTest {
    @Test fun noSamplesDoNotLookLikeLowLoad() {
        assertEquals("Bez měření",loadBand(Movement(),null,false))
        assertEquals("Vysoká",loadBand(Movement(),null,true))
        assertEquals("Zvýšená",loadBand(Movement(12000),null,false))
    }

    @Test fun shortShiftAndRestAreBothOnTimeline() {
        val events=dailyAgenda(LocalDate.of(2026,12,1),LocalTime.NOON,"SD","V",
            CoachResult(GuidedPlan("Test",listOf(GuidedStep("Pás",600,"")),"")),
            null,emptyMap<String,String>(),emptyMap<String,String>(),false,null,null).events
        assertTrue("06:00" to "Začátek směny" in events)
        val start=events.single{it.second=="Trénink"}.first
        assertTrue(start>="14:00")
        assertTrue(LocalTime.parse(start).plusMinutes(10).toString() to "Odpočinek" in events)
    }
}
