package cz.parma.fit

import java.time.*

internal data class Movement(val steps: Long? = null, val raised: Boolean = false)

// Compare distinct measured minutes within the same Garmin stream. Never infer
// a sport, calories, a clinical threshold or a personal zone from daily pulse.
internal fun sustainedRise(samples: List<WorkoutPulse>, now: Instant): Boolean {
    val minutes = samples.filter { it.time <= now && it.time > now.minusSeconds(7200) && it.bpm in 30L..230L }
        .groupBy { Duration.between(it.time,now).seconds / 60 }
        .mapValues { (_, rows) -> rows.distinctBy { it.time }.map { it.bpm }.sorted().let { it[it.size/2] } }
    val earlier = minutes.filterKeys { it >= 15 }.values.sorted()
    if (earlier.size < 20) return false
    val limit = earlier[earlier.size/2] + 25
    return minutes.count { it.key < 10 && it.value >= limit } >= 7 &&
        minutes.any { it.key < 2 && it.value >= limit }
}

internal fun availableMinutes(day: LocalDate, now: LocalTime, shift: String, bed: LocalDateTime?, until: Int?): Int? {
    val start = day.atTime(trainingStart(shift,now))
    val end = listOfNotNull(until?.takeIf { it in 0..1439 }?.let { day.atStartOfDay().plusMinutes(it.toLong()) },
        bed?.takeIf { it >= day.atStartOfDay() && it <= day.plusDays(1).atTime(12,0) }?.minusMinutes(30))
        .minOrNull() ?: return null
    return Duration.between(start,end).toMinutes().coerceAtLeast(0).toInt()
}

internal fun garminMovement(activity: CoachActivity?, day: LocalDate, zone: ZoneId, now: Instant): Long? {
    val records = activity?.records.orEmpty().filter { it.completed && it.session.source == GARMIN_ORIGIN }
    return activityMinutes(records.map { it.session },day.atStartOfDay(zone).toInstant(),now,zone,now)[day]
}

// Applied to the unstarted recommendation only. Session matching and the diary
// stay independent: an outdoor ride is workload, not proof of calisthenics.
internal fun lifePlan(result: CoachResult, movement: Movement, sport: Long?, hard: Boolean,
    yesterday: Boolean, available: Int?, extra:String?=null): CoachResult {
    val plan = result.plan
    val steps = movement.steps
    val load = when {
        hard -> "Po fyzicky náročném dni je dnes na řadě odpočinek."
        movement.raised -> "Tep je v posledních minutách vyšší než dříve. Odpočiň si a zkontroluj stav později."
        steps != null && steps >= 18000 -> "Po $steps krocích dnes nech prostor pro regeneraci."
        steps != null && steps >= 12000 -> "Po $steps krocích dnes jen velmi lehce."
        extra != null -> "$extra. Dnes jen velmi lehce."
        yesterday -> "Po včerejší fyzické práci dnes jen velmi lehce."
        else -> null
    }
    val observed = sport?.let { "Garmin • $it min pohybu v dnešní zátěži. Překryvy počítám jednou." }
    val reason = listOfNotNull(observed,load).joinToString("\n")
    val remaining = available ?: Int.MAX_VALUE
    val rest = hard || movement.raised || (steps ?: 0) >= 18000 || remaining < 8
    val shorter = load != null || remaining.toLong() * 60 < plan.totalSeconds
    if (plan.steps.isEmpty() || !shorter && !rest) {
        val label = if (sport != null && result.options.isNotEmpty() && result.credit == 0L)
            "Pohyb započten • odpočinek" else plan.title
        return if (reason.isEmpty()) result else result.copy(plan = plan.copy(title=label,
            note=if(plan.steps.isEmpty() && (sport!=null || movement.raised || hard || (steps ?: 0)>=18000)) "$reason\n${plan.note}" else plan.note),
            explanation=listOfNotNull(reason,result.explanation).joinToString("\n"))
    }
    val why = listOfNotNull(reason.takeIf { it.isNotBlank() },
        if (remaining.toLong() * 60 < plan.totalSeconds) "Do konce volného času zbývá $remaining min." else null
    ).joinToString("\n")
    if (plan.activeRecovery) {
        val safe = when {
            rest -> GuidedPlan("Úplný odpočinek",emptyList(),why)
            plan.mix!=null && plan.mode!=null && remaining>=12 ->
                recoveryPlan(plan.mode,plan.mix.variant,plan.note.substringBefore(" Pohyb zcela"),minOf(plan.mix.total,remaining,if(load!=null) 12 else 24))
            remaining*60L < plan.totalSeconds -> GuidedPlan("Úplný odpočinek",emptyList(),why)
            else -> plan
        }
        return result.copy(plan=safe,explanation=why,historyReason=null,readiness=result.reducedReadiness())
    }
    if (!rest && load != null && remaining >= 60) plan.easyHour()?.let {
        return result.copy(plan=it,explanation=why,historyReason=null,readiness=result.reducedReadiness())
    }
    val mode = plan.mode
    val update = if (rest || mode == null) GuidedPlan("Dnes regenerace",emptyList(),
        listOf(why,result.importText).filter { it.isNotBlank() }.joinToString("\n"))
    else (if (load == null) compactSession(plan,remaining) else null) ?: run {
        val limit=when {
            load==null -> 14
            (steps ?: 0)>=15000 -> 12
            extra!=null || yesterday -> 16
            else -> 20
        }
        plan.unload(minOf(limit,remaining),why)
    }
    return result.copy(plan=update,explanation=why,historyReason=null,readiness=result.reducedReadiness())
}

internal fun CoachResult.reducedReadiness() =
    if("neúplná data" in readiness) readiness else "Připravenost • snížená\nOdhad Parmicu, bez Garmin Body Battery"
