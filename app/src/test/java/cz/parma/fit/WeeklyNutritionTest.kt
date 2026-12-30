package cz.parma.fit
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*
class WeeklyNutritionTest {
    private val start = LocalDate.of(2027,1,4)
    private val dates = (0L..6L).map(start::plusDays)
    private val codes = listOf("R","R2","V","SD","N","N2","V")
    private val shifts = dates.zip(codes).toMap()
    private val profile = CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet(),
        customRestrictions="alergie na vejce",favorites=setOf(PantryItem.RICE,PantryItem.EGG),
        dislikes=setOf(PantryItem.BANANA),enabledExtras=extraFoods)
    private val settings = mapOf("profile.$start" to profile.encode(),
        "shifts" to JSONObject().apply { shifts.forEach { (day,code) -> put(day.toString(),code) } }.toString())
    private val kitchen = mapOf("RICE" to 450,"CHICKEN" to 300,"TOMATO" to 350,
        "OATS" to 200,"expires.CHICKEN" to dates[1].toString())
    private val training = mapOf(dates[2] to 45,dates[3] to 25)
    private val trend = settings + ("profileTrend.${dates[3]}" to "95.0|94.3")

    @Test fun weeklyReport() {
        assertEquals(profile,profileOn(start,settings))
        val menu = monthMeals(start,trend,kitchen,training=training)
        val before = monthMeals(start,settings,kitchen,training=training)
        val rest = monthMeals(start,trend,kitchen)
        for (day in dates.take(3)) assertEquals(before[day],menu[day])
        // Do not force a new recipe on the first day for a small correction.
        assertNotEquals(energyPlan(dates[3],settings)?.kcal,energyPlan(dates[3],trend)?.kcal)
        assertTrue(dates.drop(3).any { before[it]!=menu[it] })
        assertNotEquals(rest[dates[2]],menu[dates[2]])
        val week = menu.filterKeys { it in dates }.mapValues { it.value.values.toList() }
        val stock = PantryItem.entries.associateWith { kitchen[it.name] as? Int ?: 0 }
        val missing = datedShopping(week,stock,stockExpiry(kitchen))
        assertTrue(week.values.flatten().map { it.dish }.distinct().size >= 12)
        assertEquals(menu.getValue(start)[MealSlot.LUNCH]?.dish,menu.getValue(dates[1])[MealSlot.LUNCH]?.dish)
        assertTrue(missing.keys.none { it in profile.blocked })
        for (day in dates) {
            val meals = menu.getValue(day)
            val target = energyPlan(day,trend)!!
            val times = mealTimes(shifts[day],shifts[day.minusDays(1)])
            assertEquals(4,meals.size)
            assertTrue(meals.values.all { it.allowedFor(profile.blocked) })
            assertTrue(meals.values.sumOf { it.kcal } <= target.kcal)
            println("## $day • ${shifts[day]} • ${training[day]?.let { "trénink $it min" } ?: "odpočinek"}")
            println("\n| Čas a jídlo | Suroviny v gramech | kcal | B | S | T |\n|---|---|---:|---:|---:|---:|")
            for ((slot,b) in meals.entries.sortedBy { times[it.key] }) {
                assertTrue(b.perPlate.values.sum() <= when (slot) {
                    MealSlot.BREAKFAST -> 460
                    MealSlot.SNACK -> 350
                    else -> 580
                })
                val parts = b.perPlate.entries.joinToString { "${it.key.label} ${it.value}" }
                println("| ${times[slot]} ${slot.label} • ${b.dish.label} | $parts | ${b.kcal} | ${b.protein} | ${b.carbs} | ${b.fat} |")
            }
            val p = meals.values
            println("| **Součet** | | ${p.sumOf { it.kcal }} | ${p.sumOf { it.protein }} | ${p.sumOf { it.carbs }} | ${p.sumOf { it.fat }} |")
            println("| Profil | | ${target.kcal} | ${target.protein} | ${target.carbs} | ${target.fat} |\n")
        }
        println("## Dokoupit na týden\n")
        missing.forEach { (item,g) -> println("- ${item.label} $g g") }
        println("\n## Porovnání stejného data\n")
        for ((day,old) in listOf(dates[2] to rest,dates[3] to before)) {
            for (version in listOf(old,menu)) {
                val meals = version.getValue(day)
                println("- $day • ${if (version === menu) "po" else "před"} • ${meals.values.sumOf { it.kcal }} kcal • " +
                    meals.values.joinToString { "${it.dish.label} ${it.perPlate.values.sum()} g (${it.kcal} kcal)" })
            }
        }
    }
}
