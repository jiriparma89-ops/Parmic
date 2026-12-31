package cz.parma.fit

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.io.File

class PhoneMonthTest {
    private val start=LocalDate.of(2026,5,1)
    private val visible=listOf("N","V","D","R","SD","V","R","D")
    private val shifts=JSONObject().apply {
        repeat(30){put(start.plusDays(it.toLong()).toString(),visible.getOrElse(it){"V"})}
    }
    private val profile=CoreProfile(95.0,85.0,start.plusDays(200),40,180,true,1,60,emptySet(),2200)
    private val today=GuidedPlan("Regenerační den • odpočinek",emptyList(),"Před noční dej přednost odpočinku.")
    private val empty=emptyMap<String,String>()
    private fun settings(p:CoreProfile)=mapOf("profile.$start" to p.encode(),"shifts" to shifts.toString())
    private fun month(s:Map<String,String>)=combinedMonth(start,today,s,empty,empty,null)

    @Test fun phoneDaysAcrossUpgradeAndExampleMonth(){
        val v1="1|95.0|85.0|2026-11-17|40|180|true|1|0||2200|LOSE|false"
        val migrated=month(settings(profile)+("profile.$start" to v1))
        assertEquals(2200,migrated[2].goal?.kcal)
        assertTrue(migrated[2].training.plan.title.contains("ověření výdrže"))
        val days=month(settings(profile))
        assertEquals(30,days.size)
        assertEquals(visible,days.take(8).map { it.training.shift })
        assertEquals(12,days.count { it.training.plan.totalSeconds==3600 })
        assertEquals(8,days.count { it.training.plan.activeRecovery })
        assertEquals(4,days[2].meals.size)
        for (row in days){
            assertEquals(4,row.meals.size)
            assertTrue(row.meals.values.sumOf { it.kcal }<=2200)
            assertTrue(row.meals.values.all { it.dish.label in row.summary() })
            assertTrue(row.recovery.isNotBlank())
        }
        val report=buildString {
            appendLine("# Parmic • 1. až 30. května 2026")
            appendLine("Modelový test aplikace. Syntetický rozpis. Zkušební profil 95 → 85 kg s potvrzenou výdrží 60 minut, bez alergií. Před startem rozhodují skutečná data.")
            appendLine("\n|Den|Směna|Pohyb|Jídla|")
            appendLine("|---|---|---|---|")
            for(row in days)appendLine("|${row.training.day}|${row.training.shift}|${row.training.plan.title}|${row.meals.values.joinToString { it.dish.label }}|")
            for(row in days){
                appendLine("\n## ${row.training.day} • ${row.training.shift}")
                appendLine(row.detail().replace("\n","  \n"))
            }
        }
        File("build/reports").mkdirs()
        File("build/reports/Month85.md").writeText(report)
        File("build/reports/Day85.md").writeText("# 3. 5. 2026 • testovací den s potvrzenou výdrží 60 min\n\n"+days[2].detail().replace("\n","  \n"))
    }

    @Test fun customRestrictionCoversReplacementCopyAndShopping() {
        for(term in listOf("laktóza, vejce","neznámý alergen | sója")){
            val p=profile.copy(customRestrictions=term)
            val s=settings(p)
            assertEquals(p,profileOn(start,s))
            val stock=mapOf(start.toString() to DinnerBatch(Dinner.EGG_ROLL).encode())
            val draft=WeekPlan(start,stock,withSnack=true,horizon=30,excluded={profileOn(it,s)?.blocked})
            draft.length=30
            assertTrue(start.toString() in draft.blocked)
            val result=draft.proposePeriod { DailyGoal.on(it,s) }
            assertTrue(result.missing.keys.none { it in p.blocked })
            for (day in draft.days) for(slot in MealSlot.entries){
                assertTrue(draft.options(slot,day).all { it.allowedFor(p.blocked) })
                assertNotEquals(false,draft.nextDayBatch(day,slot)?.allowedFor(p.blocked))
            }
            val food=month(s).flatMap { it.meals.values }
            if(term.startsWith("neznámý")) assertTrue(food.isEmpty() && result.missing.isEmpty())
            else assertTrue(food.isNotEmpty() && food.none { PantryItem.EGG in it.perPlate || PantryItem.YOGURT in it.perPlate })
        }
    }

    @Test fun periodSharesBudgetAndCarriesTrainingLoadAcrossPages(){
        val auto=profile.copy(manual=null)
        val urgent=auto.copy(deadline=start.plusDays(12))
        assertEquals(start.plusDays(154),urgent.alternativeDeadline(start))
        assertNull(auto.alternativeDeadline(start))
        assertTrue(auto.canReuseDiary)
        assertFalse(auto.copy(customRestrictions="vejce").canReuseDiary)
        assertTrue(PantryItem.EGG !in auto.blocked)
        val s=settings(auto)+("shifts" to JSONObject().apply {repeat(60){put(start.plusDays(it.toLong()).toString(),"V")}}.toString())
        val page=combinedMonth(start,today,s,empty,empty,null,offset=30)
        assertEquals(trainingWeek(start,today,s,days=60).drop(30),page.map { it.training })
        assertEquals(30,page.size)
        assertTrue(page.all { it.meals.isNotEmpty() && it.goal?.kcal==energyPlan(it.training.day,s)?.kcal })
        assertTrue(page.any { it.training.plan.activeRecovery })
        assertTrue(page.filter { it.training.plan.activeRecovery }.all { it.training.plan.mealTrainingMinutes==0 && "Tréninkový den" !in it.menu() })
    }

    @Test fun trendAndNewDeadlineLeavePreviousDatesAlone(){
        val s=settings(profile.copy(manual=null))
        val later=start.plusDays(3)
        val before=month(s)
        val changed=month(s+("profile.$later" to profile.copy(manual=null,deadline=start.plusDays(365)).encode()))
        val trend=month(s+("profileTrend.$later" to "95.0|93.0"))
        for(rows in listOf(changed,trend)){
            // Tomorrow's lunch can unlink the joint cooking instructions.
            // Every dated meal, portion, shortage and workout must stay unchanged.
            assertEquals(before.take(2),rows.take(2))
            assertEquals(before[2].copy(prep=null,prepShortage=null),rows[2].copy(prep=null,prepShortage=null))
            if(rows[2].prep?.first==later.minusDays(1)) {
                assertEquals(rows[2].meals[MealSlot.LUNCH],rows[3].meals[MealSlot.LUNCH])
                assertEquals(rows[2].prep,rows[3].prep)
            }
            assertNotEquals(before[3].goal,rows[3].goal)
            assertNotEquals(before[3].meals,rows[3].meals)
            assertSame(today,rows.first().training.plan)
        }
    }
}
