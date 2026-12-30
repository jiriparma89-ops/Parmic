package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class BookUpgradeTest {
    private val date=LocalDate.of(2028,4,10)
    private val person=CoreProfile(92.0,84.0,date.plusDays(200),43,175,true,1,60,emptySet())

    @Test fun activeBookAndRecipeOrigins() {
        val catalog=person.copy(enabledExtras=extraFoods).recipeBook()
        assertTrue(catalog.size>=100)
        assertEquals(catalog.size,catalog.distinctBy { it.label }.size)
        for(dish in catalog) {
            assertTrue(dish.name,dish.method.isNotBlank() && dish.prepMinutes>0)
            if(dish.name.startsWith("MAIN_") || dish.name.startsWith("AM_") || dish.name.startsWith("SN_"))
                assertTrue(dish.inspiration.contains("https://"))
        }
        assertTrue(person.copy(foodRules=FoodRules("neznámé složení")).recipeBook().isEmpty())
    }

    @Test fun legacyEmptyIsDifferentFromIntentionalEmptyAndExclusionsWin() {
        val day="profile.$date"
        val old="4|92.0|84.0|${date.plusDays(200)}|43|175|true|1|60|||LOSE|false||||[\"\",\"sezam\",\"\",\"humus\",\"\"]"
        val settings=mapOf(day to old)
        val p=profileOn(date,settings)!!
        assertEquals("sezam",p.foodRules.allergies)
        assertTrue(PantryItem.CHICKEN in p.menuFoods && PantryItem.COD in p.menuFoods)
        val explicit=p.copy(noExtras=true)
        assertEquals(explicit,profileOn(date,mapOf(day to explicit.encode())))
        assertTrue(explicit.blocked.containsAll(extraFoods))
        val partial=p.copy(enabledExtras=setOf(PantryItem.CHICKEN))
        assertTrue(PantryItem.SALMON in profileOn(date,mapOf(day to partial.encode()))!!.blocked)
        val limits=p.copy(foodRules=FoodRules("ryby, česnek","mléko","drůbež"))
        assertTrue(limits.blocked.containsAll(listOf(PantryItem.COD,PantryItem.SALMON,PantryItem.CHICKEN,
            PantryItem.TURKEY,PantryItem.GARLIC,PantryItem.COTTAGE)))
        assertTrue(limits.recipeBook().none { d -> d.grams.keys.any { it in limits.blocked } })
        assertEquals(old,settings[day])
    }

    @Test fun oneReservationPerPlateAndExpiry() {
        val item=PantryItem.CHICKEN
        val stock=mapOf(item to 180)
        val expires=mapOf(item to date)
        val one=DinnerBatch(Dinner.CHICKEN_PASTA)
        val pantry=PantryAllocation(stock,expires)
        assertNull(pantry.reserve(date,one)[item])
        assertEquals(60,pantry.reserve(date,one)[item])
        assertEquals(240,pantry.reserve(date.plusDays(1),one.copy(portions=2))[item])
        val cart=datedShopping(mapOf(date to listOf(one,one),date.plusDays(1) to listOf(one.copy(portions=2))),stock,expires)
        assertEquals(300,cart[item])
        assertEquals(180,stock[item])
    }
}
