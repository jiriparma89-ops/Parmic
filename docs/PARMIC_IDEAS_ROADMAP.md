# Parmic – inovace a vývojová roadmapa
Aktualizováno: 2026-12-13. **Nové koncepty jsou návrhy, nikoli implementované funkce.**
Primární specifikace: [PARMIC_DEVELOPMENT_SKILL.md](PARMIC_DEVELOPMENT_SKILL.md).
Pro realizaci vyžaduj vždy určení vhodného zdroje dat, souhlas a test v aplikaci.

## Uživatelem výslovně vyžádané – nesmí se ztratit
- [ ] Garmin Connect/Health Connect: aktuální kroky a aktivity, včetně vysvětlení rozdílů Garmin vs Parmic.
- [ ] Hodinový graf kroků a denní/týdenní/měsíční přehledy.
- [ ] Tmavá jednoduchá grafika podobná Garmin, okamžité zobrazení bez stahování siluety.
- [ ] Variabilní uživatelské cíle (ne jen -10 kg), změny kalorického a tréninkového cíle.
- [ ] Trénink kolo/rotoped/pás s doporučením pro KAŽDÝ naplánovaný trénink a využitím tepových dat.
- [ ] Párování skutečně zaznamenaných aktivit z Garminu k plánu.
- [ ] Import rozpisu směn z fotek do kalendáře, úpravy po OCR, plán dle směn a regenerace.
- [ ] Jednoduché aktualizace a žádný nutný počítač.
- [ ] Přehled vývoje a nových nápadů uvnitř aplikace.
Zaškrtnutí zde znamená OVĚŘENO PRO UŽIVATELE, nikoli pouze CI build.

## Návrhy nových vývojových funkcí (čekají na produktové schválení)
| ID | Novinka | Přínos | Priorita | Podmínka / kritérium úspěchu |
|---|---|---|---|---|
| N01 | Ranní karta „Co dnes dělat?“ | Jediným pohledem: doporučený trénink, čas, tep a důvod | P1 | Zohlední směnu, poslední aktivitu, dostupná data; ukáže proč |
| N02 | Skóre připravenosti s důvěryhodností | Doporučí trénink vs regeneraci a přizná chybějící data | P1 | Zatížení, spánek a tep jen tam, kde existují; žádná smyšlená přesnost |
| N03 | Inteligentní přesun tréninku při změně směny | Minimalizuje ruční přepis rozvrhu | P1 | Před změnou nabídne náhled; zachová historii |
| N04 | Centrum synchronizace / původu dat | Diagnostika Garmin vs Health Connect, zpoždění a duplicit | P0 | Zobrazuje poslední aktualizaci a zdroj každé klíčové metriky |
| N05 | Tréninkové zóny podle dostupných parametrů | Efektivnější rotoped/kolo/pás, ne jen odhad dle věku | P1 | Nastavení a kalibrace zón; bezpečný fallback, žádné zdravotní tvrzení |
| N06 | Záznam plán vs skutečnost | Dává aplikaci zpětnou vazbu | P1 | Přiřazení záznamu Garmin k plánu bez dvojího započítání |
| N07 | Týdenní souhrn: cíl, trend, bariéry | Srozumitelné pokroky i při nočních směnách | P2 | Srovnání týdnů bez nátlaku na nerealistické cíle |
| N08 | Offline režim a fronta synchronizace | Aplikace čitelná i bez signálu | P2 | Zobrazí poslední platná data a jejich stáří |
| N09 | Kontextová zpětná vazba „jak náročné to bylo“ | Adaptace i při nedostupných tepech | P2 | RPE 1–10 po aktivitě, dobrovolné, do pár klepnutí |
| N10 | Rozpoznání a kontrola směn s mírou jistoty OCR | Méně chybných nočních a volna | P1 | Označit nejisté položky a přechody přes půlnoc |
| N11 | Bezpečný režim nízké zátěže | Alternativy při bolesti/únavě | P1 | Uživatel nastaví omezení; vždy nabídne méně zatěžující variantu |
| N12 | Přehled verzí a „Co je nového“ v aplikaci | Jasná orientace bez GitHubu | P1 | Ověřit skutečnou dostupnost podepsaného APK, ne jen novější commit |
| N13 | Vlastní schránka nápadů s prioritou | Nápady se neztrácejí | P2 | V aplikaci přidat, označit, filtrovat podle stavu |
| N14 | Soukromí a export dat | Přenositelnost a důvěra | P2 | Možnost exportu plánu/historie a přehled datových oprávnění |
| N15 | Volitelná připomenutí podle směn | Připomenutí vhodné aktivity, bez rušení po noční | P3 | Uživatel řídí notifikace a tichá období |
| N16 | Upozornění na neúplná data | Zabraňuje falešným závěrům o výdeji/kaloriích | P0 | Při chybějících datových typech neschová chybu za nulu |

## Doporučené pořadí realizace
1. Sloučit a otestovat PR #6 → #7 → #8, ověřit aktualizační kanál a data v telefonu.
2. N04 + N16: centrum synchronizace, původ dat a jejich stáří.
3. N01 + N03 + N05 + N06: denní doporučení propojené se směnami a realitou Garminu.
4. N02 + N09 + N11: bezpečnější personalizace a zpětná vazba.
5. N07 + N08 + N12–N15: historie, spolehlivost, produktové pohodlí.

## Registr rozhodnutí
- 2026-12-13: N01–N16 navrhl asistent jako možnosti; uživatel zatím nevybral jednotlivé novinky.
- Otevřené PR #6-8 byly úspěšně sestaveny, ale při poslední kontrole nebyly sloučené.
- Neoznačovat žádnou z novinek jako implementovanou bez důkazu.


## Dřívější požadavky obnovené z GitHub Issues
Při další práci kontrolovat i issue #2, #3, #4, #5 (jde o původní specifikace, nikoli nově navržené funkce).
- [ ] #2 Potravinová databáze + EAN + lokální recepty/oblíbené + foto jídla a kontrolované AI odhady.
- [ ] #3 AI receptář: ingredience z fotky/textu, porce, alergeny, makra, návrhy podle kalorického cíle.
- [ ] #4 Jídelníček 1–7 dní ze zásob, nákupní seznam, kalorický zůstatek, expirace.
- [ ] #5 Variabilní osobní cíle, rozumný energetický plán, tréninky a směny, režim po noční.
**Zásada:** všechny tyto body patří do inventáře stejně jako Garmin, tréninky a import směn.

## Stav hlavní větve po integraci (2026-12-13)
- PR #6 den/týden/měsíc: sloučeno do main.
- PR #7 plán tréninku a tep Health Connect: sloučeno do main.
- PR #8 OCR import směn a kontrolní kalendář: sloučeno do main.
- CI všech tří merge commitů: úspěšný build; stále čeká ověření instalace a funkčnosti na telefonu.
- GitHub Releases zatím bez vydání, automatický upgrade telefonu nezajištěn.
- Rozpracované větve už nejsou důvodem k opakovanému implementování těchto funkcí.

## Souběžné vývojové proudy
- A / aktualizace a release: správa podpisového klíče, postup pro zachování dat, releasový CI, in-app upozornění a stahování.
- B / synchronizace: Garmin/Health Connect, původ dat, duplicity, tep, spánek a čas poslední aktualizace.
- C / trénink a regenerace: doporučení pro každý trénink, porovnání s realitou, směnové úpravy.
- D / výživa a cíle: potraviny, EAN, recepty, jídelníček a adaptivní rozpočet.
- E / UX a QA: přehled pro uživatele, přehled verzí a nápadů, offline a použití bez PC.
U každého proudu udržuj samostatný issue, kontrolní testy a stav. Souběžná práce nesmí znamenat neuspořádané změny současně ve stejném souboru.


## Cílový termín – 31. prosince 2026 (odsouhlasený ambiciózní deadline)
Uživatelský cíl: do konce roku zpřístupnit co nejúplnější Parmic. Termín je vývojový závazek pro plánování, **nikoli příslib, že všechny pokročilé funkce budou hotové**. Vydání musí být bezpečné a otestované, případné odklady uvádět pravdivě.

### P0: Do 31. 12. je cílem funkční použitelná verze (ne pouze úspěšný CI build)
- [ ] Stabilní verze APK s prokazatelně zachovanými lokálními daty; vyřešený podpis, GitHub Release, kontrola verze a bezpečný uživatelský postup aktualizace.
- [ ] Základní dashboard ve stylu Garmin, hodinové kroky, denní/týdenní/měsíční přehledy a aktuální čas poslední synchronizace.
- [ ] Přesně ověřený Health Connect tok kroků a aktivit, včetně původu a řešení případných duplicit a opožděné synchronizace.
- [ ] Zobrazení/import směn z fotografie s náhledem a manuální opravou; noční směny přes půlnoc.
- [ ] Tréninkový deník a jednoduché doporučení pro každý plánovaný trénink podle zvoleného cíle, směny a dostupných tepových dat, se bezpečnou variantou bez tepu.
- [ ] Proměnný osobní cíl a základní energetický přehled (bez falešné přesnosti a automatického nadhodnocení výdeje).
- [ ] Základní telefonní QA: instalace/upgrade, oprávnění, galerie, synchronizace, zpětná kompatibilita a test s reálnými daty.

### P1: Rozšíření do 31. 12. pokud bude P0 stabilní
- [ ] Základní potravinová databáze + EAN skener.
- [ ] Jednoduché návrhy receptů ze zadaných surovin.
- [ ] První verze denního přehledu „Co dnes dělat?“ a plánování regenerace.
- [ ] Přehled vývoje/novinek v aplikaci.

### P2: Pokročilé funkce bez garance dokončení do termínu
- [ ] AI rozpoznávání jídel na fotografiích, přesný odhad porcí s potvrzením, integrace služby a souhlas s přenosem fotek.
- [ ] Kompletní jídelníčky 1–7 dní, zásoby a nákupní seznam.
- [ ] Pokročilá adaptivní inteligence, personalizované tepové zóny, podrobné skóre regenerace.
- [ ] Robustní režim offline, export/zálohování a komplexní dlouhodobá analytika.

### Denní kontrola pokroku při aktivní práci
1. Ověřit GitHub main, PR, Actions a Releases; zaznamenat blokéry a skutečné ověření v telefonu.
2. Držet oblast aktualizací jako kritickou cestu: bez distribuovatelného APK nejsou další funkce skutečně dostupné.
3. Neslibovat nepřetržité programování mimo aktivní běh; pravidelný týdenní souhrn poskytuje monitoring, nikoliv automatické vytváření kódu.
4. Při riziku zpoždění přednost stabilní použitelné aplikaci před polofunkčním balíkem všech nápadů.


## Priorita P1 – podrobný spánek z Garminu (issue #16, 2026-12-13)
- [ ] Získávat skutečně dostupné SleepSessionRecord přes Health Connect, včetně fází spánku, časy usnutí/probuzení a historie 7/30 dní.
- [ ] Časová osa fází, délka spánku, spánek přes půlnoc a po nočních směnách; nedostupná data označit jako nedostupná, ne jako nula.
- [ ] Při tréninkových doporučeních brát dostupné údaje o regeneraci, opatrně zacházet s chybějícími či opožděnými daty.
- [ ] Body Battery, Garmin Sleep Score a další proprietární ukazatele pouze po ověření datového zdroje, nepředstírat dostupnost přes Health Connect.
- Produktový cíl: uživatel má běžné údaje o zdraví, pohybu, spánku, trénincích a výživě přehledně v Parmic; Garmin Connect zůstává nutný pro synchronizaci hodinek, dokud není ověřeno přímé spojení.


## Pravidlo souběžného vývoje (13. 12. 2026)
Požadavek uživatele: všechny hlavní funkční proudy Parmic **vyvíjet a rozvíjet souběžně**, ne čekat na dokončení jednoho modulu a teprve potom začít další. Paralelní proudy: (1) Garmin + Health Connect a kvalita dat; (2) denní adaptivní trénink včetně směn, průběžných kroků/výdeje, neplánovaných aktivit a spánku; (3) výživa, recepty a měnitelné cíle; (4) Garmin-inspired UX, grafy; (5) bezpečné podpisy a instalovatelné aktualizace Preview/stable.
Pravidla integrace: malé prověřitelné změny ve větvích/PR, průběžná CI kontrola, bez duplicitních synchronizací a bez rozbití instalace; Preview slouží průběžné vizualizaci, produkční Parmic dostává jen otestované funkce. **Souběžné priority neznamenají tvrdit, že se pracuje automaticky na pozadí nebo že je něco nasazeno, dokud to nebylo ověřeno.**
