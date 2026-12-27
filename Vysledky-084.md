# Ověření Preview 0.8.4 (33)

[PR #113](https://github.com/jiriparma89-ops/Parmic/pull/113) má shodný strom 77e3838 a e3d8bc4 na main. Prošlo [CI](https://github.com/jiriparma89-ops/Parmic/actions/runs/52135246957), [380 testů JVM](Testy-084.md) a [sestavení](https://github.com/jiriparma89-ops/Parmic/actions/runs/52135614671). [Sedm simulací](Rozbor-084.md) vzniklo spuštěním [Report84.java](Report84.java) proti třídám aplikace.

[Emulátor Android 14](https://github.com/jiriparma89-ops/Parmic/actions/runs/52135671352) prošel na čistém profilu i po adb install -r z 0.8.3. Zachovány zkušební údaje profilu, 61 vážení, jídla, trénink, směny a pět oprávnění Health Connect. [Týdenní vyhodnocení](upgrade-review-084.png) a [výhled](upgrade-cycle-084.png) používají modelové záznamy.

[Publikace](https://github.com/jiriparma89-ops/Parmic/actions/runs/52176615035) a [vydání](https://github.com/jiriparma89-ops/Parmic/releases/tag/preview-v0.8.4) pro cz.parma.fit.preview. Veřejný soubor má SHA-256 036dcbbc774945b8546fb29cd32371a7fb27f683602d48908f0807e1f2185350 a shodný certifikát s 0.8.3. Kód aktualizátoru nad veřejným seznamem vybral 33 pro 32 a odmítl 33 pro 33. Stabilní vydání beze změny.

Zbývá instalace přes aplikaci na telefonu, reálné hodinky a dlouhodobá zkušenost. Po sedmi uzavřených dnech redukčního programu zkontrolujte při otevření aplikace Dnes → Týdenní rozbor. Záznamy vysvětlují možné souvislosti, příčinu změny váhy nelze určit s jistotou.

