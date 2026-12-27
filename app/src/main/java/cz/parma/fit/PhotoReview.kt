package cz.parma.fit

import android.app.AlertDialog
import android.graphics.ImageDecoder
import android.net.Uri
import android.text.InputType
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun ComponentActivity.detectFood(uri: Uri): Map<PantryItem, String> {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val size = info.size
        val longest = maxOf(size.width, size.height)
        if (longest > 1600) decoder.setTargetSize(
            (size.width * 1600L / longest).toInt().coerceAtLeast(1),
            (size.height * 1600L / longest).toInt().coerceAtLeast(1)
        )
    }
    val image = InputImage.fromBitmap(bitmap, 0)
    val labels = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS).use { client ->
        Tasks.await(client.process(image)).map { it.text to it.confidence }
    }
    val text = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { client ->
        Tasks.await(client.process(image)).text
    }
    return ingredientHints(text, labels)
}

internal fun ComponentActivity.reviewFoodPhoto(uri: Uri, prefill: (PhotoPortion) -> Unit) {
    val progress = AlertDialog.Builder(this).setMessage("ML Kit čte fotografii v telefonu…")
        .setNegativeButton("Zrušit", null).show()
    lifecycleScope.launch {
        val hints = withContext(Dispatchers.IO) {
            try { detectFood(uri) } catch (_: Exception) { null }
        }
        if (!progress.isShowing || isFinishing || isDestroyed) return@launch
        progress.dismiss()
        val body = LinearLayout(this@reviewFoodPhoto).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (18 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        fun note(value: String) {
            body.addView(TextView(body.context).apply { text = value })
        }
        note(when {
            hints == null -> "Fotku se nepodařilo přečíst. Suroviny můžeš vyplnit ručně."
            hints.isEmpty() -> "Žádná shoda s podporovanými surovinami. Vyplň je ručně."
            else -> "Možné shody z obrazu a textu na fotce. Ověř druh i úpravu surovin."
        })
        note("Vyplň gramy pouze u potvrzených surovin pro jednu porci. Prázdné pole vynechám. Z fotky nelze určit hmotnost ani olej.")
        val fields = PantryItem.entries.sortedByDescending { it in hints.orEmpty() }.associateWith { item ->
            note(item.label + (hints?.get(item)?.let { " • $it" } ?: ""))
            EditText(body.context).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                hint = if (item in hints.orEmpty()) "Např. ${item.startGrams()} g • ověř vážením" else "Gramy (1–5000)"
                body.addView(this)
            }
        }
        val dialog = AlertDialog.Builder(body.context).setTitle("Kontrola surovin")
            .setView(ScrollView(body.context).apply { addView(body) })
            .setNegativeButton("Zrušit", null).setPositiveButton("Spočítat porci", null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val amounts = mutableMapOf<PantryItem, Int>()
            for ((item, field) in fields) {
                val raw = field.text.toString()
                if (raw.isBlank()) continue
                val grams = raw.toIntOrNull()
                if (grams == null || grams !in 1..5000) {
                    field.error = "Zadej 1 až 5000 g nebo nech prázdné."
                    return@setOnClickListener
                }
                amounts[item] = grams
            }
            if (amounts.isEmpty()) {
                Toast.makeText(body.context, "Potvrď alespoň jednu surovinu zadáním gramáže.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val portion = PhotoPortion(amounts)
            val permitted = runCatching {
                val raw = diaryPrefs("dinnerPlanV1",android.content.Context.MODE_PRIVATE).getString(PROFILE,null)
                readProfile(org.json.JSONObject(requireNotNull(raw))).choices()
            }.getOrNull()
            val summary = buildString {
                appendLine(portion.description)
                appendLine("≈ ${portion.kcal} kcal • bílkoviny ${portion.protein} g • sacharidy ${portion.carbs} g • tuky ${portion.fat} g")
                appendLine("USDA FoodData Central. Pouze zadané suroviny, bez přidaného oleje. Do deníku lze přenést název, kcal a bílkoviny.")
                if (permitted == null) appendLine("Pro tipy potvrď omezení v jídelníčku.")
                else appendLine("\nDalší nápady z místních receptů na jednu porci. Zkontroluj alergeny.")
                for (batch in portion.recipes().filter { it.dish in permitted.orEmpty() }) {
                    appendLine("\n${batch.dish.label} • ≈ ${batch.kcal} kcal")
                    appendLine(batch.perPlate.entries.joinToString { (item,g) -> "${item.label} $g g" })
                    val missing = shoppingList(listOf(batch), amounts)
                    if (missing.isNotEmpty()) appendLine("Chybí " + missing.entries.joinToString { (item,g) -> "${item.label} $g g" })
                    appendLine(batch.dish.method)
                }
            }
            AlertDialog.Builder(body.context).setTitle("Odhad zadané porce").setMessage(summary)
                .setNegativeButton("Upravit", null)
                .setPositiveButton("Předvyplnit porci") { _, _ ->
                    dialog.dismiss()
                    prefill(portion)
                }.show()
        }
    }
}
