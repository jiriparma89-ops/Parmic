package cz.parma.fit

import android.app.Activity
import android.provider.Settings
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest
import android.content.Intent
import android.app.AlertDialog
import java.net.HttpURLConnection
import java.net.URL
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.Paint
import android.graphics.Typeface
import android.content.Context
import android.view.ViewGroup
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import java.time.temporal.ChronoUnit
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var screen: LinearLayout
    private lateinit var summary: TextView
    private lateinit var stepsGraph: HourlyStepsChart
    private lateinit var stepsHeading: TextView
    private var reading = false
    private var selectedDate = LocalDate.now()
    private var period = 0 // 0=day, 1=week, 2=month
    private lateinit var dateHeading: TextView
    private lateinit var periodButtons: List<Button>
    private lateinit var shiftCalendar: LinearLayout
    private lateinit var shiftSelected: TextView
    private lateinit var shiftHistory: TextView
    private lateinit var shiftKind: Spinner
    private lateinit var shiftFile: TextView
    private lateinit var workoutHistory: TextView
    private lateinit var workoutKind: Spinner
    private lateinit var workoutMinutes: EditText
    private lateinit var workoutMinHr: EditText
    private lateinit var workoutMaxHr: EditText
    private lateinit var history: TextView
    private lateinit var photoLabel: TextView
    private lateinit var food: EditText
    private lateinit var calories: EditText
    private lateinit var protein: EditText
    private lateinit var meal: Spinner
    private var photoUri: String = ""
    private val permissions = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class)
    )
    private val permissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted -> if (granted.isEmpty()) toast("Oprávnění nebyla udělena") else readHealth() }
    private val photoLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri:Uri? ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_:Exception) {}
            photoUri=uri.toString()
            photoLabel.text="Fotografie vybrána"
        }
    }

    private val shiftFileLauncher=registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri:Uri? ->
        if(uri!=null) importShiftFile(uri)
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor=Color.rgb(12,19,30)
        window.navigationBarColor=Color.rgb(12,19,30)
        val scroll=ScrollView(this).apply { setBackgroundColor(Color.rgb(12,19,30)) }
        screen=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(28,38,28,40)
        }
        scroll.addView(screen)
        setContentView(scroll)
        header("PARMA FIT")
        label("PŘEHLED   •   Health Connect")
        val dateRow=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        val prev=Button(this).apply { text="‹"; setOnClickListener { shiftPeriod(-1) } }
        dateHeading=TextView(this).apply {
            gravity=android.view.Gravity.CENTER
            textSize=16f
            setTextColor(Color.WHITE)
            setOnClickListener {
                android.app.DatePickerDialog(this@MainActivity,{ _,y,m,d ->
                    selectedDate=LocalDate.of(y,m+1,d)
                    refreshPeriod()
                },selectedDate.year,selectedDate.monthValue-1,selectedDate.dayOfMonth).show()
            }
        }
        val next=Button(this).apply { text="›"; setOnClickListener { shiftPeriod(1) } }
        dateRow.addView(prev,LinearLayout.LayoutParams(0,dp(52),1f))
        dateRow.addView(dateHeading,LinearLayout.LayoutParams(0,dp(52),4f))
        dateRow.addView(next,LinearLayout.LayoutParams(0,dp(52),1f))
        screen.addView(dateRow)
        val tabs=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        periodButtons=listOf("Den","Týden","Měsíc").mapIndexed { index,name ->
            Button(this).apply {
                text=name
                setOnClickListener { period=index;refreshPeriod() }
                tabs.addView(this,LinearLayout.LayoutParams(0,dp(48),1f))
            }
        }
        screen.addView(tabs)
        updatePeriodHeading()
        stepsHeading=label("KROKY  •  načítám…")
        stepsHeading.textSize=29f
        stepsHeading.setTypeface(null,Typeface.BOLD)
        stepsHeading.setTextColor(Color.rgb(64,206,228))
        stepsGraph=HourlyStepsChart(this)
        screen.addView(stepsGraph,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(238)))
        summary=label("Načítám dostupné údaje…")
        summary.setPadding(dp(16),dp(16),dp(16),dp(16))
        summary.background=panel()
        summary.setLineSpacing(dp(5).toFloat(),1f)
        button("Obnovit údaje z Health Connect") { readHealth() }
        button("Spravovat oprávnění") { grant() }
        button("Zkontrolovat novou verzi") { checkForUpdate(true) }
        header("Rozpis směn")
        label("Vyber fotografii rozpisu z galerie nebo textový soubor. Aplikace se pokusí rozpoznat směny a před uložením je nechá zkontrolovat. PDF zatím zůstává pouze podkladem.")
        shiftFile=label("Zatím není nahraný rozpis")
        button("Zobrazit nahraný rozpis") { openShiftSource() }
        label("Po nahrání fotografie zkontroluj rozpoznané směny a potvrď uložení. Pokud tabulku nerozpoznám, směny opravíš přímo v kalendáři.")
        button("Nahrát fotografii rozpisu") { shiftFileLauncher.launch(arrayOf("image/*")) }
        button("Nahrát PDF nebo textový rozpis") {
            shiftFileLauncher.launch(arrayOf("application/pdf","text/plain","text/csv","application/csv"))
        }
        label("Textový rozpis: na každém řádku datum a směna, například 2026-12-14,R nebo 2026-12-15,N.")
        shiftCalendar=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            screen.addView(this)
        }
        shiftSelected=label("")
        shiftKind=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf("Ranní 06–18 (R2)","Noční 18–06 (N2)","Volno","SD – krátká směna 06–14","D – dovolená"))
            setBackgroundColor(Color.rgb(222,235,239))
            screen.addView(this)
        }
        button("Uložit / změnit směnu vybraného dne") { saveShift() }
        button("Smazat směnu vybraného dne") { deleteShift() }
        shiftHistory=label("")
        renderShifts()
        header("Plán tréninku")
        label("Ulož trénink pro vybraný den. Po synchronizaci porovnám skutečné aktivity z Health Connect.")
        workoutKind=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf("Běžecký pás","Spinning","Pás + posilování","Spinning + posilování","Posilování vlastní vahou"))
            setBackgroundColor(Color.rgb(222,235,239))
            screen.addView(this)
        }
        workoutMinutes=field("Délka tréninku (min)",true)
        workoutMinHr=field("Doporučený tep od (volitelné)",true)
        workoutMaxHr=field("Doporučený tep do (volitelné)",true)
        label("Tepová zóna je pouze orientační; pokud není individuálně nastavená, pole nech prázdná.")
        button("Uložit plán na vybraný den") { saveWorkout() }
        workoutHistory=label("Tréninky se načítají…")
        header("Přidat jídlo")
        meal=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf("Snídaně","Svačina","Oběd","Večeře","Ostatní"))
        }
        meal.setBackgroundColor(Color.rgb(222,235,239))
        screen.addView(meal)
        food=field("Co jsi jedl? (např. kaiserka se sýrem)",false)
        calories=field("Kalorie (kcal)",true)
        protein=field("Bílkoviny (g) – nepovinné",true)
        photoLabel=label("Bez fotografie")
        button("Vybrat fotografii jídla") { photoLauncher.launch(arrayOf("image/*")) }
        button("Uložit jídlo") { saveFood() }
        header("Dnešní záznamy")
        history=label("")
        renderHistory()
        readHealth()
        checkForUpdate(false)
    }

    override fun onResume() {
        super.onResume()
        if (::stepsGraph.isInitialized) readHealth()
    }

    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()

    private fun panel():GradientDrawable = GradientDrawable().apply {
        setColor(Color.rgb(24,36,51))
        cornerRadius=dp(18).toFloat()
        setStroke(dp(1),Color.rgb(40,56,74))
    }

    private fun header(t:String) {
        screen.addView(TextView(this).apply {
            text=t; textSize=25f; setTextColor(Color.WHITE); setTypeface(null,Typeface.BOLD); setPadding(0,dp(20),0,dp(14))
        })
    }
    private fun label(t:String):TextView {
        return TextView(this).apply {
            text=t; textSize=16f; setTextColor(Color.rgb(199,212,222)); setPadding(0,dp(8),0,dp(12)); screen.addView(this)
        }
    }
    private fun button(t:String, action:()->Unit) {
        screen.addView(Button(this).apply { text=t; setTextColor(Color.WHITE); setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(18,115,158))); setOnClickListener{action()} })
    }
    private fun field(hintText:String,numeric:Boolean):EditText {
        return EditText(this).apply {
            hint=hintText; setSingleLine(true); setTextColor(Color.WHITE); setHintTextColor(Color.rgb(160,177,192)); backgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(64,206,228))
            if (numeric) inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            screen.addView(this)
        }
    }
    private fun toast(t:String) { Toast.makeText(this,t,Toast.LENGTH_LONG).show() }
    private fun periodStart():LocalDate=when(period) {
        1 -> selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        2 -> selectedDate.withDayOfMonth(1)
        else -> selectedDate
    }
    private fun periodEnd():LocalDate=when(period) {
        1 -> periodStart().plusWeeks(1)
        2 -> periodStart().plusMonths(1)
        else -> selectedDate.plusDays(1)
    }
    private fun updatePeriodHeading() {
        val fmt=DateTimeFormatter.ofPattern("d. M. yyyy")
        dateHeading.text=when(period) {
            1 -> periodStart().format(fmt)+" – "+periodEnd().minusDays(1).format(fmt)
            2 -> selectedDate.format(DateTimeFormatter.ofPattern("LLLL yyyy",java.util.Locale("cs","CZ")))
            else -> selectedDate.format(fmt)
        }
        periodButtons.forEachIndexed { index,b -> b.alpha=if(index==period) 1f else .55f }
    }
    private fun shiftPeriod(direction:Int) {
        selectedDate=when(period) {
            1 -> selectedDate.plusWeeks(direction.toLong())
            2 -> selectedDate.plusMonths(direction.toLong())
            else -> selectedDate.plusDays(direction.toLong())
        }
        refreshPeriod()
    }
    private fun refreshPeriod() {
        updatePeriodHeading()
        renderHistory()
        if(::shiftHistory.isInitialized) renderShifts()
        if(::workoutHistory.isInitialized) renderWorkouts(emptyList(),null)
        readHealth()
    }
    private fun shiftPreferences()=getSharedPreferences("parma_fit",MODE_PRIVATE)

    private fun getStoredShifts():JSONObject {
        val raw=shiftPreferences().getString("shifts","{}") ?: "{}"
        return try { JSONObject(raw) } catch (_:Exception) { JSONObject() }
    }

    private fun shiftLabel(code:String)=when(code) {
        "R" -> "Ranní 06–18"
        "N" -> "Noční 18–06"
        "V" -> "Volno"
        "SD" -> "SD – krátká směna 06–14"
        "D" -> "Dovolená"
        else -> "Nezadáno"
    }

    private fun saveShift() {
        val value=when(shiftKind.selectedItemPosition) { 0 -> "R"; 1 -> "N"; 2 -> "V"; 3 -> "SD"; else -> "D" }
        val json=getStoredShifts()
        json.put(selectedDate.toString(),value)
        shiftPreferences().edit().putString("shifts",json.toString()).apply()
        renderShifts()
        toast("Směna uložena: "+selectedDate.format(DateTimeFormatter.ofPattern("d. M. yyyy")))
    }

    private fun deleteShift() {
        val json=getStoredShifts()
        json.remove(selectedDate.toString())
        shiftPreferences().edit().putString("shifts",json.toString()).apply()
        renderShifts()
        toast("Směna odstraněna")
    }

    private fun openShiftSource() {
        val source=shiftPreferences().getString("shift_file_uri",null)
        if(source==null) { toast("Nejdřív nahraj rozpis."); return }
        try {
            val uri=Uri.parse(source)
            val mime=contentResolver.getType(uri) ?: "*/*"
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri,mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (_:Exception) { toast("Podklad nelze otevřít. Nahraj ho prosím znovu.") }
    }

    private fun renderShifts() {
        if(!::shiftHistory.isInitialized || !::shiftCalendar.isInitialized) return
        val prefs=shiftPreferences()
        val json=getStoredShifts()
        val month=selectedDate.withDayOfMonth(1)
        val monthEnd=month.plusMonths(1)
        val fmt=DateTimeFormatter.ofPattern("d. M.",java.util.Locale("cs","CZ"))
        val days=mutableListOf<String>()
        var day=month
        while(day<monthEnd) {
            val value=json.optString(day.toString(),"")
            if(value.isNotEmpty()) days.add(day.format(fmt)+" • "+shiftLabel(value))
            day=day.plusDays(1)
        }
        val fileName=prefs.getString("shift_file_name",null)
        val count=prefs.getInt("shift_import_count",-1)
        shiftFile.text=if(fileName==null) {
            "Zatím není nahraný rozpis"
        } else {
            "Podklad: "+fileName+(if(count>=0) "\nPoslední potvrzený import: "+count+" směn" else "\nFotografie je uložená, směny však nemusí být rozpoznané.")
        }
        val selectedCode=json.optString(selectedDate.toString(),"")
        shiftSelected.text="Vybraný den: "+selectedDate.format(DateTimeFormatter.ofPattern("d. M. yyyy"))+
            " • "+shiftLabel(selectedCode)+"\nKlepni na den v kalendáři a níže směnu uprav."
        if(::shiftKind.isInitialized) shiftKind.setSelection(when(selectedCode) { "N" -> 1; "V" -> 2; "SD" -> 3; "D" -> 4; else -> 0 })
        shiftHistory.text=if(days.isEmpty()) {
            "V tomto měsíci zatím nejsou uložené žádné směny."
        } else {
            "Uloženo "+days.size+" dní v měsíci. Klepnutím na datum v kalendáři můžeš každou směnu změnit."
        }
        renderShiftCalendar(month,json)
    }

    private fun renderShiftCalendar(month:LocalDate,shifts:JSONObject) {
        shiftCalendar.removeAllViews()
        val navigation=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        val previous=Button(this).apply {
            text="‹"; setOnClickListener {
                selectedDate=selectedDate.plusMonths(-1).withDayOfMonth(1)
                period=0
                refreshPeriod()
            }
        }
        val monthTitle=TextView(this).apply {
            text=month.format(DateTimeFormatter.ofPattern("LLLL yyyy",java.util.Locale("cs","CZ")))
                .replaceFirstChar { it.titlecase(java.util.Locale("cs","CZ")) }
            setTextColor(Color.WHITE)
            textSize=17f
            gravity=android.view.Gravity.CENTER
        }
        val next=Button(this).apply {
            text="›"; setOnClickListener {
                selectedDate=selectedDate.plusMonths(1).withDayOfMonth(1)
                period=0
                refreshPeriod()
            }
        }
        navigation.addView(previous,LinearLayout.LayoutParams(0,dp(44),1f))
        navigation.addView(monthTitle,LinearLayout.LayoutParams(0,dp(44),4f))
        navigation.addView(next,LinearLayout.LayoutParams(0,dp(44),1f))
        shiftCalendar.addView(navigation)
        val weekdayTitles=listOf("Po","Út","St","Čt","Pá","So","Ne")
        val heading=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        weekdayTitles.forEach { title ->
            heading.addView(TextView(this).apply {
                text=title
                gravity=android.view.Gravity.CENTER
                setTextColor(Color.rgb(165,188,200))
                textSize=12f
            },LinearLayout.LayoutParams(0,dp(30),1f))
        }
        shiftCalendar.addView(heading)
        val first=month.minusDays((month.dayOfWeek.value-1).toLong())
        val cells=((month.lengthOfMonth()+month.dayOfWeek.value-2)/7+1)*7
        for(week in 0 until cells/7) {
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
            for(column in 0..6) {
                val date=first.plusDays((week*7+column).toLong())
                val sameMonth=date.month==month.month && date.year==month.year
                val code=shifts.optString(date.toString(),"")
                val selected=date==selectedDate
                val cell=TextView(this).apply {
                    text=date.dayOfMonth.toString()+(if(code.isNotEmpty()) "\n"+code else "\n·")
                    gravity=android.view.Gravity.CENTER
                    textSize=14f
                    setTextColor(when {
                        selected -> Color.rgb(10,25,34)
                        !sameMonth -> Color.rgb(92,112,127)
                        code.isNotEmpty() -> Color.rgb(75,213,231)
                        else -> Color.WHITE
                    })
                    background=GradientDrawable().apply {
                        cornerRadius=dp(8).toFloat()
                        setColor(if(selected) Color.rgb(76,208,228) else if(code.isNotEmpty() && sameMonth) Color.rgb(30,53,70) else Color.rgb(19,31,45))
                    }
                    setOnClickListener {
                        selectedDate=date
                        period=0
                        refreshPeriod()
                    }
                }
                row.addView(cell,LinearLayout.LayoutParams(0,dp(53),1f).apply {
                    setMargins(dp(1),dp(1),dp(1),dp(1))
                })
            }
            shiftCalendar.addView(row)
        }
    }

    private fun importShiftFile(uri:Uri) {
        try {
            // Keep access to the chosen document without uploading private shift data.
            try { contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_:Exception) {}
            var name="Rozpis směn"
            contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { cursor ->
                if(cursor.moveToFirst()) name=cursor.getString(0) ?: name
            }
            val mime=contentResolver.getType(uri) ?: ""
            val textFile=mime.startsWith("text/") || name.endsWith(".csv",true) || name.endsWith(".txt",true)
            if(mime.startsWith("image/")) {
                shiftPreferences().edit().putString("shift_file_uri",uri.toString())
                    .putString("shift_file_name",name).apply()
                shiftPreferences().edit().remove("shift_import_count").apply()
                renderShifts()
                recognizeShiftPhoto(uri)
                return
            }
            if(!textFile) {
                shiftPreferences().edit().putString("shift_file_uri",uri.toString())
                    .putString("shift_file_name",name).apply()
                shiftPreferences().edit().remove("shift_import_count").apply()
                renderShifts()
                toast("Podklad uložen. PDF zatím neumím automaticky převést na směny; lze ho zobrazit a směny zadat ručně.")
                return
            }
            val raw=contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText().take(100000) } ?: ""
            previewShiftImport(raw,name,uri)

        } catch(e:Exception) { toast("Soubor se nepodařilo načíst: "+(e.message ?: "")) }
    }

    private fun recognizeShiftPhoto(uri:Uri) {
        try {
            val img=InputImage.fromFilePath(this,uri)
            val client=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            client.process(img).addOnSuccessListener { result ->
                client.close()
                if(result.text.isBlank()) {
                    AlertDialog.Builder(this).setTitle("Směny se nepodařilo rozpoznat")
                        .setMessage("Fotografie je uložená jako podklad. Zkus ostřejší snímek nebo doplň směny klepnutím na dny v kalendáři.")
                        .setPositiveButton("Rozumím",null).show()
                } else {
                    val detected=parseShiftTable(result)
                    if(detected.isNotEmpty()) {
                        confirmShiftImport(detected,"Fotografie rozpisu",uri)
                    } else {
                        previewShiftImport(result.text,"Fotografie rozpisu",uri)
                    }
                }
            }.addOnFailureListener { error ->
                client.close()
                toast("Rozpoznání fotografie se nepodařilo: "+(error.message ?: ""))
            }
        } catch(e:Exception) {
            toast("Fotografii nelze otevřít: "+(e.message ?: ""))
        }
    }

    // Interpret tabular OCR by column position rather than expecting dates
    // and shifts adjacent in text. Supports a header numbered 1..31 and an
    // adjacent first shift row containing R2 / N2 / SD. Other spreadsheet rows
    // (hours, holiday balances) are not treated as work shifts.
    private fun parseShiftTable(recognized:com.google.mlkit.vision.text.Text):Map<String,String> {
        data class Token(val word:String,val x:Float,val y:Float,val h:Float)
        val tokens=recognized.textBlocks.flatMap { block ->
            block.lines.flatMap { line ->
                line.elements.mapNotNull { item ->
                    item.boundingBox?.let { box ->
                        Token(item.text.trim().uppercase(java.util.Locale.ROOT),
                            box.exactCenterX(),box.exactCenterY(),box.height().toFloat())
                    }
                }
            }
        }
        if(tokens.isEmpty()) return emptyMap()
        // Some OCR versions split "R2" into separate elements. Combine only
        // spatially adjacent pieces on the same row.
        val normalized=tokens.toMutableList()
        for(t in tokens) {
            if(t.word !in listOf("R","N","S")) continue
            val neighbor=tokens.filter {
                it!==t && kotlin.math.abs(it.y-t.y)<t.h*.65f &&
                    it.x>t.x && it.x-t.x<t.h*2.7f
            }.minByOrNull { it.x-t.x } ?: continue
            val combined=t.word+neighbor.word
            if(combined in listOf("R2","N2","SD")) {
                normalized.add(Token(combined,(t.x+neighbor.x)/2f,t.y,t.h))
            }
        }
        val dates=normalized.mapNotNull { item ->
            val number=item.word.toIntOrNull()
            if(number!=null && number in 1..31) number to item else null
        }
        if(dates.size<8) return emptyMap()
        // Search the densest single row of day numbers. Repeated numeric
        // hour values elsewhere in the image are rejected by sequence order.
        var best:List<Pair<Int,Token>> = emptyList()
        for(candidate in dates) {
            val row=dates.filter {
                kotlin.math.abs(it.second.y-candidate.second.y)<candidate.second.h*.85f
            }.sortedBy { it.second.x }
            val unique=row.distinctBy { it.first }
            val increasing=unique.zipWithNext().count { (a,b) -> b.first==a.first+1 }
            if(increasing>=8 && unique.size>best.size) best=unique
        }
        if(best.size<10) return emptyMap()
        val days=best.sortedBy { it.second.x }
        val headerY=days.map { it.second.y }.sorted()[days.size/2]
        val medianHeight=days.map { it.second.h }.sorted()[days.size/2].coerceAtLeast(8f)
        val shiftTokens=normalized.filter {
            it.word in listOf("R2","N2","SD","R","N","V") &&
            it.y>headerY+medianHeight*.6f &&
            it.y<headerY+medianHeight*5.5f
        }
        if(shiftTokens.isEmpty()) return emptyMap()
        // First populated shift row only; later D values may represent
        // vacations or bookkeeping and must not silently overwrite it.
        val rowY=shiftTokens.minOf { it.y }
        val firstRow=shiftTokens.filter { kotlin.math.abs(it.y-rowY)<medianHeight*1.35f }
        val monthText=recognized.text.uppercase(java.util.Locale.ROOT)
        val monthIndex=mapOf(
            "LEDEN" to 1,"ÚNOR" to 2,"BREZEN" to 3,"BŘEZEN" to 3,
            "DUBEN" to 4,"KVĚTEN" to 5,"CERVEN" to 6,"ČERVEN" to 6,
            "ČERVENEC" to 7,"SRPEN" to 8,"ZÁŘÍ" to 9,"ZARI" to 9,
            "ŘÍJEN" to 10,"RIJEN" to 10,"LISTOPAD" to 11,
            "PROSINEC" to 12
        ).entries.firstOrNull { monthText.contains(it.key) }?.value ?: selectedDate.monthValue
        val year=Regex("""20\d{2}""").find(monthText)?.value?.toIntOrNull() ?: selectedDate.year
        val month=try { LocalDate.of(year,monthIndex,1) } catch (_:Exception) { return emptyMap() }
        val result=linkedMapOf<String,String>()
        for(token in firstRow) {
            val nearest=days.minByOrNull { kotlin.math.abs(it.second.x-token.x) } ?: continue
            val spacing=days.zipWithNext().map { (a,b) -> b.second.x-a.second.x }
                .filter { it>0 }.sorted()
            val typical=spacing.getOrNull(spacing.size/2) ?: medianHeight*3f
            if(kotlin.math.abs(token.x-nearest.second.x)>typical*.48f) continue
            val day=nearest.first
            if(day>month.lengthOfMonth()) continue
            val code=when(token.word) {
                "R2","R" -> "R"
                "N2","N" -> "N"
                "SD" -> "SD"
                "V" -> "V"
                else -> continue
            }
            result[month.withDayOfMonth(day).toString()]=code
        }
        if(result.size<3) return emptyMap()
        // User confirmed: blank cells on the main shift row represent free days.
        // Fill the fully recognized month first. Never import vacation from a
        // different row of the spreadsheet, since it may belong to a colleague.
        val complete=linkedMapOf<String,String>()
        for(day in 1..month.lengthOfMonth()) {
            val date=month.withDayOfMonth(day).toString()
            complete[date]=result[date] ?: "V"
        }
        return complete
    }

    private fun previewShiftImport(raw:String,name:String,uri:Uri) {
        val editable=EditText(this).apply {
            setText(raw)
            minLines=5
            maxLines=15
            inputType=android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(20),dp(10),dp(20),dp(10))
        }
        AlertDialog.Builder(this).setTitle("Zkontroluj přečtené směny")
            .setMessage("Oprav rozpoznaný text. Podporovaný formát: 14.12.2026 R nebo 2026-12-15 N. R = ranní, N = noční, V = volno. Z tabulkových fotek mohou chybět dny.")
            .setView(editable)
            .setNegativeButton("Zrušit",null)
            .setPositiveButton("Vyhodnotit") { _,_ ->
                val parsed=parseShiftText(editable.text.toString())
                if(parsed.isEmpty()) {
                    AlertDialog.Builder(this)
                        .setTitle("Žádné jednoznačné směny")
                        .setMessage("Nebylo možné spolehlivě spojit data a směny. Zkontroluj fotku nebo zadej směny ručně.")
                        .setPositiveButton("OK",null).show()
                } else confirmShiftImport(parsed,name,uri)
            }.show()
    }

    private fun parseShiftText(raw:String):Map<String,String> {
        val parsed=linkedMapOf<String,String>()
        val pattern=Regex(
            """(?i)(?<!\d)(\d{4}-\d{1,2}-\d{1,2}|\d{1,2}\.\s*\d{1,2}\.(?:\s*\d{4})?)\s*[,;:\t \-]+\s*(rann[ií]|no[cč]n[ií]|volno|R2|N2|SD|[RNVD])\b"""
        )
        for(line in raw.lines()) {
            val match=pattern.find(line) ?: continue
            val dateText=match.groupValues[1].replace(" ","")
            val day=try {
                if(dateText.contains("-")) {
                    val pieces=dateText.split("-").map { it.toInt() }
                    LocalDate.of(pieces[0],pieces[1],pieces[2])
                } else {
                    val pieces=dateText.trimEnd('.').split(".").map { it.toInt() }
                    LocalDate.of(pieces.getOrElse(2){selectedDate.year},pieces[1],pieces[0])
                }
            } catch (_:Exception) { continue }
            val code=when(match.groupValues[2].lowercase(java.util.Locale.ROOT)) {
                "r","r2","ranni","ranní" -> "R"
                "n","n2","nocni","nočni","noční" -> "N"
                "sd" -> "SD"
                "d" -> "D"
                else -> "V"
            }
            parsed[day.toString()]=code
        }
        return parsed
    }

    private fun confirmShiftImport(parsed:Map<String,String>,name:String,uri:Uri) {
        // OCR results are editable before any changes are persisted.
        val rows=parsed.entries.sortedBy { it.key }.joinToString("\n") { (day,code) ->
            "$day $code"
        }
        val input=EditText(this).apply {
            setText(rows)
            minLines=7
            maxLines=18
            inputType=android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setPadding(dp(20),dp(12),dp(20),dp(12))
        }
        val dialog=AlertDialog.Builder(this)
            .setTitle("Upravit rozpoznané směny")
            .setMessage("Před uložením můžeš opravit, přidat nebo smazat celý řádek. Jeden den na řádek: 2026-12-14 R, 2026-12-15 N nebo 2026-12-16 V. R/R2 = ranní, N/N2 = noční, SD = krátká směna 06:00–14:00, D = dovolená, V = volno. Prázdné dny z tabulky vyplním jako volno. U tabulek zkontroluj, zda D patří do tvého řádku, ne kolegovi. Nic se neuloží bez potvrzení.")
            .setView(input)
            .setNegativeButton("Zrušit",null)
            .setPositiveButton("Potvrdit a uložit",null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val lines=input.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
                val accepted=linkedMapOf<String,String>()
                var invalid:String?=null
                for(line in lines) {
                    // Require exactly one date + shift: don't silently omit bad rows.
                    val parsedLine=parseShiftText(line)
                    val validSyntax=Regex(
                        """(?i)^(\d{4}-\d{1,2}-\d{1,2}|\d{1,2}\.\s*\d{1,2}\.(?:\s*\d{4})?)\s+(R2|N2|SD|[RNVD]|rann[ií]|no[cč]n[ií]|volno)$"""
                    ).matches(line)
                    if(!validSyntax || parsedLine.size!=1) {
                        invalid=line
                        break
                    }
                    val (day,code)=parsedLine.entries.first()
                    if(accepted.containsKey(day)) {
                        invalid="Duplicitní datum: $day"
                        break
                    }
                    accepted[day]=code
                }
                when {
                    lines.isEmpty() -> toast("Rozpis je prázdný. Přidej alespoň jeden den nebo import zruš.")
                    invalid!=null -> {
                        input.error="Zkontroluj řádek: $invalid"
                        toast("Oprav řádek: $invalid")
                    }
                    else -> {
                        val prefs=shiftPreferences()
                        val json=getStoredShifts()
                        accepted.forEach { (day,code) -> json.put(day,code) }
                        prefs.edit().putString("shifts",json.toString())
                            .putString("shift_file_uri",uri.toString())
                            .putString("shift_file_name",name)
                            .putInt("shift_import_count",accepted.size).apply()
                        // Move to the first imported date so the result is visible.
                        selectedDate=LocalDate.parse(accepted.keys.minOrNull()!!)
                        period=0
                        refreshPeriod()
                        dialog.dismiss()
                        toast("Potvrzeno a uloženo "+accepted.size+" směn. Další změny uděláš v kalendáři.")
                    }
                }
            }
        }
        dialog.show()
    }

    private fun saveWorkout() {
        if(period!=0) { toast("Nejdřív vyber konkrétní den."); return }
        val minutes=workoutMinutes.text.toString().toIntOrNull()
        val low=workoutMinHr.text.toString().toIntOrNull()
        val high=workoutMaxHr.text.toString().toIntOrNull()
        if(minutes==null || minutes !in 5..240) { toast("Zadej délku 5 až 240 minut.");return }
        if((low!=null || high!=null) && (low==null || high==null || low !in 40..210 || high !in 41..230 || low>=high)) {
            toast("Zadej platné tepové rozmezí nebo obě pole nech prázdná.");return
        }
        val prefs=getSharedPreferences("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("workouts","[]")) } catch (_:Exception) { JSONArray() }
        arr.put(JSONObject().apply {
            put("day",selectedDate.toString());put("kind",workoutKind.selectedItem.toString())
            put("minutes",minutes)
            if(low!=null && high!=null) { put("lowHr",low);put("highHr",high) }
        })
        prefs.edit().putString("workouts",arr.toString()).apply()
        renderWorkouts(emptyList(),null)
        readHealth()
        toast("Trénink uložen")
    }

    private fun renderWorkouts(exercises:List<ExerciseSessionRecord>, heartRates:List<HeartRateRecord>?) {
        val prefs=getSharedPreferences("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("workouts","[]")) } catch (_:Exception) { JSONArray() }
        val plans=(0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.filter {
            val d=try { LocalDate.parse(it.optString("day")) } catch (_:Exception) { null }
            d!=null && d>=periodStart() && d<periodEnd()
        }
        val zone=ZoneId.systemDefault()
        val rows=mutableListOf<String>()
        for(plan in plans) {
            val day=plan.optString("day")
            val kind=plan.optString("kind")
            val minutes=plan.optInt("minutes")
            val desired=if(plan.has("lowHr")) " • cílový tep "+plan.optInt("lowHr")+"–"+plan.optInt("highHr") else ""
            // A match is a suggestion, not proof: confirm the chosen activity in a later version.
            val sameDay=exercises.filter { it.startTime.atZone(zone).toLocalDate().toString()==day }
            val match=sameDay.minByOrNull { kotlin.math.abs(Duration.between(it.startTime,it.endTime).toMinutes()-minutes) }
            val actual=if(match==null) "Zatím nespárováno" else {
                val actualMinutes=Duration.between(match.startTime,match.endTime).toMinutes()
                val pulse=heartRates?.flatMap { it.samples }?.filter { it.time>=match.startTime && it.time<=match.endTime }
                    ?.takeIf { it.isNotEmpty() }?.let { samples ->
                        val average=samples.map { it.beatsPerMinute }.average().roundToInt()
                        " • průměr TF "+average+" tep/min"
                    } ?: ""
                "Možná odpovídající aktivita: "+actualMinutes+" min"+pulse
            }
            rows.add(day+" • "+kind+" • plán "+minutes+" min"+desired+"\n"+actual)
        }
        val imported=exercises.sortedByDescending { it.startTime }.take(8).map { activity ->
            val start=activity.startTime.atZone(zone)
            val mins=Duration.between(activity.startTime,activity.endTime).toMinutes()
            val samples=heartRates?.flatMap { it.samples }?.filter {
                it.time>=activity.startTime && it.time<=activity.endTime
            }
            val pulse=if(samples==null) " • tep: bez oprávnění" else if(samples.isEmpty()) " • tep není dostupný"
                else " • průměr TF "+samples.map { it.beatsPerMinute }.average().roundToInt()+" tep/min"+
                    " • max "+samples.maxOf { it.beatsPerMinute }
            start.format(DateTimeFormatter.ofPattern("d. M. HH:mm"))+" • aktivita "+mins+" min"+pulse
        }
        workoutHistory.text="NAPLÁNOVÁNO\n"+(if(rows.isEmpty()) "Žádné tréninky pro období" else rows.joinToString("\n\n"))+
            "\n\nZAZNAMENANÉ AKTIVITY\n"+(if(imported.isEmpty()) "Žádné dostupné aktivity" else imported.joinToString("\n\n"))+
            "\n\nData jsou z Health Connect po synchronizaci; původ Garmin není zaručen. Spárování je jen orientační."
    }

    private fun saveFood() {
        val name=food.text.toString().trim()
        val kcal=calories.text.toString().toDoubleOrNull()
        if (name.isBlank() || kcal==null || kcal<0) {
            toast("Doplň název jídla a kalorie"); return
        }
        val prefs=getSharedPreferences("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("foods","[]")) } catch (_:Exception) { JSONArray() }
        arr.put(JSONObject().apply {
            put("day",LocalDate.now().toString());put("time",LocalTime.now().toString().take(5))
            put("meal",meal.selectedItem.toString());put("name",name)
            put("kcal",kcal);put("protein",protein.text.toString().toDoubleOrNull() ?: 0.0)
            put("photo",photoUri)
        })
        prefs.edit().putString("foods",arr.toString()).apply()
        food.text.clear();calories.text.clear();protein.text.clear()
        photoUri="";photoLabel.text="Bez fotografie"
        renderHistory()
        toast("Jídlo uloženo")
    }
    private fun renderHistory() {
        val prefs=getSharedPreferences("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("foods","[]")) } catch (_:Exception) { JSONArray() }
        val items=mutableListOf<String>()
        var total=0.0;var prot=0.0
        for(i in 0 until arr.length()) {
            val x=arr.optJSONObject(i) ?: continue
            val entryDate=try { LocalDate.parse(x.optString("day")) } catch (_:Exception) { continue }
            if(entryDate<periodStart() || entryDate>=periodEnd()) continue
            total+=x.optDouble("kcal");prot+=x.optDouble("protein")
            items.add(x.optString("time")+" • "+x.optString("meal")+" • "+
                x.optString("name")+" • "+x.optDouble("kcal").roundToInt()+" kcal"+
                (if(x.optString("photo").isNotEmpty()) " 📷" else ""))
        }
        history.text="Za zvolené období: "+total.roundToInt()+" kcal • "+prot.roundToInt()+" g bílkovin\n\n"+
            (if(items.isEmpty()) "Zatím žádná jídla" else items.joinToString("\n\n"))
    }

    private data class RemoteApk(
        val tag:String, val page:String, val assetUrl:String,
        val checksumUrl:String?
    )

    private fun isPreviewChannel()=packageName.endsWith(".preview")

    private fun fetchReleaseText(url:String,maxBytes:Int=256_000):String {
        val conn=URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout=10000
        conn.readTimeout=10000
        conn.setRequestProperty("Accept","application/vnd.github+json")
        conn.setRequestProperty("User-Agent","Parmic-Updater")
        try {
            if(conn.responseCode !in 200..299) throw IllegalStateException("HTTP "+conn.responseCode)
            return conn.inputStream.bufferedReader().use { it.readText().take(maxBytes) }
        } finally { conn.disconnect() }
    }

    private fun numericVersion(tag:String):List<Int>? {
        val version=tag.removePrefix("preview-v").removePrefix("stable-v")
        val numbers=version.split(".")
        if(numbers.size!=3) return null
        return numbers.map { it.toIntOrNull() ?: return null }
    }

    private fun checkForUpdate(showNoUpdates:Boolean) {
        lifecycleScope.launch {
            try {
                val current=packageManager.getPackageInfo(packageName,0).versionName
                    ?.substringBefore("-") ?: "0.5"
                val installed=numericVersion("stable-v"+current) ?: listOf(0,5,0)
                val remote=withContext(Dispatchers.IO) {
                    val releases=JSONArray(fetchReleaseText(
                        "https://api.github.com/repos/jiriparma89-ops/Parmic/releases?per_page=50"))
                    val channel=if(isPreviewChannel()) "preview-v" else "stable-v"
                    val apkName=if(isPreviewChannel()) "Parmic-Preview.apk" else "Parmic.apk"
                    val found=mutableListOf<RemoteApk>()
                    for(i in 0 until releases.length()) {
                        val release=releases.optJSONObject(i) ?: continue
                        if(release.optBoolean("draft",false)) continue
                        val tag=release.optString("tag_name")
                        if(!tag.startsWith(channel) || numericVersion(tag)==null) continue
                        val assets=release.optJSONArray("assets") ?: continue
                        var apk:String?=null
                        var checksum:String?=null
                        for(j in 0 until assets.length()) {
                            val entry=assets.optJSONObject(j) ?: continue
                            val name=entry.optString("name")
                            val url=entry.optString("browser_download_url")
                            if(!url.startsWith("https://github.com/jiriparma89-ops/Parmic/releases/download/")) continue
                            if(name==apkName) apk=url
                            if(name==apkName+".sha256") checksum=url
                        }
                        val page=release.optString("html_url")
                        if(apk!=null && page.startsWith("https://github.com/jiriparma89-ops/Parmic/releases/tag/")) {
                            found.add(RemoteApk(tag,page,apk,checksum))
                        }
                    }
                    found.maxWithOrNull(Comparator { x,y ->
                        val vx=numericVersion(x.tag) ?: listOf(0,0,0)
                        val vy=numericVersion(y.tag) ?: listOf(0,0,0)
                        for(k in 0..2) if(vx[k]!=vy[k]) return@Comparator vx[k].compareTo(vy[k])
                        0
                    })
                }
                if(remote==null || numericVersion(remote.tag)!!.zip(installed)
                        .firstOrNull { it.first!=it.second }?.let { it.first>it.second } != true) {
                    if(showNoUpdates) toast("Pro "+(if(isPreviewChannel()) "Preview" else "Parmic")+" není novější vydaná verze.")
                    return@launch
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Nová verze "+(if(isPreviewChannel()) "Parmic Preview" else "Parmic"))
                    .setMessage("K dispozici je "+remote.tag+". Stáhnu APK a Android se tě zeptá na instalaci. Tvá uložená data zůstanou zachována pouze při aktualizaci stejného balíčku se stejným podpisem.")
                    .setNegativeButton("Později",null)
                    .setNeutralButton("Stránka vydání") { _,_ ->
                        startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(remote.page)))
                    }
                    .setPositiveButton("Stáhnout a aktualizovat") { _,_ ->
                        downloadAndInstall(remote)
                    }.show()
            } catch(e:Exception) {
                if(showNoUpdates) toast("Kontrola aktualizací selhala: "+(e.message ?: "neznámá chyba"))
            }
        }
    }

    private fun downloadAndInstall(release:RemoteApk) {
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Povolit instalaci aktualizace")
                .setMessage("Android vyžaduje povolení instalace z Parmic. Po povolení se vrať do aplikace a klepni znovu na Zkontrolovat novou verzi. Bez tvého potvrzení nic neinstaluji.")
                .setNegativeButton("Zrušit",null)
                .setPositiveButton("Otevřít nastavení") { _,_ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:"+packageName)))
                }.show()
            return
        }
        toast("Stahuji aktualizaci…")
        lifecycleScope.launch {
            try {
                val archive=withContext(Dispatchers.IO) {
                    val folder=File(cacheDir,"updates").apply { mkdirs() }
                    val output=File(folder,"parmic-update.apk")
                    val conn=URL(release.assetUrl).openConnection() as HttpURLConnection
                    conn.connectTimeout=15000
                    conn.readTimeout=30000
                    conn.instanceFollowRedirects=true
                    try {
                        if(conn.responseCode !in 200..299) throw IllegalStateException("Stažení: HTTP "+conn.responseCode)
                        val max=180L*1024*1024
                        var bytes=0L
                        val digest=MessageDigest.getInstance("SHA-256")
                        conn.inputStream.use { input ->
                            output.outputStream().use { out ->
                                val buf=ByteArray(32768)
                                while(true) {
                                    val count=input.read(buf)
                                    if(count<0) break
                                    bytes+=count
                                    if(bytes>max) throw IllegalStateException("APK je příliš velké")
                                    digest.update(buf,0,count)
                                    out.write(buf,0,count)
                                }
                            }
                        }
                        if(bytes<10_000) throw IllegalStateException("Stažený APK soubor je neúplný")
                        val sha=digest.digest().joinToString("") { "%02x".format(it) }
                        if(release.checksumUrl!=null) {
                            val expected=fetchReleaseText(release.checksumUrl,1000)
                                .trim().split(Regex("""\s+""")).firstOrNull()?.lowercase()
                            if(expected!=sha) throw IllegalStateException("Kontrolní součet APK nesouhlasí")
                        }
                        val info=packageManager.getPackageArchiveInfo(output.absolutePath,0)
                            ?: throw IllegalStateException("Stažený soubor není platné APK")
                        if(info.packageName!=packageName) throw IllegalStateException("APK patří jiné aplikaci")
                        val installed=packageManager.getPackageInfo(packageName,0)
                        val newCode=info.longVersionCode
                        val oldCode=installed.longVersionCode
                        if(newCode<=oldCode) throw IllegalStateException("Stažená verze není novější")
                        output
                    } catch(e:Exception) {
                        output.delete()
                        throw e
                    } finally { conn.disconnect() }
                }
                val uri=FileProvider.getUriForFile(
                    this@MainActivity,packageName+".updates",archive)
                val install=Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri,"application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(install)
                toast("Potvrď instalaci v Androidu.")
            } catch(e:Exception) {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Aktualizaci se nepodařilo nainstalovat")
                    .setMessage((e.message ?: "Neznámá chyba")+
                        "\nPůvodní aplikace zůstala zachována. Nic neodinstalovávej.")
                    .setPositiveButton("OK",null).show()
            }
        }
    }

    private fun grant() {
        if (HealthConnectClient.getSdkStatus(this)!=HealthConnectClient.SDK_AVAILABLE) {
            toast("Health Connect není dostupný");return
        }
        lifecycleScope.launch {
            try {
                val client=HealthConnectClient.getOrCreate(this@MainActivity)
                val missing=permissions-client.permissionController.getGrantedPermissions()
                if(missing.isNotEmpty()) permissionLauncher.launch(missing)
                else toast("Přístup již povolen")
            }catch(e:Exception){toast("Chyba oprávnění: "+e.message)}
        }
    }
    private fun readHealth() {
        if (reading || !::stepsGraph.isInitialized) return
        if(HealthConnectClient.getSdkStatus(this)!=HealthConnectClient.SDK_AVAILABLE) {
            summary.text="Health Connect není dostupný"; return
        }
        reading=true
        lifecycleScope.launch {
            try {
                val client=HealthConnectClient.getOrCreate(this@MainActivity)
                val granted=client.permissionController.getGrantedPermissions()
                if (!granted.contains(HealthPermission.getReadPermission(StepsRecord::class))) {
                    summary.text="Povol čtení kroků v Health Connect."
                    return@launch
                }
                val zone=ZoneId.systemDefault()
                val start=periodStart().atStartOfDay(zone).toInstant()
                val now=Instant.now()
                val end=minOf(now,periodEnd().atStartOfDay(zone).toInstant())
                if (start>=end) {
                    stepsHeading.text="KROKY  •  bez údajů"
                    stepsGraph.visibility=View.GONE
                    summary.text="Vybrané období je v budoucnosti."
                    renderWorkouts(emptyList(),null)
                    return@launch
                }
                val range=TimeRangeFilter.between(start,end)
                val values=IntArray(24)
                // Hourly aggregates use Health Connect source priority and prevent naive
                // double-counting of overlapping records from phone and watch.
                val endHour=if(selectedDate==LocalDate.now()) LocalTime.now().hour else 23
                if(period==0) for(h in 0..endHour) {
                    val hStart=selectedDate.atTime(h,0).atZone(zone).toInstant()
                    val hEnd=minOf(end,selectedDate.atTime(h,0).plusHours(1).atZone(zone).toInstant())
                    if(hStart<hEnd) {
                        val agg=client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL),
                            TimeRangeFilter.between(hStart,hEnd)))
                        values[h]=(agg[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
                    }
                }
                stepsGraph.visibility=if(period==0) View.VISIBLE else View.GONE
                stepsGraph.chartDate=selectedDate
                stepsGraph.values=values
                val all=client.aggregate(AggregateRequest(
                    setOf(StepsRecord.COUNT_TOTAL),range
                ))
                val total=all[StepsRecord.COUNT_TOTAL] ?: 0L
                stepsHeading.text="KROKY ZA OBDOBÍ   •   "+total.toString()
                val parts=mutableListOf<String>()
                if(period!=0) {
                    val elapsedDays=ChronoUnit.DAYS.between(periodStart(),minOf(LocalDate.now().plusDays(1),periodEnd())).coerceAtLeast(1)
                    parts.add("Průměr: "+(total/elapsedDays)+" kroků/den")
                }
                if(granted.contains(HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class))) {
                    val a=client.aggregate(AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),range))
                    parts.add("Aktivní výdej: "+(a[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories?.roundToInt() ?: 0)+" kcal")
                }
                if(granted.contains(HealthPermission.getReadPermission(SleepSessionRecord::class))) {
                    val sleep=client.readRecords(ReadRecordsRequest(SleepSessionRecord::class,range)).records
                    val minutes=sleep.sumOf {
                        val s=maxOf(start,it.startTime);val e=minOf(end,it.endTime)
                        if(e>s) Duration.between(s,e).toMinutes() else 0L
                    }
                    parts.add("Spánek v období: "+minutes/60+" h "+minutes%60+" min")
                }
                val exercises=if(granted.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class))) {
                    client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class,range)).records
                } else emptyList()
                parts.add(if(granted.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class)))
                    "Aktivity: "+exercises.size else "Aktivity: chybí oprávnění")
                val heartRates=if(granted.contains(HealthPermission.getReadPermission(HeartRateRecord::class))) {
                    client.readRecords(ReadRecordsRequest(HeartRateRecord::class,range)).records
                } else null
                renderWorkouts(exercises,heartRates)
                parts.add("Načteno z Health Connect: "+LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                parts.add("Garmin musí nejdřív synchronizovat údaje do Health Connect.")
                summary.text=parts.joinToString("\n")
            } catch(e:Exception) {
                summary.text="Načtení se nepodařilo: "+(e.message ?: "neznámá chyba")
            } finally { reading=false }
        }
    }
}

private class HourlyStepsChart(context:Context):View(context) {
    // Incoming Health Connect values are steps PER HOUR. Garmin-style day chart
    // displays the cumulative total, not a series of isolated hourly spikes.
    var values=IntArray(24)
        set(v) { field=v.copyOf(); invalidate() }

    private val grid=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=Color.rgb(52,68,82); strokeWidth=dp(1f)
    }
    private val curve=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=Color.WHITE; strokeWidth=dp(2.4f); style=Paint.Style.STROKE
        strokeJoin=Paint.Join.ROUND; strokeCap=Paint.Cap.ROUND
    }
    private val labelPaint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color=Color.rgb(165,183,195); textSize=12f*resources.displayMetrics.scaledDensity
    }
    private val background=Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(24,36,51) }
    private val line=Path()

    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val w=width.toFloat()
        val h=height.toFloat()
        canvas.drawRoundRect(0f,0f,w,h,dp(16f),dp(16f),background)
        val left=dp(46f)
        val right=w-dp(16f)
        val top=dp(18f)
        val bottom=h-dp(34f)
        if(right<=left || bottom<=top) return

        val cumulative=IntArray(25)
        for(i in 0 until 24) cumulative[i+1]=cumulative[i]+values.getOrElse(i){0}.coerceAtLeast(0)
        val maxSteps=cumulative.last().coerceAtLeast(1)
        // Rounded data-dependent axis: do not show an invented goal as a target.
        val rough=maxSteps/4f
        val power=Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(rough.toDouble())).toDouble()).toFloat()
        val step=listOf(1f,2f,5f,10f).firstOrNull{ it*power>=rough }?.times(power) ?: 10f*power
        val scale=(step*4f).coerceAtLeast(4f)

        labelPaint.textAlign=Paint.Align.RIGHT
        for(i in 0..4) {
            val y=bottom-(bottom-top)*i/4f
            canvas.drawLine(left,y,right,y,grid)
            val amount=(scale*i/4f).toInt()
            val tick=if(amount>=1000) String.format(java.util.Locale.US,"%.1fk",amount/1000f).replace(".0k","k") else amount.toString()
            canvas.drawText(tick,left-dp(7f),y+dp(4f),labelPaint)
        }

        labelPaint.textAlign=Paint.Align.CENTER
        for(hour in 0..24 step 4) {
            val x=left+(right-left)*hour/24f
            canvas.drawText(hour.toString().padStart(2,'0'),x.coerceIn(left+dp(8f),right-dp(8f)),bottom+dp(21f),labelPaint)
        }

        // Do not draw the full future day as a flat line. Historical days are
        // complete; today's line stops at the current local hour.
        val activeEnd=if(chartDate==java.time.LocalDate.now()) {
            java.time.LocalTime.now().hour.coerceIn(0,23)+1
        } else 24
        val visibleEnd=activeEnd.coerceIn(0,24)
        line.reset()
        for(i in 0..visibleEnd) {
            val x=left+(right-left)*i/24f
            val y=bottom-(bottom-top)*(cumulative[i]/scale)
            if(i==0) line.moveTo(x,y) else line.lineTo(x,y)
        }
        canvas.drawPath(line,curve)
    }

    var chartDate: java.time.LocalDate=java.time.LocalDate.now()
        set(value) { field=value; invalidate() }

    private fun dp(value:Float)=value*resources.displayMetrics.density
}
