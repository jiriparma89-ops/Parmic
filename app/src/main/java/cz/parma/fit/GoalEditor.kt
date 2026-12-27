package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.text.InputType
import android.widget.*
import java.time.LocalDate

internal fun Context.editDailyGoal(settings: SharedPreferences, refresh: () -> Unit) {
    val today = LocalDate.now()
    if(this is MainActivity && profileOn(today,settings.all)!=null) return editProfile(refresh)
    val current = DailyGoal.on(today, settings.all)
    val kind = Spinner(this).apply {
        adapter = ArrayAdapter(this@editDailyGoal, android.R.layout.simple_spinner_dropdown_item,
            GoalKind.entries.map { it.label })
        setSelection(current?.kind?.ordinal ?: 0)
    }
    val energy = EditText(this).apply {
        hint = "Denní příjem v kcal (volitelné)"
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(current?.kcal?.toString().orEmpty())
    }
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (20 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, 0)
        addView(kind)
        addView(energy)
        addView(TextView(context).apply {
            text = "Zadej vlastní cíl příjmu. Výdej z hodinek se nepřičítá. Změna platí ode dneška, i když prohlížíš historii. Dřívější dny a uložená jídla zůstanou beze změny."
        })
    }
    fun save(value: String) {
        settings.edit().putString(DailyGoal.PREFIX + LocalDate.now(), value).apply()
        refresh()
    }
    val dialog = AlertDialog.Builder(this).setTitle("Můj cíl")
        .setView(ScrollView(this).apply { addView(content) })
        .setPositiveButton("Uložit", null).setNegativeButton("Zrušit", null)
    if (current != null) dialog.setNeutralButton("Pozastavit") { _, _ -> save(DailyGoal.PAUSED) }
    val shown = dialog.show()
    shown.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val raw = energy.text.toString().trim()
        val budget = parseBudget(raw)
        if (raw.isNotEmpty() && budget == null) {
            energy.error = "Zadej kladné celé číslo do pěti číslic nebo nech pole prázdné."
            return@setOnClickListener
        }
        save(DailyGoal(GoalKind.entries[kind.selectedItemPosition], budget).encode())
        shown.dismiss()
    }
}
