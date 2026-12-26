package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.lifecycleScope
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private suspend fun <T> readMetric(block: suspend () -> T): T? = try {
    withTimeoutOrNull(6000L) { block() }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    currentCoroutineContext().ensureActive()
    null
}

internal fun ComponentActivity.showProgressReport() {
    val dialog = AlertDialog.Builder(this).setTitle("Osobní pokrok • 7, 28 a 90 dní")
        .setMessage("Načítám deník a Health Connect…")
        .setPositiveButton("Zavřít", null).show()
    val job = lifecycleScope.launch {
        val text = withContext(Dispatchers.IO) {
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            val today = now.atZone(zone).toLocalDate()
            suspend fun <T> days(load: suspend (TimeRangeFilter) -> T): T? {
                for (n in listOf(91L,29L,8L)) {
                    val first = today.minusDays(n).atStartOfDay(zone).toInstant()
                    readMetric { load(TimeRangeFilter.between(first,now)) }?.let { return it }
                }
                return null
            }
            val client = readMetric { HealthConnectClient.getOrCreate(applicationContext) }
            val granted = readMetric { client?.permissionController?.getGrantedPermissions() }.orEmpty()
            val sessions = async {
                if (client == null || HealthPermission.getReadPermission(ExerciseSessionRecord::class) !in granted) null
                else days { range ->
                    healthPages { token ->
                        val page = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range, pageToken = token))
                        currentCoroutineContext().ensureActive()
                        page.records.map {
                            WorkoutSession(it.startTime, it.endTime, it.exerciseType, it.metadata.dataOrigin.packageName)
                        } to page.pageToken
                    }
                }
            }
            val sleep = async {
                if (client == null || HealthPermission.getReadPermission(SleepSessionRecord::class) !in granted) null
                else days { range ->
                    healthPages { token ->
                        val page = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range, pageToken = token))
                        currentCoroutineContext().ensureActive()
                        page.records.map { it.asSleepEntry() } to page.pageToken
                    }
                }
            }
            val settings = getSharedPreferences("parma_fit", Context.MODE_PRIVATE).all
            val weights = getSharedPreferences("parmic_manual_weight_kg", Context.MODE_PRIVATE).all
            val guided = getSharedPreferences("guided_session_v1", Context.MODE_PRIVATE).all
            val aggregates = if (client == null) PersonalHistory() else readPersonalMetrics(client,today,zone,granted)
            val history = personalHistory(now,zone,sessions.await(),sleep.await(),aggregates)
            personalReport(today,history,settings,weightHistory(weights,today),guided) + "\n" +
                progressReport(now, zone, sessions.await(), sleep.await(), settings, weights)
        }
        if (dialog.isShowing && !isFinishing && !isDestroyed) dialog.setMessage(text)
    }
    dialog.setOnDismissListener { job.cancel() }
}
