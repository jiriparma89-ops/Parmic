package cz.parma.fit

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.SharedPreferences
import android.text.InputType
import android.widget.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal fun SharedPreferences.coachRecovery(day: LocalDate): CoachRecovery =
    CoachRecovery(
        getString("coachPainDay", null) == day.toString(),
        getString("coachFatigueDay", null) == day.toString(),
        coachRange(getString("coachLow", "").orEmpty(), getString("coachHigh", "").orEmpty()),
        CoachMode.entries.find { getString("coachMode", null) == "$day:${it.name}" } ?: CoachMode.AUTO,
        getString("coachShortDay", null) == day.toString(),
        getString("coachBedtime", null)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() },
        getString("coachLowEnergyDay", null) == day.toString(),
        bikeTarget = coachRange(getString("coachBikeLow", "").orEmpty(), getString("coachBikeHigh", "").orEmpty())
    )

internal fun Context.editRecovery(prefs: SharedPreferences, refresh: () -> Unit) {
    val day = LocalDate.now()
    val current = prefs.coachRecovery(day)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (18 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad)
    }
    fun flag(title: String, value: Boolean) = CheckBox(this).apply {
        text = title
        isChecked = value
        content.addView(this)
    }
    content.addView(TextView(this).apply {
        text = "Dnešní návrh • změna platí jen dnes. Deník se nemění. Při doporučeném odpočinku má přednost regenerace."
    })
    val mode = Spinner(this).apply {
        adapter = ArrayAdapter(this@editRecovery, android.R.layout.simple_spinner_dropdown_item,
            CoachMode.entries.map { it.title })
        setSelection(current.mode.ordinal)
        content.addView(this)
    }
    val shorter = flag("Zkrátit nejvýše na 8 minut", current.shorter)
    val pain = flag("Dnes mě bolí koleno", current.pain)
    val lowEnergy = flag("Mám dnes málo energie", current.lowEnergy)
    val fatigue = Spinner(this).apply {
        adapter = ArrayAdapter(this@editRecovery, android.R.layout.simple_spinner_dropdown_item,
            listOf("Bez únavy", "Mírná únava • jen lehce", "Výrazná únava nebo ospalost • odpočinek"))
        setSelection(when {
            current.tired -> 2 // Never downgrade the legacy checkbox on upgrade.
            prefs.getString("response.$day.fatigue", null) == "MILD" -> 1
            else -> 0
        })
        content.addView(this)
    }
    content.addView(TextView(this).apply {
        text = "Při bolesti nebo výrazné únavě dnes navrhnu odpočinek. Pro chůzi a kolo můžeš uložit různá ověřená rozmezí tepu i na další dny. Neznámé rozmezí nech prázdné. Tep nedoháněj."
    })
    var bedtime = current.bedtime?.takeIf { it >= LocalDateTime.now().minusHours(1) }
    val format = DateTimeFormatter.ofPattern("d. M. HH:mm")
    val sleep = Button(this)
    val clear = Button(this).apply { text = "Zrušit čas spánku" }
    fun displayBedtime() {
        sleep.text = bedtime?.let { "Plánovaný spánek • ${it.format(format)}" }
            ?: "Kdy půjdu spát? (volitelné)"
        clear.visibility = if (bedtime == null) android.view.View.GONE else android.view.View.VISIBLE
    }
    sleep.setOnClickListener {
        val initial = bedtime?.toLocalTime() ?: LocalTime.now()
        TimePickerDialog(this, { _, h, m ->
            bedtime = nextBedtime(LocalDateTime.now(), LocalTime.of(h, m))
            displayBedtime()
        }, initial.hour, initial.minute, true).show()
    }
    clear.setOnClickListener { bedtime = null; displayBedtime() }
    content.addView(sleep)
    content.addView(clear)
    content.addView(TextView(this).apply {
        text = "Čas platí jednorázově. Dřívější hodina znamená zítra. Do 90 minut před spaním plán zkrátím, posledních 30 minut doporučím klid."
    })
    displayBedtime()
    fun bpm(title: String, value: Int?) = EditText(this).apply {
        hint = title
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(value?.toString().orEmpty())
        content.addView(this)
    }
    content.addView(TextView(this).apply { text = "Chůze na pásu" })
    val low = bpm("Od (tep/min)", current.target?.first)
    val high = bpm("Do (tep/min)", current.target?.last)
    content.addView(TextView(this).apply { text = "Spinningové kolo" })
    val bikeLow = bpm("Od (tep/min)", current.bikeTarget?.first)
    val bikeHigh = bpm("Do (tep/min)", current.bikeTarget?.last)
    val dialog = AlertDialog.Builder(this).setTitle("Jak se dnes cítíš?")
        .setView(ScrollView(this).apply { addView(content) })
        .setNegativeButton("Zrušit", null).setPositiveButton("Uložit", null).show()
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        val from = low.text.toString().trim()
        val to = high.text.toString().trim()
        if (!validWorkoutHr(from, to)) {
            high.error = "Zadej obě hranice od nižší po vyšší nebo obě pole vymaž."
            return@setOnClickListener
        }
        val bikeFrom = bikeLow.text.toString().trim()
        val bikeTo = bikeHigh.text.toString().trim()
        if (!validWorkoutHr(bikeFrom,bikeTo)) {
            bikeHigh.error = "Zadej obě hranice pro kolo nebo obě pole vymaž."
            return@setOnClickListener
        }
        if (LocalDate.now() != day) {
            Toast.makeText(this, "Začal nový den. Otevři nastavení znovu.", Toast.LENGTH_LONG).show()
        } else {
            val tired = fatigue.selectedItemPosition == 2
            prefs.edit()
                .putString("response.$day.fatigue", if (fatigue.selectedItemPosition == 1) "MILD" else null)
                .putString("coachBikeLow",bikeFrom).putString("coachBikeHigh",bikeTo)
                .putString("response.$day.knee", if (pain.isChecked) "PAIN" else null)
                .putString("response.$day.energy", if (lowEnergy.isChecked) "LOW" else null)
                .putString("response.$day", when {
                    tired -> "TIRED"
                    lowEnergy.isChecked -> "LOW"
                    else -> null
                })
                .putString("coachBedtime", bedtime?.toString())
                .putString("coachMode", "$day:${CoachMode.entries[mode.selectedItemPosition].name}")
                .putString("coachShortDay", if (shorter.isChecked) day.toString() else null)
                .putString("coachLowEnergyDay", if (lowEnergy.isChecked) day.toString() else null)
                .putString("coachPainDay", if (pain.isChecked) day.toString() else null)
                .putString("coachFatigueDay", if (tired) day.toString() else null)
                .putString("coachLow", from).putString("coachHigh", to).apply()
        }
        dialog.dismiss()
        refresh()
    }
}
