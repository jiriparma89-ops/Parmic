package cz.parma.fit
import org.junit.Test
import org.junit.Assert.*
import java.time.*
import org.json.JSONObject
import java.io.File
import androidx.health.connect.client.records.ExerciseSessionRecord as Session

class Example83Test {
 @Test fun compare() {
    val day=LocalDate.of(2026,12,27)
    val profile=CoreProfile(95.0,85.0,day.plusDays(200),40,180,true,1,60,emptySet(),customRestrictions="laktóza")
    val shifts=JSONObject().apply { repeat(30){put(day.plusDays(it.toLong()).toString(),"NVVRRVVV".getOrNull(it)?.toString() ?: "V")} }
    val prefs=mapOf("shifts" to shifts.toString(),"profile.$day" to profile.encode())
    val empty=emptyMap<String,String>()
    val rest=GuidedPlan("Odpočinek",emptyList(),"Noční směna")
    fun run(changes:Map<String,String>)=combinedMonth(day,rest,prefs+changes,empty,empty,null)
    val base=run(empty)
    val d=day.plusDays(2)
    val night=run(mapOf("shifts" to shifts.put(d.toString(),"N").toString()))
    val rapid=run(mapOf("profileTrend.$d" to "95.0|93.0"))
    val later=run(mapOf("profile.$d" to profile.copy(deadline=day.plusDays(365)).encode()))
    for(m in listOf(base,night,rapid,later)) {
        assertEquals(base.take(2),m.take(2))
        assertTrue(m.all { row->row.meals.values.none { PantryItem.YOGURT in it.perPlate } })
    }
    assertTrue(night[2].training.plan.steps.isEmpty())
    val zone=ZoneId.of("Europe/Prague")
    val start=d.atTime(10,0).atZone(zone).toInstant()
    val record=CoachRecord(WorkoutSession(start,start.plusSeconds(2880),Session.EXERCISE_TYPE_RUNNING_TREADMILL,GARMIN_ORIGIN),emptyList(),true)
    fun sync(n:Int)=coachForToday(d,LocalTime.NOON,zone,"V","V",profile.kind,
        CoachActivity(LocalTime.NOON,n>0,CoachSleep(480,"simulace"),records=List(n){record}),false,CoachRecovery(target=96..117),null,
        emptyList(),profile=profile){null}
    val original=sync(0)
    val timer=GuidedSession.start(original.plan,d,10)
    val result=sync(2)
    assertEquals(sync(1),result)
    assertEquals(40L,result.credit)
    assertEquals(3600,timer.plan.totalSeconds)
    File("build/reports/Adapt83.md").writeText(buildString {
        appendLine("# Dopad změn na 29. prosince")
        appendLine("Modelové vstupy 95 → 85 kg, 200 dní, 40 let, muž, 180 cm, lehký pohyb, výdrž 60 minut, vyloučená laktóza. Automatický příjem. V každém scénáři zůstaly 27. a 28. prosinec stejné.")
        for((title,rows) in listOf("Původní volno" to base,"Změna volna na noční" to night,"Týdenní průměry 95 → 93 kg" to rapid,"Posun termínu na 365 dní od začátku" to later)){
            appendLine("\n## $title\n")
            appendLine(rows[2].summary().replace("\n","  \n"))
            appendLine("\n"+rows[2].menu().replace("\n","  \n"))
        }
        appendLine("\n## Simulace opakovaného importu stejného 48minutového pásu z Garminu\n")
        appendLine("Před importem • "+original.plan.title)
        appendLine("\nPo dvou importech • ${result.credit} min započteného kardia. "+result.plan.title+" "+result.importText)
        appendLine("\nJiž spuštěný plán zůstává dlouhý ${timer.plan.totalSeconds/60} minut.")
    })
 }
}
