package cz.parma.fit

import android.app.AlertDialog
import android.widget.*
import java.time.LocalDate
import kotlin.math.roundToInt

internal val DinnerBatch.kilojoules get()=(kcal*4.184).roundToInt()

// Cooked and peeled ingredients already specify the weighed state in the catalog.
private val PantryItem.weighedLabel get() = when (this) {
    PantryItem.TOMATO, PantryItem.CUCUMBER, PantryItem.BANANA, PantryItem.APPLE -> "$label (za syrova)"
    PantryItem.OATS, PantryItem.SEEDS -> "$label (v suchém stavu)"
    else -> label
}

internal fun DinnerBatch.recipeText()=buildString {
    val grams = perPlate.values.sum()
    appendLine("Na porci ≈ $kcal kcal • $kilojoules kJ")
    appendLine("Bílkoviny $protein g • tuky $fat g • sacharidy $carbs g")
    appendLine(fiberTenths?.let { "Vláknina ≈ ${it/10},${it%10} g" } ?: "Vláknina • chybí údaje")
    appendLine()
    if (portions == 1) appendLine("1 porce • $grams g surovin")
    else {
        appendLine("Celá dávka • $portions × $grams g = ${grams * portions} g surovin")
        appendLine("Na 1 porci / na celou dávku")
    }
    for ((food,g) in perPlate) {
        append("${food.weighedLabel} • $g g")
        if (portions > 1) append(" / ${g * portions} g")
        appendLine()
    }
    appendLine("Suroviny važ v uvedeném stavu před sestavením jídla. Součet nezahrnuje přidanou vodu.")
    if (portions > 1) appendLine("Množství vody v postupu platí pro jednu porci.")
    val method=dish.method
    appendLine()
    appendLine(method.substringBefore(". ")+".")
    method.substringAfter(". ",method).split(Regex("(?<=[.!?]) +")).forEachIndexed { i,text ->
        appendLine("${i+1}. $text")
    }
    appendLine()
    appendLine(labelCheck)
    appendLine(dish.inspiration)
}

internal fun MainActivity.mealList(row:PlanDate, current:()->Boolean, close:()->Unit):ScrollView {
    val context=this
    val body=LinearLayout(context).apply {
        orientation=LinearLayout.VERTICAL
        val pad=(18*resources.displayMetrics.density).roundToInt()
        setPadding(pad,pad/2,pad,pad)
    }
    fun note(s:String){ body.addView(TextView(context).apply { text=s; textSize=16f }) }
    note(row.menuHeader())
    for((slot,meal) in row.meals){
        val prep=row.prep?.takeIf { slot==MealSlot.LUNCH }
        if(prep!=null) note(prep.label(row.training.day))
        body.addView(Button(context).apply {
            isAllCaps=false
            text="${row.times[slot]} ${slot.label} • ${meal.dish.label} ≈ ${meal.kcal} kcal • ${meal.kilojoules} kJ ›"
            setOnClickListener {
                if(!current()){
                    Toast.makeText(context,"Plán se změnil. Otevři jej znovu.",Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val shopping=if(prep!=null && prep.first!=row.training.day) "Obě porce jsou ve společném nákupu." else (if(prep!=null) row.prepShortage else row.shortages[slot])?.let { missing ->
                    if(missing.isEmpty()) "Zapsané zásoby na dávku stačí."
                    else "Na celou dávku po dřívějších jídlech chybí\n"+
                        missing.entries.joinToString("\n") { (food,g) -> "${food.weighedLabel} • $g g" }
                }.orEmpty()
                val dialog=AlertDialog.Builder(context).setTitle(meal.dish.label)
                    .setMessage((prep?.detail(row.training.day) ?: meal.recipeText())+"\n"+shopping).setNegativeButton("Zpět",null)
                if(row.training.day in LocalDate.now()..LocalDate.now().plusDays(30))
                    dialog.setPositiveButton("Vyměnit jídlo"){_,_->
                        if(current()){
                            close()
                            openMeals(month=true,swap=MealSelection(row.training.day,slot,meal))
                        } else Toast.makeText(context,"Otevři aktuální plán.",Toast.LENGTH_LONG).show()
                    }
                dialog.setNeutralButton("Hodnotit"){_,_-> context.rateMeal(meal.dish) }
                dialog.show()
            }
        })
        note("${meal.perPlate.values.sum()} g • B ${meal.protein} g • S ${meal.carbs} g • T ${meal.fat} g")
    }
    note(row.menuFooter())
    return ScrollView(this).apply { addView(body) }
}

internal data class MealSelection(val date:LocalDate,val slot:MealSlot,val batch:DinnerBatch)
