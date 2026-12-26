package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.text.InputType
import android.util.AtomicFile
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.io.*
import java.util.UUID
import java.time.LocalDate

private fun Context.index() = getSharedPreferences("diary_index",Context.MODE_PRIVATE)
private fun Context.activeId() = index().getString("active","")!!
internal fun Context.diaryPrefs(name: String,mode: Int) = getSharedPreferences(name + activeId(),mode)

private fun Context.capture(id: String = activeId()): DiaryCopy = diaryStores.associateWith { name ->
    getSharedPreferences(name+id,Context.MODE_PRIVATE).all.mapValues { requireNotNull(it.value) }
}

private fun Context.stage(copy: DiaryCopy): String {
    copy.checked()
    val id = "_" + UUID.randomUUID()
    for ((name,data) in copy) {
        val prefs = getSharedPreferences(name+id,Context.MODE_PRIVATE)
        check(prefs.all.isEmpty())
        val edit = prefs.edit()
        for ((key,value) in data) when (value) {
            is Boolean -> edit.putBoolean(key,value)
            is Long -> edit.putLong(key,value)
            is Int -> edit.putInt(key,value)
            is String -> edit.putString(key,value)
            else -> error("typ")
        }
        check(edit.commit())
    }
    check(capture(id)==copy)
    return id
}

private fun InputStream.limited(): ByteArray = use {
    val result = ByteArrayOutputStream()
    val block = ByteArray(16384)
    while (true) {
        val size = read(block)
        if (size < 0) break
        require(size > 0 && result.size()+size <= MAX_ARCHIVE)
        result.write(block,0,size)
    }
    result.toByteArray()
}

internal fun reminderDue(enabled: Boolean, changes: Int, today: LocalDate, last: Long?) =
    enabled && changes >= 3 && (last == null || last <= today.minusDays(7).toEpochDay())

internal class LocalBackup(private val host: ComponentActivity) {
    private val local get() = AtomicFile(File(host.noBackupFilesDir,"diary.parmic"))
    private var working = false
    private fun toast(msg: String) = Toast.makeText(host,msg,Toast.LENGTH_LONG).show()
    private fun dialog() = AlertDialog.Builder(host)
    private fun <T> runJob(work: () -> T, done: (T) -> Unit) {
        if (working) return
        working = true
        val wait = dialog().setMessage("Kontroluji data…").setCancelable(false).show()
        host.lifecycleScope.launch {
            try {
                val value = withContext(Dispatchers.IO) { work() }
                if (!host.isDestroyed && !host.isFinishing) done(value)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { toast("Operace se nezdařila. Zkontroluj heslo, soubor a volné místo.") }
            finally {
                working = false
                if (!host.isDestroyed) wait.dismiss()
            }
        }
    }

    private val export = host.registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) runJob({
            val data = local.openRead().limited()
            requireNotNull(host.contentResolver.openOutputStream(uri,"wt")).use { it.write(data) }
            check(requireNotNull(host.contentResolver.openInputStream(uri)).limited().contentEquals(data))
        }) { toast("Soubor uložen a ověřen.") }
    }
    private val load = host.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) password(false) { pass ->
            runJob({ try {
                openDiary(requireNotNull(host.contentResolver.openInputStream(uri)).limited(),pass)
            } finally { pass.fill(' ') } },::preview)
        }
    }

    private fun password(create: Boolean, action: (CharArray) -> Unit) {
        val box = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
        fun field(title: String) = EditText(host).apply {
            hint = title
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSaveEnabled = false
            box.addView(this)
        }
        val first = field("Heslo • 12 až 256 znaků")
        val second = if (create) field("Zopakuj heslo") else null
        dialog().setTitle(if (create) "Nová místní záloha" else "Odemknout zálohu")
            .setMessage(if (create) "Nahradí poslední místní kopii. Bez hesla data neobnovíš. Pro přenos nebo ochranu před odinstalací pak vyber Exportovat kopii."
                else "Použij jen vlastní zálohu. Nejdřív se zobrazí porovnání.")
            .setView(box).setNegativeButton("Zrušit",null)
            .setPositiveButton(if (create) "Vytvořit" else "Ověřit") { _,_ ->
                val pass = first.text.toString()
                if (pass.length !in 12..256 || pass.isBlank() || (second != null && pass != second.text.toString()))
                    toast("Zkontroluj délku a shodu hesla.")
                else action(pass.toCharArray())
            }.show()
    }

    fun afterRoster(changes: Int) {
        if (working || host.isFinishing || host.isDestroyed) return
        val prefs = host.index()
        val today = LocalDate.now()
        if (!reminderDue(prefs.getBoolean("remindRoster", false), changes, today,
                prefs.all["lastReminder"] as? Long)) return
        prefs.edit().putLong("lastReminder", today.toEpochDay()).apply()
        dialog().setTitle("Rozpis uložen")
            .setMessage("Počet změněných dní • $changes. Chceš teď vytvořit novou šifrovanou zálohu?")
            .setNegativeButton("Teď ne", null)
            .setPositiveButton("Otevřít zálohy") { _,_ -> show() }.show()
    }

    fun show() {
        if (working) return
        val options = linkedMapOf<String,()->Unit>()
        options["Vytvořit místní zálohu"] = {
            password(true) { pass ->
                runJob({
                    try {
                        val original = host.capture()
                        val bytes = sealDiary(original,pass)
                        check(openDiary(bytes,pass)==original)
                        val file = local
                        val stream = file.startWrite()
                        try { stream.write(bytes); file.finishWrite(stream) }
                        catch (e: Exception) { file.failWrite(stream); throw e }
                        check(file.openRead().limited().contentEquals(bytes))
                    } finally { pass.fill(' ') }
                }) { toast("Místní záloha je ověřena. Můžeš ji exportovat.") }
            }
        }
        if (local.baseFile.exists()) {
            options["Exportovat kopii do souboru"] = { export.launch("Parmic-${java.time.LocalDate.now()}.parmic") }
            options["Obnovit místní kopii"] = {
                password(false) { pass ->
                    runJob({ try { openDiary(local.openRead().limited(),pass) } finally { pass.fill(' ') } },::preview)
                }
            }
        }
        options["Načíst zálohu ze souboru"] = { load.launch(arrayOf("*/*")) }
        host.index().getString("previous",null)?.let { previous ->
            options["Vrátit poslední obnovu"] = { runJob({ host.capture(previous).also { it.checked() } },::preview) }
        }
        val remind = host.index().getBoolean("remindRoster",false)
        options[if (remind) "Vypnout připomenutí po importu směn" else "Zapnout připomenutí po importu směn"] = {
            host.index().edit().putBoolean("remindRoster", !remind).apply()
            toast(if (remind) "Připomenutí vypnuto." else
                "Při importu alespoň tří změněných dní připomenu zálohu nejvýše jednou týdně.")
        }
        dialog().setTitle("Zálohy • deník, směny, cíle, váha a tréninky")
            .setItems(options.keys.toTypedArray()) { _,i -> options.values.elementAt(i)() }
            .setNegativeButton("Zavřít",null).show()
    }

    private fun preview(copy: DiaryCopy) {
        val current = host.capture()
        if ("running" in current.getValue("guided_session_v1")) return toast("Nejdřív dokonči trénink.")
        if (copy == current) return toast("Data jsou shodná. Nic jsem nezměnil.")
        val before = current.checked()
        val after = copy.checked()
        fun HistoryCheck.line() = "jídla $meals • směny $shifts • plány $plans • vážení $weights"
        val changes = diaryStores.sumOf { name ->
            val a = current.getValue(name)
            val b = copy.getValue(name)
            (a.keys + b.keys).count { a[it] != b[it] }
        }
        dialog().setTitle("Potvrď nahrazení dat")
            .setMessage("Teď • ${before.line()}\nZáloha • ${after.line()}\nZměněných položek úložiště • $changes\n\nNahradím celý místní deník, tréninky, cíle, jídelníček a nastavení ze zálohy. Novější záznamy v ní mohou chybět. Předchozí stav lze vrátit. Fotografie a soubory směn zůstávají jen odkazy. Health Connect ani oprávnění se nemění.")
            .setNegativeButton("Zrušit",null)
            .setPositiveButton("Nahradit data") { _,_ ->
                runJob({ host.stage(copy) }) { id ->
                    check(host.capture()==current)
                    val previous = host.activeId()
                    if (!host.index().edit().putString("previous",previous).putString("active",id).commit()) {
                        host.index().edit().putString("active",previous).commit()
                        error("zápis")
                    }
                    toast("Obnova dokončena.")
                    host.recreate()
                }
            }.show()
    }
}
