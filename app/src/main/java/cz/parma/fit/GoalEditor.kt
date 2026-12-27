package cz.parma.fit

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.content.SharedPreferences
import android.text.InputType
import android.view.View
import android.widget.*
import java.time.LocalDate
import org.json.JSONObject

internal fun Context.goalWeights(day: LocalDate) =
    weightHistory(diaryPrefs("parmic_manual_weight_kg",0).all,day)

internal fun JSONObject.profile(kind: GoalKind, kg: Double, target: Double?) = GoalProfile(
    kind,kg,target,optString("due").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
    getInt("height"),getInt("age"),getInt("sex")==1,getInt("activity"),getInt("minutes"),
    optString("limits"),optString("equipment"),optString("experience"),optString("diet"),optString("routine"))

internal fun Context.refreshEnergy(settings: SharedPreferences, history: PersonalHistory): EnergyPlan? {
    if (settings.getString("energyMode",null) != "auto") return null
    val day = LocalDate.now()
    val current = DailyGoal.on(day,settings.all) ?: return null
    val plan = runCatching {
        val raw = JSONObject(settings.getString("profileV1","{}")!!)
        val target = diaryPrefs("parmic_weight_target",0).getString("kg",null)?.let(::parseWeightKg)
        val meals = settings.all["foods"]
        val intake = (1L..7L).mapNotNull {
            MealIntake.read(day.minusDays(it),meals,true)?.takeIf { meal -> meal.recorded.size >= 3 }?.kcal
        }
        raw.profile(current.kind,raw.getDouble("kg"),target).calculate(day,goalWeights(day),history,intake)
    }.getOrNull()
    val goal = plan?.goal ?: DailyGoal(current.kind,null)
    if (goal != current) settings.edit().putString(DailyGoal.PREFIX+day,goal.encode()).apply()
    return plan
}

internal fun Context.editDailyGoal(settings: SharedPreferences, refresh: () -> Unit) {
    val today = LocalDate.now()
    val current = DailyGoal.on(today,settings.all)
    val raw = runCatching { JSONObject(settings.getString("profileV1","{}")!!) }.getOrDefault(JSONObject())
    val targets = diaryPrefs("parmic_weight_target",0)
    val old = targets.getString("kg",null).orEmpty()
    val weights = goalWeights(today)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (20 * resources.displayMetrics.density).toInt()
        setPadding(pad,pad,pad,0)
    }
    fun note(value: String) = TextView(this).apply { text = value; content.addView(this) }
    fun select(options: List<String>, index: Int) = Spinner(this).apply {
        adapter = ArrayAdapter(this@editDailyGoal,android.R.layout.simple_spinner_dropdown_item,options)
        setSelection(index.coerceIn(options.indices))
        content.addView(this)
    }
    fun field(title: String, value: String, numeric: Boolean = true): EditText {
        note(title)
        return EditText(this).apply {
            if (numeric) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(value)
            content.addView(this)
        }
    }
    val auto = CheckBox(this).apply {
        text = "Automatický příjem"
        isChecked = settings.getString("energyMode",null) == "auto" || current == null && !settings.contains("energyMode")
        content.addView(this)
    }
    val kind = select(GoalKind.entries.map { it.label },current?.kind?.ordinal ?: if (old.isEmpty()) 0 else 1)
    val manual = field("Ruční kcal • volitelné",settings.getString("manualKcal",null)
        ?: current?.kcal?.toString().orEmpty())
    val kg = field("Aktuální kg • změna přidá dnešní vážení",weights.values.firstOrNull()?.toString().orEmpty())
    val target = field("Cílová kg • pro změnu hmotnosti",old)
    var due = runCatching { LocalDate.parse(raw.optString("due")) }.getOrNull()
    content.addView(Button(this).apply {
        fun update() { text = due?.let { "Termín • ${it.format(weightCalendarDate)}" } ?: "Zvolit termín" }
        update()
        setOnClickListener {
            val d = due ?: today.plusMonths(3)
            DatePickerDialog(context,{ _,y,m,a -> due = LocalDate.of(y,m+1,a); update() },
                d.year,d.monthValue-1,d.dayOfMonth).show()
        }
    })
    val height = field("Výška (cm)",raw.optString("height"))
    val age = field("Věk (18–80)",raw.optString("age"))
    val sex = select(listOf("Žena","Muž","Zvol pohlaví pro výpočet"),raw.optInt("sex",2))
    val activity = select(listOf("Málo pohybu","Střední aktivita","Vysoká aktivita"),raw.optInt("activity"))
    val minutes = field("Čas na pohyb (min/den)",raw.optString("minutes","30"))
    note("Volitelné • pouze v místním profilu a vlastní záloze")
    val extra = mapOf("routine" to "Denní režim","limits" to "Zdravotní omezení",
        "equipment" to "Domácí vybavení","experience" to "Zkušenosti","diet" to "Omezení a preference jídla")
        .mapValues { (key,title) -> field(title,raw.optString(key),false) }
    note("Odhad pro dospělé. Při těhotenství, kojení, poruše příjmu potravy či léčebné dietě použij individuální plán odborníka. Změny platí od dneška.")
    fun toggle() {
        manual.isEnabled = !auto.isChecked
        for (v in listOf<View>(height,age,sex,activity,minutes,kg)) v.isEnabled = auto.isChecked
    }
    toggle()
    auto.setOnCheckedChangeListener { _,_ -> toggle() }
    fun save(mode: String, value: String) {
        settings.edit().putString("energyMode",mode).putString("profileV1",raw.toString())
            .putString("manualKcal",if (mode=="paused") settings.getString("manualKcal",current?.kcal?.toString()) else manual.text.toString())
            .putString(DailyGoal.PREFIX+today,value).apply()
        refresh()
    }
    val builder = AlertDialog.Builder(this).setTitle("Můj cíl")
        .setView(ScrollView(this).apply { addView(content) })
        .setPositiveButton("Uložit",null).setNegativeButton("Zrušit",null)
    if (current != null) builder.setNeutralButton("Pozastavit") { _,_ -> save("paused",DailyGoal.PAUSED) }
    val dialog = builder.show()
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val goal = GoalKind.entries[kind.selectedItemPosition]
        val aim = parseWeightKg(target.text.toString())
        val weight = parseWeightKg(kg.text.toString())
        val budget = parseBudget(manual.text.toString())
        fun error(msg: String) = Toast.makeText(this,msg,Toast.LENGTH_LONG).show()
        if (today != LocalDate.now()) return@setOnClickListener error("Den se změnil. Otevři cíl znovu.")
        if (target.text.isNotBlank() && aim == null) return@setOnClickListener error("Oprav cílovou hmotnost.")
        if (!auto.isChecked && manual.text.isNotBlank() && budget == null) return@setOnClickListener error("Oprav ruční kcal.")
        raw.put("due",due?.toString())
        extra.forEach { (key,input) -> raw.put(key,input.text.toString().trim()) }
        if (auto.isChecked) {
            if (weight == null || sex.selectedItemPosition == 2) return@setOnClickListener error("Doplň hmotnost a pohlaví.")
            raw.put("kg",weight).put("height",height.text.toString()).put("age",age.text.toString())
                .put("minutes",minutes.text.toString()).put("sex",sex.selectedItemPosition).put("activity",activity.selectedItemPosition)
            val p = runCatching { raw.profile(goal,weight,aim) }.getOrNull()
                ?: return@setOnClickListener error("Doplň výšku, věk a dostupné minuty.")
            if (p.direction != 0 && (aim == null || (aim-weight)*p.direction <= 0 || due?.isAfter(today) != true))
                return@setOnClickListener error("Zkontroluj směr změny kg a vyber budoucí termín.")
            if (runCatching { p.calculate(today,emptyMap(),PersonalHistory(),emptyList()) }.isFailure)
                return@setOnClickListener error("Ověř věk, výšku a čas 0–180 min. Mimo BMI 18,5–45 využij odborníka.")
            if (weight != weights.values.firstOrNull()) {
                if (today in weights) return@setOnClickListener error("Dnešní vážení oprav v historii hmotnosti.")
                diaryPrefs("parmic_manual_weight_kg",0).edit().putString(today.toString(),weight.toString()).apply()
            }
        }
        targets.edit().putString("kg",aim?.toString()).apply()
        save(if (auto.isChecked) "auto" else "manual",DailyGoal(goal,if (auto.isChecked) null else budget).encode())
        dialog.dismiss()
    }
}
