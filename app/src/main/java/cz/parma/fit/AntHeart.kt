package cz.parma.fit

import android.app.Activity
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

    fun close(reason: String = "Živý tep nepřipojen") {
        generation++
        pulse.clear()
        status = reason
        val old = handle
        handle = null
        runCatching { old?.close() }
    }

    fun offer(activity: Activity, running: () -> Boolean) {
        if (connected) return close()
        AlertDialog.Builder(activity).setTitle("Tep přes ANT+")
            .setMessage("Původní Venu Sq vysílá tep přes ANT+. Samotné spárování Bluetooth nestačí. Zapni na hodinkách vysílání tepu a vyber svůj snímač.\n\nTelefon potřebuje přijímač ANT+ a služby ANT Radio Service a ANT+ Plugins Service. Bez nich můžeš dál cvičit podle pocitu. Po pauze připoj snímač znovu.")
            .setPositiveButton("Vyhledat") { _,_ -> if (running()) connect(activity) }
            .setNegativeButton("Zavřít",null).show()
    }

    private fun connect(activity: Activity) {
        close("Hledám ANT+ • bez měření")
        val id = generation
        val app = activity.applicationContext
        try {
            for (pkg in listOf("com.dsi.ant.plugins.antplus","com.dsi.ant.service.socket")) {
                if (!app.packageManager.getApplicationInfo(pkg,0).enabled)
                    return close("Služba ANT+ je vypnutá • bez měření")
            }
            handle = AntPlusHeartRatePcc.requestAccess(activity,app,true,-1,{ sensor,result,_ ->
                main.post {
                    if (generation != id) return@post
                    if (sensor == null || result != RequestAccessResult.SUCCESS) {
                        close(when(result) {
                            RequestAccessResult.ADAPTER_NOT_DETECTED -> "Přijímač ANT+ nenalezen"
                            RequestAccessResult.USER_CANCELLED -> "Připojení zrušeno"
                            else -> "ANT+ není dostupné • bez měření"
                        })
                        return@post
                    }
                    status = "ANT+ • čekám na aktuální tep"
                    runCatching {
                        sensor.subscribeHeartRateDataEvent { _, flags, bpm, beat, _, state ->
                            val received = SystemClock.elapsedRealtime()
                            main.post {
                                if (generation == id) {
                                    pulse.accept(bpm,beat,received,state == AntPlusHeartRatePcc.DataState.LIVE_DATA,
                                        flags == null || EventFlag.WAS_BUFFERED in flags)
                                    status = "ANT+ • chybí čerstvý signál"
                                }
                            }
                        }
                    }.onFailure { close("ANT+ • měření se nezdařilo") }
                }
            },{ state ->
                main.post {
                    if (generation == id && state != DeviceState.TRACKING) {
                        pulse.clear()
                        if (state == DeviceState.DEAD || state == DeviceState.CLOSED)
                            close("ANT+ • spojení ukončeno")
                        else status = "ANT+ • bez živého signálu"
                    }
                }
            })
            if (handle == null) close("ANT+ • nelze zahájit hledání")
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
            close("Chybí služba ANT+ • bez živého tepu")
        } catch (_: Exception) {
            close("ANT+ nedostupné • trénink pokračuje")
        }
    }
}
