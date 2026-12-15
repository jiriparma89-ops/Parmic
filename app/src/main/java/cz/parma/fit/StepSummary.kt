package cz.parma.fit

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun stepHeading(total: Long?) =
    "KROKY ZA OBDOBÍ   •   " + (total?.toString() ?: "bez údajů")

internal fun stepOrigins(packages: Collection<String>): String {
    val names = packages.filter { it.isNotBlank() }.distinct().sorted().map {
        if (it == "com.garmin.android.apps.connectmobile") "Garmin Connect" else it
    }
    return "Zdroje kroků: " + names.joinToString().ifEmpty { "Health Connect je neuvedl" }
}

internal fun stepTime(time: Instant, zone: ZoneId): String =
    DateTimeFormatter.ofPattern("d. M. yyyy HH:mm XXX").withZone(zone).format(time)

// Input contains Health Connect aggregates, never raw phone/watch records.
// A repeated local hour during the autumn clock change occupies one chart slot.
internal fun hourlySteps(
    buckets: List<Pair<Instant, Long?>>,
    zone: ZoneId,
    total: Long,
    day: java.time.LocalDate? = buckets.firstOrNull()?.first?.atZone(zone)?.toLocalDate()
): IntArray? {
    if (buckets.none { it.second != null } || total !in 0..Int.MAX_VALUE.toLong()) return null
    val midnight = day?.atStartOfDay(zone)?.toInstant() ?: return null
    val hours = IntArray(24)
    val seenStarts = HashSet<Instant>()
    var sum = 0L
    for ((start, count) in buckets) {
        // One-hour duration groups start at day start + N elapsed hours.
        // Reject overlaps, repeated missing buckets and spillover from another day.
        if (start.atZone(zone).toLocalDate() != day || !seenStarts.add(start)) return null
        if (start.nano != midnight.nano || (start.epochSecond - midnight.epochSecond) % 3600 != 0L) return null
        if (count == null) continue
        if (count !in 0..(total - sum)) return null
        sum += count
        hours[start.atZone(zone).hour] += count.toInt()
    }
    // Rounding and a concurrent sync can make a chart disagree with the total.
    return hours.takeIf { sum == total }
}

internal fun activeEnergyLabel(kcal: Int?): String =
    "Aktivní výdej: " + (kcal?.let { "$it kcal" } ?: "bez údajů")

internal fun sleepLabel(minutes: Long?): String =
    "Spánek v období: " + (minutes?.let { "${it/60} h ${it%60} min" } ?: "bez údajů")
