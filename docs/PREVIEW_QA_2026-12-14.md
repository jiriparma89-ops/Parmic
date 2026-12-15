# Ověření Parmic Preview dne 14. 12. 2026

## První etapa

V main na commitu 6ea696f jsou PR #24–28. [Sestavení main](https://github.com/jiriparma89-ops/Parmic/actions/runs/49356977616) prošlo. Místní společné sestavení včetně dvou testů z PR #29 prošlo s 34 testy. [Podepsané Preview 0.6.1 (7)](https://github.com/jiriparma89-ops/Parmic/actions/runs/49357444570) vzniklo z ecb67a4 na větvi cloud/signed. Workflow ověřilo balíček, verzi a shodný certifikát s 0.6.0. Jde o časově omezený artefakt Actions.

## Druhá etapa

| PR | Ověřit v aplikaci |
|---|---|
| #30 | Ranní, noční, den po noční, SD, D i V, ruční plán, odmítnutí doporučení a chybějící data |
| #31 | Oprava podle data, desetinná čárka a chybějící týden měření |
| #32 | Skutečný zdroj a fáze spánku, probuzení po půlnoci, souběh zdrojů a nedostupná historie |
| #33 | Skener a ruční vstup EAN, zrušení bez odeslání, nedostupná služba, kontrola gramáže a etikety |
| #34 | Změna večeře a porcí, nákupní seznam, nezměněné zásoby a rozepsané jídlo |
| #35 | Zapnutí widgetu, odebrání oprávnění, změna dne, pásma a vypnutí |

## Testovací postup před vydáním

Na zkušebním zařízení použít syntetická data. Zaznamenat verzi, oprávnění a obsah jednotlivých záznamů před aktualizací a po ní. Ověřit stejný balíček a certifikát a vyšší versionCode. Při neshodě podpisu skončit bez odinstalace a bez mazání dat. Otestovat rovněž zrušení a přerušení instalace. Při regresi zastavit vydávání, zachovat data a připravit opravu s vyšším versionCode.

Samostatně ověřit aktualizátor přes skutečný kanál Releases. Ruční instalace testovacího APK sama tento scénář nepokrývá. Výsledky z telefonu dosud chybí.
