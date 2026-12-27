package cz.parma.fit

import android.app.AlertDialog
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class PlanDate(val training:TrainingDay, val goal:DailyGoal?, val meals:Map<MealSlot,DinnerBatch>,
    val recordedKcal:Int? = null, val automatic:Boolean = false) {
    fun summary():String {
        val plan=training.plan
        val kcal=goal?.kcal?.let { "$it kcal" } ?: "bez rozpočtu"
        val fmt=DateTimeFormatter.ofPattern("EEE d. M.",Locale.forLanguageTag("cs-CZ"))
        val label=when(training.shift){
            "R","R2"->"ranní"
            "SD"->"do 14 h"
            "N","N2"->"noční"
            "V"->"volno"
            "D"->"dovolená"
            else->"směna neurčena"
        }
        return "${training.day.format(fmt)}  •  $label  •  $kcal\n${plan.title}\n${meals.size} návrhů jídel"
    }
    fun detail()=buildString {
        val plan=training.plan
        appendLine(plan.summary)
        appendLine()
        goal?.kcal?.let { target ->
            val source = if (automatic) "Výpočet z profilu" else "Ruční cíl"
            appendLine("$source • $target kcal")
            if (recordedKcal == null) appendLine("Příjem nelze ověřit.")
            else appendLine("Zapsáno $recordedKcal kcal • před návrhy zbývá ${(target-recordedKcal).coerceAtLeast(0)} kcal")
        }
        appendLine("Jídla na zbývající část dne • odhady na porci")
        for((slot,batch) in meals) {
            appendLine("\n${slot.label} • ${batch.dish.label} ≈ ${batch.kcal} kcal")
            appendLine(batch.perPlate.entries.joinToString { (item,g) -> "${item.label} $g g" })
            appendLine("B ${batch.protein} g • S ${batch.carbs} g • T ${batch.fat} g")
            appendLine(batch.dish.method)
        }
        if(meals.isEmpty()) appendLine("Bez návrhu. Ověř zapsaná jídla, zbývající rozpočet a omezení.")
        else appendLine("\nDohromady ≈ ${meals.values.sumOf { it.kcal }} kcal. Návrhy nemusí vyčerpat celý rozpočet. Ověř složení na obalech.")
    }
}

internal fun combinedMonth(day:LocalDate,current:GuidedPlan?,settings:Map<String,*>,guided:Map<String,*>,
    kitchen:Map<String,*>,recent:WorkoutMeal?):List<PlanDate> {
    require(profileOn(day,settings)!=null)
    val intake = MealIntake.period((0L..29L).map(day::plusDays),settings["foods"])
    val meals=monthMeals(day,settings,kitchen,recent,intake)
    return trainingWeek(day,current,guided+settings,guided["done"]==day.toString(),days=30).map { training ->
        val date=training.day
        val profile = profileOn(date,settings)
        val allowed=profile?.excluded
        val choices=meals[date].orEmpty().filterValues { it.allowedFor(allowed) }
        PlanDate(training,DailyGoal.on(date,settings),choices,intake[date]?.kcal,profile != null && profile.manual == null)
    }
}

internal fun MainActivity.openMonth(plan:List<PlanDate>,current:()->Boolean) {
    val items=plan.map { it.summary() }.toTypedArray()
    val list=AlertDialog.Builder(this).setTitle("30 dní • průběžný plán")
        .setItems(items,null).setNegativeButton("Zavřít",null).show()
    list.listView.setOnItemClickListener { _,_,index,_ ->
        if(!current()) {
            list.dismiss()
            Toast.makeText(this,"Plán se změnil. Otevři aktuální přehled.",Toast.LENGTH_LONG).show()
        } else {
            val row=plan[index]
            AlertDialog.Builder(this).setTitle(row.training.day.format(DateTimeFormatter.ofPattern("d. M. yyyy")))
                .setMessage(row.detail()).setPositiveButton("Zpět",null).show()
        }
    }
}
