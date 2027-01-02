package cz.parma.fit

import android.app.Activity
import android.provider.Settings
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import android.content.Intent
import android.app.AlertDialog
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var dashboardSummary: TextView
    private lateinit var overviewScroll: ScrollView
    private lateinit var screen: LinearLayout
    private lateinit var summary: TextView
    private lateinit var sleepChart: PeriodStepChart
    private lateinit var exerciseChart: PeriodStepChart
    private lateinit var sleepTitle: TextView
    private lateinit var exerciseTitle: TextView
    private lateinit var periodChart: PeriodStepChart
    private lateinit var stepsGraph: HourlyStepsChart
    private lateinit var widgetConsent: CheckBox
    private lateinit var stepsHeading: TextView
    private var healthRead: Job? = null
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
    private lateinit var mealAdvice:TextView
    private lateinit var extraButton:Button
    private lateinit var importedActivity:TextView
    private var diaryWorkouts=""
    private var decisionText=""
    private fun renderPlanList() {
        if(!::workoutHistory.isInitialized || !::todayCard.isInitialized) return
        val today=LocalDate.now()
        val preview=plannedTrainingText(today,periodStart(),periodEnd(),todayCard.weekToday(),
            outlook.map { it.training },dashboardLoading)
        workoutHistory.text=preview+"\n\n"+diaryWorkouts
    }
    private lateinit var workoutKind: Spinner
    private lateinit var workoutMinutes: EditText
    private lateinit var workoutMinHr: EditText
    private lateinit var workoutMaxHr: EditText
    private lateinit var goalSummary: TextView
    private lateinit var history: TextView
    private lateinit var portionWeight: EditText
    private lateinit var photoLabel: TextView
    private lateinit var food: EditText
    private lateinit var calories: EditText
    private lateinit var protein: EditText
    private lateinit var meal: Spinner
    private var photoUri: String = ""
    private val permissions = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(androidx.health.connect.client.records.DistanceRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class)
    )
    private val permissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.isEmpty()) toast("Oprávnění nebyla udělena")
        refreshToday()
        readHealth()
    }
    private val photoLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri:Uri? ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_:Exception) {}
            photoUri=uri.toString()
            photoLabel.text="Fotografie vybrána • potvrď hmotnost celé porce v gramech"
            portionWeight.text.clear()
            portionWeight.visibility=View.VISIBLE
        }
    }

    private val shiftFileLauncher=registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri:Uri? ->
        if(uri!=null) importShiftFile(uri)
    }

    private var personal = PersonalHistory()
    private lateinit var shiftMeals: ShiftMeals
    private val backup = LocalBackup(this)
    private val voiceMeal = VoiceMeal(this, {
        food.text.isBlank() && calories.text.isBlank() && protein.text.isBlank() &&
            photoUri.isEmpty() && portionWeight.text.isBlank()
    }) { portion ->
        food.setText(portion.name)
        calories.setText(portion.kcal)
        protein.setText(portion.protein.orEmpty())
    }

    private lateinit var dayAdvice: TextView
    private lateinit var heavy: Button
    private var agendaText = ""
    private var movementToday: Pair<LocalDate,Movement>? = null

    private fun timeChoice() {
        val day = LocalDate.now()
        val key = "freeUntil.$day"
        val prefs = shiftPreferences()
        val time = LocalTime.now().plusHours(1)
        val picker = android.app.TimePickerDialog(this,{ _,hour,minute ->
            if (day == LocalDate.now()) {
                prefs.edit().putInt(key,hour*60+minute).apply()
                renderCoach()
            }
        },time.hour,time.minute,true)
        picker.setTitle("Dnes mám čas do")
        picker.setButton(android.app.AlertDialog.BUTTON_NEUTRAL,"Bez omezení") { _,_ ->
            prefs.edit().remove(key).apply()
            renderCoach()
        }
        picker.show()
    }

    private lateinit var design: SportShell
    private lateinit var fitnessPanel: FitnessPanel
    private lateinit var sports: SportCenter
    override fun attachBaseContext(base: Context) {
        val config=android.content.res.Configuration(base.resources.configuration)
        val dark=base.getSharedPreferences("appearance",0).getBoolean("dark",true)
        config.uiMode=(config.uiMode and 48.inv()) or (if(dark) 32 else 16)
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let {
            selectedDate = LocalDate.ofEpochDay(it.getLong("dashboardDate", selectedDate.toEpochDay()))
            period = it.getInt("dashboardPeriod", 0).coerceIn(0, 2)
        }
        val dark=resources.configuration.uiMode and 48 == 32
        design=SportShell(this,dark) {
            if (listOf(food,calories,protein,portionWeight,workoutMinutes,workoutMinHr,workoutMaxHr).any { it.text.isNotBlank() } || photoUri.isNotEmpty())
                toast("Nejdřív dokonči rozepsaný záznam.")
            else {
                getSharedPreferences("appearance",0).edit().putBoolean("dark",!dark).apply()
                recreate()
            }
        }
        window.statusBarColor=design.base
        window.navigationBarColor=design.card
        if (!dark) window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val scroll=design.scroll
        overviewScroll=scroll
        screen=design.pages[0]
        setContentView(design.root)
        sports=SportCenter(design)
        design.setup.setOnClickListener{ configure() }
        design.program.setOnClickListener { showProgram { design.month.performClick() } }
        design.month.setOnClickListener{
            if(profileOn(LocalDate.now(),shiftPreferences().all)==null) configure()
            else if(outlook.size==31) {
                val snapshot=outlook
                displayPeriod(snapshot,0)
            } else toast("Přehled ještě není k dispozici. Zkontroluj profil a jídelníček.")
        }
        design.slot.setOnClickListener{design.go(1)}
        design.load.setOnClickListener{dayAdvice.performClick()}

        dashboardSummary = label("Dnes • načítám…").apply {
            background = panel()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isFocusable = true
            setOnClickListener { openDashboardDay(LocalDate.now()) }
        }
        screen.addView(View(this), LinearLayout.LayoutParams(1, dp(8)))
        todayCard = TodayCard(this, ::renderCoach,
            skip = {
                val prefs = shiftPreferences()
                val day = LocalDate.now().toString()
                val skip = prefs.getString("coachSkipDay", null) != day
                prefs.edit().putString("coachSkipDay", if (skip) day else null).apply()
                renderCoach()
            })
        dayAdvice = label("").apply {
            setTextColor(design.accent)
            setOnClickListener {
                renderCoach()
                android.app.AlertDialog.Builder(this@MainActivity).setTitle("Můj den")
                    .setMessage(agendaText).setPositiveButton("Zavřít",null)
                    .setNegativeButton("Zálohy") { _,_ -> backup.show() }
                    .setNeutralButton("Mám čas do…") { _,_ -> timeChoice() }.show()
            }
        }
        heavy = Button(this).apply {
            isAllCaps = false
            setOnClickListener {
                val key = "heavy."+LocalDate.now()
                val prefs = shiftPreferences()
                prefs.edit().putBoolean(key,!prefs.getBoolean(key,false)).apply()
                DailyWidget.refresh(this@MainActivity)
                renderCoach()
            }
        }
        screen.removeView(dayAdvice)
        screen.addView(design.details)
        design.details.addView(dayAdvice)
        design.details.addView(design.timeline)
        screen.addView(heavy)
        design.trainer=todayCard
        todayCard.onStarted={ renderCoach(); design.go(1) }
        todayCard.explain={
            AlertDialog.Builder(this).setTitle("Proč tento plán?").setMessage(decisionText)
                .setNegativeButton("Zavřít",null)
                .setPositiveButton("Přepočítat"){_,_->
                    monthInput=null
                    refreshToday()
                }.show()
        }
        screen.removeView(dashboardSummary)
        design.details.addView(dashboardSummary)
        screen=design.pages[1]
        fitnessPanel=FitnessPanel(design)
        screen.addView(fitnessPanel)
        button("Historie aktivit") { sports.show(selectedDate) }
        button("Kalendář tréninků") {
            if(outlook.size==31) design.month.performClick()
            else showTrainingWeek(todayCard.weekToday(),null)
        }
        extraButton=Button(this).apply {
            isAllCaps=false
            text="Další aktivity"
            setTextColor(design.soft)
            minHeight=dp(48)
            background=panel()
            setOnClickListener { otherActivities() }
            screen.addView(this)
        }
        importedActivity=label("")
        fold(importedActivity)
        importedActivity.maxLines=5
        importedActivity.setOnClickListener {
            importedActivity.maxLines=if(importedActivity.maxLines==5) Int.MAX_VALUE else 5
        }
        feedback = label("").apply { visibility = View.GONE }
        button("Garmin • kontrola připojení") { garminGuide() }
        button("Garmin • porovnání a regenerace") {
            val today = LocalDate.now()
            val activity = coachActivity?.takeIf { it.first == today }?.second
            val logs = diaryPrefs("guided_session_v1",MODE_PRIVATE).all
            val comparison = postTraining(activity,logs,today,ZoneId.systemDefault()).summary
            val map = recoveryMap(today,activity?.history,shiftPreferences().all,logs)
            android.app.AlertDialog.Builder(this).setTitle("Plán a skutečnost • 28 dní")
                .setMessage(comparison.ifBlank { "Čekám na potvrzený trénink z této verze." } +
                    "\n\n" + map).setPositiveButton("Zavřít",null)
                .setNeutralButton("Obnovit") { _,_ -> refreshToday() }.show()
        }
        button("Trénink na 7 dní") { showTrainingWeek(todayCard.weekToday(), outlook.takeIf { it.firstOrNull()?.training?.day==LocalDate.now() }?.take(7)?.map { it.training }) }
        screen=design.pages[2]
        mealAdvice=label("Dnešní jídla • připravuji návrh…").apply {
            background=panel()
            setPadding(dp(12),dp(10),dp(12),dp(10))
            setOnClickListener {
                val row=outlook.firstOrNull()?.takeIf { it.training.day==LocalDate.now() }
                if(row==null) openMeals()
                else {
                    lateinit var opened:AlertDialog
                    opened=AlertDialog.Builder(this@MainActivity).setTitle("Dnešní jídla a porce")
                    .setView(mealList(row,{outlook.firstOrNull()===row && row.training.day==LocalDate.now()}){opened.dismiss()}).setPositiveButton("Jídelníček a nákup"){_,_->openMeals()}
                    .setNegativeButton("Zavřít",null).show()
                }
            }
        }
        button("Jídelníček a nákup") { openMeals() }
        button("Kuchařka podle profilu") { openRecipeBook() }
        screen=design.pages[3]
        button("Přehled pohybu") { sports.show(selectedDate,stats=true) }
        button("Osobní pokrok • 7, 28 a 90 dní") { showProgressReport() }
        label("PŘEHLED   •   Health Connect")
        val dateRow=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        val prev=Button(this).apply { text="‹"; setOnClickListener { shiftPeriod(-1) } }
        dateHeading=TextView(this).apply {
            gravity=android.view.Gravity.CENTER
            minimumHeight=dp(52)
            isFocusable=true
            textSize=16f
            setTextColor(design.ink)
            setOnClickListener {
                android.app.DatePickerDialog(this@MainActivity,{ _,y,m,d ->
                    openDashboardDay(LocalDate.of(y,m+1,d))
                },selectedDate.year,selectedDate.monthValue-1,selectedDate.dayOfMonth).show()
            }
        }
        val next=Button(this).apply { text="›"; setOnClickListener { shiftPeriod(1) } }
        prev.contentDescription = "Předchozí období"
        next.contentDescription = "Další období"
        dateRow.addView(prev,LinearLayout.LayoutParams(dp(52),ViewGroup.LayoutParams.WRAP_CONTENT))
        dateRow.addView(dateHeading,LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f))
        dateRow.addView(next,LinearLayout.LayoutParams(dp(52),ViewGroup.LayoutParams.WRAP_CONTENT))
        screen.addView(dateRow)
        val compact = resources.configuration.screenWidthDp < 360 || resources.configuration.fontScale > 1.15f
        val tabs=LinearLayout(this).apply { orientation=if (compact) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL }
        fun tabSize() = if (compact) LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT)
            else LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f)
        periodButtons=listOf("Den","Týden","Měsíc").mapIndexed { index,name ->
            Button(this).apply {
                text=name
                isAllCaps=false
                setOnClickListener { period=index;refreshPeriod() }
                tabs.addView(this,tabSize())
            }
        }
        tabs.addView(Button(this).apply {
            text = "Dnes"
            isAllCaps = false
            setOnClickListener { openDashboardDay(LocalDate.now()) }
        }, tabSize())
        screen.addView(tabs)
        updatePeriodHeading()
        stepsHeading=label("KROKY  •  načítám…")
        stepsHeading.textSize=29f
        stepsHeading.setTypeface(null,Typeface.BOLD)
        stepsHeading.setTextColor(design.accent)
        stepsGraph=HourlyStepsChart(this)
        screen.addView(stepsGraph,LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(238)))
        periodChart = PeriodStepChart(this).apply { visibility = View.GONE }
        screen.addView(periodChart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        fun minuteChart() = PeriodStepChart(this).apply {
            visibility = View.GONE
            screen.addView(this, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        sleepTitle = label("SPÁNEK • minuty včetně bdění podle probuzení").apply { visibility = View.GONE }
        sleepChart = minuteChart()
        exerciseTitle = label("DOKONČENÉ AKTIVITY • minuty").apply { visibility = View.GONE }
        exerciseChart = minuteChart()
        summary=label("Načítám dostupné údaje…")
        summary.setPadding(dp(16),dp(16),dp(16),dp(16))
        summary.background=panel()
        summary.setLineSpacing(dp(5).toFloat(),1f)
        button("Obnovit údaje z Health Connect") { refreshToday(); readHealth() }
        label("Pro vzdálenost u aktivity můžeš povolit její čtení v Health Connect. Bez něj se trénink plánuje dál.")
        button("Spravovat oprávnění") { grant() }
        button("Volitelně povolit čtení nastoupaných metrů") {
            grant(setOf(HealthPermission.getReadPermission(androidx.health.connect.client.records.ElevationGainedRecord::class)))
        }
        val loadConsent=DailyWidget.loadConsent(this, design.ink)
        widgetConsent = CheckBox(this).apply {
            text = "Zobrazovat kroky a směnu ve widgetu na ploše"
            setTextColor(design.ink)
            isChecked = DailyWidget.enabled(this@MainActivity)
            setOnClickListener {
                DailyWidget.setEnabled(this@MainActivity, isChecked)
                loadConsent.isChecked=false
                if (isChecked) readHealth()
            }
            screen.addView(this)
        }
        screen.addView(loadConsent)
        screen=design.pages[0]
        button("Dostupné aktualizace") { checkForUpdate(true) }
        header("Můj cíl dnes")
        goalSummary=label("").apply {
            background=panel()
            setPadding(dp(16),dp(12),dp(16),dp(12))
        }
        button("Upravit dnešní cíl") {
            editDailyGoal(diaryPrefs("parma_fit",MODE_PRIVATE)) { renderHistory(); renderCoach() }
        }
        button("Zálohy a obnova") { backup.show() }
        button("Kontrola historie před a po aktualizaci") { historyDialog() }
        button("Hmotnost a trend") {
            showWeightHistory(changed={renderHistory();renderCoach()}) { day ->
                openDashboardDay(day)
                scroll.post { scroll.smoothScrollTo(0, dateRow.top) }
            }
        }
        screen=design.pages[3]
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
        screen=design.pages[1]

        val advanced=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; visibility=View.GONE }
        button("Rozšířené možnosti") {
            advanced.visibility=if(advanced.visibility==View.VISIBLE) View.GONE else View.VISIBLE
        }
        screen.addView(advanced)
        screen=advanced
        button("Upravit dnešek • únava, koleno a tep") { editRecovery(shiftPreferences(), ::renderCoach) }
        header("Volitelný vlastní plán")
        label("Ulož trénink pro vybraný den. Po synchronizaci porovnám skutečné aktivity z Health Connect.")
        workoutKind=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf(TREADMILL,SPINNING,"Pás + posilování","Spinning + posilování",BODY_WEIGHT))
            setBackgroundColor(Color.rgb(222,235,239))
            screen.addView(this)
        }
        workoutMinutes=field("Délka tréninku (min)",true)
        workoutMinHr=field("Doporučený tep od (volitelné)",true)
        workoutMaxHr=field("Doporučený tep do (volitelné)",true)
        label("Tepová zóna je pouze orientační; pokud není individuálně nastavená, pole nech prázdná.")
        button("Uložit plán na vybraný den") { saveWorkout() }
        screen=design.pages[1]
        workoutHistory=label("")
        screen.removeView(workoutHistory)
        screen.addView(workoutHistory,1)
        fold(workoutHistory)
        renderWorkouts(emptyList(),null)
        screen=design.pages[2]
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
        button("Nadiktovat jídlo") { voiceMeal.start() }
        shiftMeals = ShiftMeals(this, screen) { slot, portion, instant ->
            if (food.text.isBlank() && calories.text.isBlank() && protein.text.isBlank() &&
                photoUri.isEmpty() && portionWeight.text.isBlank()) {
                meal.setSelection(slot.diaryIndex)
                food.setText(portion.name)
                calories.setText(portion.kcal)
                protein.setText(portion.protein.orEmpty())
                if(instant) saveFood() else {
                    design.go(2)
                    overviewScroll.post { overviewScroll.smoothScrollTo(0, meal.top) }
                    toast("Zkontroluj porci a potvrď uložení jídla.")
                }
            } else toast("Nejdřív dokonči rozepsané jídlo.")
        }
        button("Najít potravinu podle EAN") {
            fun draft() = FoodDraft(food.text.toString(), calories.text.toString(), protein.text.toString(),
                photoUri, portionWeight.text.toString())
            val before = draft()
            showFoodLookup { portion ->
                fun fill(replace: Boolean) {
                    if (!before.acceptsLookup(draft(), replace)) {
                        toast("Jídlo se mezitím změnilo. Nic jsem nepřepsal.")
                        return
                    }
                    food.setText(portion.name)
                    calories.setText(portion.kcal)
                    protein.setText(portion.protein.orEmpty())
                    // The previous weight belongs to the old photo draft. Never turn ml into grams.
                    portionWeight.text.clear()
                    toast("Zkontroluj hodnoty a případně je uprav před uložením.")
                }
                if (!before.hasValues) fill(false)
                else AlertDialog.Builder(this).setTitle("Nahradit rozepsané údaje?")
                    .setMessage("${portion.name} • ${portion.kcal} kcal\nNahradím název, kalorie a bílkoviny." +
                        if (before.photo.isBlank()) "" else " Fotku ponechám, hmotnost zadej znovu podle vážení.")
                    .setNegativeButton("Zachovat původní", null)
                    .setPositiveButton("Nahradit") { _, _ -> fill(true) }.show()
            }
        }
        photoLabel=label("Bez fotografie")
        portionWeight=field("Hmotnost celé porce (g)",true).apply { visibility=View.GONE }
        button("Vybrat fotografii jídla") { photoLauncher.launch(arrayOf("image/*")) }
        button("Rozpoznat suroviny na fotce v telefonu") {
            val source = photoUri
            if (source.isBlank()) toast("Nejdřív vyber fotografii jídla nebo obalu.")
            else reviewFoodPhoto(Uri.parse(source)) { portion ->
                if (source != photoUri || portionWeight.text.isNotBlank() || food.text.isNotBlank() || calories.text.isNotBlank() || protein.text.isNotBlank()) {
                    toast("Fotografie nebo rozpracované jídlo se změnilo. Nic jsem nepřepsal.")
                } else {
                    portionWeight.setText(portion.amounts.values.sum().toString())
                    food.setText(portion.description)
                    calories.setText(portion.kcal.toString())
                    protein.setText(portion.protein.toString())
                    toast("Před uložením zkontroluj porci a doplň případné další suroviny.")
                }
            }
        }
        button("Uložit jídlo na dnešek") { saveFood() }
        button("Recepty a jídelníček na 1–31 dní") { openMeals() }

        history=label("")
        screen.removeView(history)
        screen.addView(history,1)
        fold(history)
        renderHistory()
        readHealth()
        savedInstanceState?.let { saved ->
            draftFields().forEachIndexed { i,f -> saved.getString("draft$i")?.let { f.setText(it) } }
            meal.setSelection(saved.getInt("draftSlot",0))
            workoutKind.setSelection(saved.getInt("draftSport",0))
            photoUri=saved.getString("draftPhoto").orEmpty()
            if(photoUri.isNotEmpty()){
                portionWeight.visibility=View.VISIBLE
                photoLabel.text="Fotografie vybrána • potvrď hmotnost celé porce v gramech"
            }
        }
        design.go(savedInstanceState?.getInt("page") ?: if(todayCard.isRunning) 1 else 0)
        if(savedInstanceState?.getBoolean("gym")==true) todayCard.post {
            if (!isFinishing && !isDestroyed) todayCard.openGym()
        }
        onBackPressedDispatcher.addCallback(this,object:androidx.activity.OnBackPressedCallback(true){
            override fun handleOnBackPressed(){
                if(design.index!=0) design.go(0) else {
                    isEnabled=false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled=true
                }
            }
        })
        if (savedInstanceState == null) openWidgetCoach(intent)
        checkForUpdate(false)
        if (savedInstanceState == null) historyDialog(automatic = true)
    }

    private var outlook=emptyList<PlanDate>()
    private var futurePage: (suspend (Int)->List<PlanDate>)? = null
    private fun displayPeriod(snapshot:List<PlanDate>,offset:Int) {
        val today=snapshot.first().training.day
        val deadline=profileOn(today,shiftPreferences().all)?.deadline ?: return
        fun valid()=outlook===snapshot && today==LocalDate.now()
        val load=futurePage ?: return
        lifecycleScope.launch {
            val rows=try {
                if(offset==0) snapshot else withContext(Dispatchers.Default){load(offset)}.filter { it.training.day<=deadline }
            } catch(e:CancellationException){throw e} catch(_:Exception){emptyList()}
            if(!valid() || rows.isEmpty()) { toast("Otevři aktuální plán znovu."); return@launch }
            val next:(()->Unit)?=if(rows.last().training.day<deadline) ({displayPeriod(snapshot,offset+31)}) else null
            openMonth(rows,next,::valid)
        }
    }
    private var monthJob:Job?=null
    private var monthInput:List<Any?>?=null
    internal fun configure(){
        editProfile {
            refreshProfileTrend(personal)
            renderHistory()
            renderCoach()
            design.go(0)
        }
    }

    private fun updateMonth(day:LocalDate, activity:CoachActivity?, running:Boolean, observed:Map<LocalDate,Long>) {
        val settings=shiftPreferences().all
        val profile=profileOn(day,settings)
        design.setup.text=if(profile==null) "Nastavit osobní profil" else "Upravit profil"
        val cycle=effective("profile.",day,settings)?.let { programOn(day,it,settings) }
        design.program.visibility=if(profile?.kind==GoalKind.LOSE && !profile.paused) View.VISIBLE else View.GONE
        design.program.text="Týdenní rozbor • "+(cycle?.phase ?: TrainingPhase.BASE).label
        design.month.visibility=if(profile==null) View.GONE else View.VISIBLE
        val kitchen=diaryPrefs("dinnerPlanV1",MODE_PRIVATE).all
        val guided=diaryPrefs("guided_session_v1",MODE_PRIVATE).all
        val current=todayCard.weekToday()
        val recent=workoutMeal(day,Instant.now(),ZoneId.systemDefault(),getStoredShifts().optString(day.toString()),
            guided,activity,MealIntake.read(day,settings["foods"],true),settings["foods"])
        val watch=activity?.let { garminBaseline(day,ZoneId.systemDefault(),it,"V",shiftPreferences().coachRecovery(day)) { k -> settings[k] as? String } }
        val key=listOf(day,watch,settings,kitchen,observed,activity?.history,guided.filterKeys{it!="running" && it!="voiceStatus"},current,recent,running)
        if(monthInput==key) return
        design.budget.text=if(profile==null) "Cíl, termín a omezení pro jídelníček" else profileSummary(day,settings)
        monthJob?.cancel()
        outlook=emptyList()
        monthInput=key
        mealAdvice.text=if(profile==null) "Nastavit profil a omezení pro jídelníček ›" else "Přepočítávám dnešní porce…"
        if(profile==null) return
        design.month.text="Počítám plán…"
        monthJob=lifecycleScope.launch {
            val rows=try {
                withContext(Dispatchers.Default){combinedMonth(day,current,settings,guided,kitchen,recent,observed,count=31,history=activity?.history,garmin=watch)}
            } catch(e:CancellationException){throw e}
            catch(_:Exception){emptyList()}
            if(day!=LocalDate.now() || key!=monthInput) return@launch
            futurePage={ offset -> combinedMonth(day,current,settings,guided,kitchen,recent,observed,offset,count=31,history=activity?.history,garmin=watch) }
            outlook=rows
            renderPlanList()
            design.month.text=if(rows.size==31) "Plán na 31 dní" else "Plán nedostupný"
            val today=rows.firstOrNull()
            mealAdvice.text=if(today==null) "Plán jídel nedostupný. Ověř profil a omezení." else
                "DNEŠNÍ JÍDLA  ›  Porce a postup\n"+today.meals.entries.joinToString("\n") { (slot,batch) ->
                    "${today.times[slot] ?: slot.label} • ${batch.dish.label} ≈ ${batch.kcal} kcal"
                }.ifEmpty { today.mealProblem }
            if(today!=null && today.meals.isNotEmpty()){
                val meal=today.meals.entries.first()
                design.budget.text=profileSummary(day,settings)+"\n"+meal.key.label+" • "+meal.value.dish.label+" ≈ "+meal.value.kcal+" kcal"
            }
        }
    }

    internal fun openMeals(month:Boolean=false,swap:MealSelection?=null) {
        if(profileOn(LocalDate.now(),shiftPreferences().all)==null){configure();return}
        if(outlook.firstOrNull()?.training?.day!=LocalDate.now()){toast("Počkej na výpočet plánu.");return}
        showDinnerPlanner(month=month,swap=swap,training=outlook.associate { it.training.day to it.training.plan.mealTrainingMinutes },onSave = {renderHistory();renderCoach()}, activity = coachActivity?.takeIf { it.first == LocalDate.now() }?.second) { slot, batch ->
            if (food.text.isNotBlank() || calories.text.isNotBlank() || protein.text.isNotBlank() || photoUri.isNotEmpty()) {
                toast("Nejdřív dokonči rozepsané jídlo. Zůstalo beze změny.")
            } else {
                meal.setSelection(slot.diaryIndex)
                food.setText(batch.dish.label + " (1 porce, odhad)")
                calories.setText(batch.kcal.toString())
                protein.setText(batch.protein.toString())
                design.go(2)
                overviewScroll.post { overviewScroll.smoothScrollTo(0, meal.top) }
                toast("Zkontroluj porci a potvrď uložení jídla.")
            }
        }
    }

    private fun draftFields()=listOf(food,calories,protein,portionWeight,workoutMinutes,workoutMinHr,workoutMaxHr)

    override fun onDestroy(){
        if(::todayCard.isInitialized) todayCard.closeGym()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        draftFields().forEachIndexed { i,f ->
            if(f.text.length<=8000) outState.putString("draft$i",f.text.toString())
        }
        outState.putString("draftPhoto",photoUri)
        outState.putInt("draftSlot",meal.selectedItemPosition)
        outState.putInt("draftSport",workoutKind.selectedItemPosition)
        outState.putBoolean("gym",todayCard.gymVisible)
        outState.putInt("page",design.index)
        outState.putLong("dashboardDate", selectedDate.toEpochDay())
        outState.putInt("dashboardPeriod", period)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openWidgetCoach(intent)
        if (intent.action == DailyWidget.OPEN_TODAY) openDashboardDay(LocalDate.now())
    }

    private fun openWidgetCoach(intent: Intent) {
        if (intent.action == DailyWidget.OPEN_COACH && DailyWidget.enabled(this)) {
            design.go(1)
            overviewScroll.post { overviewScroll.smoothScrollTo(0, todayCard.top) }
        }
    }

    internal fun selectDay(day:LocalDate){
        selectedDate=day
        period=0
        refreshPeriod()
    }
    private fun openDashboardDay(day: LocalDate) {
        design.go(3)
        selectedDate = day
        period = 0
        refreshPeriod()
        overviewScroll.post {
            if (period == 0 && selectedDate == day) {
                val row = dateHeading.parent as View
                overviewScroll.smoothScrollTo(0, row.top)
            }
        }
    }

    private val refreshClock = object : Runnable {
        override fun run() {
            if (coachDay != LocalDate.now()) {
                renderHistory()
                refreshToday()
            } else {
                renderCoach()
                // Foreground only. Re-read changes from Health Connect even when
                // the dashboard is showing an older date. Keep the current card
                // in place until the next complete, uncancelled snapshot arrives.
                if (coachRead?.isActive != true) refreshToday(periodic = true)
            }
            screen.postDelayed(this, 60_000L)
        }
    }

    override fun onPause() {
        coachRead?.cancel()
        screen.removeCallbacks(refreshClock)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        refreshProfileTrend(personal)
        todayCard.resumeTimer()
        screen.postDelayed(refreshClock, 60_000L)
        widgetConsent.isChecked = DailyWidget.enabled(this)
        DailyWidget.refresh(this)
        if (::history.isInitialized) renderHistory()
        refreshToday()
        if (::stepsGraph.isInitialized) readHealth()
    }

    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()

    private fun panel() = design.box()

    private fun fold(text: TextView) {
        text.maxLines=3
        text.ellipsize=android.text.TextUtils.TruncateAt.END
        text.background=panel()
        text.setPadding(dp(12),dp(10),dp(12),dp(10))
        text.setOnClickListener {
            text.maxLines=if(text.maxLines==3) Int.MAX_VALUE else 3
        }
    }
    private fun header(t:String) {
        screen.addView(TextView(this).apply {
            text=t; textSize=25f; setTextColor(design.ink); setTypeface(null,Typeface.BOLD); setPadding(0,dp(20),0,dp(14))
        })
    }
    private fun label(t:String):TextView {
        return TextView(this).apply {
            text=t; textSize=16f; setTextColor(design.soft); setPadding(0,dp(8),0,dp(12)); screen.addView(this)
        }
    }
    private fun button(t:String, action:()->Unit) {
        screen.addView(Button(this).apply { text=t; isAllCaps=false; setTextColor(design.accent); background=panel(); minHeight=dp(48); layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)}; setOnClickListener{action()} })
    }
    private fun field(hintText:String,numeric:Boolean):EditText {
        return EditText(this).apply {
            hint=hintText; setSingleLine(true); setTextColor(design.ink); setHintTextColor(design.soft); backgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(64,206,228))
            if (numeric) inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            screen.addView(this)
        }
    }
    private fun toast(t:String) { Toast.makeText(this,t,Toast.LENGTH_LONG).show() }
    private fun periodStart() = dashboardStart(selectedDate, period)
    private fun periodEnd() = dashboardEnd(selectedDate, period)
    private fun updatePeriodHeading() {
        design.select(selectedDate)
        val fmt=DateTimeFormatter.ofPattern("d. M. yyyy")
        dateHeading.text=when(period) {
            1 -> periodStart().format(fmt)+" – "+periodEnd().minusDays(1).format(fmt)
            2 -> selectedDate.format(DateTimeFormatter.ofPattern("LLLL yyyy",java.util.Locale("cs","CZ")))
            else -> selectedDate.format(fmt)
        }
        dateHeading.contentDescription = "Vybrat den v kalendáři • ${dateHeading.text}"
        periodButtons.forEachIndexed { index,b ->
            b.isSelected = index == period
            b.text = (if (b.isSelected) "✓ " else "") + listOf("Den","Týden","Měsíc")[index]
            b.setPadding(dp(2),dp(6),dp(2),dp(6))
        }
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
    private fun shiftPreferences()=diaryPrefs("parma_fit",MODE_PRIVATE)

    private fun readShifts() = runCatching { checkedShifts(shiftPreferences().all["shifts"]) }.getOrNull()
    private fun getStoredShifts() = readShifts() ?: JSONObject()
    private fun shiftsForEdit() = readShifts().also {
        if (it == null) toast("Rozpis nelze přečíst. Původní data zůstala zachována.")
    }

    private fun shiftLabel(code:String)=when(code) {
        "R", "R2" -> "Ranní 06–18"
        "N", "N2" -> "Noční 18–06"
        "V" -> "Volno"
        "SD" -> "SD – krátká směna 06–14"
        "D" -> "Dovolená"
        else -> "Nezadáno"
    }

    private fun saveShift() {
        val value=when(shiftKind.selectedItemPosition) { 0 -> "R"; 1 -> "N"; 2 -> "V"; 3 -> "SD"; else -> "D" }
        val json=shiftsForEdit() ?: return
        json.put(selectedDate.toString(),value)
        shiftPreferences().edit().putString("shifts",json.toString()).apply()
        DailyWidget.refresh(this)
        renderShifts()
        toast("Směna uložena: "+selectedDate.format(DateTimeFormatter.ofPattern("d. M. yyyy")))
    }

    private fun deleteShift() {
        val json=shiftsForEdit() ?: return
        json.remove(selectedDate.toString())
        shiftPreferences().edit().putString("shifts",json.toString()).apply()
        DailyWidget.refresh(this)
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

    private lateinit var feedback: TextView
    private var healthCheck = "Health Connect • zatím bez ověření"
    private var antState = ""
    internal fun diagnose(sleep:Boolean) {
        val title=if(sleep) "Spánek" else "Kroky"
        val available=HealthConnectClient.getSdkStatus(this)==HealthConnectClient.SDK_AVAILABLE
        val dialog=AlertDialog.Builder(this).setTitle("$title • Health Connect")
            .setMessage("Ověřuji přístup a poslední záznam…")
            .setNegativeButton("Zavřít",null)
            .setPositiveButton("Obnovit"){_,_-> refreshToday();readHealth()}
            .setNeutralButton("Oprávnění"){_,_->grant()}.show()
        val job=lifecycleScope.launch {
            val client=if(available) coachSource { HealthConnectClient.getOrCreate(this@MainActivity) } else null
            val key=if(sleep) HealthPermission.getReadPermission(SleepSessionRecord::class)
                else HealthPermission.getReadPermission(StepsRecord::class)
            val allowed=client?.let { coachSource { key in it.permissionController.getGrantedPermissions() } }
            val now=Instant.now()
            val range=TimeRangeFilter.between(now.minusSeconds(7*86400L),now)
            val times=if(client!=null && allowed==true) coachSource {
                val records=if(sleep) client.readRecords(ReadRecordsRequest(SleepSessionRecord::class,
                    range,ascendingOrder=false,pageSize=20)).records.map{it.endTime}
                else client.readRecords(ReadRecordsRequest(StepsRecord::class,
                    range,ascendingOrder=false,pageSize=20)).records.map{it.endTime}
                records.filter { it<=now }
            } else null
            fun stamp(t:Instant)=stepTime(t,ZoneId.systemDefault())
            if(dialog.isShowing)dialog.setMessage(missingReading(available,allowed,
                times?.let { stamp(Instant.now()) },times?.maxOrNull()?.let(::stamp),times==null))
        }
        dialog.setOnDismissListener{job.cancel()}
    }

    private fun garminGuide() {
        antState = AntHeart.check(this)
        android.app.AlertDialog.Builder(this).setTitle("Garmin • kontrola připojení")
            .setMessage("$antState\n\n$healthCheck\n\n" +
                "1. Pro živý tep potřebuješ přijímač ANT+, ANT Radio Service a ANT+ Plugins Service. Bluetooth párování nestačí.\n\n" +
                "2. Na Venu Sq zapni vysílání tepu. V Parmicu spusť trénink, klepni na Připojit ANT+ a vyber svůj snímač.\n\n" +
                "3. Porovnej tep s hodinkami. Po výpadku zkusím třikrát stejný snímač. Po pauze ho připoj znovu.\n\n" +
                "4. I bez ANT+ můžeš cvičit. Po dokončení synchronizuj hodinky v Garmin Connect a povol sdílení do Health Connect. Čas synchronizace samotných hodinek není dostupný.")
            .setPositiveButton("Zavřít",null)
            .setNegativeButton("Obnovit") { _,_ -> refreshToday() }
            .setNeutralButton("Oprávnění") { _,_ -> grant() }.show()
    }

    private lateinit var todayCard: TodayCard
    private var coachActivity: Pair<LocalDate, CoachActivity>? = null
    private var coachDay = LocalDate.now()
    private var coachRead: Job? = null
    private var dashboardLoading = true

    private fun refreshToday(periodic: Boolean = false) {
        coachRead?.cancel()
        val day = LocalDate.now()
        coachDay = day
        if (!periodic) {
            coachActivity = null
            dashboardLoading = true
            renderCoach()
        }
        antState = AntHeart.check(this)
        coachRead = lifecycleScope.launch {
            var load = Movement()
            var history = PersonalHistory()
            var check = "Health Connect • oprávnění nelze ověřit"
            val result = try {
                readCoachToday(HealthConnectClient.getOrCreate(this@MainActivity), day,
                    diaryPrefs("guided_session_v1",MODE_PRIVATE).all, fullHistory = !periodic, prior = personal, personal = { history = it }, movement = { load = it }) { granted, read, stamp ->
                    val missing = (permissions - granted).map {
                        when (it.substringAfterLast('.')) {
                            "READ_DISTANCE" -> "vzdálenost (volitelné)"
                            "READ_SLEEP" -> "spánek"
                            "READ_EXERCISE" -> "aktivity"
                            "READ_HEART_RATE" -> "tep"
                            "READ_STEPS" -> "kroky"
                            else -> "aktivní kalorie"
                        }
                    }
                    val format = DateTimeFormatter.ofPattern("d. M. HH:mm").withZone(ZoneId.systemDefault())
                    check = "Health Connect • " + (if (missing.isEmpty()) "všech ${permissions.size} oprávnění" else "chybí " + missing.joinToString()) +
                        (if (read) "\nAktivity načteny " + format.format(Instant.now()) else "\nAktivity nedostupné") +
                        "\nPoslední změna aktivity Garminu v načtených datech: " + (stamp?.let { format.format(it) } ?: "nezjištěna")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) { null }
            ensureActive()
            if (day != LocalDate.now()) {
                refreshToday()
                return@launch
            }
            if (periodic && DailyWidget.enabled(this@MainActivity)) {
                val stillAllowed=coachSource { HealthPermission.getReadPermission(StepsRecord::class) in
                    HealthConnectClient.getOrCreate(this@MainActivity).permissionController.getGrantedPermissions() }
                ensureActive()
                if(stillAllowed==true) DailyWidget.record(this@MainActivity,load.steps,Instant.now(),ZoneId.systemDefault())
                else DailyWidget.hideSteps(this@MainActivity)
            }
            movementToday = day to load
            personal = history
            if (!periodic) refreshProfileTrend(personal)
            if (!periodic) closeProgramWeek(day,personal)
            healthCheck = check
            dashboardLoading = false
            val changed=coachActivity?.second?.records!=result?.records
            coachActivity = result?.let { day to it }
            if(periodic && changed && day>=periodStart() && day<periodEnd()) readHealth()
            renderCoach()
        }
    }

    private fun renderCoach() {
        val today = LocalDate.now()
        val prefs = shiftPreferences()
        val shifts = getStoredShifts()
        val skipped = prefs.getString("coachSkipDay", null) == today.toString()
        val saved = runCatching {
            val plans = JSONArray(prefs.getString("workouts", "[]"))
            (0 until plans.length()).mapNotNull { plans.optJSONObject(it) }
                .filter { it.optString("day") == today.toString() }
        }.getOrNull()
        val manual = if (saved == null) "plán nelze načíst, zkontroluj deník"
            else saved.lastOrNull()?.let { "${it.optString("kind")} • ${it.optInt("minutes")} min" }
        val targets = saved.orEmpty().mapNotNull {
            val range = coachRange(it.optString("lowHr"), it.optString("highHr")) ?: return@mapNotNull null
            WorkoutPlan(today, it.optString("kind"), it.optInt("minutes")) to range
        }
        val activity = coachActivity?.takeIf { it.first == today }?.second
        val performance = postTraining(activity, diaryPrefs("guided_session_v1",MODE_PRIVATE).all,
            today, ZoneId.systemDefault())
        val now = LocalTime.now()
        val measured = activity?.copy(excessiveLoad = performance.reduce, confirmedWindows = performance.timers)
        val observed = observedTrainingMinutes(measured,today,ZoneId.systemDefault(),Instant.now())
        val forCoach = measured?.let {
            val closed = observed.filterKeys { date -> date < today }
            if (closed.isEmpty()) it else {
                val prior = it.history ?: CoachHistory(emptyMap(),emptyMap())
                it.copy(history=prior.copy(minutes=prior.minutes + closed))
            }
        }
        val original = coachForToday(today, now, ZoneId.systemDefault(),
            shifts.optString(today.toString()), shifts.optString(today.minusDays(1).toString()),
            DailyGoal.on(today, prefs.all)?.kind, forCoach, skipped, prefs.coachRecovery(today),
            manual, targets, (1L..28L).mapNotNull { offset ->
                val date = today.minusDays(offset)
                shifts.optString(date.toString()).takeIf { it.isNotBlank() }?.let { date to it }
            }.toMap(),profile=trainingProfile(today,prefs.all)) { key ->
                if (key.startsWith("response.")) prefs.getString(key,null) else todayCard.decision(key)
            }
        val explicitHeavy=prefs.getBoolean("heavy.$today",false)
        val busy = prefs.all.heavyDay(today)
        extraButton.text="Další aktivity"+(prefs.all.extraLoad(today)?.let { " • "+it.label } ?: "")
        val prev = today.minusDays(1)
        val shift = shifts.optString(today.toString())
        val deadline = (prefs.all["freeUntil.$today"] as? Int)?.takeIf { it in 0..1439 }
        val available = availableMinutes(today,now,shift,prefs.coachRecovery(today).bedtime,deadline)
        val movement = movementToday?.takeIf { it.first == today }?.second ?: Movement()
        val sport = garminMovement(activity,today,ZoneId.systemDefault(),Instant.now())
        val timed = trainingLoad(original,today,prefs.all,movement,sport,available)
        val result = personalPlan(timed,today,personal,movement,sport,activity,prefs.all)
        todayCard.show(today, result, skipped, dashboardLoading)
        if(::fitnessPanel.isInitialized) {
            fitnessPanel.visibility=if(todayCard.isRunning) View.GONE else View.VISIBLE
            if(!dashboardLoading) fitnessPanel.refresh()
        }
        val guided = diaryPrefs("guided_session_v1",MODE_PRIVATE).all
        val running = "running" in guided
        updateMonth(today,forCoach,running,observed)
        if(!dashboardLoading) sports.update(today,activity,prefs.all,guided,result)
        val info=packageManager.getPackageInfo(packageName,0)
        decisionText=decisionDetails("${info.versionName} (${info.longVersionCode})",today,
            todayCard.weekToday(),result.explanation ?: result.historyReason,shiftLabel(shift),
            shiftLabel(shifts.optString(prev.toString())),trainingProfile(today,prefs.all),prefs.coachRecovery(today),
            forCoach,movement.steps,available,manual,skipped,busy,running,dashboardLoading)
        renderPlanList()
        val agenda = dailyAgenda(today,now,shift,shifts.optString(prev.toString()),result,activity,
            prefs.all,guided,busy,movement.steps,available,diaryPrefs("dinnerPlanV1",MODE_PRIVATE).all)
        design.show(now,shiftLabel(shift),agenda,result,movement,sport,busy,activity?.sleep?.upperMinutes)
        design.fieldValues(fieldGuide(now,agenda.events,nextFood,shift,design.load.text.toString(),agenda.headline,busy,agenda.detail))
        dayAdvice.visibility = if (running) View.GONE else View.VISIBLE
        heavy.visibility = dayAdvice.visibility
        dayAdvice.text = agenda.headline + "\nMůj den • plán a čas ›"
        agendaText = agenda.detail + (deadline?.let { "\nDnes mám čas do " + LocalTime.of(it/60,it%60) } ?: "")
        heavy.text = if (explicitHeavy) "✓ Náročný den • zrušit" else "Dnes fyzicky náročný den"
        heavy.setTextColor(Color.WHITE)
        heavy.backgroundTintList = android.content.res.ColorStateList.valueOf(
            if (explicitHeavy) Color.rgb(130,74,32) else Color.rgb(37,66,85))
        if (::shiftMeals.isInitialized) shiftMeals.refresh()
        feedback.text = performance.latest
        feedback.visibility = if (performance.latest == null) View.GONE else View.VISIBLE
        updateDashboardSummary()
    }

    private fun updateDashboardSummary() {
        val today = LocalDate.now()
        val activity = coachActivity?.takeIf { it.first == today }?.second
        val shift = shiftLabel(getStoredShifts().optString(today.toString()))
        val latest = activity?.records?.filter { it.completed }?.maxByOrNull { it.session.end }?.session
        val line = activityLine(LocalTime.now(), activity?.readAt, activity?.activityKnown == true,
            latest?.let { "${it.label} • ${it.minutes} min" }, dashboardLoading)
        val sleep = sleepLine(activity?.sleep, dashboardLoading)
        dashboardSummary.text = "Dnes • $shift   ›   Detail dne\n${goalSummary.text}\n$nextFood\n$line\n$sleep"
    }

    private fun renderShifts() {
        renderCoach()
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
            setTextColor(design.ink)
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
            var name="Rozpis směn"
            contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { cursor ->
                if(cursor.moveToFirst()) name=cursor.getString(0) ?: name
            }
            val mime=contentResolver.getType(uri) ?: ""
            val textFile=mime.startsWith("text/") || name.endsWith(".csv",true) || name.endsWith(".txt",true)
            if(mime.startsWith("image/")) {
                recognizeShiftPhoto(uri)
                return
            }
            if(!textFile) {
                keepShiftDocument(uri)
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

    private fun keepShiftDocument(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            toast("Přístup k podkladu může po zavření aplikace vypršet.")
        }
    }

    private fun recognizeShiftPhoto(uri:Uri) {
        val month = selectedDate
        try {
            val img=InputImage.fromFilePath(this,uri)
            val client=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            client.process(img).addOnSuccessListener { result ->
                client.close()
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if(result.text.isBlank()) {
                    previewShiftImport("", "Fotografie rozpisu", uri, month.year)
                } else {
                    val detected=parseShiftTable(result, month)
                    if(detected!=null) {
                        confirmShiftImport(detected.confirmedCodes,"Fotografie rozpisu",uri,detected.emptyLookingCells,detected.uncertainCells,month.year)
                    } else {
                        previewShiftImport(result.text,"Fotografie rozpisu",uri,month.year)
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

    private fun parseShiftTable(recognized:com.google.mlkit.vision.text.Text, month:LocalDate):ShiftTableResult? {
        val tokens=recognized.textBlocks.flatMap { block ->
            block.lines.flatMap { line ->
                line.elements.mapNotNull { item ->
                    item.boundingBox?.let { box ->
                        ShiftOcrToken(item.text.trim().uppercase(java.util.Locale.ROOT),
                            box.exactCenterX(),box.exactCenterY(),box.height().toFloat())
                    }
                }
            }
        }
        return parseShiftOcrTable(tokens,recognized.text,month)
    }

    private fun previewShiftImport(raw:String,name:String,uri:Uri,year:Int=selectedDate.year) {
        val editable=EditText(this).apply {
            setText(raw)
            minLines=5
            maxLines=15
            inputType=android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(20),dp(10),dp(20),dp(10))
        }
        val uncertain = parseShiftRows(raw,year).uncertainCells
        val review = AlertDialog.Builder(this)
            .setTitle(if (raw.isBlank()) "Žádné čitelné směny" else "Zkontroluj přečtené směny")
            .setMessage("Nic se zatím neuložilo. Oprav nebo doplň jeden den na řádek, např. 14.12.$year SD. D je dovolená, SD končí ve 14:00, V je volno. Nejasné uložené dny měň jen v kalendáři.")
            .setView(editable)
            .setNegativeButton("Zrušit",null)
            .setPositiveButton("Vyhodnotit",null).show()
        review.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val parsed = parseShiftRows(editable.text.toString(), year)
            if (parsed.confirmedCodes.isEmpty()) {
                editable.error = "Chybí jednoznačná směna. Oprav kódy a duplicitní data, nebo import zruš."
                editable.requestFocus()
            } else {
                review.dismiss()
                confirmShiftImport(parsed.confirmedCodes,name,uri,uncertain=uncertain + parsed.uncertainCells,year=year)
            }
        }
    }

    private fun confirmShiftImport(parsed:Map<String,String>,name:String,uri:Uri,emptyLooking:Set<String> = emptySet(),uncertain:Set<String> = emptySet(),year:Int) {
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
        val guidance=buildString {
            append("Jeden den na řádek, např. 2026-12-14 R. R/R2 = ranní, N/N2 = noční, SD = 06–14, D = dovolená, V = volno.")
            if(uncertain.isNotEmpty()) {
                append("\nNejasné dny (uložené směny uprav v kalendáři) ")
                append(uncertain.sorted().joinToString(", "))
                append(".")
            }
            if(emptyLooking.isNotEmpty()) append("\nVolna doplň až po kontrole prázdných polí na fotce.")
            append("\nUloží se pouze potvrzené řádky.")
        }
        val builder=AlertDialog.Builder(this)
            .setTitle("Upravit rozpoznané směny")
            .setMessage(guidance)
            .setView(input)
            .setNegativeButton("Zrušit",null)
            .setPositiveButton("Potvrdit a uložit",null)
        if(emptyLooking.isNotEmpty()) builder.setNeutralButton("Doplnit volna",null)
        val dialog=builder.create()
        dialog.setOnShowListener {
            if(emptyLooking.isNotEmpty()) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val saved=getStoredShifts().keys().asSequence().toSet()
                val edited=parseShiftRows(input.text.toString(),year)
                val additions=optionalFreeDates(emptyLooking,saved,edited.confirmedCodes.keys + edited.uncertainCells)
                if(additions.isEmpty()) toast("Žádná další volna k doplnění.")
                else {
                    val previous=input.text.toString().trimEnd()
                    val newRows=additions.joinToString("\n") { "$it V" }
                    input.setText(if(previous.isEmpty()) newRows else "$previous\n$newRows")
                    toast("Zkontroluj doplněná volna podle fotky, teprve potom ulož.")
                }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val lines=input.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
                val accepted=linkedMapOf<String,String>()
                var invalid:String?=null
                for(line in lines) {
                    // Require exactly one date + shift: don't silently omit bad rows.
                    val parsedLine=parseShiftRows(line,year).confirmedCodes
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
                        val json=shiftsForEdit() ?: return@setOnClickListener
                        val saved=json.keys().asSequence().associateWith { json.getString(it) }
                        val changes=changedShifts(saved,accepted)
                        val blocked = protectedShiftChanges(saved, accepted, uncertain, emptyLooking)
                        if(blocked.isNotEmpty()) {
                            input.error="Nejasné uložené dny změň jednotlivě v kalendáři. Vynech řádky " +
                                blocked.joinToString()
                            return@setOnClickListener
                        }
                        fun saveReviewed() {
                            if(!dialog.isShowing || shiftsForEdit()?.toString()!=json.toString()) {
                                toast("Rozpis se změnil. Zkontroluj ho znovu.")
                                return
                            }
                            keepShiftDocument(uri)
                            accepted.forEach { (day,code) -> json.put(day,code) }
                            prefs.edit().putString("shifts",json.toString())
                                .putString("shift_file_uri",uri.toString())
                                .putString("shift_file_name",name)
                                .putInt("shift_import_count",accepted.size).apply()
                            backup.afterRoster(accepted.count { (key,value) -> saved[key]!=value })
                            DailyWidget.refresh(this@MainActivity)
                            // Move to the first imported date so the result is visible.
                            selectedDate=LocalDate.parse(accepted.keys.minOrNull()!!)
                            period=0
                            refreshPeriod()
                            dialog.dismiss()
                            toast("Potvrzeno a uloženo "+accepted.size+" směn. Další změny uděláš v kalendáři.")
                        }
                        if(changes.isEmpty()) saveReviewed()
                        else AlertDialog.Builder(this)
                            .setTitle("Přepsat uložené směny?")
                            .setMessage(changes.entries.sortedBy { it.key }.joinToString("\n") { (day,code) ->
                                "$day   ${saved[day]} → $code"
                            })
                            .setNegativeButton("Zpět k úpravám",null)
                            .setPositiveButton("Potvrdit změny") { _,_ -> saveReviewed() }
                            .show()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun saveWorkout() {
        if(period!=0) { toast("Nejdřív vyber konkrétní den."); return }
        val minutes=workoutMinutes.text.toString().toIntOrNull()
        val low=workoutMinHr.text.toString().trim()
        val high=workoutMaxHr.text.toString().trim()
        if(minutes==null || minutes !in 5..240) { toast("Zadej délku 5 až 240 minut.");return }
        if(!validWorkoutHr(low,high)) {
            toast("Zadej platné tepové rozmezí nebo obě pole nech prázdná.");return
        }
        val prefs=diaryPrefs("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("workouts","[]")) } catch (_:Exception) {
            toast("Uložené tréninky nelze přečíst. Nový plán jsem neuložil.")
            return
        }
        arr.put(JSONObject().apply {
            put("day",selectedDate.toString());put("kind",workoutKind.selectedItem.toString())
            put("minutes",minutes)
            if(low.isNotBlank()) { put("lowHr",low.toInt());put("highHr",high.toInt()) }
        })
        prefs.edit().putString("workouts",arr.toString()).apply()
        renderWorkouts(emptyList(),null)
        renderCoach()
        readHealth()
        toast("Trénink uložen")
    }

    private fun otherActivities() {
        val today=LocalDate.now()
        val prefs=shiftPreferences()
        val key="extraLoad.$today"
        fun save(load:ExtraLoad?) {
            if(today!=LocalDate.now()) { toast("Den se změnil. Zvol aktivitu znovu."); return }
            prefs.edit().putString(key,load?.encode()).apply()
            DailyWidget.refresh(this)
            renderCoach()
        }
        val choices=OtherActivity.entries
        val dialog=AlertDialog.Builder(this).setTitle("Dnešní pohyb mimo hodinky")
            .setItems(choices.map { it.label }.toTypedArray()) { _,i ->
                AlertDialog.Builder(this).setTitle(choices[i].label)
                    .setMessage("Zohledním dnešní náročnost. Nahradím předchozí volbu bez přičtení minut nebo kalorií. Rozjetý trénink zůstane stejný.")
                    .setPositiveButton("Mírná"){_,_->save(ExtraLoad(choices[i],false))}
                    .setNegativeButton("Náročná"){_,_->save(ExtraLoad(choices[i],true))}
                    .setNeutralButton("Zrušit",null).show()
            }.setNegativeButton("Zavřít",null)
        if(prefs.contains(key)) dialog.setNeutralButton("Zrušit dnešní volbu"){_,_->save(null)}
        dialog.show()
    }

    private fun renderWorkouts(exercises:List<ExerciseSessionRecord>, heartRates:List<HeartRateRecord>?,
        metrics:Map<WorkoutSession,ActivityMetrics> = emptyMap(), loaded:Boolean=false) {
        val prefs=diaryPrefs("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("workouts","[]")) } catch (_:Exception) { JSONArray() }
        val plans=(0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.filter {
            val d=try { LocalDate.parse(it.optString("day")) } catch (_:Exception) { null }
            d!=null && d>=periodStart() && d<periodEnd()
        }
        val zone=ZoneId.systemDefault()
        val sessions = exercises.map {
            WorkoutSession(it.startTime, it.endTime, it.exerciseType, it.metadata.dataOrigin.packageName)
        }.distinct().sortedByDescending { it.start }
        val matches = suggestWorkouts(plans.map {
            WorkoutPlan(LocalDate.parse(it.getString("day")), it.optString("kind"), it.optInt("minutes"))
        }, sessions, zone)
        val pulses = heartRates?.groupBy { it.metadata.dataOrigin.packageName }?.mapValues { (_, records) ->
            records.flatMap { record -> record.samples.map { WorkoutPulse(it.time, it.beatsPerMinute) } }
        }
        fun describe(session: WorkoutSession, range: IntRange? = null): String {
            val pulse = if (pulses == null) "tep nedostupný"
                else session.pulseText(session.uniquePulse(sessions, pulses[session.source].orEmpty()), range)
            return activityDetails(session,metrics[session],zone)+"\n"+pulse
        }
        val rows = plans.mapIndexed { index, plan ->
            val target = if (plan.has("lowHr") && plan.has("highHr"))
                " • cílový tep ${plan.optInt("lowHr")}–${plan.optInt("highHr")} tep/min" else ""
            val actual = matches[index]?.let { "Možná shoda\n" + describe(it,coachRange(plan.optString("lowHr"),plan.optString("highHr"))) } ?: "Bez jednoznačné shody"
            "${plan.optString("day")} • ${plan.optString("kind")} • plán ${plan.optInt("minutes")} min$target\n$actual"
        }
        val imported = sessions.filter { it.end<=Instant.now() && it.end>it.start }.map { describe(it) }
        importedActivity.text=if(imported.isEmpty()) {
            if(loaded) "Health Connect • v období bez dokončené aktivity"
            else "Aktivity • bez ověřených údajů"
        } else imported.joinToString("\n\n")+"\n\nTep je ze vzorků stejného zdroje během aktivity. Klepnutím sbalíš přehled."
        diaryWorkouts="VLASTNÍ PLÁNY\n"+(if(rows.isEmpty()) "Bez ručně uloženého tréninku pro období" else rows.joinToString("\n\n"))+
            "\n\nShoda podle dne, typu a délky je orientační. Kombinované vlastní plány nepáruji."
        renderPlanList()
    }

    private fun saveFood(confirmed: PhotoMeal? = null) {
        val name=food.text.toString().trim()
        val kcal=mealNumber(calories.text.toString())
        val grams=mealNumber(protein.text.toString())
        if (protein.text.isNotBlank() && grams==null) {
            protein.error="Zadej nezáporné číslo nebo nech pole prázdné"
            return
        }
        if (name.isBlank() || kcal==null) {
            toast("Doplň název jídla a kalorie"); return
        }
        if (photoUri.isNotEmpty()) {
            val weight=photoGrams(portionWeight.text.toString())
            if (weight==null) {
                portionWeight.error="Zadej kladnou hmotnost v g (nejvýše 5 číslic a 3 desetinná místa)."
                portionWeight.requestFocus()
                return
            }
            val draft=PhotoMeal(photoUri,name,meal.selectedItem.toString(),kcal,grams,weight)
            if (confirmed != draft) {
                AlertDialog.Builder(this).setTitle("Potvrď jídlo a hmotnost")
                    .setMessage(draft.summary())
                    .setNegativeButton("Upravit", null)
                    .setPositiveButton("Potvrdit a uložit") { _, _ -> saveFood(draft) }
                    .show()
                return
            }
        } else if (confirmed != null) return
        val prefs=diaryPrefs("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("foods","[]")) } catch (_:Exception) {
            toast("Deník nelze načíst. Původní data zůstala zachována.")
            return
        }
        val now=java.time.LocalDateTime.now()
        arr.put(JSONObject().apply {
            put("recordedAt",now.toString())
            put("day",now.toLocalDate().toString());put("time",now.toLocalTime().toString().take(5))
            put("meal",meal.selectedItem.toString());put("name",name)
            put("kcal",kcal)
            put("protein", grams ?: 0.0) // Legacy readers require a numeric field.
            if (grams == null) put("proteinMissing", true)
            put("photo",photoUri)
            confirmed?.let { put("portionGrams",it.portionGrams) }
        })
        prefs.edit().putString("foods",arr.toString()).apply()
        food.text.clear();calories.text.clear();protein.text.clear()
        photoUri="";photoLabel.text="Bez fotografie"
        portionWeight.text.clear()
        portionWeight.visibility=View.GONE
        renderHistory()
        renderCoach()
        toast("Jídlo uloženo")
    }
    private var nextFood = "Jídlo • načítám…"

    private fun renderHistory() {
        val prefs=diaryPrefs("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("foods","[]")) } catch (_:Exception) {
            design.energy(null)
            nextFood = "Jídlo • deník nelze načíst"
            history.text="Deník nelze načíst."
            goalSummary.text="Zůstatek nelze určit."
            updateDashboardSummary()
            return
        }
        val today=LocalDate.now()
        val settings=prefs.all
        val loggedMeals = mutableSetOf<String>()
        val todayIntake=mutableListOf<Double?>()
        val intake=mutableListOf<Double?>()
        val proteins=mutableListOf<Double?>()
        val items=mutableListOf<String>()
        val start=periodStart()
        val end=periodEnd()
        for(i in 0 until arr.length()) {
            val x=arr.optJSONObject(i)
            val day=runCatching { LocalDate.parse(x?.optString("day")?.trim()) }.getOrNull()
            if(x==null || day==null) {
                // An undated meal cannot safely be excluded from either total.
                todayIntake.add(null)
                intake.add(null)
                proteins.add(null)
                continue
            }
            val energy=mealNumber(x.optString("kcal"))
            if(day==today) { todayIntake.add(energy); loggedMeals.add(x.optString("meal")) }
            if(day<start || day>=end) continue
            intake.add(energy)
            proteins.add(if (x.optBoolean("proteinMissing")) null else mealNumber(x.optString("protein")))
            items.add((if (period == 0) "" else day.format(DateTimeFormatter.ofPattern("d. M. "))) + x.optString("time")+" • "+x.optString("meal")+" • "+
                x.optString("name")+(if (x.has("portionGrams")) " • "+x.optString("portionGrams")+" g" else "")+
                " • "+(energy?.roundToInt() ?: "–")+" kcal"+
                (if(x.optString("photo").isNotEmpty()) " 📷" else ""))
        }
        design.energy(diaryTotal(todayIntake).takeIf { todayIntake.isNotEmpty() })
        nextFood = if (profileOn(today,settings)==null) "Nastav profil a omezení" else if (null in todayIntake) "Jídlo • neúplný deník" else nextMealLine(today,loggedMeals,
            diaryPrefs("dinnerPlanV1",MODE_PRIVATE).all,profileOn(today,settings)?.blocked,profileOn(today,settings)?.avoidedDishes.orEmpty())
        goalSummary.text=DailyGoal.on(today,settings)?.summaryForDay(todayIntake)
            ?: "Cíl není nastaven. Můžeš si zvolit i cíl bez počítání kalorií."
        updateDashboardSummary()
        val pastGoal=if(period==0 && start<today) DailyGoal.on(start,settings) else null
        val energyTotal=diaryTotal(intake)?.let { "$it kcal" } ?: "Neúplný příjem"
        val proteinTotal=diaryTotal(proteins)?.let { "$it g bílkovin" } ?: "bílkoviny neúplné"
        history.text=listOfNotNull(
            dateHeading.text.toString(),
            pastGoal?.summaryForDay(intake),
            if(intake.isNotEmpty()) "$energyTotal • $proteinTotal" else "Zatím žádná jídla",
            items.joinToString("\n\n")
        ).joinToString("\n")

    }

    private fun android.content.pm.PackageInfo.updateIdentity() = UpdateIdentity(
        packageName, longVersionCode, versionName,
        signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
    )

    private fun isPreviewChannel()=packageName.endsWith(".preview")

    private fun fetchReleaseText(url:String,maxBytes:Int=1_000_000):String = updateAttempts { attempt ->
        val conn=updateConnection(url,attempt)
        try {
            checkUpdateStatus(conn.responseCode)
            check(conn.responseCode==200) { "Neúplná odpověď serveru." }
            conn.inputStream.use { input ->
                val data=java.io.ByteArrayOutputStream()
                val buffer=ByteArray(8192)
                while(true) {
                    val count=input.read(buffer)
                    if(count<0) break
                    check(data.size()+count<=maxBytes) { "Odpověď serveru je příliš velká." }
                    data.write(buffer,0,count)
                }
                if(conn.contentLengthLong > data.size()) throw java.io.EOFException()
                data.toString("UTF-8")
            }
        } finally { conn.disconnect() }
    }

    private fun checkForUpdate(showNoUpdates:Boolean) {
        lifecycleScope.launch {
            try {
                val current=packageManager.getPackageInfo(packageName,0).versionName
                    ?: error("Chybí verze aplikace.")
                val version=current.removeSuffix("-preview")
                val installed=numericVersion("stable-v"+version)
                    ?: numericVersion("stable-v"+version+".0")
                    ?: error("Neznámá verze aplikace.")
                val remote=withContext(Dispatchers.IO) {
                    val releases=JSONArray(fetchReleaseText(
                        "https://api.github.com/repos/jiriparma89-ops/Parmic/releases?per_page=50"))
                    latestRelease(releases,isPreviewChannel())
                }
                if(remote==null || numericVersion(remote.tag)!!.zip(installed)
                        .firstOrNull { it.first!=it.second }?.let { it.first>it.second } != true) {
                    if(showNoUpdates) toast("Pro "+(if(isPreviewChannel()) "Preview" else "Parmic")+" není novější vydaná verze. Nainstalováno: $current")
                    return@launch
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Nová verze "+(if(isPreviewChannel()) "Parmic Preview" else "Parmic"))
                    .setMessage("Nainstalováno: $current\nK dispozici: ${remote.tag}\n\nPo stažení ověřím součet, verzi a podpis APK. Instalaci potvrdíš v Androidu.")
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

    private var updateJob:Job?=null
    private fun downloadAndInstall(release:RemoteApk) {
        if(updateJob?.isActive==true) return
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Povolit instalaci aktualizace")
                .setMessage("Android vyžaduje povolení instalace z Parmic. Po povolení se vrať do aplikace a klepni znovu na Dostupné aktualizace. Bez tvého potvrzení nic neinstaluji.")
                .setNegativeButton("Zrušit",null)
                .setPositiveButton("Otevřít nastavení") { _,_ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:"+packageName)))
                }.show()
            return
        }
        val progress=AlertDialog.Builder(this).setTitle("Stahuji "+release.tag)
            .setMessage("Ověřuji kontrolní součet vydání…")
            .setNegativeButton("Zrušit") { _,_ -> updateJob?.cancel() }
            .setCancelable(false).show()
        updateJob=lifecycleScope.launch {
            try {
                val archive=withContext(Dispatchers.IO) {
                    val expected=releaseChecksum(fetchReleaseText(
                        release.checksumUrl,1000),release.apkName)
                    val folder=File(cacheDir,"updates").apply { mkdirs() }
                    // A second download must not overwrite an APK already handed to Android.
                    val staleBefore=System.currentTimeMillis()-86_400_000L
                    folder.listFiles()?.filter { it.name.endsWith(".apk") && it.lastModified()<staleBefore }
                        ?.forEach { it.delete() }
                    val output=File.createTempFile("parmic-", ".apk", folder)
                    try {
                        var last=-1L
                        var previousAttempt=0
                        downloadUpdate(output,expected,{ updateConnection(release.assetUrl,it) },{ attempt,bytes,total ->
                            ensureActive()
                            val mb=bytes/1_048_576
                            if(last!=mb || previousAttempt!=attempt) {
                                previousAttempt=attempt
                                last=mb
                                val size=total?.let { " z "+((it+1_048_575)/1_048_576)+" MB" }.orEmpty()
                                runOnUiThread {
                                    if(progress.isShowing) progress.setMessage("Staženo $mb MB$size • pokus $attempt/3")
                                }
                            }
                        })
                        ensureActive()
                        val flags=PackageManager.GET_SIGNING_CERTIFICATES
                        val info=packageManager.getPackageArchiveInfo(output.absolutePath,flags)
                            ?: error("Stažený soubor není platné podepsané APK.")
                        val installed=packageManager.getPackageInfo(packageName,flags)
                        verifyUpdate(installed.updateIdentity(),info.updateIdentity(),release.tag)
                        output
                    } catch(e:Exception) {
                        output.delete()
                        throw e
                    }
                }
                val uri=FileProvider.getUriForFile(
                    this@MainActivity,packageName+".updates",archive)
                val install=Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri,"application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                historyDialog {
                    try {
                        startActivity(install)
                        toast("Potvrď instalaci v Androidu.")
                    } catch (_: Exception) {
                        toast("Instalaci nelze otevřít. Původní aplikaci neodinstalovávej.")
                    }
                }
            } catch(e:CancellationException) {
                throw e
            } catch(e:Exception) {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Aktualizaci se nepodařilo nainstalovat")
                    .setMessage((e.message ?: "Neznámá chyba")+
                        "\nPůvodní aplikace zůstala zachována. Nic neodinstalovávej.")
                    .setNeutralButton("Stránka vydání") { _,_ ->
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(release.page))) }
                            .onFailure { toast("Stránku vydání nelze otevřít.") }
                    }
                    .setNegativeButton("Zavřít",null)
                    .setPositiveButton("Zkusit znovu") { _,_ -> checkForUpdate(true) }.show()
            } finally {
                progress.dismiss()
            }
        }
    }

    private fun grant(requested:Set<String> = permissions) {
        if (HealthConnectClient.getSdkStatus(this)!=HealthConnectClient.SDK_AVAILABLE) {
            toast("Health Connect není dostupný");return
        }
        lifecycleScope.launch {
            try {
                val client=HealthConnectClient.getOrCreate(this@MainActivity)
                val missing=requested-client.permissionController.getGrantedPermissions()
                if(missing.isNotEmpty()) permissionLauncher.launch(missing)
                else toast("Přístup již povolen")
            }catch(e:Exception){toast("Chyba oprávnění: "+e.message)}
        }
    }
    private fun hideMinuteCharts() {
        listOf(sleepChart, exerciseChart, sleepTitle, exerciseTitle).forEach { it.visibility = View.GONE }
    }

    private fun showMinutes(chart: PeriodStepChart, title: TextView, values: Map<LocalDate, Long>,
        last: LocalDate, color: Int) {
        if (period == 0) return
        val days = generateSequence(periodStart()) { it.plusDays(1) }.takeWhile { it <= last }
            .associateWith { values[it] }
        if (days.values.all { it == null }) return
        title.visibility = View.VISIBLE
        chart.displayValues(days, title.text.toString(), color, ::openDashboardDay)
    }

    private fun readHealth() {
        if (!::stepsGraph.isInitialized) return
        healthRead?.cancel()
        val ticket = DailyWidget.stepReads.begin()
        fun denySteps() = DailyWidget.stepReads.accept(ticket, false) {
            DailyWidget.hideSteps(this@MainActivity)
        }
        renderCoach()
        if (::workoutHistory.isInitialized) renderWorkouts(emptyList(), null)
        hideMinuteCharts()
        periodChart.visibility=View.GONE
        stepsGraph.visibility=View.GONE
        stepsHeading.text=stepHeading(null)
        summary.text="Načítám dostupné údaje…"
        if(HealthConnectClient.getSdkStatus(this)!=HealthConnectClient.SDK_AVAILABLE) {
            denySteps()
            summary.text="Health Connect není dostupný"; return
        }
        val parts=mutableListOf<String>()
        healthRead=lifecycleScope.launch {
            try {
                val client=HealthConnectClient.getOrCreate(this@MainActivity)
                val granted=client.permissionController.getGrantedPermissions()
                ensureActive()
                val canReadSteps = HealthPermission.getReadPermission(StepsRecord::class) in granted
                if (!canReadSteps) denySteps()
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
                val metric = StepsRecord.COUNT_TOTAL
                val all = if (canReadSteps) client.aggregate(AggregateRequest(setOf(metric), range)) else null
                ensureActive()
                val total = all?.get(metric)
                if (canReadSteps && period == 0 && selectedDate == now.atZone(zone).toLocalDate()) {
                    val stillAllowed = HealthPermission.getReadPermission(StepsRecord::class) in
                        client.permissionController.getGrantedPermissions()
                    ensureActive()
                    if (!stillAllowed) throw SecurityException()
                    DailyWidget.stepReads.accept(ticket, stillAllowed) {
                        DailyWidget.record(this@MainActivity, total, now, zone)
                    }
                }
                stepsHeading.text = stepHeading(total)
                parts.add("Health Connect • načteno " + stepTime(Instant.now(), zone))
                if (!canReadSteps) {
                    parts.add("Kroky: chybí oprávnění v Health Connect.")
                } else if (all == null || total == null) {
                    parts.add("Pro toto období nejsou údaje o krocích. Zkontroluj synchronizaci zdroje.")
                } else {
                    parts.add(stepOrigins(all.dataOrigins.map { it.packageName }))
                    if (period != 0) {
                        val series = optionalStepDetail {
                            val localStart = start.atZone(zone).toLocalDateTime()
                            val localEnd = end.atZone(zone).toLocalDateTime()
                            val daily = client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(
                                setOf(metric), TimeRangeFilter.between(localStart, localEnd), java.time.Period.ofDays(1)))
                            dailyStepSeries(localStart.toLocalDate(), end.minusNanos(1).atZone(zone).toLocalDate(),
                                total, daily.map { it.startTime.toLocalDate() to it.result[metric] })
                        }
                        ensureActive()
                        if (series != null) {
                            periodChart.display(series, ::openDashboardDay)
                            parts.add(series.summary)
                            parts.add("Klepnutím na sloupec otevřeš den. Pomlčka značí chybějící údaje.")
                        } else parts.add("Denní údaje chybí nebo nesouhlasí s celkovým počtem kroků.")
                    }
                    summary.text = parts.joinToString("\n")
                    // Raw records are for provenance only. Never sum them across sources.
                    val latest = optionalStepDetail {
                        client.readRecords(ReadRecordsRequest(StepsRecord::class, range,
                            ascendingOrder = false, pageSize = 1)).records.firstOrNull()
                    }
                    ensureActive()
                    if (period == 0 && selectedDate == now.atZone(zone).toLocalDate()) {
                        parts.add(stepRecency(latest?.endTime, now))
                    }
                    if (latest != null) {
                        parts.add("Nejnovější záznam kroků začíná " +
                            stepTime(latest.startTime, zone) + " (" + latest.metadata.dataOrigin.packageName + ")")
                    } else if (period != 0 || selectedDate != now.atZone(zone).toLocalDate()) {
                        parts.add("Čas záznamu kroků není dostupný.")
                    }
                    parts.add("Čas načtení není čas synchronizace hodinek. Součet závisí na prioritách zdrojů v Health Connect.")
                    if (period == 0) {
                        val hours = optionalStepDetail {
                            val groups = client.aggregateGroupByDuration(AggregateGroupByDurationRequest(
                                setOf(metric), range, Duration.ofHours(1)))
                            hourlySteps(groups.map { it.startTime to it.result[metric] }, zone, total, selectedDate)
                        }
                        ensureActive()
                        if (hours != null) {
                            stepsGraph.chartDate=selectedDate
                            stepsGraph.values=hours
                            stepsGraph.visibility=View.VISIBLE
                        } else parts.add("Hodinová data chybí nebo nesouhlasí s denním součtem. Zkus údaje obnovit.")
                    }
                }
                summary.text = parts.joinToString("\n")
                if(granted.contains(HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class))) {
                    val a=coachSource { client.aggregate(AggregateRequest(setOf(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),range)) }
                    parts.add(activeEnergyLabel(a?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories?.roundToInt()))
                } else parts.add("Aktivní výdej: chybí oprávnění")
                if(granted.contains(HealthPermission.getReadPermission(SleepSessionRecord::class))) {
                    val first = periodStart()
                    val last = minOf(now.atZone(zone).toLocalDate(), periodEnd().minusDays(1))
                    // Include the night preceding the earliest wake day.
                    val from = minOf(first, last.minusDays(29)).minusDays(1).atStartOfDay(zone).toInstant()
                    val sleepRange = TimeRangeFilter.between(from, end)
                    try {
                        val sleep = healthPages { token ->
                            val page = client.readRecords(ReadRecordsRequest(
                                SleepSessionRecord::class, sleepRange, pageToken = token))
                            ensureActive()
                            page.records.map { it.asSleepEntry() } to page.pageToken
                        }
                        ensureActive()
                        showMinutes(sleepChart, sleepTitle, wakeDayMinutes(sleep,zone,now), last, Color.rgb(181,158,255))
                        parts.add(sleepHistory(sleep, first, last, zone, now))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: SecurityException) {
                        parts.add("Spánek: zkontroluj oprávnění k historii.")
                    } catch (_: Exception) {
                        parts.add("Spánek: historii se nepodařilo načíst.")
                    }
                    ensureActive()
                } else parts.add("Spánek: chybí oprávnění")
                val exercises=if(granted.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class))) {
                    healthPages { token ->
                        val page = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageToken = token))
                        ensureActive()
                        page.records to page.pageToken
                    }
                } else emptyList()
                ensureActive()
                val uniqueExercises = exercises.distinctBy {
                    WorkoutSession(it.startTime, it.endTime, it.exerciseType, it.metadata.dataOrigin.packageName)
                }
                parts.add(if(granted.contains(HealthPermission.getReadPermission(ExerciseSessionRecord::class)))
                    "Aktivity: "+uniqueExercises.size else "Aktivity: chybí oprávnění")
                if (period != 0 && uniqueExercises.isNotEmpty()) {
                    val sessions = uniqueExercises.map {
                        WorkoutSession(it.startTime,it.endTime,it.exerciseType,it.metadata.dataOrigin.packageName)
                    }
                    showMinutes(exerciseChart,exerciseTitle,activityMinutes(sessions,start,end,zone,now),
                        end.minusNanos(1).atZone(zone).toLocalDate(), Color.rgb(114,221,159))
                }
                val heartRates=if(granted.contains(HealthPermission.getReadPermission(HeartRateRecord::class))) coachSource {
                    healthPages { token ->
                        val page = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range, pageToken = token))
                        ensureActive()
                        page.records to page.pageToken
                    }
                } else null
                ensureActive()
                val metrics=readActivityMetrics(client,granted,range,uniqueExercises.map {
                    WorkoutSession(it.startTime,it.endTime,it.exerciseType,it.metadata.dataOrigin.packageName)
                })
                ensureActive()
                renderWorkouts(uniqueExercises,heartRates,metrics,
                    HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted)
                summary.text=parts.joinToString("\n")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                if (e is SecurityException) {
                    denySteps()
                    stepsHeading.text = stepHeading(null)
                    stepsGraph.visibility = View.GONE
                    hideMinuteCharts()
                    periodChart.visibility = View.GONE
                    summary.text = "Zkontroluj oprávnění v Health Connect."
                } else {
                    parts.add("Některé údaje se nepodařilo načíst. Zkus je obnovit.")
                    summary.text = parts.joinToString("\n")
                }
            }
        }
    }

    private suspend fun <T> optionalStepDetail(load: suspend () -> T): T? =
        try { load() }
        catch (e: CancellationException) { throw e }
        catch (e: SecurityException) { throw e }
        catch (_: Exception) { null }
}

private class HourlyStepsChart(context:Context):View(context) {
    // Incoming Health Connect values are steps PER HOUR. Garmin-style day chart
    // displays the cumulative total, not a series of isolated hourly spikes.
    private var picked = -1
    init {
        isClickable=true
        setOnClickListener {
            if(picked in 0..23 && (chartDate!=LocalDate.now() || picked<=LocalTime.now().hour)){
                val total=values.take(picked+1).sum()
                Toast.makeText(context,"$picked h • celkem do konce intervalu $total kroků",Toast.LENGTH_SHORT).show()
            }
        }
    }
    override fun onTouchEvent(event:android.view.MotionEvent):Boolean{
        if(event.actionMasked==android.view.MotionEvent.ACTION_UP){
            val left=maxOf(dp(46f),labelPaint.measureText("999.9k")+dp(8f))
            picked=kotlin.math.floor((event.x-left)*24/(width-dp(16f)-left).coerceAtLeast(1f)).toInt()
        }
        return super.onTouchEvent(event)
    }
    var values=IntArray(24)
        set(v) {
            field=v.copyOf()
            contentDescription = "Kroky během dne $chartDate • celkem ${v.sum()}. " +
                v.indices.filter { v[it] > 0 }.joinToString(", ") { "$it h • ${v[it]}" }
            invalidate()
        }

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
        val left=maxOf(dp(46f),labelPaint.measureText("999.9k")+dp(8f))
        val right=w-dp(16f)
        val top=dp(18f)
        val bottom=h-maxOf(dp(34f),labelPaint.textSize+dp(12f))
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
        val spacing = if ((right-left)/6f < labelPaint.measureText("00")+dp(8f)) 8 else 4
        for(hour in 0..24 step spacing) {
            val x=left+(right-left)*hour/24f
            canvas.drawText(hour.toString().padStart(2,'0'),x.coerceIn(left,right),bottom+labelPaint.textSize+dp(3f),labelPaint)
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
