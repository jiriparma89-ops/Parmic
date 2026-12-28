package cz.parma.fit

internal data class GuidedStep(val title: String, val seconds: Int, val description: String, val moveId: String? = null, val cardio:CardioPhase?=null)

internal data class GuidedPlan(val title: String, val steps: List<GuidedStep>, val note: String, val mode: CoachMode? = null, val mix: Mix? = null,
    val focus: Int? = null, val easy: Boolean = true, val target: IntRange? = null, val activeRecovery:Boolean = false) {
    val totalSeconds = steps.sumOf { it.seconds }
    val summary: String get() = listOf(title, instructions, note).filter { it.isNotBlank() }.joinToString("\n")

    val instructions: String get() = steps.joinToString("\n\n") {
        val duration = if (it.seconds % 60 == 0) "${it.seconds / 60} min" else "${it.seconds} s"
        "${it.title} · $duration\n${it.description}"+it.cardio?.let { part -> "\n${part.reason} ${heartGuide(it)}" }.orEmpty()
    }

    fun intervalIndex(elapsed: Int): Int {
        var end = 0
        for ((index,step) in steps.withIndex()) {
            end += step.seconds
            if (elapsed < end) return index
        }
        return steps.size
    }

    fun current(elapsed: Int): Pair<GuidedStep, Int>? {
        var end = 0
        for (step in steps) {
            end += step.seconds
            if (elapsed < end) return step to (end - elapsed)
        }
        return null
    }
}

internal fun guidedSteps(mode: CoachMode, minutes: Int, pace: String): List<GuidedStep> = buildList {
    require(mode != CoachMode.AUTO && minutes in listOf(2, 4, 6, 8))
    val warm = when (mode) {
        CoachMode.WALK -> "Jdi pomalu po rovině bez sklonu."
        CoachMode.BIKE -> "Šlapej zvolna vsedě s minimálním odporem."
        else -> "Vsedě bez zátěže pomalu kruž rameny a ohýbej lokty."
    }
    add(GuidedStep("1 · Zahřátí", 180, warm,cardio=if(mode==CoachMode.STRENGTH) null else CardioPhase.WARM))
    if (mode == CoachMode.STRENGTH) {
        val sets = minutes / 2
        repeat(sets) { index ->
            val series = "2 · Hlavní část • série ${index + 1}/$sets"
            add(GuidedStep(series, 30, "Vsedě 6× stáhni lopatky a povol. Cvič $pace."))
            add(GuidedStep("Pauza", 30, "Uvolni ramena."))
            add(GuidedStep("2 · Paže • série ${index + 1}/$sets", 30,
                "Vsedě 6× pokrč a natáhni lokty bez závaží."))
            add(GuidedStep("Pauza", 30, "Odpočívej vsedě."))
        }
    } else {
        add(GuidedStep("2 · Hlavní část", minutes * 60, "Cvič $pace ${mode.movement}. Udrž tempo na rozhovor.",cardio=CardioPhase.STEADY))
    }
    val cool = when (mode) {
        CoachMode.WALK -> "Postupně zpomal chůzi na pásu až do zastavení."
        CoachMode.BIKE -> "Při minimálním odporu zpomal šlapání až do zastavení."
        else -> "Uvolni ramena, nech paže volně a klidně dýchej."
    }
    add(GuidedStep("3 · Zklidnění", 180, cool,cardio=if(mode==CoachMode.STRENGTH) null else CardioPhase.COOL))
}
