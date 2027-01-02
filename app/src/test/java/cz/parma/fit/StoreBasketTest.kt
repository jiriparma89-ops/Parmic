package cz.parma.fit

import cz.parma.fit.PantryItem.*
import org.junit.Assert.*
import org.junit.Test

class StoreBasketTest {
    @Test fun neverCombineStoresInQuoteOrRankIncompleteOffersFirst() {
        val rows=quotes(mapOf(PASTA to 1101, RICE to 200, TUNA to 130, COD to 0))
        assertEquals("Tesco ČR",rows.first().store)
        assertEquals(2*22.90+29.90+45.90,rows.first().total!!,0.001)
        assertTrue(rows.first().packs.values.all { it.source=="Tesco ČR" })
        assertTrue(rows.drop(1).all { it.total==null && TUNA in it.missing })
        assertTrue(quotes(mapOf(RICE to 0)).isEmpty())
        assertTrue(quotes(mapOf(TUNA to 1,COD to 1)).none { it.total!=null })
    }

    @Test fun fitOneBasketPreserveOwnPricesAndCarryDryPacks() {
        val settings=mapOf(shopKey to "Tesco ČR")
        val prices=quotes(mapOf(PASTA to 400, RICE to 200)).filter { it.total!=null }
        assertEquals("Rohlík.cz",prices.first().store)
        assertEquals(15.90+29.90,prices.first().total!!,0.001)
        assertEquals(22.90,PASTA.pack(settings)!!.crowns,0.001)
        assertNull(PASTA.reference(settings+("grocery.PASTA" to "70")))
        val bills=pricedWeeks(listOf(900,200,100).map { mapOf(PASTA to it) },settings)
        assertEquals(listOf(900,0,100),bills.map { it[PASTA] })
        assertEquals(45.80,bills.sumOf { basketCost(it,settings) },0.001)
    }
}
