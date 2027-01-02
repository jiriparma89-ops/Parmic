package cz.parma.fit

import cz.parma.fit.PantryItem.*
import org.junit.Assert.*
import org.junit.Test

class ChainOffersTest {
    @Test fun sameGroceriesHaveIndependentPackSizesAndPrices() {
        val needs=mapOf(OATS to 700,QUARK to 1000,RICE to 1000,BROCCOLI to 380,
            SPINACH to 300,BULGUR to 1100,BUCKWHEAT to 1000,EGG to 500)
        val rows=quotes(needs)
        val albert=rows.single { it.store.startsWith("Albert ") }
        val penny=rows.single { it.store.startsWith("PENNY ") }
        assertEquals(2*24.90+4*19.90+19.90+2*34.90+29.90+29.90+35.90+99.90,albert.total!!,0.001)
        assertEquals(2*11.90+4*19.90+29.90+29.90+31.90+26.90+33.90+49.90,penny.total!!,0.001)
        for(row in listOf(albert,penny)) {
            assertEquals(row.total!!,basketCost(needs,mapOf(shopKey to row.store)),0.001)
            assertTrue(row.packs.values.all { it.source==row.store && it.url.startsWith("https://wolt.com/") })
        }
        val fish=quotes(needs+(POLLOCK to 330))
        assertEquals(penny.total!!+109.90,fish.single { it.store==penny.store }.total!!,0.001)
        assertEquals(setOf(POLLOCK),fish.single { it.store==albert.store }.missing)
    }
}
