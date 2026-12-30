package cz.parma.fit

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class RestrictionCatalogTest {
    private val today=LocalDate.of(2028,3,1)
    private val person=CoreProfile(92.0,84.0,today.plusDays(200),43,175,true,1,60,emptySet(),
        enabledExtras=extraFoods,foodRules=FoodRules("marhule, sezam, pineapple","laktóza","hummus"))
    private val settings=mapOf("profile.${today.minusDays(4)}" to person.encode(),
        "shifts" to JSONObject().apply { for(i in -1L..31L) put(today.plusDays(i).toString(),
            listOf("V","V","R","SD","V","N","V")[Math.floorMod(i,7L).toInt()]) }.toString())
    @Test fun wholeAliasesAndDerivativesOnly(){
        for(alias in listOf("ANANAS","ananasu","sUŠENÝ ANANAS","ananasová šťáva","bromelain",
            "meruňka","MERUNKY","meruněk","merunkami","marhuľa","apricot","meruňkový džem","meruňková jádra"))
            assertTrue(alias,restrictions(alias).unknown.isEmpty())
        assertTrue(restrictions("ananas a neurčená přísada").unknown.isNotEmpty())
        assertTrue(restrictions("humus").unknown.isNotEmpty())
        for(alias in listOf("humus","hummus","HUMMUSEM")){
            val p=person.copy(foodRules=FoodRules(avoid=alias))
            assertTrue(p.medical.unknown.isEmpty())
            assertFalse(PantryItem.CHICKPEAS in p.blocked)
            assertFalse(PantryItem.LENTILS in p.blocked)
            assertTrue(Dinner.CARROT_DIP in p.avoidedDishes)
            assertTrue(Dinner.CHICKPEA_DIP in p.avoidedDishes)
            assertFalse(Dinner.SALAD in p.avoidedDishes)
        }
    }

    @Test fun fullMonthPreservesSavedRulesPortionsAndShopping(){
        val saved=mapOf(MealSlot.SNACK.key(today) to DinnerBatch(Dinner.CARROT_DIP).encode())
        val month=combinedMonth(today,null,settings,emptyMap<String,String>(),saved,null,count=31)
        assertEquals(31,month.size)
        val week=WeekPlan(today,saved,withSnack=true,horizon=31,hasProfile=true,
            avoidDishes={person.avoidedDishes},excluded={person.blocked})
        week.length=31
        val totals=mutableMapOf<PantryItem,Int>()
        val report=StringBuilder()
        for(row in month){
            val date=row.training.day
            assertEquals(person.foodRules,profileOn(date,settings)!!.foodRules)
            assertEquals(row.summary(),4,row.meals.size)
            assertTrue(row.meals.values.sumOf { it.kcal }<=requireNotNull(row.goal?.kcal))
            assertTrue(row.menu().contains("stopy"))
            for((slot,meal) in row.meals){
                assertTrue(meal.dish.method.isNotBlank())
                assertTrue(meal.dish !in person.avoidedDishes)
                assertTrue(meal.perPlate.keys.none { it in setOf(PantryItem.YOGURT,PantryItem.COTTAGE,PantryItem.RYE) })
                assertTrue(week.permits(date,meal))
                week[date][slot]=meal
                meal.perPlate.forEach { (k,g) ->
                    assertTrue(g>0)
                    totals[k]=(totals[k] ?: 0)+g*meal.portions
                }
                assertTrue(week.replacementOptions(date,slot,row.goal).all { week.permits(date,it.first) })
            }
            report.appendLine(row.summary()).appendLine(row.detail()).appendLine("===DAY===")
        }
        assertEquals(totals,week.missing())
        assertEquals(DinnerBatch(Dinner.CARROT_DIP).encode(),saved.values.single())
        java.io.File("build/reports/Meal98.txt").apply {
            parentFile.mkdirs()
            writeText(report.toString()+totals.entries.joinToString("\n") { "${it.key.label} • ${it.value} g" })
        }
    }

    @Test fun twoLightDaysDoNotRequireStoppingButRecoveryAndRealWorkMatter(){
        val small=settings+("profile.$today" to person.copy(capacity=18).encode())
        val easy=mixedPlan("Lehce",CoachMode.WALK,Mix(14,4,0),true,"")
        val plan=trainingWeek(today,easy,small)
        assertTrue(plan[2].plan.steps.isNotEmpty())
        assertTrue(trainingWeek(today,easy,small,observed=mapOf(today to 90L))[1].plan.activeRecovery)
        val low=small+("coachLowEnergyDay" to today.toString())
        assertTrue(trainingWeek(today,easy,low)[1].plan.activeRecovery)
        assertTrue(trainingWeek(today,easy,low,history=CoachHistory(emptyMap(),mapOf(today to 310L)))[1].plan.steps.isEmpty())
        assertSame(easy,trainingWeek(today,easy,low).first().plan)
    }
}
