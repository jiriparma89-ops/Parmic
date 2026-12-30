package cz.parma.fit

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal enum class TrainingLoad(val label:String) {
    TEMPO("Náročnější intervaly"), LIGHT("Lehké kardio"),
    RECOVERY("Aktivní regenerace"), REST("Úplný odpočinek")
}

internal data class LoadChoice(val kind:TrainingLoad, val reason:String, val limit:Int, val used:Int, val lightStreak:Boolean=false) {
    val note get() = "$reason Za předchozích šest dní $used min, orientační strop pro sedm dní $limit min."
}

// Only completed, rated work can raise capacity. The calendar reserves minutes
// separately, without treating any future entry as evidence of fitness.
internal class WeeklyTraining(private val today:LocalDate, private val completed:List<Completion>,
    observed:Map<LocalDate,Long> = emptyMap()) {
    private val minutes = observed.filterKeys { it <= today }.mapValues {
        it.value.coerceIn(0,1440).toInt()
    }.toMutableMap()
    private val tempo = mutableSetOf<LocalDate>()
    init {
        for (c in completed) {
            minutes[c.day] = maxOf(minutes[c.day] ?: 0,c.minutes)
            // Older sessions have no intensity marker. Leave a buffer after a full hour.
            if (c.minutes >= 60 && c.rating != Effort.EASY) tempo.add(c.day)
        }
    }

    fun priorMinutes(day:LocalDate,days:Int)=(1..days).sumOf { minutes[day.minusDays(it.toLong())] ?: 0 }

    fun reserve(day:LocalDate, plan:GuidedPlan) {
        // A watch import and the guided timer may describe the same workout.
        minutes[day] = maxOf(minutes[day] ?: 0,plan.totalSeconds / 60)
        if (!plan.easy && plan.totalSeconds >= 3000) tempo.add(day)
    }

    fun choose(day:LocalDate, shift:String, profile:CoreProfile):LoadChoice {
        val history = completed.filter { it.day >= today.minusDays(14) }
        val difficult = history.any { it.day >= today.minusDays(7) && it.rating == Effort.HARD }
        val comfortable = history.filter { it.minutes >= 60 && it.rating in setOf(Effort.RIGHT,Effort.EASY) }
        val recent = comfortable.count { it.day >= today.minusDays(7) }
        val previous = comfortable.size - recent
        val daysLeft = ChronoUnit.DAYS.between(day,profile.deadline)
        val kgLeft = profile.currentKg - profile.targetKg
        // Never increase exercise to catch up with an aggressive or expired deadline.
        val hold = when {
            profile.phase == TrainingPhase.RECOVERY -> "Odlehčovací týden, dopřej tělu regeneraci."
            profile.rapidChange -> "Rychlá změna týdenního průměru hmotnosti vyžaduje kontrolu."
            difficult -> "Poslední týden obsahuje příliš těžký trénink."
            daysLeft <= 0 -> "Termín cíle uplynul, ověř další postup."
            kgLeft < 0.2 -> "Hmotnost je u cíle, ponech lehký režim."
            kgLeft * 7 / daysLeft > profile.currentKg * 0.01 ->
                "Velmi krátký termín redukce nedoháněj vyšší zátěží."
            else -> null
        }
        val limit = when {
            hold != null -> 180
            recent >= 4 && previous >= 3 -> 300
            recent >= 3 && previous >= 2 -> 280
            recent >= 1 && comfortable.size >= 2 -> 260
            else -> 220
        }
        fun past(n:Long) = minutes[day.minusDays(n)] ?: 0
        val used = (1L..6L).sumOf(::past)
        val left = limit - used
        fun pick(kind:TrainingLoad, why:String) = LoadChoice(kind,why,limit,used)
        // Only confirmed, low-volume recovery counts here. An unverified
        // calendar slot or a larger observed workout cannot unlock exercise.
        val recentDays=(1L..3L).map { day.minusDays(it) }
        val streak=recentDays.all { (minutes[it] ?: 0)>0 }
        val volume=recentDays.sumOf { minutes[it] ?: 0 }
        val gentleDays=recentDays.count { date ->
            completed.any { it.day==date && it.recovery && it.minutes in 1..20 &&
                it.rating!=Effort.HARD && minutes[date]==it.minutes }
        }
        return when {
            streak && gentleDays>=2 && volume<60 && left>=60 && !difficult ->
                LoadChoice(TrainingLoad.RECOVERY,
                    "Za tři dny $volume min, z toho $gentleDays dny jen aktivní regenerace. Dnes nejvýše lehký pohyb.",
                    limit,used,lightStreak=true)
            streak -> pick(TrainingLoad.REST,"Za tři aktivní dny $volume min. Dopřej tělu volno.")
            left < 20 -> pick(TrainingLoad.REST,"Do týdenního stropu se nevejde ani lehkých 20 minut.")
            past(1) >= 50 && past(2) >= 50 -> pick(TrainingLoad.RECOVERY,"Po dvou dlouhých sestavách jen 20 min uvolnění.")
            left < 60 && past(1) in 1..20 -> pick(TrainingLoad.REST,"Po uvolnění už další krátkou sestavu nepřidávám.")
            left < 60 -> pick(TrainingLoad.RECOVERY,"Na celou hodinu nezbývá prostor v týdenní zátěži.")
            hold != null -> pick(TrainingLoad.LIGHT,hold)
            profile.phase == TrainingPhase.BASE -> pick(TrainingLoad.LIGHT,"Základní týden • technika a pravidelnost.")
            shift !in setOf("V","D") -> pick(TrainingLoad.LIGHT,"Po směně drž rovnoměrné tempo bez intervalů.")
            past(1) >= 50 || (1L..2L).any { day.minusDays(it) in tempo } ->
                pick(TrainingLoad.LIGHT,"Po nedávné zátěži dnes bez rychlých úseků.")
            !readyForTempo(today,history.filterNot { it.recovery }) ->
                pick(TrainingLoad.LIGHT,"Pro intervaly chybějí dvě dobře zvládnuté hodiny.")
            else -> pick(TrainingLoad.TEMPO,"Volný den a potvrzená výdrž dovolují střídání tempa.")
        }
    }
}

internal fun recoveryPlan(mode:CoachMode, variant:Int, note:String, duration:Int=20):GuidedPlan {
    require(duration in 12..24)
    val plan = mixedPlan(TrainingLoad.RECOVERY.label,mode,Mix(duration-4,4,variant),true,note)
    return plan.copy(activeRecovery=true,steps=plan.steps.take(3) + listOf(
        GuidedStep("Uvolnění",120,"Po bezpečném zastavení se posaď a uvolni ramena."),
        GuidedStep("Zklidnění",120,"Dýchej volně a zkontroluj, jak se cítíš.")
    ), title="Aktivní regenerace • $duration min • " +
        if (mode == CoachMode.BIKE) "spinning" else "pás",
        note="$note Pohyb zcela volně, bez odporu nebo sklonu. Při únavě či bolesti odpočívej.")
}

internal fun weeklySummary(plans:List<GuidedPlan>):String {
    val training = plans.filter { it.steps.isNotEmpty() && !it.activeRecovery }
    val recovery = plans.filter { it.activeRecovery }
    return "Tréninky • ${training.size} (${training.sumOf { it.totalSeconds } / 60} min)" +
        "\nAktivní regenerace • ${recovery.size} (${recovery.sumOf { it.totalSeconds } / 60} min)"
}

// A timer alone does not establish fitness. For workload only, add Garmin minutes
// demonstrably outside a confirmed window. Unknown overlap keeps the larger total.
internal fun observedTrainingMinutes(activity:CoachActivity?, today:LocalDate,
    zone:java.time.ZoneId, now:java.time.Instant):Map<LocalDate,Long> {
    if (activity == null) return emptyMap()
    val first = today.minusDays(6)
    val result = activity.history?.minutes.orEmpty().filterKeys { it >= first && it < today }.toMutableMap()
    val records = (activity.completedRecords + activity.records).filter {
        it.completed && it.session.source == GARMIN_ORIGIN && it.session.end <= now
    }.map { it.session }.distinct()
    val start = first.atStartOfDay(zone).toInstant()
    val end = today.plusDays(1).atStartOfDay(zone).toInstant()
    val totals = activityMinutes(records,start,end,zone,now)
    for ((date,total) in totals) {
        val timers = activity.confirmedWindows.filter {
            it.session.day == date && it.start.atZone(zone).toLocalDate() == date &&
                it.end.atZone(zone).toLocalDate() == date && it.end <= now &&
                it.session.skippedIndices.isEmpty() && it.start.plusSeconds(it.plan.totalSeconds.toLong()) <= it.end
        }
        val timer = timers.singleOrNull()
        val separate = if (timer == null) 0L else {
            // Keep both tails of a record that straddles the session. A pause
            // inside the timer is never automatically credited as exercise.
            val outside = records.flatMap { row ->
                listOfNotNull(
                    if (row.start < timer.start) row.copy(end=minOf(row.end,timer.start)) else null,
                    if (row.end > timer.end) row.copy(start=maxOf(row.start,timer.end)) else null
                )
            }
            timer.plan.totalSeconds / 60L + (activityMinutes(outside,start,end,zone,now)[date] ?: 0L)
        }
        result[date] = maxOf(result[date] ?: 0L,total,separate)
    }
    return result
}
