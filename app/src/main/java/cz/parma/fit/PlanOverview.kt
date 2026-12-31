package cz.parma.fit

import android.app.AlertDialog
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class PlanDate(val training:TrainingDay, val goal:DailyGoal?, val meals:Map<MealSlot,DinnerBatch>,
    val times:Map<MealSlot,java.time.LocalTime>, val budgetReason:String, val afterNight:Boolean, val restrictionNote:String,val recordedKcal:Int?, val mealProblem:String="Ověř jídelníček v profilu.", val snack:DinnerBatch?=null,
    val shortages:Map<MealSlot,Map<PantryItem,Int>> = emptyMap(), val prep:LunchPrep?=null, val prepShortage:Map<PantryItem,Int>?=null, val nutrition:EnergyPlan?=null, val learning:String="") {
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
        val menu=meals.entries.joinToString("\n") { (slot,portion) ->
            "${times[slot] ?: slot.label}  ${portion.dish.label}"
        }
        return "${training.day.format(fmt)}  •  $label  •  $kcal\n${plan.title}\n"+
            menu.ifEmpty { mealProblem }
    }

    val recovery get()=when {
        afterNight && training.plan.activeRecovery -> "Po ověřeném spánku jen uvolnění. Při ospalosti odpočívej."
        afterNight -> "Po návratu z noční dej přednost spánku. Odlož další zátěž."
        training.shift in setOf("N","N2") -> "Před noční si vyhraď čas na odpočinek. Po směně naplánuj spánek."
        training.plan.activeRecovery -> "Dnes jen uvolnění. Při únavě odpočívej."
        training.plan.steps.isEmpty() -> "Volný čas ponech na regeneraci. Nedoháněj vynechanou zátěž."
        training.plan.totalSeconds>=3000 -> "Po sestavě doplň tekutiny. Další těžký trénink dnes vynech."
        else -> "Po cvičení zkontroluj únavu a koleno. Při bolesti nepokračuj."
    }

    fun menuHeader()=buildString {
        appendLine(goal?.kcal?.let { "Denní cíl $it kcal" } ?: "Bez rozpočtu")
        appendLine(budgetReason)
        goal?.kcal?.let { target ->
            if (recordedKcal==null) appendLine("Nelze ověřit denní příjem.")
            else if (recordedKcal>0) appendLine("Zapsáno $recordedKcal kcal • zbývá ${(target-recordedKcal).coerceAtLeast(0)} kcal")
        }
        if(restrictionNote.isNotEmpty()) appendLine(restrictionNote)
        if (training.plan.mealTrainingMinutes >= 20 && MealSlot.SNACK in meals)
            appendLine("Tréninkový den • větší díl příjmu připadá na svačinu. Výdej nepřičítám.")
        appendLine("Navržené časy • odhady na porci")
    }

    fun menu()=buildString {
        append(menuHeader())
        for((slot,batch) in meals) {
            appendLine("\n${times[slot] ?: ""} ${slot.label} • ${batch.dish.label} ≈ ${batch.kcal} kcal")
            appendLine(if(slot==MealSlot.LUNCH && prep!=null) prep.detail(training.day) else batch.recipeText())
        }
        append(menuFooter())
    }

    fun menuFooter()=buildString {
        if (meals.isNotEmpty()) appendLine("Návrhy celkem • B ${meals.values.sumOf { it.protein }} g • S ${meals.values.sumOf { it.carbs }} g • T ${meals.values.sumOf { it.fat }} g")
        if (meals.isNotEmpty() && nutrition!=null) {
            appendLine("Denní odhad cíle • bílkoviny ${nutrition.protein} g • sacharidy ${nutrition.carbs} g • tuky ${nutrition.fat} g")
            if (learning.isNotEmpty()) appendLine("Při výběru zohledňuji hodnocení • $learning")
            if (recordedKcal==0 && meals.size==MealSlot.entries.size) {
                fun diff(n:Int)=if(n>0) "+$n" else n.toString()
                val b=meals.values.sumOf { it.protein }-nutrition.protein
                val s=meals.values.sumOf { it.carbs }-nutrition.carbs
                val t=meals.values.sumOf { it.fat }-nutrition.fat
                appendLine("Proti cíli • B ${diff(b)} g • S ${diff(s)} g • T ${diff(t)} g. Porce vybírám z povolených receptů v mezích rozpočtu, bez násobení všech surovin.")
            }
            if (recordedKcal!=0 || meals.size!=MealSlot.entries.size)
                appendLine("Součet živin zahrnuje jen navržené porce. Zapsaná jídla do něj nepočítám.")
        }
        if(meals.isEmpty()) appendLine(mealProblem)
        else appendLine("\nDohromady ≈ ${meals.values.sumOf { it.kcal }} kcal. Návrhy nemusí vyčerpat celý rozpočet. Ověř složení na obalech.")
        snack?.let {
            appendLine("Volitelná svačina ze zbývajícího rozpočtu • zatím mimo košík • ${it.dish.label}")
            appendLine("Pokud ji přidáš, zbude ${requireNotNull(goal?.kcal)-requireNotNull(recordedKcal)-meals.values.sumOf { m->m.kcal }-it.kcal} kcal.")
            appendLine(it.recipeText())
        }
    }

    fun detail()=training.plan.summary+"\n\nRegenerace • "+recovery+"\n\n"+menu()
}

internal fun CoreProfile.optionalSnack(meals:Map<MealSlot,DinnerBatch>,target:Int?,logged:Int?):DinnerBatch? {
    if(target==null || logged==null || meals.isEmpty()) return null
    val space=target-logged-meals.values.sumOf { it.kcal }
    if(space<160) return null
    return listOf(Dinner.BANANA_COTTAGE,Dinner.BANANA_CUP,Dinner.EGG_TOMATO,Dinner.BERRY_DRINK,
        Dinner.APPLE_CUP,Dinner.COTTAGE_APPLE,Dinner.BANANA_DRINK,Dinner.LENTIL_CUP)
        .filter { dish -> meals.values.none { it.dish==dish } }.map { DinnerBatch(it) }
        .filter { it.allowedFor(blocked,avoidedDishes) && it.kcal in 1..space && it.perPlate.values.sum()<=300 }
        .maxByOrNull { it.protein*3 + it.kcal }
}

internal fun combinedMonth(day:LocalDate,current:GuidedPlan?,settings:Map<String,*>,guided:Map<String,*>,
    kitchen:Map<String,*>,recent:WorkoutMeal?,observed:Map<LocalDate,Long> = emptyMap(), offset:Int=0,count:Int=30,history:CoachHistory?=null,garmin:GarminBaseline?=null):List<PlanDate> {
    require(count in 30..31 && offset in 0..1830)
    val first=day.plusDays(offset.toLong())
    require(profileOn(day,settings)!=null)
    val shifts=checkedShifts(settings["shifts"])
    val intake=MealIntake.period((0L until count.toLong()).map(first::plusDays),settings["foods"])
    val sessions=trainingWeek(day,current,guided+settings,guided["done"]==day.toString(),days=count+offset,observed=observed,skip=offset,history=history,garmin=garmin)
    val stock=if(offset==0) kitchen else kitchen.filterKeys { key -> PantryItem.entries.none { it.name==key } }
    val issues=mutableMapOf<LocalDate,String>()
    val meals=monthMeals(first,settings,stock,if(offset==0) recent else null,intake,sessions.associate { it.day to it.plan.mealTrainingMinutes },count,issues)
    val preps=lunchPreps(meals.keys.toList()) { meals[it]?.get(MealSlot.LUNCH) }
    val pantry=PantryAllocation(PantryItem.entries.associateWith { stock[it.name] as? Int ?: 0 },stockExpiry(stock))
    val rows=sessions.map { training ->
        val date=training.day
        val person=profileOn(date,settings)
        val choices=meals[date].orEmpty().filterValues { it.allowedFor(person?.blocked,person?.avoidedDishes.orEmpty()) }
        val previous=shifts?.optString(date.minusDays(1).toString())
        val times=mealTimes(training.shift,previous)
        val ordered=choices.entries.sortedBy { times[it.key] }.associate { it.toPair() }
        val nutrition=energyPlan(date,settings)
        PlanDate(training,DailyGoal.on(date,settings),ordered,times,
            nutrition?.reason.orEmpty() + (if(offset==0) "" else " V dalším období už nepočítám s dnešními zásobami."),previous in setOf("N","N2"),
            profileOn(date,settings)?.foodNotice().orEmpty(),intake[date]?.kcal,
            if(ordered.isEmpty()) mealProblem(date,settings,intake[date],issues[date]) else "",
            person?.optionalSnack(choices,DailyGoal.on(date,settings)?.kcal,intake[date]?.kcal),
            ordered.mapValues { pantry.reserve(date,it.value) },preps[date],nutrition=nutrition, learning=opinionScores(settings[mealFeedbackKey],date).entries.take(3).joinToString(" • ") { (dish,mark)-> "${dish.label} (${mark.second}× ${mark.first.label})" })
    }
    val byDate=rows.associateBy { it.training.day }
    return rows.map { row ->
        val prep=row.prep
        if(prep==null || prep.first!=row.training.day) row else {
            val lunch=MealSlot.LUNCH
            val tomorrow=byDate.getValue(prep.first.plusDays(1))
            val joint=prep.portion.perPlate.keys.associateWith { item ->
                (row.shortages[lunch]?.get(item) ?: 0)+(tomorrow.shortages[lunch]?.get(item) ?: 0)
            }.filterValues { it>0 }
            row.copy(prepShortage=joint)
        }
    }
}

internal fun MainActivity.openMonth(plan:List<PlanDate>, next:(()->Unit)?=null, current:()->Boolean) {
    val items=plan.mapIndexed { i, row ->
        if (i % 7 != 0) row.summary() else {
            val block = plan.drop(i).take(7)
            "Výhled na ${block.size} dní\n" + weeklySummary(block.map { it.training.plan }) + "\n\n" + row.summary()
        }
    }.toTypedArray()
    val first=plan.first().training.day
    val builder=AlertDialog.Builder(this).setTitle(if(first==LocalDate.now()) "${plan.size} dní • plán podle směn"
        else "Výhled od ${first.format(weightCalendarDate)}")
        .setItems(items,null)
        .setNegativeButton("Zavřít",null)
    if(first==LocalDate.now()) builder.setNeutralButton("Jídla a nákup"){_,_-> if(current()) openMeals(month=true) }
    if(next!=null) builder.setPositiveButton("Další dny"){_,_-> if(current()) next() }
    val list=builder.show()
    list.listView.setOnItemClickListener { _,_,index,_ ->
        if(!current()) {
            list.dismiss()
            Toast.makeText(this,"Plán se změnil. Otevři aktuální přehled.",Toast.LENGTH_LONG).show()
        } else {
            val row=plan[index]
            fun showDay(food:Boolean){
                val date=row.training.day.format(DateTimeFormatter.ofPattern("d. M. yyyy"))
                lateinit var opened:AlertDialog
                opened=AlertDialog.Builder(this).setTitle(date+if(food) " • Jídla" else " • Pohyb")
                    .apply {
                        if(food) setView(mealList(row,current){opened.dismiss();list.dismiss()})
                        else setMessage(row.training.plan.summary+"\n\n"+row.recovery)
                    }
                    .setPositiveButton(if(food) "Pohyb" else "Jídla"){_,_->
                        if(current()) showDay(!food) else {
                            list.dismiss()
                            Toast.makeText(this,"Otevři aktuální plán.",Toast.LENGTH_LONG).show()
                        }
                    }.apply {
                        if(food && row.meals.isEmpty()) setNeutralButton("Upravit profil"){_,_->
                            list.dismiss()
                            configure()
                        }
                    }.setNegativeButton("Zpět",null).show()
            }
            showDay(false)
        }
    }
}

internal val GuidedPlan.mealTrainingMinutes get() = if (activeRecovery) 0 else totalSeconds/60
