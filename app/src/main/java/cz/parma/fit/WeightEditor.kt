package cz.parma.fit

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.text.InputType
import android.widget.EditText
import android.widget.TextView
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val weightDate = DateTimeFormatter.ofPattern("d. M. yyyy")
private fun Double.kgText() = toString().removeSuffix(".0").replace('.', ',')

internal fun Context.showWeightHistory() {
    val today = LocalDate.now()
    val settings = getSharedPreferences("parmic_manual_weight_kg", Context.MODE_PRIVATE)
    val measurements = weightHistory(settings.all, today)
    val entries = measurements.entries.toList()
    val trend = weightTrend(measurements, today)?.summary()
        ?: "Pro trend je potřeba vážení alespoň ve 3 různých dnech za posledních 7 dní i za předchozích 7 dní."
    val title = TextView(this).apply {
        val pad = (20 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad / 2)
        text = "Hmotnost • ruční záznamy v telefonu\n\n$trend\n\n" +
            "Hmotnost kolísá i kvůli vodě a času vážení. Průměry vycházejí pouze ze zapsaných dní." +
            if (entries.isEmpty()) "\n\nZatím žádné záznamy." else "\n\nKlepnutím na záznam ho opravíš."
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
            dialog.dismiss()
            showWeightHistory()
        }
    }
    AlertDialog.Builder(this)
        .setCustomTitle(title)
        .setItems(entries.map { "${it.key.format(weightDate)} • ${it.value.kgText()} kg" }.toTypedArray()) { _, index ->
            edit(entries[index].key)
        }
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
