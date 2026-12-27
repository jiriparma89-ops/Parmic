package cz.parma.fit

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ArrayAdapter
import android.widget.Button
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val weightDate = DateTimeFormatter.ofPattern("d. M. yyyy")
private fun Double.kgText() = toString().removeSuffix(".0").replace('.', ',')

internal fun Context.showWeightHistory(changed: () -> Unit = {}, openDay: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val settings = diaryPrefs("parmic_manual_weight_kg", Context.MODE_PRIVATE)
    val measurements = weightHistory(settings.all, today)
    val entries = measurements.entries.toList()
    val trend = weightTrend(measurements, today)?.summary()
        ?: "Pro trend je potřeba vážení alespoň ve 3 různých dnech za posledních 7 dní i za předchozích 7 dní."
    val targets = diaryPrefs("parmic_weight_target", Context.MODE_PRIVATE)
    val profile=profileOn(today,diaryPrefs("parma_fit",Context.MODE_PRIVATE).all)
    val target = profile?.targetKg ?: targets.getString("kg", null)?.let(::parseWeightKg)
    lateinit var historyDialog: AlertDialog
    fun editTarget() {
        if(this is MainActivity) {
            historyDialog.dismiss()
            editProfile { changed(); showWeightHistory(changed,openDay) }
            return
        }
        val field = EditText(this).apply {
            hint = "Cílová hmotnost v kg"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(target?.kgText().orEmpty())
        }
        fun save(kg: Double?) {
            targets.edit().putString("kg", kg?.toString()).apply()
            historyDialog.dismiss()
            showWeightHistory(changed,openDay)
        }
        val builder = AlertDialog.Builder(this).setTitle("Cílová hmotnost")
            .setMessage("Volitelná hodnota pro odhad vývoje. Nemění kalorický cíl ani záznamy vážení.")
            .setView(field).setPositiveButton("Uložit", null).setNegativeButton("Zrušit", null)
        if (target != null) builder.setNeutralButton("Zrušit cíl") { _, _ -> save(null) }
        val dialog = builder.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val kg = parseWeightKg(field.text.toString())
            if (kg == null) {
                field.error = "Zadej kladnou hmotnost pod 1 000 kg, nejvýše dvě desetinná místa."
                return@setOnClickListener
            }
            dialog.dismiss()
            save(kg)
        }
    }
    val header = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (20 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad / 2)
        addView(TextView(context).apply {
            text = "Ruční záznamy v telefonu\n\n$trend\n\nHmotnost kolísá i kvůli vodě a času vážení. " +
                "Průměry vycházejí pouze ze zapsaných dní."
        })
        val chart = WeightChart(context)
        val interval = TextView(context)
        fun showWindow(count: Int) {
            val days = weightDays(measurements, today, count)
            interval.text = "Hmotnost v kg • ${days.first().date.format(weightDate)} – ${today.format(weightDate)}" +
                "\nVážení ve ${days.count { it.kg != null }} z $count dní. Pomlčka značí den bez vážení. Klepnutím otevřeš přehled dne."
            chart.display(days) { date ->
                historyDialog.dismiss()
                openDay(date)
            }
        }
        val controls = LinearLayout(context)
        for (count in listOf(7,28)) {
            controls.addView(Button(context).apply {
                text = "$count dní"
                setOnClickListener { showWindow(count) }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        addView(controls)
        addView(interval)
        addView(chart)
        showWindow(28)
        addView(Button(context).apply {
            text = target?.let { "Upravit cíl • ${it.kgText()} kg" } ?: "Nastavit cílovou hmotnost"
            setOnClickListener { editTarget() }
        })
        if (target != null) addView(TextView(context).apply {
            text = weightForecast(measurements, today, target).explanation()
        })
        addView(TextView(context).apply {
            text = if (entries.isEmpty()) "\nZatím žádné záznamy." else "\nKlepnutím na záznam ho opravíš."
        })
    }
    fun edit(day: LocalDate) {
        val existing = measurements[day]
        val field = EditText(this).apply {
            hint = "Hmotnost v kg"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.kgText().orEmpty())
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Hmotnost • ${day.format(weightDate)}")
            .setMessage(existing?.let { "Uloženo ${it.kgText()} kg. Opravíš jen tento den." }
                ?: "Zadej hmotnost v kg.")
            .setView(field)
            .setNegativeButton("Zrušit", null)
            .setPositiveButton(if (existing == null) "Uložit" else "Opravit", null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val kg = parseWeightKg(field.text.toString())
            if (kg == null) {
                field.error = "Zadej kladnou hmotnost pod 1 000 kg, nejvýše dvě desetinná místa."
                return@setOnClickListener
            }
            settings.edit().putString(day.toString(), kg.toString()).apply()
            if(this is MainActivity) refreshProfileTrend()
            changed()
            dialog.dismiss()
            showWeightHistory(changed,openDay)
        }
    }
    val historyList = ListView(this).apply {
        addHeaderView(header, null, false)
        adapter = ArrayAdapter(this@showWeightHistory, android.R.layout.simple_list_item_1,
            entries.map { "${it.key.format(weightDate)} • ${it.value.kgText()} kg" })
        setOnItemClickListener { _, _, index, _ ->
            val day = entries.getOrNull(index - headerViewsCount)?.key ?: return@setOnItemClickListener
            historyDialog.dismiss()
            edit(day)
        }
    }
    historyDialog = AlertDialog.Builder(this)
        .setTitle("Hmotnost a trend")
        .setView(historyList)
        .setPositiveButton("Dnes") { _, _ -> edit(today) }
        .setNeutralButton("Jiný den") { _, _ ->
            DatePickerDialog(this, { _, y, m, d ->
                val day = LocalDate.of(y, m + 1, d)
                if (day <= today) edit(day)
            }, today.year, today.monthValue - 1, today.dayOfMonth).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }
        .setNegativeButton("Zavřít", null).show()
}
