package cz.parma.fit

import androidx.health.connect.client.records.SleepSessionRecord
import java.time.Duration
import java.time.Instant

internal data class SleepSegment(val start: Instant, val end: Instant, val stage: Int)

internal fun SleepSessionRecord.asSleepEntry() =
    SleepEntry(startTime, endTime, metadata.dataOrigin.packageName, metadata.lastModifiedTime)
        .withStages(stages.map { SleepSegment(it.startTime, it.endTime, it.stage) })

// Validate the timeline before aggregating. A duplicate awake stage must never
// shorten the coach's sleep allowance twice. Gaps remain unclassified.
internal fun SleepEntry.withStages(segments: List<SleepSegment>): SleepEntry {
    val phases = linkedMapOf<String, Duration>()
    var awakeTime = Duration.ZERO
    var until = start
    for (segment in segments.distinct().sortedBy { it.start }) {
        if (segment.start < until || segment.end <= segment.start || segment.end > end)
            return copy(phases = emptyMap(), awake = Duration.ZERO)
        until = segment.end
        val label = when (segment.stage) {
            SleepSessionRecord.STAGE_TYPE_LIGHT -> "Lehký"
            SleepSessionRecord.STAGE_TYPE_DEEP -> "Hluboký"
            SleepSessionRecord.STAGE_TYPE_REM -> "REM"
            SleepSessionRecord.STAGE_TYPE_AWAKE,
            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> "Bdění"
            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> "Mimo postel"
            SleepSessionRecord.STAGE_TYPE_SLEEPING -> "Spánek bez rozlišení"
            else -> continue
        }
        val duration = Duration.between(segment.start, segment.end)
        when (segment.stage) {
            SleepSessionRecord.STAGE_TYPE_AWAKE,
            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> awakeTime += duration
        }
        phases[label] = (phases[label] ?: Duration.ZERO) + duration
    }
    return copy(phases = phases, awake = awakeTime)
}
