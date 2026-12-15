package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CHECKS = "parmic_upgrade_counts_v1"

private suspend fun Context.currentCounts(): HistoryCheck {
    val granted = try {
        HealthConnectClient.getOrCreate(this).permissionController.getGrantedPermissions()
            .map { it.substringAfterLast('.') }.toSet()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) { null }
    fun read(name: String) = runCatching { getSharedPreferences(name, Context.MODE_PRIVATE).all }.getOrNull()
    return historyCheck(packageManager.getPackageInfo(packageName,0).longVersionCode,
        read("parma_fit"), read("parmic_manual_weight_kg"), granted)
}

private fun Context.previousCounts(): HistoryCheck? {
    val prefs = getSharedPreferences(CHECKS, Context.MODE_PRIVATE)
    if (!prefs.contains("version")) return null
    fun count(key: String) = prefs.getInt(key,-1).also { require(it >= 0) }
    return HistoryCheck(prefs.getLong("version",0L),count("foods"),count("shifts"),
        count("plans"),count("weights"),prefs.getStringSet("permissions",null)?.toSet(),
        listOf("foods","shifts","plans","weights").mapNotNull { key ->
            prefs.getString("sha256.$key", null)?.let { key to it }
        }.toMap())
}

// Only reached on an explicit tap. No access to editors for diary or health stores.
private fun Context.saveCheck(check: HistoryCheck): Boolean {
    require(check.readable)
    return getSharedPreferences(CHECKS, Context.MODE_PRIVATE).edit()
        .apply { check.fingerprints.forEach { (key, value) -> putString("sha256.$key", value) } }
        .putLong("version",check.version)
        .putInt("foods",requireNotNull(check.meals))
        .putInt("shifts",requireNotNull(check.shifts))
        .putInt("plans",requireNotNull(check.plans))
        .putInt("weights",requireNotNull(check.weights))
        .putStringSet("permissions",check.permissions).commit()
}

internal fun ComponentActivity.historyDialog(automatic: Boolean = false, install: (() -> Unit)? = null) {
    lifecycleScope.launch {
        val before = withContext(Dispatchers.IO) { runCatching { previousCounts() } }
        if (automatic && before.isSuccess && (before.getOrNull()?.version ?: Long.MAX_VALUE) >=
            packageManager.getPackageInfo(packageName,0).longVersionCode) return@launch
        val now = withContext(Dispatchers.IO) { currentCounts() }
        if (isFinishing || isDestroyed) return@launch
        val message = buildString {
            if (before.isFailure) appendLine("Uložený souhrn nelze přečíst.")
            append(now.report(before.getOrNull()))
            if (!automatic && now.readable && before.isSuccess) {
                append("\n\nPřed aktualizací můžeš uložit počty, otisky dat a seznam oprávnění pouze do telefonu. Nový souhrn nahradí předchozí. Není to záloha.")
            }
        }
        val builder = AlertDialog.Builder(this@historyDialog)
            .setTitle("Kontrola historie")
            .setMessage(message)
            .setNegativeButton("Zavřít", null)
        if (!automatic && now.readable && before.isSuccess) {
            builder.setPositiveButton(if (install == null) "Uložit souhrn" else "Uložit a pokračovat") { _, _ ->
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) { runCatching { saveCheck(now) }.getOrDefault(false) }
                    Toast.makeText(this@historyDialog, if (ok) "Souhrn uložen" else "Souhrn se nepodařilo uložit",
                        Toast.LENGTH_LONG).show()
                    if (ok && !isFinishing && !isDestroyed) install?.invoke()
                }
            }
        }
        builder.show()
    }
}
