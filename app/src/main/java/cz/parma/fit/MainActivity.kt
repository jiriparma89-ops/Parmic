package cz.parma.fit

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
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
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var screen: LinearLayout
    private lateinit var summary: TextView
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
        HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    )
    private val permissionLauncher = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted -> toast(if (granted.isEmpty()) "Oprávnění nebyla udělena" else "Oprávnění aktualizována") }
    private val photoLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri:Uri? ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_:Exception) {}
            photoUri=uri.toString()
            photoLabel.text="Fotografie vybrána"
        }
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll=ScrollView(this)
        screen=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(32,40,32,32)
        }
        scroll.addView(screen)
        setContentView(scroll)
        header("Parma Fit")
        label("Osobní kalorický deník • údaje zůstávají v telefonu")
        summary=label("Zatím nenačteny údaje z Garminu")
        button("Povolit Health Connect") { grant() }
        button("Načíst dnešní kroky, spánek a aktivity") { readHealth() }
        header("Přidat jídlo")
        meal=Spinner(this).apply {
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,
                listOf("Snídaně","Svačina","Oběd","Večeře","Ostatní"))
        }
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
    }

    private fun header(t:String) {
        screen.addView(TextView(this).apply {
            text=t; textSize=25f; setPadding(0,20,0,14)
        })
    }
    private fun label(t:String):TextView {
        return TextView(this).apply {
            text=t; textSize=17f; setPadding(0,8,0,12); screen.addView(this)
        }
    }
    private fun button(t:String, action:()->Unit) {
        screen.addView(Button(this).apply { text=t; setOnClickListener{action()} })
    }
    private fun field(hintText:String,numeric:Boolean):EditText {
        return EditText(this).apply {
            hint=hintText; setSingleLine(true)
            if (numeric) inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            screen.addView(this)
        }
    }
    private fun toast(t:String) { Toast.makeText(this,t,Toast.LENGTH_LONG).show() }
    private fun today()=LocalDate.now().toString()
    private fun saveFood() {
        val name=food.text.toString().trim()
        val kcal=calories.text.toString().toDoubleOrNull()
        if (name.isBlank() || kcal==null || kcal<0) {
            toast("Doplň název jídla a kalorie"); return
        }
        val prefs=getSharedPreferences("parma_fit",MODE_PRIVATE)
        val arr=try { JSONArray(prefs.getString("foods","[]")) } catch (_:Exception) { JSONArray() }
        arr.put(JSONObject().apply {
            put("day",today());put("time",LocalTime.now().toString().take(5))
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
            if(x.optString("day")!=today()) continue
            total+=x.optDouble("kcal");prot+=x.optDouble("protein")
            items.add(x.optString("time")+" • "+x.optString("meal")+" • "+
                x.optString("name")+" • "+x.optDouble("kcal").roundToInt()+" kcal"+
                (if(x.optString("photo").isNotEmpty()) " 📷" else ""))
        }
        history.text="Celkem: "+total.roundToInt()+" kcal • "+prot.roundToInt()+" g bílkovin\n\n"+
            (if(items.isEmpty()) "Zatím žádná jídla" else items.joinToString("\n\n"))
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
        if(HealthConnectClient.getSdkStatus(this)!=HealthConnectClient.SDK_AVAILABLE) {
            toast("Health Connect není dostupný");return
        }
        lifecycleScope.launch {
            try {
                val client=HealthConnectClient.getOrCreate(this@MainActivity)
                val granted=client.permissionController.getGrantedPermissions()
                if(!granted.containsAll(permissions)) { toast("Nejdříve povol Health Connect");return@launch }
                val start=LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
                val end=LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
                val range=TimeRangeFilter.between(start,end)
                val a=client.aggregate(AggregateRequest(
                    setOf(StepsRecord.COUNT_TOTAL,ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),range
                ))
                val sleep=client.readRecords(ReadRecordsRequest(SleepSessionRecord::class,range)).records
                val minutes=sleep.sumOf {
                    val s=maxOf(start,it.startTime);val e=minOf(end,it.endTime)
                    if(e>s) Duration.between(s,e).toMinutes() else 0L
                }
                val exercises=client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class,range)).records
                val text="Kroky: "+(a[StepsRecord.COUNT_TOTAL] ?: 0L)+
                    "\nAktivní výdej: "+(a[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories?.roundToInt() ?: 0)+" kcal"+
                    "\nSpánek (dnešní překryv): "+minutes/60+" h "+minutes%60+" min"+
                    "\nAktivity: "+exercises.size+
                    (if(exercises.isEmpty()) "" else "\n"+exercises.joinToString("\n") {
                        (it.title ?: "Pohyb")+" • "+Duration.between(it.startTime,it.endTime).toMinutes()+" min"
                    })
                summary.text=text
            } catch(e:Exception) { toast("Health Connect: "+e.message) }
        }
    }
}