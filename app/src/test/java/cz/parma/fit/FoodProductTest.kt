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
        val portion = product.portion("12,5", PortionBasis.MASS)!!
        assertEquals("40", portion.kcal)
        assertNull(portion.protein)
        assertTrue(portion.name.contains("Open Food Facts"))
        assertEquals("1.56", foodProduct("Oves", 320.0, 12.5)!!.portion("12.5", PortionBasis.MASS)!!.protein)
    }

    @Test fun explicitMassAndVolumeAndUnknownBasis() {
        val drink = foodProduct("Nápoj", 40.0, 2.0)!!
        val solid = foodProduct("Potravina", 200.0, 10.0)!!
        val liquidPortion = drink.portion("250", PortionBasis.VOLUME)!!
        val solidPortion = solid.portion("150", PortionBasis.MASS)!!
        assertEquals("100", liquidPortion.kcal)
        assertEquals("5", liquidPortion.protein)
        assertTrue(liquidPortion.name.contains("250 ml"))
        assertEquals("300", solidPortion.kcal)
        assertEquals("15", solidPortion.protein)
        assertTrue(solidPortion.name.contains("150 g"))
        assertNull(drink.portion("250", null))
        assertNull(solid.portion("150", null))
    }

    @Test fun confirmedPortionsAndLegacyEnergyAreSummedWithoutRescaling() {
        val day = java.time.LocalDate.of(2026, 12, 16)
        val drink = foodProduct("Nápoj", 40.0, null)!!.portion("250", PortionBasis.VOLUME)!!
        val solid = foodProduct("Potravina", 200.0, null)!!.portion("150", PortionBasis.MASS)!!
        val rows = org.json.JSONArray()
            .put(org.json.JSONObject().put("day", day.toString()).put("name", "Starší porce • 250 g").put("kcal", 123))
            .put(org.json.JSONObject().put("day", day.toString()).put("name", drink.name).put("kcal", drink.kcal))
            .put(org.json.JSONObject().put("day", day.toString()).put("name", solid.name).put("kcal", solid.kcal))
        val saved = rows.toString()
        assertEquals(523, MealIntake.read(day, saved)!!.kcal)
        assertEquals(123, rows.getJSONObject(0).getInt("kcal"))
        assertEquals(saved, rows.toString())
    }

    @Test fun rejectsInvalidNutrientsAndAmounts() {
        assertNull(foodProduct("", 13.0, null))
        assertNull(foodProduct("A", Double.NaN, 1.0))
        assertNull(foodProduct("A", null, 1.0))
        val product = foodProduct("A", 0.0, Double.NaN)!!
        assertNull(product.protein)
        for (raw in listOf("", "0", "-1", "1e9", "NaN", "1,2.3")) assertNull(product.portion(raw, PortionBasis.MASS))
        assertEquals("0", product.portion("100", PortionBasis.MASS)!!.kcal)
    }
}
