package cz.parma.fit

import java.time.LocalDate

// Only an explicitly configured range for this sport is used. During recovery
// the upper bound remains a warning, the lower one is not a target to chase.
internal enum class CardioPhase(val reason:String, val work:Boolean=false) {
    WARM("Pozvolný začátek připraví klouby na pohyb."),
    STEADY("Rovnoměrná zátěž rozvíjí vytrvalost.",true),
    TEMPO("Krátký svižnější úsek rozvíjí kondici.",true),
    FLOAT("Zvolni, aby se dech před dalším úsekem uklidnil."),
    COOL("Postupně sniž zátěž před zastavením.")
}

internal fun GuidedPlan.heartGuide(step: GuidedStep):String {
    val part=step.cardio ?: return ""
    val zone=target ?: return "Bez osobního rozmezí • zvládej celé věty."
    return if(part.work && !easy) "Osobní rozmezí ${zone.first}–${zone.last} tep/min. Tep nedoháněj."
        else "Nejvýše ${zone.last} tep/min, klidně pod ${zone.first}."
}

internal fun GuidedPlan.lastStyle():String? = when {
    mix?.strength!=20 || activeRecovery -> null
    steps.any { it.cardio==CardioPhase.TEMPO } -> "interval"
    steps.any { it.cardio==CardioPhase.STEADY } -> "steady"
    else -> null
}

internal fun previousStyle(day:LocalDate,mode:CoachMode?,read:(String)->String?):String? =
    (1L..28L).firstNotNullOfOrNull { n ->
        val date=day.minusDays(n)
        if(read("completed.$date")=="${mode?.name}:60") read("cardioStyle.$date") else null
    }

internal const val WAVE_NOTE = "Vlna tempa • úseky 3, 4, 5 a 4 minuty. Po každém čtyři minuty volně. Mění se délka, rychlost nezvyšuj. "

internal fun hourCardio(mode:CoachMode,intervals:Boolean, technique:Boolean=false, wave:Boolean=false,tempoMinutes:Int=5):List<GuidedStep> = buildList {
    val bike=mode==CoachMode.BIKE
    val gentle=if(bike) "Vsedě s minimálním odporem, zkus 55–65 otáček za minutu."
        else "Po rovině 3–4 km/h nebo pomaleji."
    val steady=if(bike) "Vsedě s lehkým odporem, zkus 60–70 otáček za minutu."
        else "Chůze 3–4 km/h, sklon 0 %."
    add(GuidedStep("1 · Zahřátí",300,"Velmi lehce. $gentle Při bolesti kolene zastav.",cardio=CardioPhase.WARM))
    if(intervals) repeat(4) { i ->
        val pace=if(bike) "Vsedě 70–80 otáček za minutu s lehkým odporem."
            else "Chůze 4–5 km/h po rovině. Sklon nejvýš 1 % jen při bezpečně zvládnuté chůzi bez bolesti."
        val work=if(wave) listOf(3,4,5,4)[i]*60 else tempoMinutes.coerceIn(2,5)*60
        val title=if(wave) "Vlna tempa" else "Tempo"
        add(GuidedStep("$title • ${i+1}/4",work,"$pace Mluv v celých větách. Při bolesti zastav.",cardio=CardioPhase.TEMPO))
        add(GuidedStep("Volně • ${i+1}/4",if(wave) 240 else 480-work,"$gentle Uklidni dech.",cardio=CardioPhase.FLOAT))
    } else if (technique) repeat(4) { i ->
        val cue=if (bike) listOf("Povol ramena a stisk řídítek.","Šlapej plynule bez tlačení do pedálů.",
            "Drž pánev klidně na sedle.","Zkontroluj, zda dýcháš volně.")
        else listOf("Dívej se před sebe.","Kroky nech krátké a přirozené.",
            "Uvolni šíji a ramena.","Zkontroluj, zda dýcháš volně.")
        add(GuidedStep("Technika • ${i+1}/4",360,"$steady ${cue[i]} Při bolesti zastav.",cardio=CardioPhase.STEADY))
        add(GuidedStep("Volně • ${i+1}/4",120,"$gentle Zkontroluj koleno.",cardio=CardioPhase.FLOAT))
    } else {
        add(GuidedStep("Rozjezd",480,"Velmi lehce. $gentle Zkontroluj koleno.",cardio=CardioPhase.STEADY))
        add(GuidedStep("Vytrvalost",960,"$steady Jen pokud můžeš mluvit v celých větách.",cardio=CardioPhase.STEADY))
        add(GuidedStep("Uvolnění",480,"$gentle Uvolni ramena a zvolna zpomaluj.",cardio=CardioPhase.FLOAT))
    }
    add(GuidedStep("3 · Zpomalení",180,if(bike) "Sniž odpor na minimum a pomalu zastav šlapání."
        else "Sniž sklon na nulu a postupně zpomal až do zastavení pásu.",cardio=CardioPhase.COOL))
}

internal fun GuidedPlan.ceilingOnly(step:GuidedStep) =
    step.cardio!=null && (!step.cardio.work || easy)

internal fun GuidedPlan.spokenAdvice(step:GuidedStep):String {
    if(step.moveId!=null) return step.description.substringBefore(".") + "."
    if(step.cardio==null) return if(step.title.contains("Přechod")) "Bezpečně zastav stroj. Připrav se na cviky." else ""
    val action=when(step.cardio) {
        CardioPhase.WARM -> if(mode==CoachMode.BIKE) "Šlapej zvolna vsedě." else "Jdi pomalu po rovině."
        CardioPhase.TEMPO -> if(mode==CoachMode.BIKE) "Lehký odpor, 70 až 80 otáček za minutu." else "Chůze 4 až 5 kilometrů za hodinu, jen bez bolesti."
        CardioPhase.STEADY -> if(easy) "Velmi lehce, udrž tempo na rozhovor." else "Drž rovnoměrné tempo na rozhovor."
        CardioPhase.FLOAT -> if(mode==CoachMode.BIKE) "Zpomal a uber odpor." else "Zpomal a sniž sklon na nulu."
        CardioPhase.COOL -> "Postupně zpomal až do zastavení."
    }
    val limit=target?.let {
        if(ceilingOnly(step)) " Nejvýše ${it.last} tepů za minutu."
        else " Rozmezí ${it.first} až ${it.last} tepů. Tep nedoháněj."
    }.orEmpty()
    return action+limit
}
