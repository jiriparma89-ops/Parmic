package cz.parma.fit

import androidx.health.connect.client.records.SleepSessionRecord
import java.time.Duration

internal fun SleepSessionRecord.asSleepEntry(): SleepEntry {
    val phases = linkedMapOf<String, Duration>()
    var awake = Duration.ZERO
    for (segment in stages) {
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
        val duration = Duration.between(segment.startTime, segment.endTime)
        when (segment.stage) {
            SleepSessionRecord.STAGE_TYPE_AWAKE,
            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> awake += duration
        }
        phases[label] = (phases[label] ?: Duration.ZERO) + duration
    }
    return SleepEntry(startTime, endTime, metadata.dataOrigin.packageName, metadata.lastModifiedTime, phases, awake)
}
