package cz.parma.fit

// The two budgets include transitions and recovery. No extra time outside the timer.
internal fun mixedSteps(
    mode: CoachMode, cardio: Int, strength: Int, variant: Int, easy: Boolean
): List<GuidedStep> = buildList {
    require(mode == CoachMode.WALK || mode == CoachMode.BIKE)
    require(cardio in 8..48 && (strength in 4..12 || cardio == 40 && strength in 14..20) && strength % 2 == 0 && variant in 0..1)
    val bike = mode == CoachMode.BIKE
    val warm = if (cardio >= 15) 5 else 3
    val slow = if (cardio >= 12) 3 else 2
    val pace = if (easy) "Velmi lehce" else "Lehce až mírně"
    add(GuidedStep("1 · Zahřátí", warm * 60,
        (if (bike) "Šlapej zvolna vsedě s minimálním odporem." else "Jdi pomalu po rovině bez sklonu.") +
            " Při bolesti kolene skonči.",cardio=CardioPhase.WARM))
    add(GuidedStep("2 · Kardio", (cardio - warm - slow) * 60,
        "$pace ${mode.movement}. Mluv v celých větách." +
            if (strength != 20) "" else if (bike) " Zkus 60–70 otáček za minutu, podle pocitu zpomal."
            else " Zkus 3–4 km/h, sklon 0 %. Podle pocitu zpomal.",cardio=CardioPhase.STEADY))
    add(GuidedStep("3 · Zpomalení", slow * 60,
        if (bike) "Sniž odpor na minimum a postupně zastav šlapání."
        else "Zpomal chůzi a zastav pás před sestoupením.",cardio=CardioPhase.COOL))
    add(GuidedStep("4 · Přechod ke kalistenice", 60,
        "Sedni si na pevnou židli. Nohy nech volně opřené, bez tlaku do kolen. Podle potřeby čas pozastav."))

    val reps = if (easy) 4 else 6
    val moves = if (variant == 0) listOf(
        "Lopatky" to "Vsedě ${reps}× stáhni lokty dozadu, přibliž lopatky a povol.",
        "Prsa" to "Vsedě ${reps}× lehce tlač dlaně proti sobě před hrudníkem na 3 s a povol."
    ) else listOf(
        "Ramena" to "Vsedě ${reps}× pomalu upaž nejvýš do výše ramen a spusť paže.",
        "Záda" to "Vsedě ${reps}× lehce zatlač lokty do opěradla na 3 s a povol."
    )
    val sets = (strength - 2) / 2
    repeat(sets) { index ->
        for ((name, instruction) in moves) {
            add(GuidedStep("5 · $name • série ${index + 1}/$sets", 30, instruction))
            add(GuidedStep("Pauza", 30, "Uvolni paže a volně dýchej."))
        }
    }
    add(GuidedStep("6 · Zklidnění", 60, "Vsedě uvolni ramena, nech ruce na stehnech a klidně dýchej."))
}
