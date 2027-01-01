package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.security.MessageDigest

internal data class CoachRecord(val session: WorkoutSession, val pulse: List<WorkoutPulse>, val completed: Boolean,
    val overnightStart: java.time.Instant? = null)
internal data class MatchOption(val key: String, val label: String)
internal fun List<MatchOption>.declineKey() = "no." + map { it.key }.sorted().joinToString(".")

internal data class CoachResult(
    val plan: GuidedPlan, val options: List<MatchOption> = emptyList(),
    val decisionKey: String = "", val credit: Long = 0, val importText: String = "",
    val historyReason: String? = null,
    val readiness: String = "", val explanation: String? = null
)

internal fun trainingMode(shift: String, recovery: CoachRecovery) = when {
    recovery.mode != CoachMode.AUTO -> recovery.mode
    shift == "R" || shift == "R2" -> CoachMode.STRENGTH
    shift == "SD" -> CoachMode.BIKE
    else -> CoachMode.WALK
}

private fun WorkoutSession.fingerprint(): String =
    MessageDigest.getInstance("SHA-256").digest("$source|$type|$start|$end".toByteArray())
        .joinToString("") { "%02x".format(it) }

private fun CoachRecord.describe(zone: ZoneId): String {
    val clock = DateTimeFormatter.ofPattern("HH:mm").withZone(zone)
    val origin = when (session.source) {
        "com.garmin.android.apps.connectmobile" -> "Garmin Connect"
        "" -> "neznámý zdroj"
        else -> session.source
    }
    val part = overnightStart?.let {
        val stamp = DateTimeFormatter.ofPattern("d. M. HH:mm:ss").withZone(zone).format(it)
        "Dnešní část • začátek $stamp • "
    }.orEmpty()
    return "$part${session.label} • ${session.minutes} min • $origin\n" +
        "${clock.format(session.start)}–${clock.format(session.end)} • ${session.pulseText(pulse)}"
}

// Only use a known segment. Manual confirmation may substitute outdoor cardio,
// but cannot turn a strength session into cardio or an unknown type into either.
private fun WorkoutSession.isStrength() = type == Session.EXERCISE_TYPE_CALISTHENICS ||
    type == Session.EXERCISE_TYPE_STRENGTH_TRAINING

private fun WorkoutSession.isCardio() = type in setOf(Session.EXERCISE_TYPE_RUNNING_TREADMILL,
    Session.EXERCISE_TYPE_RUNNING, Session.EXERCISE_TYPE_HIKING,
    Session.EXERCISE_TYPE_WALKING, Session.EXERCISE_TYPE_BIKING, Session.EXERCISE_TYPE_BIKING_STATIONARY)

// Recompute a single credit from the current snapshot. Never append to the diary,
// sum competing sources or treat the number of steps as an exercise session.
internal fun reconcileToday(
    original: GuidedPlan, day: LocalDate, zone: ZoneId, mode: CoachMode,
    activity: CoachActivity?, recovery: CoachRecovery, savedTargets: List<Pair<WorkoutPlan, IntRange>> = emptyList(),
    decision: (String) -> String?
): CoachResult {
    if (activity == null) return CoachResult(original)
    // Clipped overnight records can look identical after midnight. Preserve
    // their original identity for review. Only exact reimports collapse.
    val records = activity.records.distinctBy { it.session to it.overnightStart }
    if (records.isEmpty()) return CoachResult(original)
    val complete = records.filter { it.completed && it.session.minutes > 0 &&
        it.session.start.atZone(zone).toLocalDate() == day }.sortedBy { it.session.start }
    val observed = records.maxBy { it.session.end }.describe(zone)
    if (original.steps.isEmpty()) return CoachResult(
        original.copy(note = original.note + "\nZáznam bez párování • $observed"), importText = observed)
    val kind = when (mode) {
        CoachMode.WALK -> TREADMILL
        CoachMode.BIKE -> SPINNING
        CoachMode.STRENGTH -> BODY_WEIGHT
        CoachMode.AUTO -> error("Unresolved training mode")
    }
    val mix = original.mix
    val plan = WorkoutPlan(day, kind, mix?.cardio ?: (original.totalSeconds / 60))
    val sync = activity.readAt.format(DateTimeFormatter.ofPattern("HH:mm"))
    val before = "Původní návrh • ${original.title}\nHealth Connect • načteno $sync • záznam po synchronizaci"
    if (complete.isEmpty()) {
        val note = "$before\n$observed\nAktivita probíhá, přesahuje půlnoc nebo je kratší než minutu. Zatím nic nezapočítávám."
        return CoachResult(GuidedPlan("Vyčkat na dokončený záznam", emptyList(), note), importText = note)
    }
    val eligible = if (mix == null) complete else complete.filter {
        (!original.activeRecovery && it.session.isStrength()) || it.session.isCardio()
    }
    if (eligible.isEmpty()) {
        val note = "$before\n$observed\nTyp aktivity nelze přiřadit ke kardiu ani kalistenice. Dnes další zátěž nepřidávám."
        return CoachResult(GuidedPlan("Odpočinek po aktivitě", emptyList(), note), importText = note)
    }
    val matches = suggestWorkouts(listOf(plan), records.map { it.session }, zone)
    val exact = matches[0]?.takeIf { it.source.isNotBlank() && complete.count { r -> plan.accepts(r.session.type) } == 1 }
    val options = eligible.map {
        val original = it.session.copy(start = it.overnightStart ?: it.session.start)
        val block = when {
            mix == null -> ""
            it.session.isStrength() -> "Jen kalistenika • "
            else -> "Jen kardio • "
        }
        MatchOption(original.fingerprint(), block + it.describe(zone))
    }
    val key = "pair.$day.$kind"
    val selected = decision(key)
    // A long block can be recorded in parts on the same watch. Require an exact
    // indoor sport and disjoint intervals. Avoid crediting the sum of ambiguous
    // copies, outdoor substitutions, overnight slices or unfinished recordings.
    if (selected == null && exact == null && plan.kind in setOf(TREADMILL,SPINNING) &&
        complete.size == records.size && complete.all { it.overnightStart == null &&
            it.session.source == GARMIN_ORIGIN && plan.accepts(it.session.type) } &&
        complete.zipWithNext().all { (left,right) -> left.session.end <= right.session.start }) {
        val elapsed = complete.fold(Duration.ZERO) { duration, row ->
            duration.plus(Duration.between(row.session.start,row.session.end))
        }
        val minutes = minOf(elapsed.toMinutes(),plan.minutes.toLong())
        val details = complete.joinToString("\n") { it.describe(zone) }
        val text = "$before\n$details\nGarmin • shodný typ kardia. Započteno $minutes z ${plan.minutes} min." +
            (if (mix != null && !original.activeRecovery) " Kalisteniku tím nepotvrzuji." else "") +
            "\nSkutečný pohyb je v denní zátěži. Další trénink dnes nepřidávám."
        return CoachResult(GuidedPlan("Kardio započteno • odpočinek",emptyList(),text),options,key,minutes,text)
    }
    val confirmed = options.indexOfFirst { it.key == selected }.takeIf { it >= 0 }
    val declined = selected == options.declineKey()
    // A single Garmin walk supplies walking minutes, not evidence of using a treadmill.
    val walk = records.singleOrNull()?.takeIf {
        mode==CoachMode.WALK && it in complete && it.overnightStart==null &&
            it.session.type==Session.EXERCISE_TYPE_WALKING && it.session.source==GARMIN_ORIGIN
    }
    val chosen = when {
        confirmed != null -> eligible[confirmed]
        selected != null -> null
        walk!=null -> walk
        else -> eligible.singleOrNull { it.overnightStart == null && it.session == exact }
    }
    if (chosen == null) {
        val why = when {
            selected != null && !declined -> "Údaje se změnily. Zkontroluj znovu předchozí volbu."
            declined -> "Párování odmítnuto. Nic není započítáno."
            complete.size > 1 -> "Více možných záznamů. Vyber jeden, souběžné zdroje nesčítám."
            complete.single().overnightStart != null -> "Aktivita začala včera. Potvrď pouze dnešní část."
            else -> "Typ, délka nebo zdroj se neshodují jednoznačně. Zatím nic nezapočítávám."
        }
        val text = "$before\n${options.last().label}\n$why\nKvůli zaznamenané zátěži další trénink nepřidávám."
        return CoachResult(GuidedPlan(if (declined) "Odpočinek po aktivitě" else "Ověřit aktivitu", emptyList(), text),
            options, key, importText = text)
    }

    val session = chosen.session
    val strength = mix != null && session.isStrength()
    val blockMinutes = if (strength) requireNotNull(mix).strength else plan.minutes
    val credited = minOf(session.minutes, blockMinutes.toLong())
    val remaining = blockMinutes - credited
    val why = if (confirmed != null) "Potvrzeno tebou" else if(walk!=null)
        "Garmin zaznamenal chůzi. Nahrazuje minuty chůze v plánu, kroky znovu nesčítám"
    else "Shoda dne, typu a délky (tolerance 20 %, nejméně 1 min)"
    val blockNote = when {
        original.activeRecovery -> " Pouze lehký pohyb bez zklidnění."
        mix == null -> ""
        strength -> " Jen kalistenika. Kardio tím není potvrzené."
        else -> " Jen kardio. Kalistenika tím není potvrzená."
    }
    val importSummary = "$before\n${chosen.describe(zone)}\n$why. Započteno $credited z $blockMinutes min.$blockNote"
    val pulse = session.uniquePulse(records.map { it.session }, chosen.pulse)
    // A personal walking range is not a cycling or running zone.
    val matchedTargets = suggestWorkouts(savedTargets.map { it.first }, records.map { it.session }, zone)
    val targetIndex = matchedTargets.entries.singleOrNull { it.value == session }?.key
    val target = when {
        session.type == Session.EXERCISE_TYPE_WALKING -> recovery.target
        // Today's clipped slice cannot establish the duration of a whole workout.
        chosen.overnightStart != null -> null
        else -> targetIndex?.let { savedTargets[it].second }
    }
    // A burst of many samples cannot cover gaps. Count observed minute buckets,
    // never interpolate time in zone or transfer walking limits to another sport.
    val buckets = pulse.map { Duration.between(session.start, it.time).toMinutes() }.toSet().size
    val slots = session.minutes + if (session.start.plusSeconds(session.minutes * 60) < session.end) 1 else 0
    val coverage = if (pulse.isEmpty()) "" else "\nTep zaznamenán v $buckets/$slots minutových úsecích."
    val comparison = session.pulseZone(pulse,target)?.let { " ${it.summary}" }.orEmpty()
    val info = importSummary + coverage + comparison
    val effort=garminEffort(session,activity.activityMetrics[session],pulse,target)
    val reason = when {
        target != null && pulse.any { it.bpm > target.last } -> "Tep překročil tvou horní mez ${target.last} tep/min."
        effort?.reason!=null -> "Odhad vyšší zátěže • ${effort.reason}. Dnes již nepřidávám další pohyb."
        strength || (mix != null && remaining == 0L) -> "Po zaznamenané aktivitě už další zátěž nepřidávám."
        remaining == 0L -> "Celý plán pokryla zaznamenaná aktivita."
        records.size > 1 -> "Další záznamy nesčítám. Dnes už zátěž nepřidávám."
        pulse.distinctBy { it.time }.size < 2 -> "Pro další zátěž chybí dost vzorků tepu."
        target != null && buckets * 2 < slots -> "Tep chybí ve více než polovině minutových úseků."
        (activity.coachSleep(day)?.upperMinutes ?: 0) < 420 -> "Regenerace není dostatečně doložená."
        remaining < 2 -> "Zbývá méně než dvě minuty."
        else -> null
    }
    // Restrict continuation to a well-observed walk on an otherwise eligible
    // full day. This is a new recommendation, never a completion or an edit
    // to the timer. Do not prescribe catch-up work from sparse pulse data.
    if (reason==null && walk!=null && mix?.total==60 && mix.cardio==40 &&
        remaining>=8 && target!=null && buckets*4>=slots*3 &&
        !activity.excessiveLoad && !recovery.lowEnergy && !recovery.tired && !recovery.pain &&
        !recovery.shorter && recovery.mode==CoachMode.AUTO && activity.activityKnown) {
        val left=Mix(remaining.toInt(),8,mix.variant)
        val note="$info\nChůzi neopakuj. Zbývá ${left.cardio} min na pásu velmi lehce a 8 min kalisteniky včetně pauz. Při únavě nebo bolesti odpočívej."
        val rest=mixedPlan("Po procházce",CoachMode.WALK,left,true,note).copy(target=target)
        return CoachResult(rest,options,key,credited,info,
            explanation="Garmin • $credited min chůze nahrazuje část pásu. Zbytek je lehčí.")
    }
    val updated = if (reason != null) GuidedPlan(
        if (remaining == 0L && mix == null) "Plán pokrytý • odpočinek" else "Částečně započteno • odpočinek",
        emptyList(), "$info\n$reason Dnes už trénink neopakuj.")
    else {
        val seconds = minOf(remaining, 3).toInt() * 60
        GuidedPlan("Jen zklidnění • ${seconds / 60} min",
            listOf(GuidedStep("Zklidnění vsedě", seconds, "Uvolni ramena a klidně dýchej. Při nepohodlí skonči.")),
            "$info\nHlavní část neopakuj. Ze zbytku nechávám jen zklidnění bez další zátěže.")
    }
    return CoachResult(updated, options, key, credited, info)
}
