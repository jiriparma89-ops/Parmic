package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class FoodProductTest {
    @Test fun validatesBothEanFormatsBeforeSending() {
        assertTrue(validEan("4006381333931"))
        assertTrue(validEan("96385074"))
        assertTrue(validEan("0123456789012"))
        for (code in listOf("4006381333930", "96385075", "00000000", "", "9638507x", "96385074/")) {
            assertFalse(validEan(code))
        }
    }

    @Test fun decimalPortionPreservesMissingProtein() {
        val product = foodProduct("Oves", 320.0, null)!!
        val portion = product.portion("12,5")!!
        assertEquals("40", portion.kcal)
        assertNull(portion.protein)
        assertTrue(portion.name.contains("Open Food Facts"))
        assertEquals("1.56", foodProduct("Oves", 320.0, 12.5)!!.portion("12.5")!!.protein)
    }

    @Test fun rejectsInvalidNutrientsAndAmounts() {
        assertNull(foodProduct("", 13.0, null))
        assertNull(foodProduct("A", Double.NaN, 1.0))
        assertNull(foodProduct("A", null, 1.0))
        val product = foodProduct("A", 0.0, Double.NaN)!!
        assertNull(product.protein)
        for (raw in listOf("", "0", "-1", "1e9", "NaN", "1,2.3")) assertNull(product.portion(raw))
        assertEquals("0", product.portion("100")!!.kcal)
    }
}
