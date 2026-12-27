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
}
