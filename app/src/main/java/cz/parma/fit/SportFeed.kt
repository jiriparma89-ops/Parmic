package cz.parma.fit

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.*
import java.time.*

internal data class SportFeed(val rows:List<SportEntry>,val zone:ZoneId,val connected:Boolean)

internal suspend fun Context.sportFeed(first:LocalDate,last:LocalDate,withPulse:Boolean):SportFeed=withContext(Dispatchers.IO) {
    val now=Instant.now()
    val zone=ZoneId.systemDefault()
    val from=first.atStartOfDay(zone).toInstant()
    val until=minOf(last.plusDays(1).atStartOfDay(zone).toInstant(),now)
    val client=coachSource { HealthConnectClient.getOrCreate(this@sportFeed) }
    val granted=client?.let { coachSource { it.permissionController.getGrantedPermissions() } }.orEmpty()
    val range=if(from<until) TimeRangeFilter.between(from,until) else null
    val watches=if(client!=null && range!=null &&
        HealthPermission.getReadPermission(ExerciseSessionRecord::class) in granted) coachSource {
        healthPages { token ->
            val page=client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class,range,pageToken=token))
            page.records.map { WorkoutSession(it.startTime,it.endTime,it.exerciseType,it.metadata.dataOrigin.packageName) } to page.pageToken
        }.distinct()
    } else null
    val sessions=watches.orEmpty()
    val metrics=if(client!=null && range!=null) readActivityMetrics(client,granted,range,sessions) else emptyMap()
    // Limit HR reads to exercise windows, never a month of round-the-clock samples.
    val samples=mutableMapOf<String,MutableList<WorkoutPulse>>()
    if(withPulse && client!=null && HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
        for(row in sessions.sortedByDescending { it.end }) {
            if(row.end>now || row.start>=row.end || row.start<from || row.start>=until) continue
            val window=TimeRangeFilter.between(row.start,row.end)
            val values=coachSource {
                healthPages { token ->
                    val page=client.readRecords(ReadRecordsRequest(HeartRateRecord::class,window,pageToken=token))
                    page.records.filter { it.metadata.dataOrigin.packageName==row.source }.flatMap { record ->
                        record.samples.filter { it.time>=row.start && it.time<row.end }
                            .map { WorkoutPulse(it.time,it.beatsPerMinute) }
                    } to page.pageToken
                }
            }
            if(values!=null) samples.getOrPut(row.source){mutableListOf()}.addAll(values)
        }
    }
    val diary=diaryPrefs("parma_fit",Context.MODE_PRIVATE).all
    val guided=diaryPrefs("guided_session_v1",Context.MODE_PRIVATE).all
    SportFeed(sportEntries(now,zone,first,last,sessions,metrics,samples,diary,guided),zone,watches!=null)
}
