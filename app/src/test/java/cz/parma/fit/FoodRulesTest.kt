package cz.parma.fit

import java.time.LocalDate
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*

class FoodRulesTest {
    private val start = LocalDate.of(2028,2,1)
    private val base = CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet())
    private val p = base.copy(enabledExtras=extraFoods,
        foodRules=FoodRules("mák, lískový ořech","laktóza","jablko","rýže, jablko"))
    private val settings = mapOf("profile.$start" to p.encode(),
        "shifts" to JSONObject().apply {
            repeat(30) { put(start.plusDays(it.toLong()).toString(),listOf("V","R","R","SD","V","N","V")[it%7]) }
        }.toString())

    @Test fun datedProfileRoundTrip(){
        for(v in listOf(base,base.copy(customRestrictions="vejce"),base.copy(enabledExtras=extraFoods),
            p.copy(customRestrictions="rajče",foodRules=p.foodRules.copy(prefer="a|b, \"c\"\nd")))){
            assertEquals(v,profileOn(start,mapOf("profile.$start" to v.encode())))
        }
        assertEquals(p,profileOn(start,settings))
        assertEquals(setOf(PantryItem.RICE),p.preferred)
        assertTrue(p.blocked.containsAll(listOf(PantryItem.YOGURT,PantryItem.COTTAGE,PantryItem.RYE,PantryItem.APPLE)))
        assertFalse(PantryItem.EGG in p.blocked)
        assertFalse(p.canReuseDiary)
        assertTrue(p.foodNotice().contains(labelCheck))
    }

    @Test fun unknownMedicalStopsMenuButTasteDoesNot(){
        val unknown=p.copy(foodRules=FoodRules(intolerances="neznámá složka"))
        assertTrue(unknown.foodNotice().contains("zastavené"))
        val week=WeekPlan(start,emptyMap<String,String>(),excluded={unknown.blocked})
        assertTrue(week.days.all { week.pending(it).isEmpty() })
        assertTrue(week.missing().isEmpty())
        assertEquals(base.blocked,base.copy(foodRules=FoodRules(avoid="neznámá složka")).blocked)
    }

    @Test fun savedMealAndReplacementsRespectRestrictions(){
        val key=MealSlot.LUNCH.key(start)
        val week=WeekPlan(start,mapOf(key to DinnerBatch(Dinner.EGG_SALAD).encode()),withSnack=true,
            excluded={p.blocked+PantryItem.EGG})
        assertTrue(key in week.blocked)
        assertFalse(week.missing().isEmpty())
        assertTrue(week.missing().keys.none { it in p.blocked || it==PantryItem.EGG })
        for(day in week.days) for(slot in MealSlot.entries){
            val candidates=week.options(slot,day)+listOfNotNull(week.nextDayBatch(day,slot))+
                week.replacementOptions(day,slot).map { it.first }
            assertTrue(candidates.all { it.allowedFor(p.blocked+PantryItem.EGG) })
        }
    }

    @Test fun syntheticMonthWithTrend(){
        val empty=emptyMap<String,String>()
        val trend=settings+("profileTrend.${start.plusDays(3)}" to "95.0|94.3")
        val before=combinedMonth(start,null,settings,empty,empty,null)
        val rows=combinedMonth(start,null,trend,empty,empty,null)
        assertEquals(30,rows.size)
        assertEquals(before.take(3).map { it.menu() },rows.take(3).map { it.menu() })
        assertNotEquals(before[3].goal?.kcal,rows[3].goal?.kcal)
        val changed=(3..9).first { before[it].meals != rows[it].meals }
        val report=java.io.File("build/reports/Vyziva87.md")
        report.parentFile?.mkdirs()
        report.writeText("# Modelový profil • 30 dní\n\n"+rows.joinToString("\n\n") {
            "## ${it.training.day} • ${it.training.shift}\n\n"+it.detail().replace("\n","  \n")
        }+"\n\n## Den ${rows[changed].training.day} před změnou trendu\n\n"+before[changed].menu())
        for(row in rows){
            assertEquals(row.training.day.toString(),4,row.meals.size)
            assertTrue(row.meals.values.sumOf { it.kcal } <= requireNotNull(row.goal?.kcal))
            for(b in row.meals.values){
                assertTrue(b.allowedFor(p.blocked))
                assertTrue(b.dish.method.contains(" min "))
                assertTrue(b.perPlate.values.all { it>0 })
            }
        }
        assertTrue(rows.flatMap { it.meals.values }.map { it.dish }.distinct().size>=12)
    }
}
