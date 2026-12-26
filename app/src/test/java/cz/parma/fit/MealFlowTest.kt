package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

class MealFlowTest {
    private val now = LocalDateTime.of(2026,12,27,1,30)
    private val yesterday = now.toLocalDate().minusDays(1)
    private val slots = mapOf(MealSlot.SNACK.key(yesterday) to DinnerBatch(Dinner.EGG_ROLL,2).encode())
    private val diary = mapOf("shifts" to """{"$yesterday":"N2"}""",
        "foods" to """[{"day":"$yesterday","time":"17:12","meal":"Večeře","name":"Moje krabička","kcal":425,"proteinMissing":true,"protein":0}]""")

    @Test fun allLocalRecipesAndIngredientsAreAvailableFromVoice() {
        for (dish in Dinner.entries) {
            val part = dictatedParts(dish.label)!!.single()
            assertEquals(dish.label, part.label)
            assertEquals(dish.grams.values.sum(),part.size)
            assertEquals(DinnerBatch(dish).kcal.toDouble(),part.kcal,0.501)
        }
        for (item in PantryItem.entries) {
            val part = dictatedParts("100 g ${item.label}")!!.single()
            assertFalse(part.suggested)
            assertEquals(item.energy.toDouble(),part.kcal,0.001)
        }
    }

    @Test fun multiFoodUsesFullRecipeNamesAndQuantitiesWithoutPartialMatches() {
        val parts = dictatedParts("Vločky s jogurtem a banánem 175 g a 100 g jablka, banán")!!
        assertEquals(3,parts.size)
        assertEquals(175,parts.first().size)
        assertEquals(100,parts[1].size)
        assertTrue(parts.last().suggested)
        val whole = dictatedParts("Vločky s jogurtem a banánem")!!.single().kcal
        assertEquals(whole/2+52+89,parts.combined().kcal.toDouble(),0.01)
        for (bad in listOf("rýžová miska a dort","banán 25 ml","jablko a jablko","0 g rajčata","1,5 g okurky"))
            assertNull(bad,dictatedParts(bad))
    }

    @Test fun historicalOffPortionUsesRecordedUnitAndNoUnknownProtein() {
        val product = """[{"name":"Kefír • 150 ml (Open Food Facts)","kcal":91,"proteinMissing":true,"protein":0}]"""
        val parts = dictatedParts("kefír a banán",product)!!
        assertEquals("ml",parts.first().unit)
        assertNull(parts.combined().protein)
        assertEquals("180",parts.combined().kcal)
        assertNull(dictatedParts("kefír 150 g",product))
        assertEquals("4006381333931",spokenEan("EAN 400 6381 333931"))
        assertNull(spokenEan("EAN 4006381333932"))
    }

    @Test fun activeNightUsesPreviousShiftAndCurrentDayIntake() {
        val first = shiftOffers(now,diary,slots)
        assertEquals("Moje krabička",first.repeat!!.food.name)
        assertNull(first.repeat!!.food.protein)
        assertEquals(DinnerBatch(Dinner.EGG_ROLL).kcal.toString(),first.night!!.food.kcal)
        assertEquals(first,shiftOffers(now,diary,slots))
        assertNull(shiftOffers(now.withHour(6),diary,slots).night)
        assertNull(shiftOffers(now,diary-"shifts",slots).night)
        val logged = diary + ("foods" to diary.getValue("foods").dropLast(1) +
            """,{"day":"${now.toLocalDate()}","time":"01:30","meal":"Svačina","kcal":265}]""")
        assertNull(shiftOffers(now,logged,slots).night)
        assertEquals(425,MealIntake.read(yesterday,logged["foods"],true)!!.kcal)
        assertEquals(265,MealIntake.read(now.toLocalDate(),logged["foods"],true)!!.kcal)
    }

    @Test fun noSilentReplacementOrRepeatAfterLoggingSameSlot() {
        val meals = diary + ("foods" to diary.getValue("foods").dropLast(1) +
            """,{"day":"${now.toLocalDate()}","meal":"Večeře","kcal":425}]""")
        assertNull(shiftOffers(now,meals,emptyMap<String,String>()).repeat)
        val invalid = diary + ("foods" to "{")
        assertEquals(ShiftOffers(null,null),shiftOffers(now,invalid,slots))
        assertNull(shiftOffers(now,diary + ("dailyGoal.${now.toLocalDate()}" to "FITNESS:10"),slots).night)
    }
}
