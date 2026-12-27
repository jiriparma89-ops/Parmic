package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.widget.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

internal const val PROFILE = "menuProfileV1"

internal fun readProfile(j: JSONObject): KitchenProfile {
    val times = j.getString("times").split(",").map { LocalTime.parse(it.trim()) }
    require(times.size in 3..4 && times.zipWithNext().all { it.first < it.second })
    val items = PantryItem.entries
    val allowed = items.filter { j.getBoolean(it.name) }.toMutableSet()
    if (j.getBoolean("milk")) allowed.remove(PantryItem.YOGURT)
    if (j.getBoolean("egg")) allowed.remove(PantryItem.EGG)
    if (j.getBoolean("gluten")) allowed.removeAll(setOf(PantryItem.RYE,PantryItem.OATS))
    if (j.getBoolean("legumes")) allowed.removeAll(setOf(PantryItem.LENTILS,PantryItem.CHICKPEAS))
    require(allowed.isNotEmpty() && j.getBoolean("confirmed"))
    return KitchenProfile(allowed,items.filter { j.getBoolean("fav$it") }.toSet(),times,
        j.getBoolean("quick"),j.getBoolean("econ"),items.mapNotNull {
            val value = j.getString("until$it")
            if (value.isBlank()) null else it to LocalDate.parse(value)
        }.toMap())
}

internal fun sharedDiet(settings: Map<String,*>) = JSONObject(settings["profileV1"] as? String ?: "{}")
    .let { listOf(it.optString("diet"),it.optString("limits")).joinToString("\n") }

internal fun confirmedKitchen(settings: Map<String,*>, kitchen: Map<String,*>) = runCatching {
    val json = JSONObject(kitchen[PROFILE] as String)
    require(json.getString("shared") == sharedDiet(settings))
    val profile = readProfile(json)
    profile.copy(recipes = profile.choices().mapNotNull { dish ->
        val raw = kitchen["recipe.$dish"] as? String ?: return@mapNotNull null
        DinnerBatch.decode(raw)?.takeIf { it.dish == dish && it.portions == 1 }?.let { dish to it }
    }.toMap())
}.getOrNull()

internal fun Activity.personalPlanner(current: GuidedPlan?, activity: CoachActivity?, legacy: () -> Unit,
    prefill: (MealSlot,DinnerBatch) -> Unit) {
    val kitchen = diaryPrefs("dinnerPlanV1",Activity.MODE_PRIVATE)
    val today = LocalDate.now()
    val data = diaryPrefs("parma_fit",Activity.MODE_PRIVATE).all
    val shared = runCatching { sharedDiet(data) }.getOrNull() ?: run {
        Toast.makeText(this,"Zkontroluj profil v nabídce Můj cíl.",Toast.LENGTH_LONG).show()
        return
    }
    val raw = kitchen.getString(PROFILE,null)
    val json = runCatching { JSONObject(raw ?: "{}") }.getOrElse {
        AlertDialog.Builder(this).setMessage("Profil výživy nelze ověřit. Plán pozastaven.").show()
        return
    }
    fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32,16,32,16) }
    fun LinearLayout.note(s: String) = addView(TextView(context).also { it.text = s })
    fun LinearLayout.button(s: String, click: () -> Unit) =
        addView(Button(context).also { it.text = s; it.setOnClickListener { click() } })
    fun edit() {
        val form = column()
        val fields = mutableMapOf<String,EditText>()
        val checks = mutableMapOf<String,CheckBox>()
        fun field(key: String, label: String, default: String = "") {
            form.note(label)
            fields[key] = EditText(this).apply { setText(json.optString(key,default)); form.addView(this) }
        }
        fun check(key: String, label: String) {
            checks[key] = CheckBox(this).apply {
                text = label
                isChecked = key != "confirmed" && json.optBoolean(key)
                form.addView(this)
            }
        }
        form.note("Alergie, intolerance i dietu promítni do výběru surovin níže. Volný text aplikace nevyhodnocuje.")
        form.note("Můj cíl • dieta a zdravotní omezení\n$shared")
        field("allergy","Alergie a intolerance (nebo žádné)")
        field("diet","Zdravotní a jiné požadavky (nebo žádné)")
        check("milk","Vyloučit mléko včetně laktózy")
        check("egg","Vyloučit vejce")
        check("gluten","Vyloučit lepek včetně ovsa")
        check("legumes","Vyloučit luštěniny")
        field("times","3 či 4 jídla • časy mimo směny","07:30,12:00,15:30,18:30")
        check("quick","Pouze rychlá příprava z již uvařených surovin")
        check("econ","Šetřit • preferovat menší nákup v gramech")
        form.note("Povol jen vhodné suroviny. Neoblíbené nech vypnuté. Ověř celé složení, stopy alergenů i kontaminaci při přípravě. Nejasný výrobek nepoužívej. Datum spotřeby zásoby je volitelné.")
        for (item in PantryItem.entries) {
            check(item.name,"Povolit • ${item.label}")
            check("fav$item","Oblíbené")
            field("g$item","Zásoba v g",kitchen.getInt(item.name,0).toString())
            field("until$item","Spotřebovat do RRRR-MM-DD")
        }
        check("confirmed","Ověřil/a jsem výběr podle všech omezení včetně rizika kontaminace.")
        val dialog = AlertDialog.Builder(this).setTitle("Můj jídelníček")
            .setView(ScrollView(this).apply { addView(form) }).setNegativeButton("Zrušit",null)
            .setPositiveButton("Potvrdit",null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val result = JSONObject().put("shared",shared)
            val changes = kitchen.edit()
            runCatching {
                fields.forEach { (k,v) -> result.put(k,v.text.toString().trim()) }
                checks.forEach { (k,v) -> result.put(k,v.isChecked) }
                require(result.getString("allergy").isNotBlank() && result.getString("diet").isNotBlank())
                readProfile(result)
                for (item in PantryItem.entries) {
                    val g = result.getString("g$item").toInt()
                    require(g in 0..100000)
                    changes.putInt(item.name,g)
                    result.remove("g$item")
                }
            }.onFailure {
                Toast.makeText(this,"Vyplň omezení, časy, gramy a data. Potvrď vhodné suroviny.",Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            changes.putString(PROFILE,result.toString()).apply()
            dialog.dismiss()
            personalPlanner(current,activity,legacy,prefill)
        }
    }
    val profile = confirmedKitchen(data,kitchen.all) ?: return edit()
    val shifts = checkedShifts(data["shifts"])
    val roster = (-1L..29L).map { today.plusDays(it) }.associateWith { shifts?.optString(it.toString()).orEmpty() }
    val finished = diaryPrefs("guided_session_v1",0).getString("done",null) == today.toString()
    val days = monthPlan(today,data,kitchen.all,current,finished)
    val workout = workoutMeal(today,java.time.Instant.now(),java.time.ZoneId.systemDefault(),roster[today],
        diaryPrefs("guided_session_v1",Activity.MODE_PRIVATE).all,activity,MealIntake.read(today,data["foods"],true),data["foods"])
    val body = column()
    val scroll = ScrollView(this).apply { addView(body) }
    val window = AlertDialog.Builder(this).setTitle("30 dní • podle mého cíle").setView(scroll)
        .setNegativeButton("Zavřít",null).show()
    fun render(day: LocalDate) {
        val menu = monthMenu(today,data,kitchen.all,days,workout?.end) ?: return
        body.removeAllViews()
        scroll.scrollTo(0,0)
        body.button("Omezení, časy a zásoby") { window.dismiss(); edit() }
        body.note("Odhady z referenčních surovin. Ověř složení a možné stopy. Plán nezapisuje spotřebu. Součty podle kalendářního dne.")
        body.button("$day • vybrat den") {
            val dates = menu.notes.keys.toList()
            AlertDialog.Builder(this).setItems(dates.map { "$it ${roster[it]}" }.toTypedArray()) { _,i -> render(dates[i]) }.show()
        }
        body.note("${roster[day]} • ${menu.notes[day]}")
        val list = menu.plates.filter { it.at.toLocalDate() == day }
        val tomorrow = menu.plates.filter { it.at.toLocalDate() == day.plusDays(1) }
        val lunch = list.find { it.slot == MealSlot.LUNCH }
        val second = tomorrow.find { it.slot == MealSlot.LUNCH }
        if (lunch != null && second != null && lunch.batch.dish == second.batch.dish) {
            val total = shoppingList(listOf(lunch.batch,second.batch),emptyMap())
            body.note("Oběd na dva dny • rychle zchlaď a ulož do lednice.\n" +
                total.entries.joinToString { "${it.key.label} ${it.value} g" })
        }
        if (list.isEmpty()) body.note("Bez další vhodné porce. Zkontroluj omezení a zůstatek.")
        for (plate in list) {
            val slot = plate.slot
            if (plate.shiftDay != day) body.note("Noční z ${plate.shiftDay}")
            body.note(plate.detail())
            fun choose(d: LocalDate, dish: Dinner) {
                kitchen.edit().putString("choice."+slot.key(d),dish.name).apply()
                render(d)
            }
            val dish = plate.batch.dish
            val key = "recipe.$dish"
            val custom = kitchen.getString(key,null)?.let { DinnerBatch.decode(it) }
            body.button(if (custom == null) "Uložit vlastní oblíbenou variantu" else "Upravit oblíbenou variantu") {
                val form = column()
                form.note("Zadej gramy na porci. Poměr použiji i příště, množství přizpůsobím cíli. Zapsané porce zůstanou stejné.")
                val fields = (custom ?: plate.batch).perPlate.mapValues { (item,g) ->
                    form.note(item.label)
                    EditText(this).apply {
                        inputType = android.text.InputType.TYPE_CLASS_NUMBER
                        setText(g.toString())
                        form.addView(this)
                    }
                }
                val dialog = AlertDialog.Builder(this).setTitle(dish.label)
                    .setView(ScrollView(this).apply { addView(form) }).setNegativeButton("Zrušit",null)
                    .setNeutralButton("Původní recept") { _,_ -> kitchen.edit().remove(key).apply(); render(day) }
                    .setPositiveButton("Uložit",null).show()
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val updated = runCatching {
                        DinnerBatch(dish,1,fields.mapValues { it.value.text.toString().toInt() })
                    }.getOrNull()
                    if (updated == null || updated.kcal !in 50..1500) {
                        Toast.makeText(this,"Zkontroluj gramy a velikost porce (50–1500 kcal).",Toast.LENGTH_LONG).show()
                    } else {
                        kitchen.edit().putString(key,updated.encode()).apply()
                        dialog.dismiss()
                        choose(day,dish)
                    }
                }
            }
            body.button("Vyměnit") {
                val choices = profile.choices().filter { it != plate.batch.dish }
                    .sortedByDescending { kitchen.contains("recipe.$it") }
                AlertDialog.Builder(this).setTitle("Dle dostupného rozpočtu")
                    .setItems(choices.map { if (kitchen.contains("recipe.$it")) "★ ${it.label}" else it.label }.toTypedArray()) { _,i -> choose(day,choices[i]) }.show()
            }
            if (day < today.plusDays(29)) body.button("Zopakovat zítra podle rozpočtu") {
                choose(day.plusDays(1),plate.batch.dish)
            }
            if (day == today) body.button("Předvyplnit do deníku") { window.dismiss(); prefill(slot,plate.batch) }
        }
        menu.plates.filter { it.shiftDay == day && it.at.toLocalDate() != day }.forEach {
            body.note("Pokračování noční • započteno zítra\n${it.detail()}")
        }
        body.button("Dokoupit na 30 dní") {
            AlertDialog.Builder(this).setMessage(menu.missing.entries.joinToString("\n") {
                "${it.key.label} • ${it.value} g"
            }.ifEmpty { "Nic nechybí pro navržené porce." }).show()
        }
        if (profile.verified.size == PantryItem.entries.size)
            body.button("Ruční plán 1–7 dní") { window.dismiss(); legacy() }
    }
    render(today)
}

internal fun Activity.confirmStockUse(batch: DinnerBatch) {
    val kitchen = diaryPrefs("dinnerPlanV1",0)
    val stock = batch.perPlate.keys.associateWith { kitchen.getInt(it.name,0) }
    val used = stockUse(batch,stock)
    if (used.isEmpty()) return
    AlertDialog.Builder(this).setTitle("Odečíst spotřebované zásoby?")
        .setMessage(used.entries.joinToString("\n") { "${it.key.label} • ${it.value} g" })
        .setNegativeButton("Ponechat",null)
        .setPositiveButton("Odečíst") { _,_ ->
            val editor = kitchen.edit()
            used.forEach { (item,g) ->
                editor.putInt(item.name,(kitchen.getInt(item.name,0) - g).coerceAtLeast(0))
            }
            editor.apply()
        }.show()
}
