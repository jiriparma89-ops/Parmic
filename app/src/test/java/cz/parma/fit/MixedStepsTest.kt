package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MixedStepsTest {
    @Test fun everyBudgetIncludesTransitionsAndTimedPauses() {
        for (mode in listOf(CoachMode.WALK,CoachMode.BIKE)) {
            for (cardio in 8..40) for (strength in 4..12 step 2) {
                val steps = mixedSteps(mode, cardio, strength, 0, false)
                assertTrue(steps.all { it.seconds > 0 })
                assertEquals(cardio * 60, steps.take(3).sumOf { it.seconds })
                assertEquals(strength * 60, steps.drop(3).sumOf { it.seconds })
                assertEquals(strength - 2, steps.count { it.title == "Pauza" && it.seconds == 30 })
                assertTrue(steps.last().title.contains("Zklidnění"))
            }
        }
    }

    @Test fun oneStartCarriesTheSessionAcrossBothBlocksAndRestore() {
        val plan = GuidedPlan("Test", mixedSteps(CoachMode.BIKE,40,12,1,false),"",CoachMode.BIKE)
        val session = GuidedSession.start(plan, LocalDate.of(2026,12,25),0)
        val restored = GuidedSession.decode(session.encode())!!
        assertEquals(plan, restored.plan)
        assertTrue(restored.plan.current(2399)!!.first.title.contains("Zpomalení"))
        assertTrue(restored.plan.current(2400)!!.first.title.contains("kalistenice"))
        assertTrue(restored.plan.current(2460)!!.first.title.contains("Ramena"))
        assertTrue(restored.plan.current(3119)!!.first.title.contains("Zklidnění"))
        assertNull(restored.plan.current(3120))
    }

    @Test fun rotationAndEffortChangeTheSeatedSets() {
        val normal = mixedSteps(CoachMode.WALK,20,10,0,false)
        val other = mixedSteps(CoachMode.WALK,20,10,1,false)
        val light = mixedSteps(CoachMode.WALK,20,10,1,true)
        assertNotEquals(normal[4].title, other[4].title)
        assertNotEquals(normal[6].title, other[6].title)
        assertTrue(normal[4].description.contains("6×"))
        assertTrue(light[4].description.contains("4×"))
        assertTrue(light[1].description.contains("Velmi lehce"))
        assertTrue(light.filter { "série" in it.title }.all { "Vsedě" in it.description })
    }
}
