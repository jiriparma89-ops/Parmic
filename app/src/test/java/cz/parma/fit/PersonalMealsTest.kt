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

    @Test fun changedRestrictionsBlockAllSavedVariantsUntilReviewed() {
        val json = org.json.JSONObject().put("shared","\n").put("confirmed",true)
            .put("times","07:00,12:00,18:00").put("quick",false).put("econ",false)
            .put("milk",true).put("gluten",false).put("legumes",false).put("egg",false)
        for (item in PantryItem.entries) {
            json.put(item.name,true).put("fav$item",false).put("until$item","")
        }
        val kitchen = mapOf(PROFILE to json.toString(),"recipe.SALAD" to DinnerBatch(Dinner.SALAD).encode())
        val safe = confirmedKitchen(goals,kitchen)!!
        assertFalse(PantryItem.YOGURT in safe.verified)
        assertTrue(safe.recipes.isEmpty())
        assertNull(confirmedKitchen(goals + ("profileV1" to """{"diet":"alergie"}"""),kitchen))
        assertNull(confirmedKitchen(goals,emptyMap<String,String>()))
        val days = monthPlan(start,goals,kitchen,null,false)
        assertEquals(30,days.size)
        assertTrue(days.all { it.meals.size == 3 && it.meals.none { text -> text.contains("jogurt",true) } })
    }

    @Test fun favoriteScalesOnlyNewPortions() {
        val original = DinnerBatch(Dinner.BOWL,1,Dinner.BOWL.grams + (PantryItem.RICE to 80))
        val saved = original.encode()
        val menu = personalMenu(start,goals,profile.copy(recipes = mapOf(Dinner.BOWL to original)),
            emptyMap(),shifts,mapOf((start to MealSlot.LUNCH) to Dinner.BOWL))
        val plate = menu.plates.single { it.at == start.atTime(15,0) }.batch
        assertEquals(Dinner.BOWL,plate.dish)
        assertTrue(plate.perPlate.getValue(PantryItem.RICE) < plate.perPlate.getValue(PantryItem.CHICKPEAS))
        assertEquals(saved,original.encode())
    }

    @Test fun shiftTrainingAndConsumption() {
        val stock = mapOf(PantryItem.RICE to 20, PantryItem.TOMATO to 500)
        val used = stockUse(DinnerBatch(Dinner.BOWL),stock)
        assertEquals(20,used[PantryItem.RICE])
        assertEquals(100,used[PantryItem.TOMATO])
        assertEquals(500,stock[PantryItem.TOMATO])
        val menu = personalMenu(start,goals,profile,stock,mapOf(start to "R"),
            workouts = mapOf(start to LocalTime.of(19,45)))
        assertTrue(menu.plates.any { it.at == start.atTime(20,0) && it.slot == MealSlot.DINNER })
    }
}
