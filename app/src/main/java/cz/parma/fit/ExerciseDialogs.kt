package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.widget.*

internal fun Context.coachSettings(prefs: SharedPreferences, active: Boolean, changed: () -> Unit) {
    val keys = listOf("voice","tones","buzz","standing","lying","tabata","mutePulse")
    val labels = arrayOf("Český hlas v zařízení","Zvukové signály","Vibrace",
        "Zvládnu cvičit vestoje s oporou","Zvládnu bezpečně přejít do lehu i vstát",
        "Povolit rytmus Tabata 8 × 20/10 s při dobré kondici",
        "Ztišit upozornění na tep a ztrátu signálu")
    val selected = BooleanArray(keys.size) { i ->
        if (i < 3) prefs.getBoolean(keys[i],i < 2) else prefs.getString(keys[i],null) == "true"
    }
    AlertDialog.Builder(this).setTitle("Pokyny a povolené polohy")
        .setMultiChoiceItems(labels,selected) { _, i, on -> selected[i] = on }
        .setPositiveButton("Uložit") { _,_ ->
            prefs.edit().apply {
                keys.forEachIndexed { i,k ->
                    if (i < 3) putBoolean(k, selected[i]) else putString(k,selected[i].toString())
                }
            }.apply()
            if (active) TrainingService.sync(this)
            changed()
        }.setNegativeButton("Zrušit",null).setNeutralButton("Vysvětlení") { _,_ ->
            AlertDialog.Builder(this).setTitle("Bezpečné nastavení")
                .setMessage("Povol jen polohy schválené pro své koleno. Výchozí kalistenika je vsedě. Změny poloh a intervalů platí od dalšího plánu. Rytmus Tabata mění časování, necvič na maximum. Při bolesti zastav.\n\n" +
                    prefs.getString("voiceStatus","Pro hlas je potřeba český hlas stažený v nastavení Androidu."))
                .setPositiveButton("Zpět") { _,_ -> coachSettings(prefs,active,changed) }.show()
        }.show()
}

internal fun Context.moveLibrary(prefs: SharedPreferences, only: Set<String>? = null, changed: () -> Unit) {
    val list = moves.filter { only == null || it.id in only }.sortedBy { it.muscle }
    val ratings = listOf("EASY","RIGHT","HARD","PAIN")
    val labels = arrayOf("Lehké","Akorát","Příliš těžké • vynechat","Bolest • vynechat","Zrušit hodnocení")
    val rows = list.map { move ->
        val i = ratings.indexOf(prefs.getString("rating.${move.id}",null))
        "${move.name} • ${move.position}\n${move.muscle} · ${move.difficulty}" +
            (labels.getOrNull(i)?.let { " · $it" } ?: "")
    }
    AlertDialog.Builder(this).setTitle(if (only == null) "Knihovna • ${rows.size} cviků" else "Hodnocení cviků")
        .setItems(rows.toTypedArray()) { _,i ->
            val m = list[i]
            val density=resources.displayMetrics.density
            val dark=resources.configuration.uiMode and 48 == 32
            val panel=LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL
                val padding=(density*18).toInt()
                setPadding(padding,0,padding,padding)
            }
            panel.addView(LinearLayout(this).apply {
                addView(Athlete(context,dark).apply { active=muscleMap(m.id); contentDescription=m.muscle },
                    LinearLayout.LayoutParams(0,-1,1f))
                addView(MoveGuide(context).apply { showMove(m.id) },LinearLayout.LayoutParams(0,-1,2f))
            },LinearLayout.LayoutParams(-1,(density*174).toInt()))
            panel.addView(TextView(this).apply {
                textSize=16f
                text="\nZaměření • ${m.muscle}\n"+("${m.position} • ${m.muscle} • ${m.difficulty}\nKoleno • ${m.knee}\n" +
                    (if (!m.safe) "Pouze pro informaci, do plánu se nezařadí.\n" else "") +
                    "\n${m.how}\n\nLehčí varianta\n${m.easier}\n\nPři bolesti přestaň. Externí video může ukazovat náročnější variantu. Dodrž polohu podle Parmicu, bez činek a gumy.")
            })
            AlertDialog.Builder(this).setTitle(m.name)
                .setView(ScrollView(this).apply { addView(panel) })
                .setPositiveButton("Hodnotit") { _,_ ->
                    AlertDialog.Builder(this).setTitle(m.name).setItems(labels) { _,n ->
                        prefs.edit().putString("rating.${m.id}",ratings.getOrNull(n)).apply()
                        changed()
                        moveLibrary(prefs,only,changed)
                    }.show()
                }.setNeutralButton("Video") { _,_ ->
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.video))) }
                        .onFailure { Toast.makeText(this,"Video nelze otevřít.",Toast.LENGTH_SHORT).show() }
                }.setNegativeButton("Zpět") { _,_ -> moveLibrary(prefs,only,changed) }.show()
        }.setNegativeButton("Zavřít",null).show()
}
