package cz.parma.fit

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

// In-memory, dated summaries. Absent days are not rest days. Daily HR is a
// device sample average, never a resting HR, live reading or a training zone.
internal data class PersonalHistory(
    val day: LocalDate? = null, val zone: ZoneId? = null,
    val steps: Map<LocalDate,Long> = emptyMap(),
    val pulse: Map<LocalDate,Long> = emptyMap(),
    val minutes: Map<LocalDate,Long> = emptyMap(),
    val sleep: Map<LocalDate,Long> = emptyMap()
)

internal fun personalHistory(now: Instant, zone: ZoneId, rows: List<WorkoutSession>?, nights: List<SleepEntry>?,
    aggregates: PersonalHistory): PersonalHistory {
    val day = now.atZone(zone).toLocalDate()
    val data = coachHistory(now,zone,rows,nights,91)
    return aggregates.copy(day=day, zone=zone, minutes=data.minutes, sleep=data.sleep.filterKeys { it < day })
}

private class DayTypes(private val settings: Map<String,*>) {
    private val shifts = checkedShifts(settings["shifts"])
    fun type(day: LocalDate): String? {
        if (settings.heavyDay(day)) return "náročná práce"
        return when (shifts?.optString(day.toString())) {
            "R","R2" -> "ranní"
            "SD" -> "krátká"
            "N","N2" -> "noční"
            "V","D" -> "volno"
            else -> null
        }
    }

    fun complaint(day: LocalDate) = settings["response.$day"] in setOf("TIRED","LOW") ||
        settings["response.$day.energy"] == "LOW" || settings["response.$day.knee"] == "PAIN"

    fun comparable(day: LocalDate): List<LocalDate> {
        val category = type(day) ?: return emptyList()
        return (1L..90).map { day.minusDays(it) }.filter { type(it) == category }
    }
}

private fun List<Long>.usual(): Long? {
    if (size < 3) return null
    val sorted = sorted()
    return (sorted[(size-1)/2] + sorted[size/2]) / 2
}

private fun PersonalHistory.caution(day: LocalDate, types: DayTypes, checkSleep:Boolean=true): String? {
    val recent = (1L..7L).map { day.minusDays(it) }
    if (checkSleep && recent.count { sleep[it] in 1L..419L } >= 3)
        return "Nejméně tři krátké spánky za týden. Ani obvyklý nedostatek spánku není známkou zotavení."
    if (recent.count { types.complaint(it) } >= 2)
        return "V posledním týdnu se opakovala únava, nízká energie nebo bolest kolene."
    if (recent.count { (minutes[it] ?: -1) >= 90 || (steps[it] ?: -1) >= 18000 ||
            types.type(it) == "náročná práce" } >= 3)
        return "V posledním týdnu byly nejméně tři náročné dny."
    return null
}

// Compare against complete days of the same kind. A partial day can demonstrate
// extra load, never a deficit. Choose the shortest window with enough peers.
private fun PersonalHistory.deviation(day: LocalDate, types: DayTypes, movement: Movement, sport: Long?,
    night: Long?): String? {
    val peers = types.comparable(day)
    for (window in listOf(7,28,90)) {
        val dates = peers.filter { it >= day.minusDays(window.toLong()) }
        val count = dates.mapNotNull(steps::get).usual()
        val training = dates.mapNotNull(minutes::get).usual()
        val sleepLength = dates.mapNotNull(sleep::get).usual()
        val reason = when {
            count != null && movement.steps != null && movement.steps >= maxOf(count + 3000, count * 3 / 2) ->
                "Dnes už ${movement.steps} kroků, obvykle $count."
            training != null && sport != null && sport >= maxOf(training + 15, training * 3 / 2) ->
                "Garmin dnes $sport min pohybu, obvykle $training min v aktivní den."
            sleepLength != null && night != null && night < 480 && night + 60 <= sleepLength ->
                "Spánek za den nejvýše $night min, obvykle $sleepLength min."
            else -> null
        }
        if (reason != null) return "$reason Srovnání • ${types.type(day)}, $window dní."
    }
    // Compare closed days only. A high sample average may reflect sport or
    // sampling bias. Require a second recovery signal before acting on it.
    val yesterday = day.minusDays(1)
    val bpm = pulse[yesterday] ?: return null
    val baseline = types.comparable(yesterday).mapNotNull(pulse::get).usual() ?: return null
    if (bpm >= baseline + 10 && (types.complaint(yesterday) || night != null && night < 420))
        return "Včerejší průměr tepu Garmin $bpm oproti obvyklým $baseline tep/min a signál slabší regenerace."
    return null
}

internal fun personalPlan(timed: CoachResult, day: LocalDate, history: PersonalHistory, movement: Movement,
    sport: Long?, activity: CoachActivity?, settings: Map<String,*>): CoachResult {
    if (history.day != day || timed.plan.steps.isEmpty() || timed.plan.totalSeconds <= 480 ||
        timed.plan.mode == null || timed.credit > 0) return timed
    val types = DayTypes(settings)
    val night=activity?.coachSleep(day)?.upperMinutes
    // An active recovery session already accounts for the sleep trend.
    val sleepAccounted=timed.plan.activeRecovery || (timed.plan.easy && timed.plan.mix!=null &&
        timed.plan.totalSeconds<=1440 && sleepDebt(day,activity?.history)!=null && night!=null && night>=420)
    val reason = history.caution(day,types,!sleepAccounted)
        ?: history.deviation(day,types,movement,sport,if(timed.plan.activeRecovery) null else night)
        ?: return timed
    if (timed.plan.activeRecovery) return timed.copy(
        plan=GuidedPlan("Úplný odpočinek",emptyList(),reason),explanation=reason,readiness=timed.reducedReadiness())
    val mode = timed.plan.mode
    if (history.caution(day,types,false)==null && history.caution(day,types)!=null &&
        mode in setOf(CoachMode.WALK,CoachMode.BIKE) && timed.plan.totalSeconds>=720) {
        val note="$reason $REST_TIP"
        val gentle=recoveryPlan(mode,0,note,minOf(16,timed.plan.totalSeconds/60))
        return timed.copy(plan=gentle,explanation=note,historyReason=null,readiness=timed.reducedReadiness())
    }
    val limit=if(history.caution(day,types,false)!=null) 12 else 16
    val plan = timed.plan.easyHour() ?: timed.plan.unload(limit,reason)
    return timed.copy(plan=plan,readiness=timed.reducedReadiness(),historyReason=null,explanation="$reason Dnes jen velmi lehce.")
}

internal fun PersonalHistory.weekWarning(day:LocalDate,settings:Map<String,*>)=caution(day,DayTypes(settings))

internal fun personalReport(day: LocalDate, data: PersonalHistory, diary: Map<String,*>,
    weights: Map<LocalDate,Double>, guided: Map<String,*>): String = buildString {
    val types = DayTypes(diary)
    val confirmed = (0L..3L).flatMap { block ->
        recentCompletions(day.minusDays(block * 28)) { guided[it] as? String }
    }.map { it.day }.toSet()
    val reasons = data.caution(day,types)
    val next = (1L..7L).map { day.plusDays(it) }.firstOrNull {
        types.type(it) == "volno" && types.type(it.minusDays(1)) in setOf("volno","krátká","ranní")
    }
    val cycle=effective("profile.",day,diary)?.let { programOn(day,it,diary) }
    appendLine("PŘÍŠTÍCH 7 DNÍ")
    appendLine(when {
        reasons != null -> "$reasons Začni dnem odpočinku a tento týden nepřidávej minuty."
        cycle!=null -> "${cycle.phase.label} • ${cycle.phase.aim}"
        next != null -> "${next.format(DateTimeFormatter.ofPattern("d. M."))} máš volno. Pokud budeš odpočatý, nech si dopoledne na lehkou sestavu podle denní karty."
        else -> "Po noční nejdřív spi. Na první volný den po kvalitním spánku si nech čas na lehkou sestavu."
    })
    appendLine()
    appendLine("VÝVOJ • DVA POSLEDNÍ UZAVŘENÉ TÝDNY")
    fun period(offset: Long) = (offset+1..offset+7).map { day.minusDays(it) }
    fun compare(rows: Map<LocalDate,Long>, label: String, unit: String) {
        val old = period(7).mapNotNull(rows::get)
        val recent = period(0).mapNotNull(rows::get)
        appendLine("$label • " + if (minOf(old.size,recent.size) < 3) "málo dat pro trend"
            else "${old.average().roundToLong()} → ${recent.average().roundToLong()} $unit (${old.size} → ${recent.size} dní)")
    }
    compare(data.minutes,"Průměr aktivity v zaznamenaných dnech","min")
    compare(data.sleep,"Průměr spánku za den nejvýše","min")
    appendLine(weightTrend(weights,day.minusDays(1))?.summary()?.replace("do dneška","do včerejška") ?: "Hmotnost • málo dat pro trend")
    appendLine("Pro srovnání je třeba aspoň 3 měření v každém týdnu. Vyšší objem pohybu sám o sobě nedokazuje lepší kondici.")
    appendLine()
    for (window in listOf(7L,28L,90L)) {
        val dates = (1L..window).map { day.minusDays(it) }
        val nights = dates.mapNotNull(data.sleep::get)
        val active = dates.count { it in confirmed || it in data.minutes }
        appendLine("$window dní do včerejška")
        appendLine("Pravidelnost • " + if (active == 0) "bez záznamů" else "$active/$window dní s aktivitou nebo potvrzeným plánem")
        appendLine("Váha • " + meanWeight(dates.mapNotNull(weights::get),window.toInt()))
        appendLine("Regenerace • " + if (nights.isEmpty()) "bez spánku v datech" else
            "pod 7 h v ${nights.count { it < 420 }}/${nights.size} měřeních")
        val symptoms = dates.count { types.complaint(it) }
        if (symptoms > 0) appendLine("Potíže hlášené v $symptoms dnech")
        for ((key,days) in dates.groupBy(types::type)) {
            fun typical(rows: Map<LocalDate,Long>, label: String): String? {
                val values = days.mapNotNull(rows::get)
                return values.usual()?.let { "$label $it (${values.size})" }
            }
            val metrics = listOfNotNull(typical(data.steps,"kroky"),typical(data.pulse,"tep"),typical(data.minutes,"pohyb"),typical(data.sleep,"spánek"))
            if (key != null) appendLine("$key • " + metrics.joinToString(", ").ifBlank { "málo měření" })
        }
        appendLine()
    }
    appendLine("Mediány za typ dne od 3 měření, v závorce počet dní. Chybějící údaje nepočítám jako nuly. Z Health Connect čtu jen přístupnou historii, proto může být 90 dní neúplných.")
    appendLine("Tep • denní průměry vzorků Garminu v tep/min. Pohyb • minuty v aktivní den. Spánek • horní mez minut podle dne probuzení. Náročná práce vychází z tvého označení.")
}
