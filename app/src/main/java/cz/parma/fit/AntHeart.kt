package cz.parma.fit

import android.app.Activity
import android.content.Context
import com.dsi.ant.plugins.antplus.pccbase.AntPluginPcc
import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.dsi.ant.plugins.antplus.pcc.AntPlusHeartRatePcc
import com.dsi.ant.plugins.antplus.pcc.defines.DeviceState
import com.dsi.ant.plugins.antplus.pcc.defines.EventFlag
import com.dsi.ant.plugins.antplus.pcc.defines.RequestAccessResult
import com.dsi.ant.plugins.antplus.pccbase.PccReleaseHandle

// Only explicit connections for a running workout. Ignore late callbacks after
// release, including a previous device's last value or a delayed search result.
internal object AntHeart {
    val pulse = LivePulse()
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private var handle: PccReleaseHandle<AntPlusHeartRatePcc>? = null
    val connected get() = handle != null
    var status = "Živý tep nepřipojen"
        private set

    private val recovery = AntRecovery()
    val connectedOrRetrying get() = connected || retrying
    private var retrying = false

    fun check(context: Context): String {
        fun enabled(pkg: String) = runCatching { context.packageManager.getApplicationInfo(pkg,0).enabled }.getOrDefault(false)
        return antCheck(enabled("com.dsi.ant.service.socket"),enabled("com.dsi.ant.plugins.antplus"),
            pulse.sample(SystemClock.elapsedRealtime()) != null,status)
    }

    fun tick(context: Context, now: Long) {
        val number = recovery.next(now) ?: return
        if (number < 0) close("ANT+ • signál nenalezen, zkus připojit znovu")
        else connect(context,null,number)
    }

    fun close(reason: String = "Živý tep nepřipojen") {
        recovery.reset()
        retrying = false
        release(reason)
    }

    private fun release(reason: String) {
        generation++
        pulse.clear()
        status = reason
        val old = handle
        handle = null
        runCatching { old?.close() }
    }

    fun offer(activity: Activity, running: () -> Boolean) {
        if (connectedOrRetrying) return close()
        AlertDialog.Builder(activity).setTitle("Tep přes ANT+")
            .setMessage("Původní Venu Sq vysílá tep přes ANT+. Samotné spárování Bluetooth nestačí. Zapni na hodinkách vysílání tepu a vyber svůj snímač.\n\nTelefon potřebuje přijímač ANT+ a služby ANT Radio Service a ANT+ Plugins Service. Bez nich můžeš dál cvičit podle pocitu. Po pauze připoj snímač znovu.")
            .setPositiveButton("Vyhledat") { _,_ -> if (running()) connect(activity,activity,null) }
            .setNegativeButton("Zavřít",null).show()
    }

    private fun connect(context: Context, activity: Activity?, number: Int?) {
        retrying = number != null
        release(if (retrying) "Obnovuji ANT+ • stejný snímač" else "Hledám ANT+ • bez měření")
        val id = generation
        val app = context.applicationContext
        try {
            for (pkg in listOf("com.dsi.ant.plugins.antplus","com.dsi.ant.service.socket")) {
                if (!app.packageManager.getApplicationInfo(pkg,0).enabled)
                    return close("Služba ANT+ je vypnutá • bez měření")
            }
            val resultReceiver = AntPluginPcc.IPluginAccessResultReceiver<AntPlusHeartRatePcc> { sensor,result,_ ->
                main.post {
                    if (generation != id) return@post
                    if (sensor == null || result != RequestAccessResult.SUCCESS) {
                        if (retrying && result == RequestAccessResult.SEARCH_TIMEOUT) {
                            release("ANT+ • čekám na další pokus")
                            return@post
                        }
                        close(when(result) {
                            RequestAccessResult.ADAPTER_NOT_DETECTED -> "Přijímač ANT+ nenalezen"
                            RequestAccessResult.USER_CANCELLED -> "Připojení zrušeno"
                            else -> "ANT+ není dostupné • bez měření"
                        })
                        return@post
                    }
                    if (!recovery.acquired(sensor.antDeviceNumber,SystemClock.elapsedRealtime())) {
                        close("ANT+ • nelze ověřit snímač")
                        return@post
                    }
                    retrying = false
                    status = "ANT+ • čekám na aktuální tep"
                    runCatching {
                        sensor.subscribeHeartRateDataEvent { _, flags, bpm, beat, _, state ->
                            val received = SystemClock.elapsedRealtime()
                            main.post {
                                if (generation == id) {
                                    pulse.accept(bpm,beat,received,state == AntPlusHeartRatePcc.DataState.LIVE_DATA,
                                        flags == null || EventFlag.WAS_BUFFERED in flags)
                                    pulse.sample(SystemClock.elapsedRealtime())?.let { recovery.measured(it.at) }
                                    status = "ANT+ • chybí čerstvý signál"
                                }
                            }
                        }
                    }.onFailure { close("ANT+ • měření se nezdařilo") }
                }
            }
            val states = AntPluginPcc.IDeviceStateChangeReceiver { state ->
                main.post {
                    if (generation == id && state != DeviceState.TRACKING) {
                        pulse.clear()
                        if (state == DeviceState.DEAD || state == DeviceState.CLOSED) {
                            recovery.lost(SystemClock.elapsedRealtime())
                            status = "ANT+ • čekám na obnovení"
                        }
                        else status = "ANT+ • bez živého signálu"
                    }
                }
            }
            handle = if (number != null) AntPlusHeartRatePcc.requestAccess(app,number,0,resultReceiver,states)
                else AntPlusHeartRatePcc.requestAccess(requireNotNull(activity),app,true,-1,resultReceiver,states)
            if (handle == null) close("ANT+ • nelze zahájit hledání")
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            close("Chybí služba ANT+ • bez živého tepu")
        } catch (_: Exception) {
            close("ANT+ nedostupné • trénink pokračuje")
        }
    }
}
