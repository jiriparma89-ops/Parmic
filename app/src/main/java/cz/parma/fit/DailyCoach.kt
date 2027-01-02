package cz.parma.fit

import java.time.LocalTime
import java.time.LocalDate
import java.time.Duration
import java.time.format.DateTimeFormatter

internal data class CoachActivity(val readAt: LocalTime, val hasActivity: Boolean,
    val sleep: CoachSleep? = null,
    val latestPulse: List<WorkoutPulse> = emptyList(),
    val latestLabel: String? = null,
    val walking: Boolean = false,
    val singleCompletedMinutes: Long? = null,
    val activityKnown: Boolean = true,
    val records: List<CoachRecord> = emptyList(),
    val history: CoachHistory? = null,
    val yesterdayWalks: List<List<WorkoutPulse>> = emptyList(),
    val sleepSignals: SleepSignals = SleepSignals(),
    val responses: List<AfterTraining> = emptyList(),
    val completedRecords: List<CoachRecord> = emptyList(),
    val excessiveLoad: Boolean = false,
    val confirmedWindows: List<TrainingWindow> = emptyList(),
    val sleep24: CoachSleep? = null,
    val afterShiftSleep: Long? = null,
    val activityMetrics: Map<WorkoutSession,ActivityMetrics> = emptyMap()
)

internal fun dailyAdvice(
    now: LocalTime, shift: String, previous: String, goal: GoalKind?,
    activity: CoachActivity?, skipped: Boolean, manual: Boolean,
    recovery: CoachRecovery = CoachRecovery(),
    manualSummary: String? = null,
    today: LocalDate = LocalDate.now(),
    lighten: Boolean = false,
    shortenHistory: Boolean = false,
    mainOverride: Int? = null,
    selectedMode: CoachMode? = null,
    range: IntRange? = null,
    mildFatigue: Boolean = false
): GuidedPlan {
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    val source = activity?.takeIf { it.activityKnown }?.let {
        "Health Connect v ${it.readAt.format(clock)} • " +
            if (it.hasActivity || it.records.isNotEmpty()) "aktivita zaznamenána" else "zatím bez záznamu"
    } ?: "Dnešní aktivity nejsou ověřené."
    val sleep = activity?.coachSleep(today)
    val sleepText = sleep?.let {
        "Spánek započtený po odečtení známého bdění • nejvýše ${it.upperMinutes / 60} h ${it.upperMinutes % 60} min (${it.source})."
    } ?: "Spánek pro dnešek není ověřený."
    val feedback = activity?.latestLabel?.let { label ->
        "\n$label • " + pulseFeedback(activity.latestPulse, if (activity.walking) recovery.target else null)
    }.orEmpty()
    fun rest(reason: String) = GuidedPlan("Regenerační den • odpočinek", emptyList(),
        "$reason\n$source$feedback\n$sleepText")
    if (recovery.pain) return rest("Kvůli bolesti kolene vynech zátěž. Vhodný návrat prober s fyzioterapeutem.")
    if (recovery.tired) return rest("Hlásíš únavu nebo nevyspání. Dej přednost odpočinku.")
    if (skipped) return rest("Dnes sis zvolil odpočinek. Uložené plány zůstávají.")
    if (previous == "N" || previous == "N2") return rest("Po noční dej přednost spánku.")
    if (shift == "N" || shift == "N2") return rest("Dnes máš noční 18–06. Šetři síly.")
    val walked = activity?.hasActivity == true
    if (walked) {
        // Only a single brief, completed walk can leave a reduced session.
        // Overlaps, ongoing exercise, unknown duration or missing pulse stay on the rest path.
        if (!activity.walking || (activity.singleCompletedMinutes ?: 0L) !in 1L..9L)
            return rest("Po dnešní aktivitě další trénink nepřidávám.")
        val target = recovery.target ?: return rest("Pro srovnání po chůzi chybí vlastní tepové rozmezí.")
        if (activity.latestPulse.distinctBy { it.time }.size < 2)
            return rest("Pro srovnání po chůzi chybí dost vzorků tepu.")
        if (activity.latestPulse.any { it.bpm > target.last })
            return rest("Při chůzi byl naměřen tep nad vlastní horní hranicí. Dnes už zátěž nepřidávám.")
        if (sleep == null || sleep.upperMinutes < 420 || previous.isBlank() || manual)
            return rest("Po chůzi už další cvičení nepřidávám.")
    }
    // A short recorded interval is a reason for caution. A longer one never proves readiness.
    if (sleep != null && sleep.upperMinutes < 360) {
        val duration="${sleep.upperMinutes / 60} h ${sleep.upperMinutes % 60} min"
        if (recovery.lowEnergy || activity?.sleepSignals?.disrupted == true || walked || activity?.activityKnown!=true || activity.records.isNotEmpty())
            return rest("Krátký záznam spánku pod 6 h (nejvýše $duration) a "+
                when { recovery.lowEnergy -> "málo energie."; walked || activity?.records?.isNotEmpty()==true -> "už zaznamenaná aktivita."
                    activity?.activityKnown!=true -> "neověřená další zátěž."
                    else -> "delší bdění." })
    }
    if (sleep!=null && sleep.upperMinutes<270)
        return GuidedPlan("Zklidnění bez fyzické zátěže",listOf(
            GuidedStep("Odpočinek",120,"Pohodlně se opři a uvolni ramena."),
            GuidedStep("Klidný dech",180,"Dýchej přirozeně bez zadržování dechu. Při ospalosti dej přednost spánku.")),
            "Záznam pod 6 h, nejvýše ${sleep.upperMinutes} min. Ověř celý spánek. $REST_TIP",activeRecovery=true)
    val chosen = recovery.mode != CoachMode.AUTO
    val todayShift = if (shift == "R2") "R" else shift
    val earliest = when (todayShift) {
        "R" -> LocalTime.of(19, 0)
        "SD" -> LocalTime.of(15, 0)
        "V", "D" -> LocalTime.of(10, 0)
        else -> null
    }
    // Evaluate the proposed start, including an upcoming shift end. A plan for
    // just after midnight belongs to the same evening, not the next evening.
    val moment = today.atTime(now)
    val bedtime = recovery.bedtime?.takeIf {
        it >= moment.minusHours(1) && it <= moment.plusDays(1)
    }
    val startTime = maxOf(now, earliest ?: now)
    val untilSleep = bedtime?.let {
        Duration.between(today.atTime(startTime), it).toMinutes()
    }
    val sleepPlan = bedtime?.let {
        "Plánovaný spánek " + (if (it.toLocalDate() > today) "zítra " else "") + it.format(clock) + "."
    } ?: "Čas spánku není zadaný."
    if (untilSleep != null && untilSleep <= 30)
        return rest("$sleepPlan Před spaním už trénink nezařazuji.")

    val reason = when (todayShift) {
        "R" -> "ranní do 18 h"
        "SD" -> "krátká směna do 14 h"
        "D", "V" -> "den bez směny"
        else -> "směna chybí"
    }
    val start = when {
        chosen && earliest == null -> "ruční volba"
        earliest == null -> "podle volného času"
        now > earliest -> "teď"
        else -> earliest.format(clock)
    }
    val mode = selectedMode ?: trainingMode(todayShift, recovery)
    val reduce = when {
        untilSleep != null && untilSleep <= 90 -> "před spaním"
        earliest == null || activity?.activityKnown != true || sleep == null || previous.isBlank() -> "kvůli chybějícím údajům"
        walked -> "po krátké chůzi"
        lighten -> "podle historie"
        recovery.shorter -> "na tvé přání"
        sleep.upperMinutes < 360 -> "podle spánku pod 6 h (nejvýše ${sleep.upperMinutes} min)"
        sleep.upperMinutes < 420 -> "podle kratšího spánku (nejvýše ${sleep.upperMinutes} min, pod 7 h)"
        todayShift == "R" -> "po dlouhé směně"
        bedtime == null && now.hour >= 20 -> "na lehkou večerní variantu"
        else -> null
    }
    val mainMinutes = when {
        recovery.shorter || mainOverride == 2 -> 2
        reduce != null -> 4
        mainOverride != null -> mainOverride
        goal == GoalKind.FITNESS && shift in setOf("D", "V") -> if (shortenHistory) 4 else 6
        else -> 4
    }
    val goalText = goal?.label ?: "bez cíle"
    val caution = if (previous.isBlank()) "Včerejší směna chybí. Po noční odpočívej. " else ""
    val intensity = (range ?: recovery.target?.takeIf { mode == CoachMode.WALK })?.let {
        "Vlastní rozmezí pro ${when(mode) { CoachMode.WALK -> "chůzi"; CoachMode.BIKE -> "kolo"; else -> "posilování" }} ${it.first}–${it.last} tep/min. Pouze při připojeném senzoru. Tep nedoháněj."
    } ?: "Bez cílového tepu. Měl bys zvládat celé věty."
    val pace = if (mildFatigue || reduce != null || sleep == null) "velmi lehce" else "lehce"
    val adjustment = reduce?.let { " • zkráceno $it" }
        ?: if (shortenHistory && mainMinutes == 4) " • kratší hlavní část podle historie" else ""
    val reminder = if (manual) "V deníku už máš vlastní plán • ${manualSummary ?: "viz deník"}. Tento návrh ho nahrazuje jen pro cvičení. Nekombinuj je.\n" else ""
    val stop = if (mildFatigue) "Při zhoršení únavy nebo bolesti kolene přestaň." else "Při únavě nebo bolesti kolene přestaň."
    return GuidedPlan("$start • ${mode.title} ${mainMinutes + 6} min",
        guidedSteps(mode, mainMinutes, pace),
        "${reminder}$reason • $goalText$adjustment. $sleepPlan\n$source$feedback\n$sleepText\n" +
            "$intensity ${caution}$stop", mode,
        activeRecovery=sleep!=null && sleep.upperMinutes<360)
}

// Build the same proposal the user would see before importing workouts, keeping
// sleep, pain, shifts and fatigue intact. Only the matching layer applies this load.
internal fun coachForToday(
    day: LocalDate, now: LocalTime, zone: java.time.ZoneId, shift: String, previous: String,
    goal: GoalKind?, activity: CoachActivity?, skipped: Boolean, recovery: CoachRecovery,
    manual: String?, targets: List<Pair<WorkoutPlan, IntRange>>,
    pastShifts: Map<LocalDate, String> = emptyMap(), decision: (String) -> String?
): CoachResult =
    coachForToday(day,now,zone,shift,previous,goal,activity,skipped,recovery,manual,targets,pastShifts,null,decision)

internal fun coachForToday(
    day: LocalDate, now: LocalTime, zone: java.time.ZoneId, shift: String, previous: String,
    goal: GoalKind?, activity: CoachActivity?, skipped: Boolean, recovery: CoachRecovery,
    manual: String?, targets: List<Pair<WorkoutPlan, IntRange>>,
    pastShifts: Map<LocalDate, String> = emptyMap(), profile: CoreProfile?, decision: (String) -> String?
): CoachResult {
    val previousEffort=activity?.previousEffort(day,zone,recovery)
    val trend=if(manual==null && recovery.mode==CoachMode.AUTO && activity!=null &&
        !activity.hasActivity && activity.records.isEmpty()) {
        reactionTrend(day,activity.responses,decision) ?: repeatedReports(day,activity.responses,decision)
    } else null
    val fatigueReason = listOfNotNull(
        trend,
        previousEffort?.let { "Garmin včera • $it. Podle odhadu zátěže dnes bez rychlých úseků." },
        if(decision("response.$day.fatigue")=="MILD" && !recovery.tired)
            "Mírná únava • drž velmi lehké tempo, zvládej celé věty. Při zhoršení skonči." else null
    ).joinToString(" ")
    val mild = fatigueReason.isNotEmpty()
    val baseline = if (activity?.records.isNullOrEmpty()) activity
        else activity?.copy(hasActivity = false, latestLabel = null)
    val actual = recentCompletions(day, decision)
    val completed = actual.filterNot { it.recovery }
    val observed = withConfirmedMinutes(activity?.history, actual)
    val history = weeklyRecovery(day, observed, pastShifts)
    // A single spike, duplicate samples or separate walks cannot establish
    // repeated elevated readings. This can only lighten an existing plan.
    val limit = recovery.target?.last
    val repeatedHigh = limit != null && activity?.yesterdayWalks.orEmpty().any { samples ->
        val high = samples.filter { it.bpm > limit }
        high.size >= 2 && Duration.between(high.first().time, high.last().time).seconds >= 60
    }
    val load = if (repeatedHigh && (history == null || history.adjustment == WeekAdjustment.SHORT))
        WeekAdvice(WeekAdjustment.LIGHT,
            "Při včerejší chůzi byl tep opakovaně nad tvou mezí $limit tep/min, proto je dnes plán lehčí.")
    else history
    val automatic = manual == null && recovery.mode == CoachMode.AUTO
    val preferred = autoSport(shift, goal, recovery, day, completed)
    val proof=if(automatic && goal==GoalKind.LOSE && profile!=null && !profile.paused && !profile.rapidChange)
        sustainedMix(day,completed,observed,decision) else null
    val capacity = profile?.takeUnless { it.paused }?.capacity?.takeIf { it in 1..60 } ?: proof?.total?.takeIf { it==60 }
    // A previous short preset alone must not make watch endurance disappear.
    val presetOnly=completed.isNotEmpty() && completed.all { it.minutes in 8..16 && it.rating!=Effort.HARD } &&
        profile!=null && !profile.paused && !profile.rapidChange && profile.phase!=TrainingPhase.RECOVERY &&
        (1L..7L).none { age ->
            val key="response.${day.minusDays(age)}"
            decision(key) in setOf("TIRED","LOW") || decision("$key.knee")=="PAIN" || decision("$key.energy")=="LOW"
        }
    val seed = if (capacity == null && automatic && (completed.isEmpty() || presetOnly) && load == null && goal != null && goal != GoalKind.GAIN &&
        activity != null && (activity.sleep?.upperMinutes ?: 0L) >= 420 && !recovery.shorter &&
        !recovery.lowEnergy && !recovery.pain && !recovery.tired && !skipped && previous.isNotBlank())
        garminBaseline(day,zone,activity,shift,recovery,decision) else null
    val full = automatic && capacity == 60
    val choice = if (full && goal == GoalKind.LOSE && profile != null && !profile.rapidChange)
        WeeklyTraining(day,actual,activity?.history?.minutes.orEmpty()).choose(day,shift,profile).let {
            if (mild && it.kind == TrainingLoad.TEMPO)
                it.copy(kind=TrainingLoad.LIGHT,reason=fatigueReason)
            else it
        } else null
    val previousDevice = actual.firstOrNull { it.mode in setOf(CoachMode.WALK,CoachMode.BIKE) }?.mode
    val defaultSport = seed?.mode ?: if (automatic && capacity != null && previousDevice != null)
        alternateDevice(previousDevice) else if (automatic && preferred == CoachMode.STRENGTH) CoachMode.WALK else preferred
    val sensitive = sensitiveSport(day,defaultSport,activity?.responses.orEmpty(),completed,activity?.history) {
        decision("response.$it")
    }
    val alternate = sensitive && recovery.mode == CoachMode.AUTO && defaultSport != CoachMode.STRENGTH &&
        manual == null && activity?.records.isNullOrEmpty()
    val longShift = shift in setOf("R","R2")
    val sport = if (alternate) CoachMode.STRENGTH else defaultSport
    val adaptation = if (sensitive) WeekAdvice(WeekAdjustment.LIGHT,
        "Po pohybu typu ${defaultSport.title} se opakoval krátký spánek nebo únava. Dnes jen lehce.") else null
    val debt = sleepDebt(day,activity?.history)
    val warning = listOfNotNull(debt,
        recoveryWarning(activity?.copy(sleep=activity.coachSleep(day)), recovery, repeatedHigh), adaptation,
        if (profile?.rapidChange == true) WeekAdvice(WeekAdjustment.LIGHT,
            "Týdenní průměr váhy se rychle mění. Ověř vážení, dnes jen lehce.") else null,
        if (activity?.excessiveLoad == true) WeekAdvice(WeekAdjustment.LIGHT,
            "Po vyšší zátěži v tréninku spárovaném s Garminem dnes jen velmi lehce.") else null).maxByOrNull { it.adjustment.ordinal }
    val week = when {
        load?.adjustment == WeekAdjustment.REST -> load
        warning?.adjustment == WeekAdjustment.REST -> warning
        // Both models can see the same short nights. Two light recommendations
        // only justify stopping together with a separate substantial load.
        warning != null && load?.adjustment == WeekAdjustment.LIGHT &&
            (repeatedHigh || (activity?.history?.minutes?.get(day.minusDays(1)) ?: 0L) >= 60L ||
                completed.any { it.day==day.minusDays(1) && it.minutes>=60 }) ->
            WeekAdvice(WeekAdjustment.REST,"Dnes odpočívej. "+warning.reason.substringBefore(",")+
                if(repeatedHigh) " a včera byl tep opakovaně nad osobní mezí."
                else " a včera už proběhla alespoň hodina pohybu.")
        warning != null -> warning
        else -> load
    }
    val range = personalRange(day,sport,recovery,targets)
    val afterNight = previous == "N" || previous == "N2"
    val night=shift in setOf("N","N2")
    val shiftRecovery = if ((night || afterNight) && automatic && !skipped && !recovery.pain &&
        !recovery.tired && !recovery.lowEnergy && !recovery.shorter && !repeatedHigh &&
        profile?.rapidChange!=true && (capacity ?: 0)>=12 && activity?.activityKnown==true &&
        !activity.hasActivity && activity.records.isEmpty() && !activity.excessiveLoad &&
        activity.sleepSignals.disrupted!=true && week?.adjustment!=WeekAdjustment.REST &&
        choice?.kind!=TrainingLoad.REST && (alternate || sport in setOf(CoachMode.WALK,CoachMode.BIKE)) &&
        recovery.bedtime?.let { Duration.between(day.atTime(now),it).toMinutes()<=90 }!=true &&
        completed.none { it.day>=day.minusDays(7) && it.rating==Effort.HARD })
        shiftRecoveryPlan(day,now,night,afterNight,activity,sport,capacity!!,previous,shift,debt) else null
    val initial = dailyAdvice(now, shift, previous, goal, baseline, skipped,
        manual != null, recovery, manual, day, selectedMode = sport, range = range, mildFatigue = mild).let { base ->
        if (!(night || afterNight) || shiftRecovery!=null || recovery.pain || recovery.tired || skipped) base
        else {
            val why=when {
                night && afterNight -> "Mezi dvěma nočními chraň čas na spánek."
                choice?.kind==TrainingLoad.REST -> choice.note
                week?.adjustment==WeekAdjustment.REST -> week.reason
                recovery.lowEnergy -> "Hlásíš málo energie, nech čas na odpočinek."
                activity?.hasActivity==true || !activity?.records.isNullOrEmpty() -> "Dnes už je zaznamenaný pohyb."
                afterNight && (activity?.afterShiftSleep ?: 0)<300 -> "Od konce směny v 06:00 zatím není doloženo ani 5 hodin spánku."
                night && now.hour !in 10..16 -> "Není časové okno před nástupem na noční."
                afterNight && now.hour !in 13..18 -> "Po noční zvaž uvolnění až odpoledne po spánku."
                else -> "Chybí podmínky pro bezpečné uvolnění kolem směny."
            }
            base.copy(note=(if(afterNight) "Po noční • " else "Před noční • ")+why+"\n"+base.note)
        }
    }
    // Keep safety decisions, user choices and real-time restrictions authoritative.
    val adjust = week?.takeIf {
        !recovery.pain && !recovery.tired && !skipped &&
            (initial.steps.isNotEmpty() || (afterNight && it.adjustment == WeekAdjustment.REST)) &&
            (it.adjustment != WeekAdjustment.SHORT || initial.totalSeconds == 720)
    }
    val basePlan = when (adjust?.adjustment) {
        WeekAdjustment.REST -> GuidedPlan("Regenerační den • odpočinek", emptyList(),
            if (afterNight) initial.note else adjust.reason)
        WeekAdjustment.LIGHT -> dailyAdvice(now, shift, previous, goal, baseline, skipped,
            manual != null, recovery, manual, day, lighten = true, selectedMode = sport, range = range, mildFatigue = mild)
        WeekAdjustment.SHORT -> dailyAdvice(now, shift, previous, goal, baseline, skipped,
            manual != null, recovery, manual, day, shortenHistory = true, selectedMode = sport, range = range, mildFatigue = mild)
        null -> initial
    }
    val change = if (manual == null && activity?.records.isNullOrEmpty() && adjust == null)
        progression(day, basePlan, completed, shift, goal, recovery) else null
    val hardFeedback=change!=null && completed.firstOrNull()?.rating==Effort.HARD
    val single = when {
        change == null -> basePlan
        change.minutes == 0 -> GuidedPlan("Regenerační den • odpočinek", emptyList(),
            change.reason+" Při bolesti kolene zátěž vynech.")
        hardFeedback && !recovery.shorter -> {
            // Reduce active work even for a previously difficult ten-minute timer.
            val steps=guidedSteps(sport,2,"velmi lehce")+
                GuidedStep("Uvolnění vsedě",120,"Po zastavení se posaď, uvolni ramena a dýchej volně.")
            GuidedPlan("Uvolnění • ${sport.title} 10 min",steps,change.reason,sport,activeRecovery=true)
        }
        else -> dailyAdvice(now, shift, previous, goal, baseline, skipped, false, recovery,
            today = day, mainOverride = change.minutes - 6, selectedMode = sport, range = range, mildFatigue = mild)
    }
    val last = completed.firstOrNull()
    val dailyLimit = single.totalSeconds / 60
    val evening = recovery.bedtime == null && now.hour >= 20
    val nearBed = recovery.bedtime?.let {
        val earliest = when (shift) { "R","R2" -> 19; "SD" -> 15; else -> 10 }
        Duration.between(maxOf(day.atTime(now), day.atTime(earliest,0)), it).toMinutes() <= 90
    } == true
    val legacy = full && knownHourAfterPreset(day,capacity,completed,activity?.history,decision)
    // A modest cumulative load can lower intensity instead of cutting a familiar
    // hour. Never use a short timer, a projection or a missing measurement as proof.
    val lighterHour = full && warning == null && !repeatedHigh && load != null &&
        load.adjustment != WeekAdjustment.REST && last?.mix?.total == 60 &&
        last.rating in setOf(Effort.RIGHT,Effort.EASY) && last.day in day.minusDays(7)..day.minusDays(2) &&
        (activity?.history?.minutes?.get(day.minusDays(1))?.let { it >= 60L } != true)
    val combine = automatic && single.steps.isNotEmpty() && sport != CoachMode.STRENGTH &&
        (dailyLimit >= 10 || longShift || legacy || lighterHour) && shift in setOf("R","R2","SD","V","D") &&
        previous.isNotBlank() && baseline?.activityKnown == true && !baseline.hasActivity &&
        (baseline.sleep?.upperMinutes ?: -1) >= 420 && !nearBed && !evening &&
        !recovery.shorter && !recovery.lowEnergy && warning == null && (lighterHour || load?.adjustment != WeekAdjustment.LIGHT) &&
        !hardFeedback && !(last != null && last.day >= day.minusDays(7) && (last.rating == Effort.HARD ||
            (!legacy && last.mix == null && last.minutes < 10)))
    val limited = capacity != null && capacity < 12 && single.totalSeconds > capacity * 60
    val afterFull = actual.firstOrNull()?.let { it.day == day.minusDays(1) && it.minutes == 60 &&
        it.rating in setOf(Effort.RIGHT,Effort.EASY) } == true
    val safeAfterFull = choice != null && afterFull && warning == null && !repeatedHigh &&
        week?.adjustment != WeekAdjustment.REST && single.steps.isNotEmpty() &&
        sport != CoachMode.STRENGTH && shift in setOf("R","R2","SD","V","D") && previous.isNotBlank() &&
        baseline?.activityKnown == true && !baseline.hasActivity && (baseline.sleep?.upperMinutes ?: 0) >= 420 &&
        !nearBed && !evening && !recovery.shorter && !recovery.lowEnergy &&
        (activity?.history?.minutes?.get(day.minusDays(1)) ?: 0) <= 60
    val sleepAdjusted = if (automatic && single.steps.isNotEmpty() && !skipped && !recovery.shorter &&
        !nearBed && !evening && previous.isNotBlank() && shift in setOf("D","V","SD","R","R2") &&
        activity?.activityKnown == true && activity.records.isEmpty() && !activity.hasActivity &&
        profile?.paused != true && profile?.rapidChange != true && !sensitive && !repeatedHigh &&
        !activity.excessiveLoad && !(last?.rating==Effort.HARD && last.day>=day.minusDays(7)) && choice?.kind!=TrainingLoad.REST)
        sleepSession(day,activity,shift,capacity,observed?.minutes?.get(day.minusDays(1)),
            recovery.lowEnergy,sport,choice,debt,activity.sleepSignals.disrupted==true ||
                activity.sleepSignals.irregular==true) else null
    val cautious = if (automatic && single.steps.isNotEmpty() &&
        !recovery.shorter && !nearBed && !evening && !sensitive && !repeatedHigh &&
        !recovery.lowEnergy && activity?.sleepSignals?.disrupted!=true && activity?.sleepSignals?.irregular!=true &&
        activity?.excessiveLoad!=true && profile?.rapidChange!=true &&
        activity?.records.isNullOrEmpty() && activity?.hasActivity!=true &&
        choice?.kind!=TrainingLoad.REST && last?.rating!=Effort.HARD &&
        activity?.coachSleep(day)?.upperMinutes?.let { it < 420 } != true)
        cautiousSession(capacity,sport,shift,previous,activity,choice,
            observed?.minutes?.get(day.minusDays(1)),week,combine || safeAfterFull) else null
    // Only redistribute an already limited budget. Two recorded nights, a
    // normal response and a free day are required even for seated strength.
    val balanced = cautious?.takeIf {
        full && choice?.kind in setOf(TrainingLoad.LIGHT,TrainingLoad.TEMPO) &&
            shift in setOf("V","D") && previous.isNotBlank() &&
            profile?.phase!=TrainingPhase.RECOVERY && warning==null &&
            activity?.activityKnown==true && activity.coachSleep(day)?.upperMinutes?.let { it>=420 }==true &&
            activity.history?.sleep?.get(day.minusDays(1))?.let { it>=420 }==true &&
            it.totalSeconds>=18*60 && (1L..7L).none { age ->
                val date=day.minusDays(age)
                decision("response.$date.knee")=="PAIN" || decision("response.$date") in setOf("TIRED","LOW") ||
                    decision("response.$date.energy")=="LOW" || decision("effort.$date")=="HARD"
            }
    }?.let {
        val duration=it.totalSeconds/60
        val strength=if(duration>=22) 6 else 4
        val mix=Mix(duration-strength,strength,1-(last?.mix?.variant ?: 1))
        mixedPlan("Lehce",sport,mix,true,
            "Po dvou záznamech spánku v délce aspoň 7 h zařazuji $strength min cviků vsedě včetně pauz. "+
                "Kvůli zátěži z předchozích dnů zůstává celkem $duration min bez intervalů.")
    }
    // A nap can support a light circuit, never an automatic full hour.
    // With chronic debt, retain at most a light fraction of verified work.
    val splitCircuit=sleepAdjusted?.takeIf {
        full && shift in setOf("V","D") &&
            (choice?.lightStreak==true || choice?.kind in setOf(TrainingLoad.LIGHT,TrainingLoad.TEMPO)) &&
            activity!=null && (activity.sleep?.upperMinutes ?: 0) in 300L..419L &&
            (activity.coachSleep(day)?.upperMinutes ?: 0)>=420 && activity.sleepSignals.disrupted!=true &&
            activity.sleepSignals.irregular!=true && !recovery.lowEnergy && warning==debt &&
            it.totalSeconds>=960 && (observed?.minutes?.get(day.minusDays(1)) ?: 0)<45 &&
            (1L..7L).none { age ->
                val date=day.minusDays(age)
                decision("response.$date.knee")=="PAIN" || decision("response.$date") in setOf("TIRED","LOW") ||
                    decision("response.$date.energy")=="LOW" || decision("effort.$date")=="HARD"
            } && debt!=null
    }?.let {
        val recent=completed.firstOrNull { c -> c.mix!=null && c.day>=day.minusDays(7) }
        val known=recent?.minutes ?: 0
        val ceiling=if(choice?.lightStreak==true) 20 else 24
        val cardioDays=if(known>=20 && choice?.lightStreak!=true)
            familiarCardioDays(day,zone,sport,requireNotNull(activity),actual,range?.last,decision) else 0
        val bonus=minOf(2,cardioDays)*2
        val duration=maxOf(it.totalSeconds/60,minOf(ceiling,known+bonus,16+known/4+bonus)/2*2)
        mixedPlan("Lehce",sport,Mix(duration-4,4,1-(recent?.mix?.variant ?: 1)),true,
            (if(duration>16) "Nedávno zvládnuto $known min. Kvůli spánkovému dluhu dnes $duration min. " else "")+
            (if(duration>known && bonus>0) "Garmin dokládá delší kardio ($cardioDays dní), přidávám jen ${duration-known} min lehkého tempa. " else "")+
            "Po doplnění spánku zařazuji 4 min lehkých cviků vsedě místo části kardia. "+it.note.substringBefore(" Pohyb zcela"))
    }
    val maintain=proof?.takeIf {
        sleepAdjusted!=null && debt==null && !recovery.lowEnergy && !recovery.pain && !recovery.tired &&
            (activity?.coachSleep(day)?.upperMinutes ?: 0)>=390 && (activity?.sleep?.upperMinutes ?: 0)>=360 &&
            activity?.sleepSignals?.disrupted!=true && activity?.sleepSignals?.irregular!=true &&
            sport!=CoachMode.STRENGTH && shift in setOf("V","D") && profile?.phase!=TrainingPhase.RECOVERY &&
            choice?.kind in setOf(TrainingLoad.LIGHT,TrainingLoad.TEMPO) &&
            (observed?.minutes?.get(day.minusDays(1)) ?: 0)<30 && it.total>=24
    }?.let {
        mixedPlan("Lehce",sport,it,true,
            "Dvě dokončené sestavy dokládají ${it.total} min. Po kratším spánku ponechávám čas, bez intervalů. Při ospalosti necvič.")
    }
    val adapted=splitCircuit ?: maintain ?: sleepAdjusted ?: balanced ?: cautious
    val proposed = shiftRecovery ?: adapted ?: if (choice?.kind == TrainingLoad.REST && single.steps.isNotEmpty()) {
        GuidedPlan("Úplný odpočinek",emptyList(),choice.note)
    } else if (choice?.kind == TrainingLoad.RECOVERY && (combine || safeAfterFull)) {
        recoveryPlan(sport,0,choice.note)
    } else if (limited) {
        if (capacity!! < 8) GuidedPlan("Regenerace • krátká výdrž",emptyList(),
            "V profilu máš méně než osm minut. Bezpečné prodloužení prober s fyzioterapeutem.")
        else dailyAdvice(now,shift,previous,goal,baseline,skipped,manual != null,recovery,manual,day,
            mainOverride = if (capacity < 10) 2 else 4, selectedMode=sport, range=range, mildFatigue=mild)
    } else if ((combine || safeAfterFull) && (capacity == null || capacity >= 12)) {
        val earned=proof?.takeIf { it.total <= (capacity ?: 60) && !safeAfterFull &&
            !lighterHour && !legacy && week==null && shift in setOf("V","D") &&
            profile?.phase!=TrainingPhase.RECOVERY && (observed?.minutes?.get(day.minusDays(1)) ?: 0)<45 }
            ?.let { it.progressed(!mild && !repeatedMild(day,sport,it,decision),capacity ?: 60) }
        val mix = earned ?: if (legacy && week == null || lighterHour || safeAfterFull) Mix(40,20,1-(last?.mix?.variant ?: 1)) else seed?.let { Mix(it.cardio,4,0) }
            ?: nextMix(day,shift,dailyLimit,completed,activity?.history,week != null,capacity,decision,sport)
        val easy = mild || profile?.phase in setOf(TrainingPhase.BASE,TrainingPhase.RECOVERY) || choice?.kind == TrainingLoad.LIGHT || longShift || week != null || mix.total < 22 || mix.total > (last?.minutes ?: 0) ||
            mix.total == 60 && (shift == "SD" || !readyForTempo(day,completed))
        val note = if (earned!=null) "Podle dvou dokončených sestav a následné regenerace dnes ${mix.total} min. "+single.note
            else if (mix.total == 60) single.note.replace(" • zkráceno"," • lehce") else single.note
        val label = if (choice != null && mix.total == 60)
            " • " + (if (easy) TrainingLoad.LIGHT.label else if (profile?.phase == TrainingPhase.STRENGTH) "Síla" else TrainingLoad.TEMPO.label) else ""
        mixedPlan(single.title.substringBefore(" • ") + label,sport,mix,easy,
            if (choice != null) "$note\n${choice.note}" else note)
    } else single
    val routine = if (proposed.mix == null || proposed.activeRecovery) proposed else adaptRoutine(proposed,day,decision,profile?.phase)
    val strained = (combine || safeAfterFull || balanced!=null || splitCircuit!=null || maintain!=null) && !routine.activeRecovery && activity != null &&
        repeatedStrain(routine,day,zone,activity.confirmedWindows,activity.history,decision)
    val personalized = if (strained) routine.unload(12,
        "Po podobné sestavě se opakoval krátký spánek nebo potíže. Dnes jen lehké kardio.") else routine
    val estimate = if (personalized.mix?.strength == 20)
        "\n" + personalized.energyEstimate(profile?.currentKg) else ""
    val tip = if (debt!=null && REST_TIP !in personalized.note) "\n$REST_TIP" else ""
    val ease = mild && personalized.steps.isNotEmpty() && !personalized.activeRecovery
    val guidance = if (ease) "$fatigueReason\n" else ""
    val measured = personalized.copy(note=guidance+personalized.note+estimate+tip,target = range?.takeIf { !personalized.activeRecovery && personalized.steps.isNotEmpty() })
    val result = reconcileToday(measured, day, zone, sport, activity, recovery, targets, decision)
    val reason = if (result.plan.steps != personalized.steps ||
        (personalized.steps.isEmpty() && proposed.mix != null)) null else
        if (shiftRecovery!=null) shiftRecovery.note.substringBefore(" Pohyb zcela") else if (strained) personalized.note else if (adapted!=null) adapted.note.substringBefore(" Pohyb zcela")
        else if (proposed.activeRecovery) change?.reason ?: choice?.reason
        else if (limited) "Délku omezuje nedávno zvládnutý čas v profilu ($capacity min)."
        else if (proposed.mix != null) when {
            REPEATED_MILD in personalized.note -> REPEATED_MILD
            EASE_BUILDUP in personalized.note -> EASE_BUILDUP
            legacy && proposed.mix.total == 60 -> "V profilu máš potvrzených 60 minut. Krátká sestava (${last?.minutes} min) se počítá do zátěže, neurčuje strop."
            lighterHour && proposed.mix.total == 60 -> "Po nedávné zátěži volím lehčí intenzitu." +
                " Nechávám zvládnutou hodinu s velmi lehkým tempem a delšími pauzami."
            proposed.mix.total == 60 && !personalized.easy && profile?.phase == TrainingPhase.STRENGTH ->
                "Silový týden • lehké kardio, 25 s cviku a 35 s pauzy."
            proposed.mix.total == 60 -> if (personalized.easy) "Podle výdrže v profilu 60 minut lehce včetně pauz."
                else if (WAVE_NOTE in personalized.note) "Po zvládnutých sestavách střídáš úseky 3, 4, 5 a 4 minuty se čtyřmi minutami volně."
                else if (personalized.steps.any { it.cardio==CardioPhase.TEMPO })
                    personalized.note.lineSequence().firstOrNull { it.startsWith(TEMPO_PROGRESS) }
                        ?: "Po dvou zvládnutých hodinách střídáš tempo 5 a 3 min."
                else "Po intervalech na stejném stroji dnes rovnoměrná vytrvalost."
            proof!=null && proposed.note.startsWith("Podle dvou") -> proposed.note.substringBefore(". ")+"."
            capacity != null && proposed.mix.total == capacity -> "Výdrž v profilu je $capacity minut. Pokud už bezpečně zvládáš více, uprav výdrž v profilu."
            longShift -> "Po dlouhé směně jen krátce a velmi lehce."
            adjust != null -> "Po předchozí zátěži dnes kratší kombinace."
            seed != null -> "Garmin • dva záznamy po alespoň ${seed.observed} min. Dnes ${seed.cardio} min velmi lehce a 4 min kalisteniky."
            capacity != null && completed.isEmpty() -> "Podle profilu a směny dnes ${proposed.mix.total} min včetně zahřátí, kalisteniky a zklidnění."
            profile != null && goal == GoalKind.LOSE && capacity == null && last == null ->
                "Cíl je 40 + 20 minut. Výdrž ještě neznám, dnes začni na ${proposed.mix.total} minutách včetně pauz."
            profile != null && last?.mix == null -> "Začni zlehka. Délku upravím podle potvrzených sestav a regenerace."
            last?.mix == null -> "Začni zlehka. K cíli 40 + 12 minut postupuj podle zvládnuté zátěže."
            proposed.mix.total > last.minutes -> "Po zvládnutých sestavách přidávám dvě minuty bez zvýšení tempa."
            proposed.mix.total < last.minutes -> "Podle směny a regenerace dnes kratší sestava."
            else -> "Délku zatím držím. Další krok závisí na zvládnutí sestavy a regeneraci."
        } else change?.reason ?: adjust?.reason ?: when {
            proposed.steps.isEmpty() -> null
            activity?.sleep == null || activity.activityKnown != true -> "Chybí část měření, proto jen krátce a velmi lehce."
            previous.isBlank() || shift.isBlank() -> "Chybí dnešní nebo včerejší směna. Po noční odpočívej."
            recovery.shorter -> "Zvolil sis kratší variantu."
            nearBed -> "Blíží se plánovaný spánek, dnes jen krátce."
            evening -> "Je večer a čas spánku není zadaný, proto jen lehce."
            recovery.mode != CoachMode.AUTO -> "Dnes platí tvoje úprava tréninku."
            shift in setOf("R","R2") -> "Po dlouhé směně dnes jen velmi lehce."
            shift == "SD" -> "Po krátké směně je v plánu lehké kolo."
            sport == CoachMode.STRENGTH -> "Pro tvůj cíl je dnes v plánu lehké posilování."
            activity.sleep.upperMinutes < 420 -> "Po kratším spánku dnes zvolníš."
            sport == CoachMode.BIKE -> "Dnes lehké kolo podle směny a dostupné regenerace."
            else -> "Dnes lehká chůze podle směny a dostupné regenerace."
        }
    return result.copy(historyReason = if (shiftRecovery==null && personalized.mix?.total != 60 && result.plan.steps == personalized.steps) change?.reason ?: adjust?.reason else null,
        explanation = result.explanation ?: if (ease && result.plan.steps == personalized.steps)
            listOfNotNull(fatigueReason, reason).joinToString(" ") else reason,
        readiness = readinessLabel(result.plan, activity, shift, previous,
            adjust ?: if (mild) WeekAdvice(WeekAdjustment.LIGHT,fatigueReason) else null))
}
