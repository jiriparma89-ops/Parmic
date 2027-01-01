package cz.parma.fit

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

// Aggregate only, no raw HR history or additional permission. A provider may
// reject the long window when the user has recently granted access.
internal suspend fun readPersonalMetrics(client: HealthConnectClient, day: LocalDate, zone: ZoneId,
    granted: Set<String>, prior: PersonalHistory? = null, compare:Boolean = false): PersonalHistory = coroutineScope {
    suspend fun daily(metric: AggregateMetric<Long>, origins: Set<DataOrigin>): Map<LocalDate,Long> {
        for (size in if (compare) listOf(180L,90L,28L,7L) else listOf(90L,28L,7L)) {
            val result = coachSource {
                val range = TimeRangeFilter.between(day.minusDays(size).atStartOfDay(),day.atStartOfDay())
                client.aggregateGroupByPeriod(AggregateGroupByPeriodRequest(setOf(metric),range,
                    Period.ofDays(1),origins)).mapNotNull { row ->
                    row.result[metric]?.let { row.startTime.toLocalDate() to it }
                }.toMap()
            }
            if (result != null) return result.filterKeys { it >= day.minusDays(size) && it < day }
        }
        return emptyMap()
    }
    val steps = async {
        if (HealthPermission.getReadPermission(StepsRecord::class) !in granted) emptyMap()
        else prior?.steps ?: daily(StepsRecord.COUNT_TOTAL,emptySet()).filterValues { it > 0 }
    }
    val pulse = async {
        if (HealthPermission.getReadPermission(HeartRateRecord::class) !in granted) emptyMap()
        else prior?.pulse ?: daily(HeartRateRecord.BPM_AVG,setOf(DataOrigin(GARMIN_ORIGIN))).filterValues { it in 30L..230L }
    }
    PersonalHistory(day,zone,steps.await(),pulse.await())
}
