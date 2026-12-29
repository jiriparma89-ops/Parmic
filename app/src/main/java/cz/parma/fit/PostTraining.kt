package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal const val GARMIN_ORIGIN = "com.garmin.android.apps.connectmobile"
internal data class Performance(val summary: String, val reduce: Boolean, val latest: String? = null,
    val timers: List<TrainingWindow> = emptyList())
internal data class TrainingWindow(val session: GuidedSession, val start: Instant, val end: Instant) {
    val plan get() = session.plan
    val cardio get() = plan.mix?.cardio?.times(60) ?: plan.totalSeconds

    fun accepts(row: WorkoutSession): Boolean {
        if (row.source != GARMIN_ORIGIN || row.minutes < 1) return false
        val sameType = when (plan.mode) {
            CoachMode.WALK -> row.type == Session.EXERCISE_TYPE_RUNNING_TREADMILL ||
                row.type == Session.EXERCISE_TYPE_WALKING
            CoachMode.BIKE -> row.type == Session.EXERCISE_TYPE_BIKING_STATIONARY ||
                row.type == Session.EXERCISE_TYPE_BIKING
            CoachMode.STRENGTH -> row.type == Session.EXERCISE_TYPE_CALISTHENICS ||
                row.type == Session.EXERCISE_TYPE_STRENGTH_TRAINING
            else -> false
        }
        // Starts must agree. Merely sharing a date, duration or GPS source is insufficient.
        if (!sameType || Duration.between(row.start,start).abs() > Duration.ofMinutes(2)) return false
        val common = Duration.between(maxOf(row.start,start), minOf(row.end,end)).seconds
        val recorded = Duration.between(row.start,row.end).seconds
        return common * 2 >= cardio && common * 3 >= recorded * 2
    }
}

internal fun trainingWindows(settings: Map<String,*>, day: LocalDate, zone: ZoneId, days:Long=28): List<TrainingWindow> {
    val first = day.minusDays(days-1).atStartOfDay(zone).toInstant()
    val until = day.plusDays(1).atStartOfDay(zone).toInstant()
    return settings.entries.mapNotNull { (key,raw) ->
        if (!key.startsWith("session.")) return@mapNotNull null
        val id = key.removePrefix("session.").toLongOrNull() ?: return@mapNotNull null
        val start = Instant.ofEpochMilli(id)
        if (start < first || start >= until || key != "session.$id") return@mapNotNull null
        val end = settings["ended.$id"]?.toString()?.toLongOrNull()?.let { Instant.ofEpochMilli(it) }
            ?: return@mapNotNull null
        if (end <= start || Duration.between(start,end) > Duration.ofHours(12)) return@mapNotNull null
        val saved = GuidedSession.decode(raw as? String ?: return@mapNotNull null) ?: return@mapNotNull null
        if (saved.startedAt == id) TrainingWindow(saved,start,end) else null
    }.sortedByDescending { it.start }
}

// Compute from scratch. One completed watch recording may identify at most one confirmed timer.
// Never append a diary entry, burn estimate or minutes to the existing Health Connect totals.
internal fun matchedWorkouts(timers: List<TrainingWindow>, rows: List<WorkoutSession>): Map<TrainingWindow,WorkoutSession> {
    val watch = rows.distinct().filter { it.source == GARMIN_ORIGIN && it.start < it.end }
    val candidates = timers.mapNotNull { timer ->
        val row = watch.singleOrNull { timer.accepts(it) } ?: return@mapNotNull null
        if (watch.any { it != row && it.start < row.end && it.end > row.start }) return@mapNotNull null
        if (timers.count { it.accepts(row) } != 1) return@mapNotNull null
        timer to row
    }
    return candidates.toMap()
}

internal fun postTraining(activity: CoachActivity?, settings: Map<String,*>, day: LocalDate, zone: ZoneId): Performance {
    val timers = trainingWindows(settings,day,zone)
    if (timers.isEmpty()) return Performance("",false)
    val raw = activity?.completedRecords?.ifEmpty { activity.records }.orEmpty()
    val records = raw.filter { it.completed && it.overnightStart == null }.groupBy { it.session }
    val matches = matchedWorkouts(timers,records.keys.toList())
    val clock = DateTimeFormatter.ofPattern("d. M. HH:mm").withZone(zone)
    var reduce = false
    var latest: String? = null
    val summary = timers.joinToString("\n\n") { timer ->
        val plan = timer.plan
        val work = plan.steps.withIndex().filter { it.value.moveId != null }
        val performed = work.filter { it.index !in timer.session.skippedIndices }
        val exercises = performed.mapNotNull { it.value.moveId }.distinct().mapNotNull { id ->
            moves.find { it.id == id }?.name
        }
        val row = matches[timer]
        buildString {
            appendLine("${clock.format(timer.start)} • plán ${plan.totalSeconds / 60} min")
            if (plan.activeRecovery) appendLine("Aktivní regenerace" + (plan.mix?.let { " • ${it.cardio} min lehce a 4 min uvolnění" } ?: ""))
            else plan.mix?.let { appendLine("Kardio ${it.cardio} min + kalistenika ${it.strength} min") }
            if (work.isNotEmpty()) {
                appendLine("Potvrzené intervaly v Parmicu ${performed.size}/${work.size}")
                if (exercises.isNotEmpty()) appendLine(exercises.joinToString())
            }
            if (row == null) {
                append(if (activity?.activityKnown == true) "Garmin • zatím bez jednoznačné shody času a druhu"
                    else "Health Connect • aktivity nedostupné")
                return@buildString
            }
            appendLine("Garmin Connect • ${row.label}, záznam ${row.minutes} min")
            // If Garmin recorded the entire circuit, do not judge strength by the cardio zone.
            val segment = row.copy(end = minOf(row.end,timer.start.plusSeconds(timer.cardio.toLong())))
            val pulse = segment.uniquePulse(emptyList(),records.getValue(row).flatMap { it.pulse })
                .filter { it.time >= timer.start }
            val target = plan.target
            appendLine("Plán • " + if (plan.easy) "velmi lehce" else "lehce až mírně")
            appendLine("Společný úsek • " + segment.pulseText(pulse,target))
            if (target == null) appendLine("Bez osobního rozmezí intenzitu neporovnávám.")
            val high = target?.let { range -> pulse.filter { it.bpm > range.last } }.orEmpty()
            val above = high.size >= 2 && Duration.between(high.first().time,high.last().time).seconds >= 60
            val longer = Duration.between(row.start,row.end).seconds * 5 > plan.totalSeconds * 6L
            val recent = timer.start.atZone(zone).toLocalDate() >= day.minusDays(1)
            if (above || longer) {
                appendLine(if (above) "Opakovaný tep nad osobní mezí." else "Záznam přesahuje plán o více než pětinu.")
                if (recent) reduce = true
            }
            val impact = when {
                !recent -> "Starší záznam zůstává v historii zátěže."
                above -> "Kvůli vyššímu tepu dnes nebo den po tréninku jen lehce či odpočinek."
                longer -> "Kvůli delšímu výkonu dnes nebo den po tréninku jen lehce či odpočinek."
                else -> "Délku započtu do zátěže. Další plán závisí i na spánku a únavě."
            }
            appendLine(impact)
            if (latest == null && recent) {
                val rate = pulse.maxOfOrNull { it.bpm }?.let { "maximum $it tep/min" } ?: "tep chybí"
                latest = "Garmin ${clock.format(row.start)} • ${row.minutes} min, $rate. $impact"
            }
            append("Hodinky nepotvrzují provedení cviků. Minuty a kalorie znovu nepřičítám.")
        }
    }
    return Performance(summary,reduce,latest,timers)
}
