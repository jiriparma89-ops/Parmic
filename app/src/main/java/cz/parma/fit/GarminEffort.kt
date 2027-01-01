package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Sport
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

// A qualitative guard, never a source of additional kcal or minutes. The
// effort of a particular person cannot be inferred from speed alone.
internal data class GarminEffort(val reason:String?, val detail:String)

internal fun garminEffort(session:WorkoutSession, metrics:ActivityMetrics?,
    pulse:List<WorkoutPulse>, target:IntRange?): GarminEffort? {
    if(session.source!=GARMIN_ORIGIN || session.start>=session.end) return null
    val seconds=Duration.between(session.start,session.end).seconds
    val distance=metrics?.meters?.takeUnless { it.partial }?.total
    val speed=distance?.let { it*3.6/seconds }?.takeIf { it.isFinite() && it>0 }
    val climb=metrics?.ascent?.takeUnless { it.partial }?.total
    val high=target?.takeIf { validWorkoutHr(it.first.toString(),it.last.toString()) }?.last
    val samples=session.uniquePulse(emptyList(),pulse)
    // Only adjacent, above-limit measurements separated by at most
    // one minute provide evidence. A lone peak cannot do so.
    var streak=0L
    var longest=0L
    if(high!=null) for(i in 1 until samples.size) {
        val a=samples[i-1]
        val b=samples[i]
        val gap=Duration.between(a.time,b.time).toMillis()
        streak=if(a.bpm>high && b.bpm>high && gap in 1L..60000L) streak+gap else 0
        longest=maxOf(longest,streak)
    }
    val bike=session.type==Sport.EXERCISE_TYPE_BIKING
    val walking=session.type==Sport.EXERCISE_TYPE_WALKING || session.type==Sport.EXERCISE_TYPE_HIKING
    val running=session.type==Sport.EXERCISE_TYPE_RUNNING
    val fast=speed!=null && when {
        walking -> speed in 6.0..10.0
        running -> speed in 10.0..24.0
        bike -> speed in 25.0..55.0
        else -> false
    }
    val climbLoad=climb!=null && when {
        walking || running -> climb>=100
        bike -> climb>=200
        else -> false
    }
    val signals=buildList {
        if(longest>=120000) add("opakovaně nad $high tep/min po dobu asi ${longest/60000} min")
        if(seconds>=1200 && climbLoad) add("stoupání ${climb!!.roundToInt()} m")
        if(seconds>=1800 && fast) add(String.format(Locale.forLanguageTag("cs-CZ"),"svižné tempo %.1f km/h",speed))
    }
    val why=if(signals.isEmpty()) null else "${session.sportLabel()} • ${session.minutes} min, "+signals.joinToString()
    val summary=buildString {
        appendLine("Stoupání • "+when {
            climb!=null -> "${climb.roundToInt()} m"
            metrics?.ascent?.partial==true -> "jen část záznamu, do odhadu nevstupuje"
            else -> "údaj chybí"
        })
        appendLine(when {
            samples.isEmpty() -> "Tep chybí."
            high==null -> "Chybí osobní rozmezí pro tento sport."
            longest>=120000 -> "Delší úsek nad osobní mezí."
            else -> "Souvislé překročení po dvě minuty není doloženo."
        })
        append(if(why==null) "Z těchto údajů vyšší intenzitu nepotvrdím. Délka se do zátěže počítá samostatně."
            else "Odhad vyšší zátěže • $why. Pro další den preferuji klidné tempo. Rychlost ani stoupání samy neměří osobní námahu.")
    }
    return GarminEffort(why,summary)
}

internal fun CoachActivity.previousEffort(day:LocalDate, zone:ZoneId, recovery:CoachRecovery):String? {
    val end=day.atStartOfDay(zone).toInstant()
    val from=day.minusDays(1).atStartOfDay(zone).toInstant()
    return completedRecords.firstNotNullOfOrNull { row ->
        val s=row.session
        if(!row.completed || s.end<=from || s.end>end || s.start<from ||
            completedRecords.any { it.session!=s && it.session.start<s.end && it.session.end>s.start })
            return@firstNotNullOfOrNull null
        val target=when(s.type) {
            Sport.EXERCISE_TYPE_WALKING,Sport.EXERCISE_TYPE_RUNNING_TREADMILL -> recovery.target
            Sport.EXERCISE_TYPE_BIKING_STATIONARY -> recovery.bikeTarget
            else -> null
        }
        garminEffort(s,activityMetrics[s],row.pulse,target)?.reason
    }
}
