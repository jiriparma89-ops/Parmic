package cz.parma.fit

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.RadioButton
import android.view.View
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private fun lookupProduct(code: String): FoodProduct? {
    require(validEan(code))
    val fields = "product_name_cs,product_name,nutriments"
    val url = URL("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=$fields")
    val connection = url.openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 6000
        connection.readTimeout = 8000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "Parmic/0.5 (https://github.com/jiriparma89-ops/Parmic)")
        if (connection.responseCode == 404) return null
        check(connection.responseCode == 200)
        val result = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        val product = result.optJSONObject("product") ?: return null
        val nutrients = product.optJSONObject("nutriments") ?: return null
        val name = product.optString("product_name_cs").ifBlank { product.optString("product_name") }
        return foodProduct(name, nutrients.optDouble("energy-kcal_100g"), nutrients.optDouble("proteins_100g"))
    } finally {
        connection.disconnect()
    }
}

internal fun ComponentActivity.showFoodLookup(prefill: (FoodPortion) -> Unit) {
    val input = EditText(this).apply {
        hint = "EAN (8 nebo 13 číslic)"
        inputType = InputType.TYPE_CLASS_NUMBER
    }
    val dialog = AlertDialog.Builder(this)
        .setTitle("Vyhledat v Open Food Facts")
        .setMessage("Skener Google Play přečte kód v telefonu. Až klepnutím na „Odeslat EAN“ pošleš kód do Open Food Facts. Služba uvidí i tvou IP adresu. Fotografie a deník zůstanou v telefonu.")
        .setView(input)
        .setNegativeButton("Zrušit", null)
        .setNeutralButton("Skenovat", null)
        .setPositiveButton("Odeslat EAN", null)
        .show()
    val search = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
    val scan = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
    scan.setOnClickListener {
        val unavailable = "Skener není dostupný. Zadej EAN ručně."
        scan.isEnabled = false
        val before = input.text.toString()
        try {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8)
                .build()
            GmsBarcodeScanning.getClient(this, options).startScan().addOnCompleteListener { task ->
                if (!dialog.isShowing || isFinishing || isDestroyed) return@addOnCompleteListener
                scan.isEnabled = input.isEnabled
                if (task.isCanceled || !input.isEnabled || input.text.toString() != before) return@addOnCompleteListener
                val code = if (task.isSuccessful) task.result.rawValue.orEmpty() else ""
                when {
                    !task.isSuccessful -> input.error = unavailable
                    !validEan(code) -> input.error = "Nečitelný EAN. Zkus to znovu nebo zadej kód ručně."
                    else -> {
                        input.error = null
                        input.setText(code)
                        input.setSelection(code.length)
                    }
                }
            }
        } catch (_: RuntimeException) {
            scan.isEnabled = true
            input.error = unavailable
        }
    }
    search.setOnClickListener {
        val code = input.text.toString().trim()
        if (!validEan(code)) {
            input.error = "Zkontroluj délku a kontrolní číslici EAN."
            return@setOnClickListener
        }
        input.isEnabled = false
        scan.isEnabled = false
        search.isEnabled = false
        search.text = "Hledám…"
        lifecycleScope.launch {
            val product = try {
                withContext(Dispatchers.IO) { lookupProduct(code) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (dialog.isShowing) dialog.setMessage("Spojení se nezdařilo. Zkus znovu odeslat EAN do Open Food Facts nebo vyplň jídlo ručně.")
                return@launch
            } finally {
                input.isEnabled = true
                scan.isEnabled = true
                search.isEnabled = true
                search.text = "Odeslat EAN"
            }
            if (!dialog.isShowing || isFinishing || isDestroyed) return@launch
            if (product == null) {
                input.error = "Výrobek nebo jeho údaje chybí. Oprav EAN nebo vyplň jídlo ručně."
            } else {
                dialog.dismiss()
                showPortion(product, prefill)
            }
        }
    }
}

private fun ComponentActivity.showPortion(product: FoodProduct, prefill: (FoodPortion) -> Unit) {
    val amount = EditText(this).apply {
        hint = "Nejprve potvrď jednotku podle obalu"
        isEnabled = false
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
    }
    // Do not infer mass from the API field name or volume from package size.
    var basis: PortionBasis? = null
    val choices = RadioGroup(this).apply {
        orientation = RadioGroup.VERTICAL
    }
    val mass = RadioButton(this).apply { id = View.generateViewId(); text = "Údaje na obalu jsou na 100 g" }
    val volume = RadioButton(this).apply { id = View.generateViewId(); text = "Údaje na obalu jsou na 100 ml" }
    choices.addView(mass)
    choices.addView(volume)
    val content = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(choices)
        addView(amount)
    }
    val protein = product.protein?.let { "$it g bílkovin" } ?: "bílkoviny neuvedeny"
    val dialog = AlertDialog.Builder(this)
        .setTitle(product.name)
        .setMessage("Open Food Facts (ODbL) • ${product.kcal} kcal, $protein na 100 g nebo 100 ml.\n\nOvěř hodnoty i jejich jednotku podle obalu. Pokud jednotku nebo shodu hodnot neznáš, zruš dialog a zadej ověřené údaje ručně. Výpočet je odhad. Předvyplnění nahradí rozepsaný název, kalorie a bílkoviny.")
        .setView(content)
        .setNegativeButton("Zrušit", null)
        .setPositiveButton("Předvyplnit", null)
        .show()
    val confirm = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
    confirm.isEnabled = false
    choices.setOnCheckedChangeListener { _, checkedId ->
        val next = when (checkedId) {
            mass.id -> PortionBasis.MASS
            volume.id -> PortionBasis.VOLUME
            else -> null
        }
        // Switching units is not a conversion. Require a fresh amount.
        if (basis != next) amount.text.clear()
        basis = next
        amount.hint = next?.hint ?: "Nejprve potvrď jednotku podle obalu"
        amount.isEnabled = next != null
        confirm.isEnabled = next != null
        amount.error = null
    }
    confirm.setOnClickListener {
        val portion = product.portion(amount.text.toString(), basis)
        if (portion == null) amount.error = "Zadej kladné množství ve zvolené jednotce, například 125,5."
        else {
            prefill(portion)
            dialog.dismiss()
        }
    }
}
