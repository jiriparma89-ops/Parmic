package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.EditText
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

// Only hands a confirmed draft to the existing diary form. No direct storage,
// pantry subtraction or network food lookup. Registration belongs to onCreate or earlier.
internal class VoiceMeal(
    private val host: ComponentActivity,
    private val emptyDraft: () -> Boolean,
    private val prefill: (FoodPortion) -> Unit
) {
    private fun canFill(): Boolean {
        if (host.isFinishing || host.isDestroyed) return false
        if (emptyDraft()) return true
        Toast.makeText(host,"Nejdřív dokonči rozepsané jídlo. Nic jsem nepřepsal.",Toast.LENGTH_LONG).show()
        return false
    }

    private val launcher = host.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && canFill()) {
            val raw = runCatching {
                result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            }.getOrNull()
            review(raw.orEmpty())
        }
    }

    fun start() {
        if (!canFill()) return
        AlertDialog.Builder(host).setTitle("Nadiktovat jídlo")
            .setMessage("Řekni například „rýžová miska 300 g a banán“. Rozpoznám místní recepty, suroviny a jednoznačné uložené porce. Můžeš také diktovat samostatný EAN.\n\nHlas zpracuje aplikace pro rozpoznávání řeči v telefonu. Požádám ji o režim offline, ale může odeslat zvuk svému poskytovateli. Deník jí neposílám.")
            .setNeutralButton("Napsat") { _,_ -> review("") }
            .setNegativeButton("Zrušit",null)
            .setPositiveButton("Mluvit") { _,_ ->
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"cs-CZ")
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
                try {
                    launcher.launch(intent)
                } catch (_: RuntimeException) {
                    Toast.makeText(host,"Hlas není dostupný. Zadej jídlo textem.",Toast.LENGTH_LONG).show()
                    review("")
                }
            }.show()
    }

    private fun review(raw: String) {
        val input = EditText(host).apply { setText(raw); hint = "Např. 120 g banánu a jablko" }
        val dialog = AlertDialog.Builder(host).setTitle("Zkontroluj přepis")
            .setMessage("Oprav název nebo množství v gramech. Více položek odděl slovem „a“ nebo čárkou. EAN vyžaduje souhlas s vyhledáním. Bez shody můžeš přenést jen text a doplnit údaje z obalu.")
            .setView(input).setNegativeButton("Zrušit",null)
            .setNeutralButton("Jen text",null).setPositiveButton("Porce",null).show()
        fun transcript(): String? {
            val value = input.text.toString().trim()
            if (value.isNotEmpty() && value.length <= 220) return value
            input.error = "Zadej 1 až 220 znaků."
            return null
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val text = transcript() ?: return@setOnClickListener
            if (canFill()) prefill(FoodPortion(text,"",null))
            dialog.dismiss()
        }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val text = transcript() ?: return@setOnClickListener
            val ean = spokenEan(text)
            if (ean != null) {
                dialog.dismiss()
                host.showFoodLookup(ean) { portion ->
                    if (canFill()) AlertDialog.Builder(host).setTitle("Potvrď výrobek a porci")
                        .setMessage("${portion.name} • ${portion.kcal} kcal • " +
                            (portion.protein?.let { "$it g bílkovin" } ?: "bílkoviny neznámé"))
                        .setNegativeButton("Zrušit",null).setPositiveButton("Potvrdit porci") { _,_ ->
                            if (canFill()) prefill(portion)
                        }.show()
                }
                return@setOnClickListener
            }
            val foods = host.getSharedPreferences("parma_fit",Activity.MODE_PRIVATE).all["foods"] as? String
            val parts = dictatedParts(text,foods)
            if (parts == null) {
                input.error = "Bez úplné shody. Zkontroluj názvy, jednotky i porce. Použij nejvýše osm různých položek."
                return@setOnClickListener
            }
            val estimate = parts.combined()
            val lines = parts.joinToString("\n\n") { it.line }
            val protein = estimate.protein?.let { "$it g bílkovin" } ?: "bílkoviny neúplné"
            dialog.dismiss()
            AlertDialog.Builder(host).setTitle("Potvrď jídlo a porci")
                .setMessage("$lines\n\nCelkem odhadem ${estimate.kcal} kcal • $protein. Ověř složení i množství. Po potvrzení zkontroluj druh jídla a klepni na Uložit jídlo na dnešek.")
                .setNegativeButton("Upravit") { _,_ -> review(text) }
                .setPositiveButton("Potvrdit porci") { _,_ ->
                    if (canFill()) prefill(estimate)
                }.show()
        }
    }
}
