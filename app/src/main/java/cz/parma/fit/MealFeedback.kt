package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.widget.Toast
import java.time.LocalDate

internal enum class MealReason(val label:String) {
    LIKE("Chutná mi"), TASTE("Nechutná mi"), TIME("Příprava je dlouhá"), COST("Drahé"),
    STOCK("Nemám suroviny"), LARGE("Porce je velká"), HUNGER("Po jídle mám hlad")
}

// One explicit opinion per recipe and actual calendar day. A suggestion or an
// unconfirmed swap is not evidence that the person ate or disliked anything.
internal const val mealFeedbackKey="mealOpinions.v1"
internal data class Opinion(val date:LocalDate,val dish:Dinner,val reason:MealReason)

internal fun opinions(raw:Any?):List<Opinion> = (raw as? String).orEmpty().lineSequence().mapNotNull {
    val p=it.split('|')
    if(p.size!=3) null else runCatching {
        Opinion(LocalDate.parse(p[0]),Dinner.valueOf(p[1]),MealReason.valueOf(p[2]))
    }.getOrNull()
}.distinctBy { it.date to it.dish }.toList()

internal fun recordOpinion(raw:Any?, entry:Opinion):String {
    val prefix="${entry.date}|${entry.dish.name}|"
    return (listOf(prefix+entry.reason.name)+(raw as? String).orEmpty().lines()
        .filter { it.isNotBlank() && !it.startsWith(prefix) }).take(256).joinToString("\n")
}

internal fun opinionScores(raw:Any?,date:LocalDate):Map<Dinner,Pair<MealReason,Int>> =
    opinions(raw).filter { !it.date.isAfter(date) && it.date>=date.minusDays(55) }
        .groupBy { it.dish }.mapNotNull { (dish,events) ->
            val recent=events.sortedByDescending { it.date }
            val reason=recent.first().reason
            val count=recent.takeWhile { it.reason==reason }.size
            if (count<2 || (reason==MealReason.STOCK && recent.first().date<date.minusDays(6))) null
            else dish to (reason to count)
        }.toMap()

// A diary match supports an existing preference. Never copy a diary ingredient,
// substitute a diary portion, or infer an allergy/like from eating alone.
private val portionLabels by lazy {
    Dinner.entries.groupBy { it.label+" (1 porce, odhad)" }
        .mapNotNull { (name,list)->list.singleOrNull()?.let { name to it } }.toMap()
}

internal fun loggedRecipes(raw:Any?,asOf:LocalDate):Map<Dinner,Set<LocalDate>> {
    val diary=runCatching { org.json.JSONArray(raw as String) }.getOrNull() ?: return emptyMap()
    val dates=mutableMapOf<Dinner,MutableSet<LocalDate>>()
    for(i in 0 until diary.length()) {
        val row=diary.optJSONObject(i) ?: continue
        val dish=portionLabels[row.optString("name")] ?: continue
        val day=runCatching { LocalDate.parse(row.optString("day")) }.getOrNull() ?: continue
        if(day>asOf || day<asOf.minusDays(55) || row.optString("photo").isNotBlank() ||
            row.has("portionGrams") || (mealNumber(row.optString("kcal")) ?: 0.0)<=0 ||
            MealSlot.entries.none { it.label==row.optString("meal") }) continue
        dates.getOrPut(dish) { mutableSetOf() }.add(day)
    }
    return dates
}

// Two consecutive portions can be one cooking decision. Require a later
// return to the recipe and a current repeated positive opinion.
internal fun repeatedUse(days:Set<LocalDate>?,date:LocalDate):Int {
    val recent=days?.filter { it<=date && it>=date.minusDays(55) }.orEmpty()
    return if(recent.size>=3 && recent.minOrNull()!!.plusDays(7)<=recent.maxOrNull()!!) recent.size else 0
}

internal fun Pair<MealReason,Int>.mealBonus(batch:DinnerBatch,missing:Boolean,reuse:Int=0):Int = when(first) {
    // Grow only with consecutive explicit taste ratings, with a ceiling
    // so old favourites cannot crowd out rotation indefinitely.
    MealReason.LIKE -> 95 + (second.coerceIn(2,5)-2)*25 + reuse.coerceIn(0,5)*8
    MealReason.STOCK -> if(missing) -170 else 0
    MealReason.TIME -> -minOf(420,batch.dish.prepMinutes*15)
    MealReason.LARGE -> -(batch.perPlate.values.sum()-250).coerceIn(0,320)
    MealReason.HUNGER -> -(500-batch.kcal).coerceIn(0,200)
    MealReason.COST -> -240
    MealReason.TASTE -> -600 - (second.coerceIn(2,5)-2)*60
}

internal fun Activity.rateMeal(dish:Dinner) {
    val prefs=diaryPrefs("parma_fit",Activity.MODE_PRIVATE)
    val today=LocalDate.now()
    val choices=MealReason.entries.map { it.label }+"Zapomenout hodnocení tohoto jídla"
    AlertDialog.Builder(this).setTitle("Hodnocení pro další návrhy\n"+dish.label)
        .setItems(choices.toTypedArray()) { _,i ->
            val raw=prefs.all[mealFeedbackKey]
            val reason=MealReason.entries.getOrNull(i)
            val updated=if(reason==null) (raw as? String).orEmpty().lines().filterNot {
                it.split('|').getOrNull(1)==dish.name
            }.joinToString("\n") else recordOpinion(raw,Opinion(today,dish,reason))
            prefs.edit().putString(mealFeedbackKey,updated).apply()
            Toast.makeText(this,if(reason==null) "Hodnocení odstraněno." else
                "Uloženo pro dnešek. Po dvou stejných hodnoceních v různých dnech se upraví další návrhy.",Toast.LENGTH_LONG).show()
        }.setNegativeButton("Zrušit",null).show()
}

internal fun Activity.reviewMeals() {
    val prefs=diaryPrefs("parma_fit",Activity.MODE_PRIVATE)
    val raw=prefs.all[mealFeedbackKey]
    val rows=opinions(raw)
    val scores=opinionScores(raw,LocalDate.now())
    val logged=loggedRecipes(prefs.all["foods"],LocalDate.now())
    val labels=rows.map { entry ->
        val mark=scores[entry.dish]
        val effect=when {
            mark==null || mark.first!=entry.reason -> ""
            entry.reason==MealReason.LIKE -> {
                val count=repeatedUse(logged[entry.dish],LocalDate.now())
                " • ${mark.second}× za sebou, upřednostním"+if(count>0) " • navíc zapsáno ve $count dnech za 56 dní" else ""
            }
            entry.reason==MealReason.TASTE -> " • ${mark.second}× za sebou, nabídnu méně často"
            else -> ""
        }
        "${entry.date} • ${entry.dish.label}\n${entry.reason.label}$effect"
    }
    AlertDialog.Builder(this).setTitle("Moje hodnocení • klepnutím odstranit")
        .setItems(labels.toTypedArray()) { _,i ->
            val entry=rows[i]
            prefs.edit().putString(mealFeedbackKey,(raw as String).lines().filterNot {
                it.startsWith("${entry.date}|${entry.dish.name}|")
            }.joinToString("\n")).apply()
            reviewMeals()
        }.setNegativeButton("Zavřít",null).setNeutralButton("Resetovat") { _,_ ->
            AlertDialog.Builder(this).setMessage("Smazat jen hodnocení jídel? Deník, omezení a zásoby zůstanou.")
                .setPositiveButton("Smazat hodnocení"){_,_-> prefs.edit().remove(mealFeedbackKey).apply() }
                .setNegativeButton("Zrušit",null).show()
        }.show()
}
