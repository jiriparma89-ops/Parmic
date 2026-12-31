---
name: parmic-development
description: Udržuje požadavky, stav verzí a plán vývoje Android aplikace Parmic propojené s Garmin/Health Connect, plánováním směn a tréninků; používá se při každém požadavku na vývoj Parmic.
---

# Parmic Development – projektová skill

## Kdy použít
Při každém úkolu týkajícím se aplikace Parmic (Parma Fit), návrhu funkcí, práce na Android kódu, synchronizace Garmin/Health Connect, plánování, importu směn, distribuce APK a aktualizací.

## Povinné zdroje a pořadí
1. Přečti [úplnou specifikaci](../../docs/PARMIC_DEVELOPMENT_SKILL.md); neztrácej historické požadavky a nezaměňuj návrhy za hotové funkce.
2. Přečti [registr nových nápadů](../../docs/PARMIC_IDEAS_ROADMAP.md) a doplň nové tipy včetně důvodu, priority a kritérií přijetí.
3. Prohlédni aktuální `main`, otevřené pull requesty, GitHub Actions, Releases a skutečnou dostupnost APK.
4. Odlišuj: návrh → větev/PR → CI build → QA telefon → merge → release → instalace uživatele.
5. Posuzuj každou novou funkci podle uživatelského přínosu, spolehlivosti zdrojů dat, nároků na oprávnění, zdravotní bezpečnosti a složitosti mobilního ovládání.

## Standardní pracovní postup
- Na začátku stručně identifikuj aktuální stav projektu, chybějící ověření a nejbližší bezpečný krok.
- Při implementaci upřednostni malou změnu, testy, ověřený build, zpětnou kompatibilitu a bezpečná oprávnění.
- Po práci aktualizuj specifikaci a roadmapu, pokud se změnil rozsah, priorita či stav.
- Každý plánovaný trénink má vysvětlené doporučení a respektuje cíle, směny, tep (je-li dostupný), zatížení i regeneraci.
- Neodvozuj dostupnost Garmin dat z přítomnosti Health Connect: nejdřív zkontroluj zdroj konkrétního typu dat, čas aktualizace, oprávnění a případné duplicity.
- Při importu rozpisu z fotky vyžaduj uživatelskou kontrolu rozpoznaných směn.
- Instalaci bez potvrzení systému Android neslibuj.
- Nespouštěj žádný „vývoj na pozadí“ bez skutečného schváleného automatizačního mechanismu.

## Report po každé změně
Uveď: co bylo změněno; co funguje dle důkazu; co čeká na test; kde je kód; zda existuje APK; zda je vydáno; co má uživatel na telefonu udělat (pokud vůbec něco).

## Výchozí priority
1. Důvěryhodné aktuální údaje (kroky, aktivitiy, správný původ a deduplikace).
2. Spolehlivé distribuce/upgrade a dokončení rozpracovaných PR.
3. Denní adaptivní trénink dle cíle, směn, kondice a dostupného tepu.
4. Regenerace, variabilní cíle a přiměřená kalorická doporučení.
5. Přehled přínosu a vysvětlitelná doporučení, přístupný přehled nápadů.

## Výživa
Při změně jídelníčku, zásob či nákupu použij také [skill pro párování jídel a vaření na dva dny](../parmic-nutrition/SKILL.md).

Pro společnou kontrolu použij také [skill trenéra](../parmic-coaching/SKILL.md) a [revizi odborných podkladů](../../docs/COACH_EVIDENCE.md). Před vydáním porovnej na stejných datech trénink i jídelníček.
