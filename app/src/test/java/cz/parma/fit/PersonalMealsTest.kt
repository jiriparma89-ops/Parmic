package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PersonalMealsTest {
    private val start = LocalDate.of(2026,12,28)
    private val next = start.plusDays(1)
    private val goals = mapOf(DailyGoal.PREFIX+start to "LOSE:1900")
    private val profile = KitchenProfile(PantryItem.entries.toSet(),emptySet(),
        listOf(7,12,16,19).map { LocalTime.of(it,0) },false,false,emptyMap())
    private val shifts = mapOf(start to "N",next to "N2",start.plusDays(3) to "SD")

    @Test fun month() {
        val menu = personalMenu(start,goals,profile,emptyMap(),shifts)
        assertEquals(120,menu.plates.size)
        assertEquals(30,menu.notes.size)
        assertEquals(120,menu.plates.map { it.at }.distinct().size)
        for ((day,plates) in menu.plates.groupBy { it.at.toLocalDate() }) {
            assertTrue(plates.sumOf { it.batch.kcal } <= 1900)
            if (day <= next) {
                println(menu.notes[day])
                plates.forEach { println(it.detail()) }
            }
        }
        assertEquals(start,menu.plates.single { it.at == next.atTime(2,0) }.shiftDay)
        assertEquals(menu.plates[1].batch.dish,menu.plates.first { it.at == next.atTime(15,0) }.batch.dish)
    }

    @Test fun forbiddenEvenWhenCopied() {
        val restricted = profile.copy(verified = profile.verified - PantryItem.YOGURT)
        val menu = personalMenu(start,goals,restricted,emptyMap(),shifts,
            mapOf((next to MealSlot.LUNCH) to Dinner.SALAD))
        assertTrue(menu.plates.isNotEmpty())
        assertFalse(menu.missing.containsKey(PantryItem.YOGURT))
        assertTrue(restricted.choices().none { PantryItem.YOGURT in it.grams })
        assertTrue(profile.copy(verified = emptySet()).choices().isEmpty())
    }

    @Test fun intakeAndChangedGoal() {
        val input = goals + mapOf(DailyGoal.PREFIX+next to "LOSE:1600",
            "foods" to """[{"day":"$start","meal":"Oběd","kcal":800}]""")
        val menu = personalMenu(start,input,profile,emptyMap(),shifts)
        val today = menu.plates.filter { it.at.toLocalDate() == start }
        assertEquals(3,today.size)
        assertTrue(today.none { it.slot == MealSlot.LUNCH })
        assertTrue(today.sumOf { it.batch.kcal } in 1..1100)
        assertTrue(menu.plates.filter { it.at.toLocalDate() == next }.sumOf { it.batch.kcal } in 1..1600)
    }

    @Test fun expirationAndSwap() {
        val stock = mapOf(PantryItem.RICE to 5000)
        val menu = personalMenu(start,goals,profile.copy(expires = mapOf(PantryItem.RICE to start)),stock,
            shifts,mapOf((start to MealSlot.LUNCH) to Dinner.BOWL))
        val used = menu.plates.filter { it.at.toLocalDate() == start }.sumOf { it.batch.perPlate[PantryItem.RICE] ?: 0 }
        assertTrue(used > 0)
        assertEquals(shoppingList(menu.plates.map { it.batch },mapOf(PantryItem.RICE to used)),menu.missing)
    }
}
