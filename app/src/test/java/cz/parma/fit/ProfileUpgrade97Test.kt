package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ProfileUpgrade97Test {
    private val date=LocalDate.of(2028,4,1)
    private val profile=CoreProfile(92.0,84.0,date.plusDays(200),43,175,true,1,0,setOf(PantryItem.EGG))
    private fun month(food:String="[]", kitchen:Map<String,String> = emptyMap(), p:CoreProfile=profile)=
        combinedMonth(date,null,mapOf("profile.${date.minusDays(7)}" to p.encode(),"foods" to food),
            emptyMap<String,String>(),kitchen,null,count=31)

    @Test fun oldWhitespaceDateKeepsAllDaysAndTodaysBalance(){
        val raw="""[{"day":"2025-01-03 ","kcal":500},{"day":" $date ","meal":"Snídaně","kcal":350}]"""
        val rows=month(raw)
        assertEquals(31,rows.size)
        assertEquals(350,rows.first().recordedKcal)
        assertFalse(MealSlot.BREAKFAST in rows.first().meals)
        assertEquals(123,rows.sumOf { it.meals.size })
        assertTrue(rows.all { r -> r.meals.values.none { PantryItem.EGG in it.perPlate } &&
            r.meals.values.sumOf { it.kcal }+r.recordedKcal!!<=requireNotNull(r.goal?.kcal) })
    }

    @Test fun unknownDatesOrAllergensStopSuggestionsWithReason(){
        val invalid=month("""[{"kcal":100}]""")
        assertTrue(invalid.all { it.meals.isEmpty() && "Stravě" in it.summary() })
        val restricted=month(p=profile.copy(customRestrictions="neznámý alergen"))
        assertTrue(restricted.all { it.meals.isEmpty() && "neznámý alergen" in it.summary() })
    }

    @Test fun damagedPortionOnlyAffectsOneDay(){
        val key=MealSlot.LUNCH.key(date.plusDays(20))
        val kitchen=mapOf(key to "broken")
        val rows=month(kitchen=kitchen)
        assertEquals(30,rows.count { it.meals.size==4 })
        assertTrue(rows[20].meals.isEmpty() && "nečitelná" in rows[20].menu())
        assertEquals("broken",kitchen[key])
    }
}
