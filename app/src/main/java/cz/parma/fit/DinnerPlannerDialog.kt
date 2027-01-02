package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.widget.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val stockRange = 0..100000

internal fun pantryBalance(needed: Int, input: String): String {
    val grams = input.toIntOrNull()?.takeIf { it in stockRange }
        ?: return "Zadej celé gramy ${stockRange.first} až ${stockRange.last}"
    return when {
        needed == 0 -> "Mimo plán"
        grams >= needed -> "Zásoba stačí"
        else -> "Chybí ${needed - grams} g"
    }
}

// The shortage concerns all portions being prepared after reserving pantry
// stock for the other meals. Energy always refers to one serving.
internal fun DinnerBatch.swapAmounts(shortage: Int): String {
    val grams = perPlate.values.sum()
    val scope = if (portions == 1) "na tuto porci" else "na celou dávku ($portions × $grams g)"
    return "1 porce • $grams g ≈ $kcal kcal • " +
        if (shortage == 0) "zásoby stačí $scope" else "chybí $shortage g $scope"
}

// Keep the draft private to this operation until the result is ready.
// Cancelling closes the editor so its draft cannot be mutated during the search.
private fun <T> Activity.computeMenu(owner:AlertDialog?, work:()->T, display:(T)->Unit) {
    val progress=AlertDialog.Builder(this).setTitle("Počítám jídelníček")
        .setMessage("Porovnávám porce, zásoby a ceny balení. Uložený plán se nezmění.")
        .setCancelable(false)
        .setNegativeButton("Zrušit a zavřít návrh") { _,_-> owner?.dismiss() }.show()
    kotlin.concurrent.thread(name="Parmic-menu") {
        val result=try { Result.success(work()) } catch(e:Exception) { Result.failure(e) }
        runOnUiThread {
            if(!isDestroyed && !isFinishing && progress.isShowing) {
                progress.dismiss()
                if(owner==null || owner.isShowing) result.fold(display) {
                    Toast.makeText(this,"Výpočet se nezdařil. Uložená data zůstala zachována.",Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}

internal fun Activity.showDinnerPlanner(month:Boolean=false,swap:MealSelection?=null,training:Map<LocalDate,Int> = emptyMap(),onSave: () -> Unit = {}, activity: CoachActivity? = null, prefill: (MealSlot, DinnerBatch) -> Unit) {
    val prefs = diaryPrefs("dinnerPlanV1", Activity.MODE_PRIVATE)
    val today = LocalDate.now()
    val goals = diaryPrefs("parma_fit", Activity.MODE_PRIVATE).all.toMutableMap<String,Any?>()
    var priceDraft:Map<String,String>?=null
    val profile=profileOn(today,goals)
    if (profile == null) {
        Toast.makeText(this, "Nejdřív v osobním profilu potvrď alergie a potravinová omezení.", Toast.LENGTH_LONG).show()
        return
    }
    val restrictions=profile.medical
    if (restrictions.unknown.isNotEmpty() || profile.blocked.size==PantryItem.entries.size) {
        AlertDialog.Builder(this).setTitle("Návrhy pozastaveny").setMessage(profile.foodNotice()+" Uprav omezení v osobním profilu.").setPositiveButton("Zavřít",null).show()
        return
    }
    val dated = MealIntake.period((0L..30L).map(today::plusDays),goals["foods"])
    val intake = dated[today]
    val rawShifts = checkedShifts(goals["shifts"])
    val shifts = (-1L..30L).map { today.plusDays(it) }.associateWith {
        rawShifts?.optString(it.toString()).orEmpty()
    }
    val workout = workoutMeal(today, java.time.Instant.now(), java.time.ZoneId.systemDefault(), shifts[today],
        diaryPrefs("guided_session_v1", Activity.MODE_PRIVATE).all, activity, intake, goals["foods"])
    val plan = runCatching { WeekPlan(today, prefs.all, intake, shifts, withSnack = true, workout = workout,
        horizon=31, datedIntake=dated,hasProfile=true,avoidDishes={profileOn(it,goals)?.avoidedDishes.orEmpty()}, excluded={ profileOn(it,goals)?.blocked }) }.getOrNull() ?: run {
        Toast.makeText(this, "Plán nelze načíst. Uložená data zůstala zachována.", Toast.LENGTH_LONG).show()
        return
    }
    // Auto-fill the editable preview only. Until explicit save, even a conflicting
    // old plan remains intact in storage and can be reopened after a profile change.
    val length = if(month) 31 else plan.length
    plan.length = length
    val stock = plan.stock
    var day = swap?.date?.takeIf { it in plan.days } ?: today
    val fmt = DateTimeFormatter.ofPattern("d. M.")

    fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (18 * resources.displayMetrics.density).toInt()
        setPadding(pad,pad,pad,pad)
    }
    fun LinearLayout.note(value: String) = TextView(context).also { it.text = value; addView(it) }
    fun LinearLayout.action(value: String, click: () -> Unit) {
        addView(Button(context).apply { text = value; setOnClickListener { click() } })
    }
    fun quantities(index: MealSlot?, update: () -> Unit) {
        val batch = index?.let { plan[day][it] }
        val fields = column()
        fun number(label: String, initial: Int): EditText {
            fields.note(label)
            return EditText(this).also {
                it.inputType = InputType.TYPE_CLASS_NUMBER
                it.setText(initial.toString())
                it.setSelectAllOnFocus(true)
                fields.addView(it)
            }
        }
        val count = batch?.let { number("Počet porcí (1–12)", it.portions) }
        val dates = mutableMapOf<PantryItem,EditText>()
        val inputs = if (batch == null) {
            fields.note("Zadej, kolik máš doma. Volitelně doplň datum spotřeby. Po něm zásoba nepokryje nákup. Čerstvost ověř vždy před vařením.")
            plan.pantryTargets().mapValues { (item, needed) ->
                val input = number("${item.label} • na celý plán $needed g\nDoma (g)", stock.getValue(item))
                val balance = fields.note(pantryBalance(needed, input.text.toString()))
                dates[item] = EditText(this).apply {
                    hint = "Spotřebovat do • RRRR-MM-DD"
                    setSingleLine()
                    setText(plan.expires[item]?.toString().orEmpty())
                    fields.addView(this)
                }
                input.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        balance.text = pantryBalance(needed, s?.toString().orEmpty())
                    }
                })
                input
            }
        } else batch.perPlate.mapValues { (item,g) -> number(item.label + " (g)", g) }
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (batch == null) "Domácí zásoby" else "Množství na jednu porci")
            .setView(ScrollView(this).apply { addView(fields) })
            .setNegativeButton("Zrušit", null).setPositiveButton("Přepočítat", null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val portions = count?.text?.toString()?.toIntOrNull()
            if (count != null && (portions == null || portions !in 1..12)) {
                count.error = "Zadej 1 až 12 porcí"
                return@setOnClickListener
            }
            val range = if (batch == null) stockRange else 1..5000
            val values = inputs.mapValues { (_, field) ->
                val value = field.text.toString().toIntOrNull()
                if (value == null || value !in range) {
                    field.error = "Zadej celé gramy ${range.first} až ${range.last}"
                    return@setOnClickListener
                }
                value
            }
            if (batch == null) {
                val checked = mutableMapOf<PantryItem,LocalDate>()
                for ((item, field) in dates) {
                    val text = field.text.toString().trim()
                    if (text.isEmpty()) continue
                    val date = runCatching { LocalDate.parse(text) }.getOrNull()
                    if (date == null || date.year !in 1900..9999) {
                        field.error = "Použij formát RRRR-MM-DD"
                        return@setOnClickListener
                    }
                    checked[item] = date
                }
                plan.expires.clear()
                plan.expires.putAll(checked)
                stock.putAll(values)
            }
            else plan[day][requireNotNull(index)] = batch.copy(portions = requireNotNull(portions), perPlate = values)
            dialog.dismiss()
            update()
        }
    }

    val body = column()
    val pendingRatings=mutableMapOf<Pair<LocalDate,MealSlot>,Opinion>()
    fun savePlan():Boolean {
        val current=diaryPrefs("parma_fit",Activity.MODE_PRIVATE).all
        if (today != LocalDate.now() || plan.days.any {
                profileOn(it,current)!=profileOn(it,goals) || DailyGoal.on(it,current)!=DailyGoal.on(it,goals)
            } || current["foods"]!=goals["foods"]) {
            Toast.makeText(this,"Profil, den nebo deník se změnil. Otevři jídelníček znovu.", Toast.LENGTH_LONG).show()
            return false
        }
        val editor = prefs.edit()
        stock.forEach { (item,grams) -> editor.putInt(item.name, grams) }
        editor.putInt("days", plan.length.coerceAtMost(7))
        editor.putString("monthDays", plan.length.toString())
        for (item in PantryItem.entries) {
            val key = "expires.${item.name}"
            val date = plan.expires[item]
            if (date == null) editor.remove(key) else editor.putString(key,date.toString())
        }
        plan.savedMeals().forEach { (key,value) -> editor.putString(key,value) }
        editor.apply()
        priceDraft?.let { values ->
            val editorPrices=diaryPrefs("parma_fit",Activity.MODE_PRIVATE).edit()
            (listOf("grocery.week",shopKey)+PantryItem.entries.flatMap { listOf("grocery.${it.name}","grocery.pack.${it.name}","grocery.cost.${it.name}","grocery.date.${it.name}") }).forEach { key ->
                editorPrices.putString(key,values[key])
            }
            editorPrices.apply()
        }
        if(pendingRatings.isNotEmpty()){
            val log=diaryPrefs("parma_fit",Activity.MODE_PRIVATE)
            var raw=log.all[mealFeedbackKey] as? String ?: ""
            pendingRatings.forEach { (key,value) ->
                if(key.first in plan.days && plan[key.first][key.second]?.dish?.let { it!=value.dish }==true)
                    raw=recordOpinion(raw,value)
            }
            log.edit().putString(mealFeedbackKey,raw).apply()
        }
        onSave()
        return true
    }
    val dialog = AlertDialog.Builder(this).setTitle("Jídelníček od dneška")
        .setView(ScrollView(this).apply { addView(body) })
        .setNegativeButton("Zrušit", null)
        .setPositiveButton("Uložit plán a zásoby") { _, _ -> savePlan() }.create()
    fun groceries(missing: Map<PantryItem,Int>) =
        "Potřeba před zaokrouhlením na balení • týdenní cenu uvidíš po použití návrhu\n" + missing.entries.joinToString("\n") { (item,g) -> "${item.label} • $g g" }.ifEmpty { "Vše je doma" }
    val checks = ShoppingChecks()
    var launchSwap:(()->Unit)?=null
    fun render() {
        body.removeAllViews()
        if (day == today && workout != null && DailyGoal.on(day,goals)?.kcal != null)
            body.note(workout.note).textSize = 17f
        body.note(profileOn(day,goals)?.foodNotice() ?: "Profil není ověřený.")
        if(opinions(diaryPrefs("parma_fit",Activity.MODE_PRIVATE).all[mealFeedbackKey]).isNotEmpty())
            body.action("Moje hodnocení jídel"){ reviewMeals() }
        if (plan.blocked.isNotEmpty()) body.note("Původní jídla s vyloučenou surovinou v návrhu vynechávám. Uložením potvrdíš možné náhrady.")
        body.note("Tři jídla a svačina. Počítám jednu porci každého jídla, nákup zahrnuje všechny porce. Plán nemění deník ani zásoby. Zkontroluj alergeny.")
        body.action("Počet dní • ${plan.length}") {
            AlertDialog.Builder(this).setTitle("Kolik dní od dneška?")
                .setItems((1..31).map { it.toString() }.toTypedArray()) { _, index ->
                    plan.length = index + 1
                    if (day !in plan.days) day = today
                    render()
                }.show()
        }
        plan.shiftPrep(shifts) { DailyGoal.on(it, goals) }?.let { prep ->
            val recipe = prep.boxes.values.first().dish
            val dates = prep.boxes.keys.joinToString(" a ") { it.format(fmt) }
            body.note("Krabičky na směny • $dates\n${recipe.label} • počet porcí ${prep.portions}")
            body.action("Připravit společně") {
                val detail = prep.boxes.entries.joinToString("\n") { (date, batch) ->
                    "${date.format(fmt)} • ${prep.slot.label} • ${batch.portions}× ${batch.perPlate.values.sum()} g ≈ ${batch.kcal} kcal na porci"
                }
                AlertDialog.Builder(this).setTitle(recipe.label)
                    .setMessage("$detail\n\nCelkem na obě směny\n${groceries(prep.ingredients)}\n\n" +
                        "Dokoupit na celý plán\n${groceries(prep.missing)}\n\n" +
                        "Zkontroluj alergeny. Rychle zchlaď a uchovej v chladu. Přepíše obě jídla jen v návrhu.")
                    .setNegativeButton("Zrušit",null).setPositiveButton("Použít v návrhu") { _,_ ->
                        prep.boxes.forEach { (date,batch) -> plan[date][prep.slot] = batch }
                        render()
                    }.show()
            }
        }
        fun proposePeriod(input:Map<String,Any?> = goals) {
            computeMenu(dialog, { plan.automaticMeals(input,training).filterValues { it.isNotEmpty() } }) { changes ->
                val proposal = PeriodMeals(changes,datedShopping(plan.days.associateWith {
                    (changes[it] ?: plan.pending(it)).values.toList()
                },stock,plan.expires))
                val preview = plan.days.joinToString("\n\n") { date ->
                    val meals = proposal.changes[date]
                    val title = "${date.format(fmt)} • ${plan.schedule(date)}"
                    if (meals == null) "$title\nBeze změny • chybí cíl nebo příjem, případně není co doplnit do rozpočtu."
                    else title + "\n" + meals.entries.joinToString("\n") { (slot, batch) ->
                        "${slot.label}${if (plan.afterWorkout(date)?.slot == slot) " po tréninku" else ""} • ${batch.dish.label} • ${batch.portions}× ${batch.perPlate.values.sum()} g ≈ ${batch.kcal} kcal na porci"
                    }
                }
                val review = AlertDialog.Builder(this).setTitle("Návrh jídel na celé období")
                    .setMessage((input.shop()?.let { "Upřednostním $it. Ověř celý košík v porovnání, u neoceněných položek použiji odhad.\n" } ?: "")+"Přepíše jen nezapsaná jídla v návrhu pro uvedené dny. Před uložením zkontroluj porce i alergeny.\n\n$preview\n\nDokoupit na celé období\n${groceries(proposal.missing)}")
                    .setNegativeButton("Zrušit", null)
                if (proposal.changes.isNotEmpty()) review.setPositiveButton("Použít v návrhu") { _,_ ->
                    if(input!==goals) {
                        goals.remove(shopKey)
                        goals.putAll(input)
                        priceDraft=goals.mapNotNull { (k,v) ->
                            if(k.startsWith("grocery.") && v is String) k to v else null
                        }.toMap()
                    }
                    proposal.changes.forEach { (date, meals) -> plan[date].putAll(meals) }
                    render()
                }
                review.show()
            }
        }
        body.action("Týdenní rozpočet a ceny") {
            editGrocery(goals) { values ->
                priceDraft=values
                goals.keys.removeAll { it.startsWith("grocery.") }
                goals.putAll(values)
                render()
                proposePeriod()
            }
        }
        if(plan.length>1) body.action("Navrhnout celé období podle směn"){ proposePeriod() }
        body.action("Jeden obchod • porovnat týdny") {
            val report=plan.shopReport(goals)
            AlertDialog.Builder(this).setTitle("Týdenní košíky • stejný jídelníček")
                .setMessage(report)
                .setNegativeButton("Zavřít",null)
                .setPositiveButton("Plánovat podle obchodu") { _,_ ->
                    val names=stores.sortedByDescending { name-> offers.count { (_,rows)->rows.any { it.source==name } } }
                    val labels=names.map { name-> "$name • ${offers.count { (_,rows)->rows.any { it.source==name } }} surovin" }+"Kombinovat obchody"
                    AlertDialog.Builder(this).setTitle("Přednost při návrhu jídel")
                        .setItems(labels.toTypedArray()) { _,i ->
                            val draft=goals.toMutableMap()
                            draft.remove(shopKey)
                            names.getOrNull(i)?.let { draft[shopKey]=it }
                            proposePeriod(draft)
                        }.show()
                }.show()
        }
        body.action("Ceny a velikosti balení") {
            val text=PantryItem.entries.joinToString("\n\n") { item ->
                val rows=item.listings(goals)
                val details=if(rows.isEmpty()) {
                    val pack=item.pack(goals)
                    item.origin(goals)+"\n"+(pack?.let { "${it.grams} g • ${money(it.crowns)}" }
                        ?: "${money(groceryCost(mapOf(item to 1000),goals))}/kg")
                } else rows.joinToString("\n") { "${it.source} • ${it.observed}\n${it.label}\n${it.url}" }
                "${item.label}\n$details"
            }
            AlertDialog.Builder(this).setTitle("Orientační ceny • offline")
                .setMessage("Orientační nákup kombinuje obchody bez dopravy. Pro každou surovinu porovnám cenu celých balení jedné nabídky na týden. Ceny přes rozvoz se mohou lišit od prodejny. Datum značí odečet nabídky. Výtěžnost po přípravě je odhad. Nejde o doporučení výrobku. Ověř složení i stopy alergenů.\n\n$text")
                .setPositiveButton("Zavřít",null).show()
        }
        body.action("Upravit zásoby") { quantities(null) { render() } }
        if (plan.expires.isNotEmpty()) body.note("Nákup počítá se zásobou jen do zadaného data spotřeby.")
        val missing = plan.missing()
        val picked = checks.reconcile(missing)
        if(plan.days.any { plan.pending(it).isNotEmpty() }) body.note(plan.costNote(goals))
        val limit=groceryGoal(goals)
        if(limit!=null && plan.weeklyCosts(goals).withIndex().any { (i,c)->c>limit*minOf(7,plan.days.size-7*i)/7.0 }) {
            body.action("Najít levnější výměnu") {
                computeMenu(dialog, { plan.cheaperMeals(goals) }) { choices ->
                    if(choices.isEmpty()) AlertDialog.Builder(this).setTitle("Levnější výměna nenalezena")
                        .setMessage("Při zachování krabiček, omezení, přiměřených porcí a živin jsem nenašel levnější výměnu. Zkontroluj ceny balení a zásoby.")
                        .setPositiveButton("Zavřít",null).show()
                    else AlertDialog.Builder(this).setTitle("Úspora za nákup • vyber jednu změnu")
                        .setItems(choices.map { it.label() }.toTypedArray()) { _,i ->
                            val choice=choices[i]
                            AlertDialog.Builder(this).setTitle("Zkontroluj složení a stopy alergenů")
                                .setMessage(choice.detail()).setNegativeButton("Zrušit",null)
                                .setPositiveButton("Použít v návrhu") { _,_ ->
                                    if(plan.pending(choice.date)[choice.slot]==choice.old && plan.permits(choice.date,choice.next)) {
                                        plan[choice.date][choice.slot]=choice.next
                                        render()
                                    }
                                }.show()
                        }.setNegativeButton("Zrušit",null).show()
                }
            }
        }
        if (plan.days.all { plan.pending(it).isEmpty() }) body.note("Bez návrhů jídel • nákup nelze určit.")
        else if (missing.isEmpty()) body.note("Nákup • vše je doma")
        else body.action("Nákup na celé období • v košíku ${picked.size}/${missing.size}") {
            val rows = missing.entries.toList()
            val weeks=pricedWeeks(plan.baskets(),goals)
            val labels = rows.map { (item, grams) ->
                val breakdown=weeks.mapIndexedNotNull { index,week ->
                    val need=week[item] ?: 0
                    if(need<=0) return@mapIndexedNotNull null
                    val pack=item.pack(goals,need)
                    val ref=item.reference(goals,need)
                    val source=ref?.source ?: item.origin(goals)
                    val cost=if(pack!=null) {
                        val count=pack.count(need)
                        val size=ref?.retail ?: "${pack.grams} g"
                        "$count × $size • ${money(count*pack.crowns)}"
                    } else money(groceryCost(mapOf(item to need),goals))
                    "${index+1}. týden • $source • $cost"
                }
                "${item.label} • $grams g do receptů\n"+breakdown.joinToString("\n")
            }.toTypedArray()
            val selected = BooleanArray(rows.size) { rows[it].key in picked }
            AlertDialog.Builder(this).setTitle("Košík platí jen do zavření jídelníčku. Zásoby nezmění.")
                .setMultiChoiceItems(labels, selected) { _, i, checked ->
                    checks.mark(rows[i].key, rows[i].value, checked)
                }.setPositiveButton("Hotovo", null)
                .setOnDismissListener { if (dialog.isShowing) render() }.show()
        }
        body.action("Vybrat den • ${day.format(fmt)}") {
            val titles = plan.days.map { date ->
                "${date.format(fmt)} • ${plan.summary(date, DailyGoal.on(date,goals)).substringBefore('\n')}"
            }
            AlertDialog.Builder(this).setTitle("Denní přehled")
                .setItems(titles.toTypedArray()) { _, index ->
                    day = plan.days[index]
                    render()
                }.show()
        }
        val goal = DailyGoal.on(day,goals)
        body.note(plan.schedule(day)).textSize = 17f
        if (rawShifts == null) body.note("Rozpis nelze načíst. Směny zůstávají beze změny.")
        body.note(plan.summary(day, goal)).textSize = 17f
        val recorded = plan.intake(day)?.recorded.orEmpty()
        val absent=MealSlot.entries - recorded - plan.pending(day).keys
        if (absent.isNotEmpty()) body.note("Bez návrhu • " + absent.joinToString { it.label } +
            ". Zkontroluj omezení, zbývající rozpočet a záznamy. Chybějící jídlo neznamená doporučení hladovět.")
        if (recorded.isNotEmpty()) {
            body.note("Už zapsáno • ${recorded.joinToString { it.label }}. Do plánu ani nákupu je znovu nepočítám.")
        }
        val remaining = goal?.kcal?.let { target -> plan.intake(day)?.let { target - it.kcal } }
        when {
            goal?.kcal == null -> body.note("Pro úpravu porcí nastav v přehledu denní kalorický cíl.")
            remaining == null -> body.note("Nejdřív zkontroluj údaje v deníku.")
            remaining <= 0 -> body.note("Cíl už je naplněn. Porce můžeš upravit ručně.")
            plan.pending(day).isNotEmpty() -> body.action("Navrhnout podle směny a zásob • zbývá $remaining kcal") {
                val proposal = plan.balancedDay(day,goals,plan.days.takeWhile { it < day }.flatMap { plan.pending(it).values },
                    training[day] ?: 0,plan.days.lastOrNull { it < day }?.let { plan.pending(it) }.orEmpty(), allowance=plan.groceryAllowance(day,plan.days.filter { it < day }.associateWith { plan.pending(it) },goals)).takeIf { it.isNotEmpty() }
                if (proposal == null) {
                    Toast.makeText(this, "Do zůstatku se návrh nevejde. Uprav porce ručně.", Toast.LENGTH_LONG).show()
                } else {
                    val details = proposal.entries.joinToString("\n") { (slot, batch) ->
                        "${slot.label}${if (plan.afterWorkout(day)?.slot == slot) " po tréninku" else ""} • ${batch.dish.label} • ${batch.perPlate.values.sum()} g ≈ ${batch.kcal} kcal"
                    }
                    val rest = remaining - proposal.values.sumOf { it.kcal }
                    AlertDialog.Builder(this).setTitle("Návrh na ${day.format(fmt)}")
                        .setMessage("$details\n\nPo jedné porci zbude asi $rest kcal. Pohyb nepřičítám. " +
                            "Návrh nahradí nezapsaná jídla tohoto dne v rozpracovaném plánu. Počet porcí zachovám.")
                        .setNegativeButton("Zrušit", null)
                        .setPositiveButton("Použít v plánu") { _, _ ->
                            plan[day].putAll(proposal)
                            render()
                        }.show()
                }
            }
        }
        body.note("Odhady podle USDA FoodData Central. Olej počítám pouze tam, kde je uveden. Jde o návrh jídel, skutečný příjem najdeš v deníku.")
        val hours = mealTimes(shifts[day], shifts[day.minusDays(1)])
        val pair=lunchPreps(plan.days) { plan.pending(it)[MealSlot.LUNCH] }[day]
        plan.pending(day).entries.sortedBy { hours[it.key] }.forEach { (index, batch) ->
            body.note("\n${hours[index]} • ${index.label} • ${batch.dish.label} • počet porcí ${batch.portions}").textSize = 18f
            if(index==MealSlot.LUNCH && pair!=null) {
                body.note(pair.label(day))
                body.action("Oběd na dva dny") {
                    AlertDialog.Builder(this).setTitle(batch.dish.label).setMessage(pair.detail(day))
                        .setPositiveButton("Zavřít",null).show()
                }
            }
            body.note(batch.perPlate.entries.joinToString("\n") { (item,g) ->
                "${item.label} • $g g na porci • ${g * batch.portions} g celkem"
            })
            body.note(batch.dish.method)
            body.note("Porce ≈ ${batch.kcal} kcal • ${batch.kilojoules} kJ • bílkoviny ${batch.protein} g • sacharidy ${batch.carbs} g • tuky ${batch.fat} g")
            body.action("Ověřit hodnoty na 100 g") {
                val reference = batch.perPlate.keys.joinToString("\n\n") { item ->
                    "${item.label} • ${item.energy} kcal\nBílkoviny ${item.protein} g • sacharidy ${item.carbs} g • tuky ${item.fat} g"
                }
                AlertDialog.Builder(this).setTitle("USDA FoodData Central • SR Legacy")
                    .setMessage("$reference\n\nOdhad pro každou surovinu = hodnota na 100 g × gramy na porci / 100. Zaokrouhluji až součet.")
                    .setPositiveButton("Zavřít",null).show()
            }
            val tomorrow = day.plusDays(1)
            val budget = if (tomorrow in plan.days) plan.replacementBudget(tomorrow,index,DailyGoal.on(tomorrow,goals)) else null
            plan.nextDayBatch(day,index)?.let { proposed ->
                if (budget == null || proposed.kcal == budget) proposed else proposed.forBudget(budget)
            }?.let { next ->
                body.action("Vařit na dva dny") {
                    val count = batch.portions + next.portions
                    val amounts = batch.perPlate.entries.joinToString("\n") { (item,g) ->
                        "${item.label} • ${g * batch.portions + next.perPlate.getValue(item) * next.portions} g"
                    }
                    val warning = when {
                        budget == null -> "Rozpočet na další den nelze ověřit."
                        next.kcal > budget -> "Plán na další den překročí denní cíl. Zkontroluj porce."
                        else -> "Plán na další den se vejde do cíle."
                    }
                    val missing = groceries(plan.missingAfterSwap(tomorrow,index,next))
                    AlertDialog.Builder(this).setTitle("${batch.dish.label} • $count porcí")
                        .setMessage("${day.format(fmt)} • ${batch.portions} porcí\n${tomorrow.format(fmt)} • ${next.portions} porcí po ${next.perPlate.values.sum()} g ≈ ${next.kcal} kcal. Druhou dávku rychle zchlaď a ulož do lednice.\n$amounts\n\n" +
                            "Nahradíš ${index.label.lowercase()} na ${tomorrow.format(fmt)} v návrhu. $warning\n\nDokoupit na celé období\n$missing")
                        .setNegativeButton("Zrušit",null).setPositiveButton("Použít v návrhu") { _,_ ->
                            plan[tomorrow][index] = next
                            render()
                        }.show()
                }
            }
            body.action("Upravit gramáž a porce") { quantities(index) { render() } }
            val replace:()->Unit=action@{
                val limit = plan.replacementBudget(day,index,goal)
                val choices = plan.replacementOptions(day,index,goal)
                if (choices.isEmpty()) {
                    Toast.makeText(this,"Pro zadaná omezení není vhodná náhrada.",Toast.LENGTH_LONG).show()
                    return@action
                }
                val title = if (limit == null) "Bez přepočtu podle cíle"
                    else "Po ostatních jídlech zbývá $limit kcal"
                fun portionNote(batch: DinnerBatch) = when {
                    limit == null -> "Základní porce"
                    batch.kcal > limit -> "Základní porce nad rozpočtem"
                    else -> "Porce podle cíle"
                }
                val titles = choices.map { (candidate, lack) ->
                    "${candidate.dish.label} • ${portionNote(candidate)}\n${candidate.swapAmounts(lack)}"
                }.toTypedArray()
                AlertDialog.Builder(this).setTitle(title)
                    .setItems(titles) { _, selected ->
                        val (next, shortage) = choices[selected]
                        val shopping = groceries(plan.missingAfterSwap(day, index, next))
                        val delta = next.kcal - batch.kcal
                        val change = if (delta > 0) "+$delta" else delta.toString()
                        val reason=Spinner(this).apply {
                            adapter=ArrayAdapter(this@showDinnerPlanner,android.R.layout.simple_spinner_dropdown_item,
                                listOf("Důvod výměny • bez hodnocení")+MealReason.entries.map { it.label })
                        }
                        // A separate custom view and a long AlertDialog message
                        // can push the confirmation buttons outside the viewport.
                        val detail=column()
                        detail.note("Hodnocení původního jídla • ${batch.dish.label}\nVolitelné. Uloží se až s plánem.")
                        detail.addView(reason)
                        detail.note("Počet porcí • ${next.portions}\n${portionNote(next)} • ${next.swapAmounts(shortage)}\nZměna na porci • $change kcal\n" +
                            "${limit?.let { "Po výměně zbývá ${it-next.kcal} kcal." }.orEmpty()}\n\n${next.recipeText()}\n\nDokoupit na celé období po výměně\n$shopping").textSize=16f
                        AlertDialog.Builder(this).setTitle(next.dish.label)
                            .setView(ScrollView(this).apply { addView(detail) })
                            .setNegativeButton("Zrušit", null)
                            .setPositiveButton("Vyměnit v návrhu") { _, _ ->
                                pendingRatings.remove(day to index)
                                MealReason.entries.getOrNull(reason.selectedItemPosition-1)?.let {
                                    pendingRatings[day to index]=Opinion(today,batch.dish,it)
                                }
                                plan[day][index] = next
                                render()
                            }.show()
                    }.show()
            }
            body.action("Vyměnit jídlo",replace)
            if(swap?.date==day && swap.slot==index && swap.batch==batch) launchSwap=replace
            if (day == today) body.action("Uložit plán i zásoby a předvyplnit jednu porci") {
                if (today == LocalDate.now()) {
                    if (!savePlan()) return@action
                    prefill(index,batch)
                    dialog.dismiss()
                } else Toast.makeText(this, "Změnil se den. Otevři plán znovu.", Toast.LENGTH_LONG).show()
            }
        }
    }
    plan.length = 31
    computeMenu(null, { plan.automaticMeals(goals,training) }) { changes ->
        changes.forEach { (date,proposals) ->
            val budget=DailyGoal.on(date,goals)?.kcal
            if (budget != null) {
                plan[date].keys.retainAll(plan.intake(date)?.recorded.orEmpty())
                plan[date].putAll(proposals)
            }
        }
        plan.length = length
        render()
        dialog.show()
        if(swap!=null) {
            launchSwap?.invoke() ?: Toast.makeText(this,"Porce se změnila. Zkontroluj aktuální návrh.",Toast.LENGTH_LONG).show()
        }
    }
}
