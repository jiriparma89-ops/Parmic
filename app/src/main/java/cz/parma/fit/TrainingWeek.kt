package cz.parma.fit

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import org.json.JSONArray
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class TrainingDay(val day: LocalDate, val shift: String, val plan: GuidedPlan)

// A rolling, read-only outlook. Never store projections as completed activities or
// feed them back to the coach as measured minutes. Today belongs to TodayCard.
internal fun trainingWeek(
    today: LocalDate, current: GuidedPlan?, settings: Map<String,*>, finished: Boolean = false, days: Int = 7,
    observed: Map<LocalDate,Long> = emptyMap(), skip:Int=0, history:CoachHistory?=null, garmin:GarminBaseline?=null
): List<TrainingDay> {
    require(days in 1..1861)
    val shifts = checkedShifts(settings["shifts"])
    val reserved = runCatching {
        val rows = JSONArray((settings["workouts"] ?: "[]") as String)
        (0 until rows.length()).map { LocalDate.parse(rows.getJSONObject(it).getString("day")) }.toSet()
    }.getOrNull()
    fun read(key:String) = settings[key] as? String
    fun range(key:String) = coachRange(read(key+"Low").orEmpty(),read(key+"High").orEmpty())
    val state = CoachRecovery(target=range("coach"),bikeTarget=range("coachBike"))
    // The completed card has no steps. Read the confirmed duration separately.
    val actual = recentCompletions(if (finished) today.plusDays(1) else today,::read)
    val completed = actual.filterNot { it.recovery }
    val proof=sustainedMix(today,completed,history,::read)
    val weekly = WeeklyTraining(today,actual,observed)
    val styles=mutableMapOf<CoachMode,String>()
    var circuits = 0
    var yesterdayMinutes = 0
    // Only confirmed capacity or today's smaller recommendation may set the ceiling.
    // Projections alternate exercises but never advance the training level.
    val cycle=effective("profile.",today,settings)?.let { programOn(today,it,settings) }
    val capacity = current?.mix
    var variant = 1 - (capacity?.variant ?: 1)
    // Reserve forecast minutes for scheduling only. Never count them as evidence of capacity.
    val lowEnergy=settings["coachLowEnergyDay"]==today.toString()
    val fatigue=settings["coachFatigueDay"]==today.toString()
    val pain=settings["coachPainDay"]==today.toString()
    val debt=sleepDebt(today,history)
    val todaySleep=history?.sleep?.get(today)
    val short=todaySleep!=null && todaySleep in 1L..359L
    val strain=actual.any { it.day>=today.minusDays(1) && it.rating==Effort.HARD }
    val observedToday=maxOf(observed[today] ?: 0L,actual.firstOrNull { it.day==today }?.minutes?.toLong() ?: 0L)
    var lastMode = actual.firstOrNull { it.mode == CoachMode.WALK || it.mode == CoachMode.BIKE }?.mode
    return (0L until days.toLong()).asSequence().map { offset ->
        val day = today.plusDays(offset)
        val shift = shifts?.optString(day.toString()).orEmpty()
        val previous = shifts?.optString(day.minusDays(1).toString()).orEmpty()
        val goal = DailyGoal.on(day, settings)?.kind
        val profile = trainingProfile(day,settings)?.takeUnless { it.paused }
        val future=if(cycle!=null && day>cycle.until && effective("profile.",day,settings)==effective("profile.",today,settings) && profile?.kind==GoalKind.LOSE)
            phaseOutlook(cycle.phase)[((day.toEpochDay()-cycle.from.toEpochDay())/7%4).toInt()] else null
        val phase=profile?.phase ?: future
        val learned=proof?.takeIf { goal==GoalKind.LOSE && profile!=null && !profile.rapidChange &&
            it.total <= (profile.capacity.takeIf { n -> n>0 } ?: 60) }
        val declared = profile?.capacity?.takeIf { it > 0 } ?: learned?.total?.takeIf { it==60 }
        val choice = if (declared == 60 && goal == GoalKind.LOSE && profile != null && !profile.rapidChange)
            weekly.choose(day,shift,profile.copy(phase=phase)) else null
        val caution = offset == 1L && (finished || settings.heavyDay(today) ||
            current?.steps?.isEmpty() == true || (current?.totalSeconds ?: Int.MAX_VALUE) <= 480)
        val recent=weekly.priorMinutes(day,2)
        val remaining=180-weekly.priorMinutes(day,6)
        val warning=if(offset!=1L || profile==null) null else when {
            pain -> "Dnes hlášená bolest kolene. Před návratem ověř, že bolest ustoupila."
            fatigue -> "Po hlášené únavě nejprve ověř zotavení."
            lowEnergy -> "Dnes málo energie, zítra znovu ověř připravenost."
            strain -> "Poslední trénink byl příliš těžký."
            debt!=null -> debt.reason
            short && observedToday>=30 -> "Krátký spánek a $observedToday min doloženého pohybu."
            else -> null
        }
        fun pause(title: String) = GuidedPlan(title, emptyList(), "")
        val plan = when {
            offset == 0L -> current ?: pause("Zkontroluj dnešní kartu")
            previous in setOf("N","N2") -> pause("Po noční • nejdřív spánek, po synchronizaci ověřím možnost uvolnění")
            shift in setOf("N","N2") -> pause("Před noční • možnost uvolnění ověřím podle spánku a času do směny")
            reserved == null -> pause("Nelze ověřit uložené tréninky")
            profile != null && settings.heavyDay(day) -> pause("Náročný den • odpočinek")
            profile != null && declared == 60 && shift in setOf("R","R2") &&
                shifts?.optString(day.minusDays(2).toString()) in setOf("N","N2") ->
                pause("Po přechodu z noční na dlouhou ranní odpočinek")
            choice?.kind == TrainingLoad.REST -> GuidedPlan("Úplný odpočinek • ${choice.reason}",emptyList(),choice.note)
            declared != null && declared < 8 -> pause("Krátká výdrž • návrat prober s fyzioterapeutem")
            warning!=null && (pain || fatigue || lowEnergy && short) -> pause(warning)
            choice==null && remaining<20 -> pause("Zátěž za šest dní včetně rezervací je ${180-remaining} min. Před dalším tréninkem ověř regeneraci.")
            day in reserved -> pause("Vlastní plán v deníku • nic nepřidávám")
            shift.isEmpty() || previous.isEmpty() -> if(profile==null)
                pause("Směna chybí • ověř odpočinek po noční")
            else {
                val duration=minOf(declared ?: 10,if(yesterdayMinutes>=24) 10 else 12)/2*2
                GuidedPlan("Předběžně • lehké uvolnění vsedě $duration min",
                    guidedSteps(CoachMode.STRENGTH,duration-6,"velmi lehce"),
                    "Chybí směna. Po noční dej přednost spánku. Před cvičením ověř směnu a aktuální stav.",
                    CoachMode.STRENGTH,activeRecovery=true)
            }
            choice?.kind == TrainingLoad.RECOVERY -> recoveryPlan(alternateDevice(lastMode),variant,choice.note)
            declared != null && declared < 12 -> GuidedPlan("Krátká chůze podle profilu • ${declared/2*2} min",
                guidedSteps(CoachMode.WALK,declared/2*2-6,"velmi lehce"),
                "Výdrž v profilu je pod 12 minut. Při bolesti odpočívej.", CoachMode.WALK,target=state.target)
            warning!=null -> recoveryPlan(alternateDevice(lastMode),variant,warning,minOf(16,declared ?: 16))
            choice==null && profile!=null && (yesterdayMinutes>=50 || recent>=90 || remaining<minOf(60,declared ?: 60)) ->
                recoveryPlan(alternateDevice(lastMode),variant,
                    "Za poslední dva dny včetně rezervací $recent min, v týdenním plánu zbývá $remaining min. Před startem ověřím výkon, spánek a koleno.",
                    minOf(declared ?: 20,if(profile.rapidChange) 12 else 20))
            else -> {
                val watch=garmin?.takeIf { profile!=null && goal==GoalKind.LOSE && declared==null &&
                    learned==null && !profile.rapidChange && !caution && yesterdayMinutes<24 &&
                    completed.all { it.minutes<=16 && it.rating!=Effort.HARD } }
                val preferred = autoSport(shift,goal,state,day,completed)
                val mode = watch?.mode ?: when {
                    profile != null && lastMode != null -> alternateDevice(lastMode)
                    preferred == CoachMode.BIKE -> CoachMode.BIKE
                    lastMode == CoachMode.WALK && goal == GoalKind.FITNESS -> CoachMode.BIKE
                    else -> CoachMode.WALK
                }
                // A goal session in the calendar is not a prescription for today.
                // Never feed these illustrative minutes into the daily coach.
                val targetOnly = goal == GoalKind.LOSE && profile != null && declared == null &&
                    watch==null && !profile.rapidChange && !caution && completed.isEmpty() && yesterdayMinutes < 24
                val budget = if (profile != null) {
                    val reference = when {
                        targetOnly -> 60
                        learned!=null -> learned.total
                        knownHourAfterPreset(today,declared,completed,null,::read) -> 60
                        completed.isNotEmpty() -> nextMix(today,"V",10,completed,history,false,declared,::read,mode).total
                        declared != null -> declared
                        else -> capacity?.total ?: 14
                    }
                    val limit = when {
                        profile.rapidChange || caution && choice == null -> 12
                        choice == null && yesterdayMinutes >= 24 -> 20
                        else -> reference
                    }
                    if(watch!=null) Mix(minOf(watch.cardio,if(shift in setOf("R","R2","SD")) 20 else 24),4,variant)
                    else if(learned!=null && limit>=learned.total && shift in setOf("V","D")) learned.copy(variant=variant)
                    else {
                        val minutes=minOf(reference,limit)
                        val work=if(minutes<60 && shift in setOf("R","R2")) minOf(minutes,24) else minutes
                        capacityMix(work,if(work<60) "V" else shift,variant)
                    }
                } else when (shift) {
                    "R","R2" -> Mix(10,4,variant)
                    "SD" -> Mix(minOf(16,capacity?.cardio ?: 10),minOf(6,capacity?.strength ?: 4),variant)
                    else -> capacity?.copy(variant=variant) ?: Mix(10,4,variant)
                }
                variant = 1 - variant
                val target = personalRange(day,mode,state,emptyList())
                val why = when {
                    watch!=null -> "Garmin • dva různé dny po alespoň ${watch.observed} min. Jen lehké kardio, bez odhadu síly či připravenosti na intervaly."
                    choice != null && budget.total == 60 -> "${choice.note} Cíl ${profile?.targetKg} kg do ${profile?.deadline?.format(weightCalendarDate)}."
                    targetOnly -> "Cílová sestava pro redukci. Výdrž zatím neznám. Začni kratší verzí z dnešní karty, na hodinu přejdi až podle zvládnuté zátěže."
                    profile?.rapidChange == true -> "Při rychlé změně průměru váhy zatím jen lehce."
                    caution && budget.total < 60 -> "Po dnešní zátěži nebo potřebě odpočinku zatím jen lehce."
                    yesterdayMinutes >= 24 -> "Kratší sestava po delším plánovaném tréninku."
                    declared != null && declared == budget.total && declared < 60 ->
                        "Potvrzená výdrž v profilu je $declared minut. Po bezpečném zvládnutí delší sestavy můžeš výdrž aktualizovat."
                    profile != null && declared != null && budget.total < declared ->
                        "Podle nedávných tréninků a směny zatím jen ${budget.total} minut z ${declared} minut v profilu."
                    shift in setOf("R","R2","SD") -> "Po směně nech čas na odpočinek."
                    declared != null && declared < 60 -> "Výdrž v profilu je $declared minut."
                    declared != null -> "Podle profilu, volného dne a dosavadní zátěže."
                    else -> "Chybí potvrzená výdrž, proto začni lehce."
                }
                val intensity = target?.let { "Vlastní rozsah $it tep/min, tep nedoháněj." }
                    ?: "Lehce, zvládej celé věty."
                val tempo = phase !in setOf(TrainingPhase.BASE,TrainingPhase.RECOVERY) && budget.total == 60 && !caution && (choice?.kind == TrainingLoad.TEMPO ||
                    choice == null && shift in setOf("V","D") && readyForTempo(today,completed))
                val label = when {
                    targetOnly -> "Cíl po ověření výdrže"
                    tempo && phase==TrainingPhase.STRENGTH -> "Síla"
                    tempo -> TrainingLoad.TEMPO.label
                    choice != null -> TrainingLoad.LIGHT.label
                    else -> "Lehce"
                }
                val heading=if(future==null || targetOnly) label else "Výhled • ${future.label} • $label"
                val condition=if(future==null) "" else "Pouze pokud zvládneš předchozí týden a zotavíš se. "
                if(budget.total==12 && declared!=12) {
                    recoveryPlan(mode,budget.variant,why,12)
                } else {
                    val draft = mixedPlan(heading,mode,budget,!tempo,
                        "$condition$why $intensity Před startem rozhodne aktuální regenerace.").copy(target=target)
                    if (profile == null) draft else adaptRoutine(draft,day,::read,phase,circuits,styles[mode] ?: previousStyle(today,mode,::read),evidenceDay=today)
                }
            }
        }
        weekly.reserve(day,plan)
        plan.mode?.let { mode -> plan.lastStyle()?.let { styles[mode]=it } }
        if (plan.totalSeconds >= 3000) circuits++
        yesterdayMinutes = if (offset == 0L && finished)
            actual.firstOrNull { it.day == today }?.minutes ?: 0 else plan.totalSeconds / 60
        if (plan.mode in setOf(CoachMode.WALK,CoachMode.BIKE) || profile == null) lastMode = plan.mode
        TrainingDay(day,shift,plan)
    }.drop(skip).toList()
}

internal fun Activity.showTrainingWeek(todayPlan: GuidedPlan?, shared:List<TrainingDay>?=null) {
    val today = LocalDate.now()
    val settings = diaryPrefs("parma_fit", Context.MODE_PRIVATE).all
    val log = diaryPrefs("guided_session_v1", Context.MODE_PRIVATE).all
    val finished = log["done"] == today.toString()
    val rows = shared ?: trainingWeek(today,todayPlan,log + settings,finished)
    val fmt = DateTimeFormatter.ofPattern("EEEE d. M.",Locale.forLanguageTag("cs-CZ"))
    val summary = rows.joinToString("\n\n") { (day, code, plan) ->
        val shift = when (code) {
            "R","R2" -> "ranní do 18 h"
            "N","N2" -> "noční 18–06"
            "SD" -> "krátká do 14 h"
            "V" -> "volno"
            "D" -> "dovolená"
            else -> "směna nezadaná"
        }
        val date = if (day == today) "Dnes" else day.format(fmt).replaceFirstChar { it.uppercase() }
        "$date • $shift\n${plan.title}" + if(plan.steps.isEmpty() && plan.note.isNotBlank())
            "\n"+plan.note.lineSequence().first() else ""
    }
    AlertDialog.Builder(this).setTitle("Trénink na 7 dní")
        .setMessage(weeklySummary(rows.map { it.plan }) + "\n\n$summary\n\nBudoucí dny jsou předběžné, intervaly jen podle regenerace. Každý den rozhodne aktuální spánek, únava a stav kolene. Cvič jen podle dnešní karty.")
        .setPositiveButton("Zavřít",null).show()
}
