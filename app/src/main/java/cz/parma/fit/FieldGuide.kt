package cz.parma.fit

import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal fun fieldGuide(now: LocalTime, events: List<Pair<String,String>>, nextFood: String,
    shift: String, load: String, plan: String, hard: Boolean, agenda:String=""): List<String> {
    val clock = DateTimeFormatter.ofPattern("HH:mm")
    val upcoming = events.mapNotNull { (at,name) ->
        val time=runCatching { LocalTime.parse(at.take(5),clock) }.getOrNull() ?: return@mapNotNull null
        if(time<now.withSecond(0).withNano(0)) null else Triple(time,at,name)
    }.sortedBy { it.first }
    val meal=upcoming.firstOrNull { (_,_,name) -> MealSlot.entries.any { it.label==name } }
    val dinner=upcoming.firstOrNull { it.third==MealSlot.DINNER.label }
    val evening=upcoming.filter { it.first.hour>=17 && it.third in listOf("Trénink","Odpočinek","Spánek","Noční směna") }
    val rest=when {
        hard -> "Po náročné práci si odpočiň."
        shift in setOf("N","N2") -> "Před noční šetři síly."
        else -> plan
    }
    val mealLine=meal?.let { (_,at,name) ->
        val hint=agenda.lineSequence().firstOrNull { it.startsWith("$name • $at • ") }
            ?.removePrefix("$name • $at • ")
        "$at  •  $name" + hint?.let { "\n$it" }.orEmpty()
    } ?: if (upcoming.isEmpty() && events.any { (_,n)->MealSlot.entries.any{it.label==n} })
        "Další čas jídla není určený" else nextFood
    return listOf(
        mealLine,
        load,
        (listOfNotNull(dinner?.takeIf { it!=meal })+evening).sortedBy { it.first }
            .joinToString("\n") { "${it.second}  •  ${it.third}" }.ifBlank { rest }
    )
}

internal fun missingReading(available:Boolean, permission:Boolean?, lastRead:String?, latest:String?, failed:Boolean):String {
    val reason=when {
        !available -> "Health Connect není dostupný. Zkontroluj instalaci a aktualizace v nastavení Androidu."
        permission==false -> "Čtení není povoleno. Otevři Oprávnění a povol přístup."
        permission==null -> "Oprávnění se nepodařilo ověřit. Otevři Health Connect a zkus to znovu."
        failed -> "Oprávnění uděleno. Čtení selhalo nebo vypršel čas. Zkus načíst znovu."
        latest==null -> "Oprávnění uděleno. Za posledních sedm dní není dostupný dokončený záznam."
        else -> "Oprávnění uděleno. Záznam existuje, ale karta nemá použitelnou dnešní hodnotu."
    }
    return listOfNotNull(reason,
        lastRead?.let { "Poslední úspěšná kontrola v Parmicu • $it" },
        latest?.let { "Konec posledního nalezeného záznamu • $it" },
        "Přesný čas synchronizace hodinek není dostupný.",
        if(permission==true) "Synchronizuj hodinky v Garmin Connect, zkontroluj sdílení do Health Connect a klepni na Obnovit." else null
    ).joinToString("\n\n")
}
