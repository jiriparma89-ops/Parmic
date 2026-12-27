package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class EnergyEvidenceTest {
    @Test fun noDoubleCountingOrInferenceFromSparseDays() {
        val sparse = energyEvidence(1800.0,1.4,List(3){12000L},List(6){2100},0.0,90.0)
        assertEquals(2520.0,sparse.estimate,.01)
        assertNull(sparse.correction)
        val active = energyEvidence(1800.0,1.4,List(7){12000L},List(7){2100},0.0,90.0)
        assertEquals(2700.0,active.estimate,.01)
        assertEquals(-100.0,active.correction!!,.01)
    }

    @Test fun rapidLossSuspendsCorrection() {
        val fast = energyEvidence(1800.0,1.4,emptyList(),List(7){2200},-.95,90.0)
        assertTrue(fast.rapidChange)
        assertNull(fast.correction)
    }
    @Test fun migratedManualCanBecomeAutomaticWithoutChangingHistory() {
        val today=java.time.LocalDate.of(2026,12,27)
        val p=CoreProfile(95.0,85.0,today.plusDays(200),40,180,true,1,60,emptySet(),2110)
        val settings=mapOf("profile.${today.minusDays(1)}" to p.encode(),
            "profile.$today" to p.copy(manual=null).encode(), "lastManualKcal" to "2110")
        assertEquals(2110,DailyGoal.on(today.minusDays(1),settings)?.kcal)
        assertEquals(2200,DailyGoal.on(today,settings)?.kcal)
        val tomorrow=today.plusDays(1)
        val changed=settings+("profile.$tomorrow" to p.copy(manual=null,deadline=tomorrow.plusDays(250)).encode())
        assertEquals(2277,DailyGoal.on(tomorrow,changed)?.kcal)
        assertEquals(2200,DailyGoal.on(today,changed)?.kcal)
        val evidence=p.adjustment(List(7){12000L},emptyList(),null)!!
        val updated=settings+("budgetAdjustment.$tomorrow" to evidence.encode())
        assertEquals(2300,DailyGoal.on(tomorrow,updated)?.kcal)
        assertEquals(2200,DailyGoal.on(today,updated)?.kcal)
        assertNull(BudgetAdjustment.read("999|7|true"))
    }
}
