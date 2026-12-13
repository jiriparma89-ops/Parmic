# Parma Fit

Android kalorický deník s ukládáním jídel a fotografií v telefonu. Čte kroky, spánek, aktivní kalorie a tréninky z Health Connect s povolením uživatele.

## Instalace APK

GitHub Actions → Build Parma Fit APK → nejnovější úspěšný běh → Artifacts → ParmaFit-APK. Stáhne se ZIP obsahující instalační soubor app-debug.apk.

Jde o první zkušební verzi, zatím bez automatické analýzy fotografií nebo automatické aktualizace na pozadí. Příjem kalorií zadává uživatel.


## Stav aktualizací (13. 12. 2026)
Aplikace má prototyp kontroly GitHub Releases (při otevření a tlačítkem). Neprovádí sama stažení ani tichou instalaci APK; pouze otevře stránku vydání. GitHub Releases zatím nejsou zveřejněné. CI sestavuje **debug** APK; klíč z každého runneru nemusí být stejný, takže bez stabilního release podpisu nelze slíbit bezproblémové aktualizace přes již instalovanou aplikaci. Dříve než uživateli doporučíme upgrade, je nutné otestovat kompatibilitu podpisu, cestu migrace lokálních dat a skutečnou dostupnost nového APK.

Vývojové požadavky: [skill](skills/parmic-development/SKILL.md), [inventář](docs/PARMIC_DEVELOPMENT_SKILL.md), [roadmapa](docs/PARMIC_IDEAS_ROADMAP.md).
