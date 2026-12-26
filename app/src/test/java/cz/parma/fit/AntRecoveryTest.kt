package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class AntRecoveryTest {
    @Test fun reconnectsOnlyToSelectedSensorAfterLoss() {
        val link = AntRecovery()
        assertFalse(link.acquired(0,0))
        assertNull(link.next(60000))
        assertTrue(link.acquired(73,60001))
        link.measured(61000)
        link.lost(62000)
        assertNull(link.next(64999))
        assertEquals(73,link.next(65000))
        assertFalse(link.acquired(42,65001))
        assertTrue(link.acquired(73,66000))
        link.measured(67000)
        assertNull(link.next(78999))
        assertEquals(73,link.next(79000))
        link.reset()
        assertNull(link.next(500000))
    }
    @Test fun silenceEventuallyEndsRetries() {
        val link = AntRecovery()
        link.acquired(8,0)
        assertEquals(listOf(8,8,8,-1,null),listOf(12L,27L,57L,102L,150L).map { link.next(it*1000) })
    }
    @Test fun servicesAloneNeverProveLiveTransmission() {
        assertTrue(antCheck(false,true,false,"").contains("ANT Radio"))
        assertTrue(antCheck(true,false,false,"").contains("Plugins"))
        assertFalse(antCheck(true,true,false,"").contains("potvrzeny"))
        assertTrue(antCheck(true,true,true,"").contains("potvrzeny"))
    }
}
