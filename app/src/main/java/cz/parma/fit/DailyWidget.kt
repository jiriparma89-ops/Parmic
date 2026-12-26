package cz.parma.fit

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.Instant
import java.time.ZoneId
import org.json.JSONObject

class DailyWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }

    override fun onDisabled(context: Context) {
        // Only the disposable widget cache. Never touch the diary or shift preferences.
        stepReads.begin()
        cache(context).edit().clear().apply()
    }

    companion object {
        internal val stepReads = StepReadOrder()
        const val OPEN_COACH = "cz.parma.fit.widget.OPEN_COACH"
        const val OPEN_TODAY = "cz.parma.fit.widget.OPEN_TODAY"
        private fun cache(context: Context) =
            context.getSharedPreferences("daily_widget", Context.MODE_PRIVATE)

        private fun ids(context: Context) = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, DailyWidget::class.java))

        fun enabled(context: Context) = cache(context).getBoolean("enabled", false)

        // A widget can be read by bystanders. Existing consent for steps is insufficient.
        fun loadConsent(context: Context, ink: Int) = android.widget.CheckBox(context).apply {
            text = "Přidat do widgetu zátěž podle kroků a náročného dne"
            setTextColor(ink)
            isChecked = cache(context).getBoolean("load",false)
            setOnClickListener {
                if (!enabled(context)) {
                    isChecked = false
                    android.widget.Toast.makeText(context,"Nejdřív povol widget s kroky.",android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    cache(context).edit().putBoolean("load",isChecked).apply()
                    refresh(context)
                }
            }
        }

        fun setEnabled(context: Context, enabled: Boolean) {
            stepReads.begin()
            cache(context).edit().clear().putBoolean("enabled", enabled).apply()
            refresh(context)
        }

        fun record(context: Context, total: Long?, readAt: Instant, zone: ZoneId) {
            if (!enabled(context) || ids(context).isEmpty()) return
            val prefs = cache(context)
            val previous = WidgetSteps(prefs.getLong("steps", -1L).takeIf { it >= 0 },
                Instant.ofEpochMilli(prefs.getLong("stamp", 0L)), prefs.getString("zone", null).orEmpty())
            val latest = previous.refreshedBy(WidgetSteps(total, readAt, zone.id), Instant.now())
            if (latest == previous) return
            prefs.edit().putLong("steps", latest.total ?: -1L)
                .putLong("stamp", latest.readAt.toEpochMilli()).putString("zone", latest.zone).apply()
            refresh(context)
        }

        fun hideSteps(context: Context) {
            if (!enabled(context)) return
            cache(context).edit().remove("steps").remove("stamp").remove("zone").apply()
            refresh(context)
        }

        fun refresh(context: Context) {
            val widgetIds = ids(context)
            if (widgetIds.isEmpty()) return
            val prefs = cache(context)
            val summary = if (!enabled(context)) {
                WidgetSummary("Parmic", "Otevřít přehled", "V aplikaci povol zobrazení na ploše.", "")
            } else {
                val now = Instant.now()
                val zone = ZoneId.systemDefault()
                val code = runCatching {
                    val raw = context.diaryPrefs("parma_fit", Context.MODE_PRIVATE)
                        .getString("shifts", "{}") ?: "{}"
                    JSONObject(raw).optString(now.atZone(zone).toLocalDate().toString())
                }.getOrNull()
                val showLoad = prefs.getBoolean("load",false)
                val heavy = showLoad && context.diaryPrefs("parma_fit",Context.MODE_PRIVATE)
                    .all["heavy."+now.atZone(zone).toLocalDate()] == true
                widgetSummary(now, zone, code, prefs.getLong("steps", -1L),
                    Instant.ofEpochMilli(prefs.getLong("stamp", 0L)), prefs.getString("zone", null), showLoad, heavy)
            }
            val open = Intent(context, MainActivity::class.java).apply {
                action = OPEN_TODAY
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val views = RemoteViews(context.packageName, R.layout.daily_widget).apply {
                setTextViewText(R.id.widget_date, if (enabled(context)) summary.date.substringAfter(" • ").substringBeforeLast(" ") + "    ▶  Trénink" else summary.date)
                if (enabled(context)) {
                    setContentDescription(R.id.widget_date,"Otevřít dnešní trénink")
                    setOnClickPendingIntent(R.id.widget_date, PendingIntent.getActivity(context, 1,
                        Intent(open).setAction(OPEN_COACH), PendingIntent.FLAG_IMMUTABLE))
                } else {
                    setContentDescription(R.id.widget_date,summary.date)
                    setOnClickPendingIntent(R.id.widget_date,null)
                }
                setTextViewText(R.id.widget_steps, summary.steps)
                setTextViewText(R.id.widget_time, summary.time)
                setTextViewText(R.id.widget_shift, summary.shift)
                setViewVisibility(R.id.widget_load, if (summary.load.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE)
                setTextViewText(R.id.widget_load,summary.load)
                setContentDescription(R.id.widget_panel, listOf(summary.date,summary.steps,summary.time,
                    summary.shift,summary.load,"Otevřít dnešní přehled").joinToString(". "))
                setOnClickPendingIntent(R.id.widget_panel,
                    PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            }
            AppWidgetManager.getInstance(context).updateAppWidget(widgetIds, views)
        }
    }
}
