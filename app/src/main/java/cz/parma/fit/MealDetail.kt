package cz.parma.fit

import android.app.AlertDialog
import android.widget.*
import java.time.LocalDate
import kotlin.math.roundToInt

internal val DinnerBatch.kilojoules get()=(kcal*4.184).roundToInt()

internal fun DinnerBatch.recipeText()=buildString {
    appendLine("Na porci ≈ $kcal kcal • $kilojoules kJ")
    appendLine("Bílkoviny $protein g • tuky $fat g • sacharidy $carbs g")
    appendLine()
    for((food,g) in perPlate) appendLine("${food.label} • $g g")
    if(portions>1) appendLine("Na $portions porcí vynásob každé množství číslem $portions.")
    val method=dish.method
    appendLine()
    appendLine(method.substringBefore(". ")+".")
    method.substringAfter(". ",method).split(Regex("(?<=[.!?]) +")).forEachIndexed { i,text ->
        appendLine("${i+1}. $text")
    }
    appendLine()
    append(labelCheck)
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
        body.addView(Button(context).apply {
            isAllCaps=false
            text="${row.times[slot]} ${slot.label} • ${meal.dish.label} ≈ ${meal.kcal} kcal • ${meal.kilojoules} kJ ›"
            setOnClickListener {
                if(!current()){
                    Toast.makeText(context,"Plán se změnil. Otevři jej znovu.",Toast.LENGTH_LONG).show()
                    return@setOnClickListener
                }
                val dialog=AlertDialog.Builder(context).setTitle(meal.dish.label)
                    .setMessage(meal.recipeText()).setNegativeButton("Zpět",null)
                if(row.training.day in LocalDate.now()..LocalDate.now().plusDays(30))
                    dialog.setPositiveButton("Vyměnit jídlo"){_,_->
                        if(current()){
                            close()
                            openMeals(month=true,swap=MealSelection(row.training.day,slot,meal))
                        } else Toast.makeText(context,"Otevři aktuální plán.",Toast.LENGTH_LONG).show()
                    }
                dialog.show()
            }
        })
        note("${meal.perPlate.values.sum()} g • B ${meal.protein} g • S ${meal.carbs} g • T ${meal.fat} g")
    }
    note(row.menuFooter())
    return ScrollView(this).apply { addView(body) }
}

internal data class MealSelection(val date:LocalDate,val slot:MealSlot,val batch:DinnerBatch)
