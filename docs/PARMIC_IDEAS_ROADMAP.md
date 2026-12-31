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

## Návrhy nových vývojových funkcí (N01–N16 schváleny pro zařazení do roadmapy 13. 12. 2026; implementace se ověřuje samostatně)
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
- 2026-12-13: N01–N16 navrhl asistent; nových sedm funkčních konceptů níže uživatel následně výslovně schválil k souběžnému rozvoji.
- PR #6, #7 a #8 byly následně sloučeny; historický zápis o otevřených PR je překonaný.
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


## Rozšíření schválené uživatelem – všech 7 oblastí (13. 12. 2026)
**Rozhodnutí:** Zařadit všech 7 nápadů do plánu a rozvíjet je souběžně. **Nejvyšší integrační priorita: fungující Preview s bezpečnou aktualizací bez PC.** Schválení neznamená implementaci ani vydání.

| # | Schválený nový modul | Vývojový proud | Realizační evidence | Akceptační test |
|---|---|---|---|---|
| 1 | Denní připravenost organismu | C / trenér, B / data | #11, #16, N02 | Směna + spánek + dostupný tep a zátěž; přizná chybějící údaje a vysvětlí volbu |
| 2 | Inteligentní plánování celého dne | C / trenér a směny | #11, N01, N03 | Při změně směny či aktivity aktualizuje doporučení bez ztráty historie |
| 3 | Trenér podle tepu při cvičení | C / trenér, B / data | #11, N05, N06 | Doporučené zóny, trvání a vyhodnocení Garmin aktivity; bez vymyšleného živého přenosu |
| 4 | Jídelníček podle směn a výdeje | D / výživa | #5, #2, #3, #4 | Reálné R2/N2/SD/D/volno; kalorie dle dostupného výdeje, bez dvojího počítání |
| 5 | Predikce dosažení cíle | F / trend a cíle | #19, #5 | Rozumné rozmezí na základě trendu, s vysvětlenou nejistotou |
| 6 | Widget na hlavní obrazovku Androidu | E / mobilní UX | #12 | Kroky, směna, doporučení a čas poslední synchronizace; bez falešné aktuálnosti |
| 7 | Jednoduchá večerní zpětná vazba | C + E / adaptace a UX | #12, #11, N09 | Dobrovolná odpověď jedním klepnutím, možnost přeskočit/vypnout a kontrolovat uložené údaje |

### Společný standard všech sedmi modulů
- Každé automatické doporučení musí vysvětlit **proč**, jaká data použilo, co nebylo dostupné a jakou jednodušší alternativu má uživatel.
- Nezobrazovat skóre/tepové zóny jako údaj Garmin, pokud Health Connect dané údaje nezpřístupňuje.
- U nočních směn zohledňovat spánek přes půlnoc a po noční. `SD` = 06:00–14:00; `D` = dovolená, tedy nepracovní den bez automatického předpokladu cestování; prázdná políčka rozpisu = volno.
- Samostatné moduly, izolované PR a kontrolní testy umožní souběžný vývoj. Integrace jen při zeleném CI a následném ověření v Preview; stabilní Parmic dostává pouze ověřené funkce.

### P0 – aktuální kritická cesta Preview (stav ověřen 13. 12. 2026)
- [x] PR #17: kód měsíčního kalendáře, úprav a importu z fotografie byl sloučen; Android CI úspěšné.
- [x] PR #18: kód ověření a stažení aktualizace z oddělených GitHub Releases byl sloučen; Android CI na main úspěšné.
- [ ] **První podepsaný Preview GitHub Release:** stabilní bezpečný podpisový klíč a GitHub Secrets dosud nejsou zajištěny.
- [ ] **Migrace nainstalovaného Preview:** kvůli měnícímu se CI debug certifikátu není garantována aktualizace přes existující Preview; před jakoukoliv přeinstalací chránit uložená data.
- [ ] **Telefonní QA:** skutečně nainstalovat/aktualizovat, ověřit kalendář ze skutečné tabulkové fotky, Garmin/Health Connect, rozdíl kroků a zachování dat.
- [ ] Vyřešit uživatelsky přívětivý vstup do Preview bez GitHub Actions/ZIP; následně použít jako testovací kanál pro všech 7 rozšiřujících oblastí.
- **Stav vydání:** úspěšná kompilace ≠ zveřejněný APK release ≠ fungující aktualizace telefonu. Dokud není release podepsaný a ověřený, neoznačovat Preview za dokončené.

### Souběžné větve vývoje (ne slib práce mimo aktivní běh)
A – release/Preview P0; B – Garmin, tep, spánek a důvěryhodnost; C – připravenost, plán dne, tepový trenér; D – výživa podle směn; E – widget, jednoduchost a check-in; F – cíle a predikce. Napříč těmito oblastmi mohou vznikat malé samostatné PR; žádný modul nesmí blokovat kritické opravy Preview.

### Cíle a výživa (14. 12. 2026)

- #4 a #5 ve vývoji na větvi `cloud/goals`. Ruční denní rozpočet, změna cíle a přepočet po uložení jídla čekají na ověření v telefonu.
- **N17 – návrh ke schválení, P2, odhad 1 den vývoje a testů.** Při zápisu jídla v historickém přehledu krátce nabídnout „Přejít na dnešek“. Uživatel hned uvidí, kam se jídlo uložilo. Rizikem je nechtěná změna zobrazeného období. Přijetí vyžaduje, aby bez klepnutí zůstalo období stejné, po klepnutí se otevřel dnešní den a v obou případech vznikl jediný záznam. Zatím bez implementace.

### N18 – Kontrola po aktualizaci (14. 12. 2026)

**Schváleno vlastníkem, P1. Ověření na telefonu čeká.** Kontrola je pouze pro čtení. Před aktualizací uložit lokálně souhrn počtů jídel, směn, plánů a vážení. Po prvním spuštění nabídnout porovnání a stav dříve udělených oprávnění. Přínosem je včasné odhalení problému s načtením historie. Odhad 1–2 dny vývoje a testů.

Rizika zahrnují falešný poplach při změně dat mezi kontrolami a odhalení citlivých informací na zamčeném telefonu. Výsledek proto zobrazit jen v aplikaci. Shoda počtů sama nepotvrzuje shodu obsahu.

Kritéria přijetí:

- Porovnat dvě různé verze Preview se stejným podpisem na zkušebním telefonu.
- Rozlišit prázdný deník, nečitelná data, chybějící výchozí stav a odebrané oprávnění.
- Žádné automatické mazání, opravy ani přenos souhrnu mimo telefon. Výsledek lze zavřít.

### N19 – Soukromí v přepínači aplikací (15. 12. 2026)

**Návrh k posouzení, P2, odhad 1–2 dny včetně testů.** Uživatel si může zvolit neutrální náhled Parmic v seznamu posledních aplikací. Při ukazování telefonu tak neodhalí například hmotnost nebo náhled rozpisu. Návrh nezahrnuje změnu widgetu.

Rizikem je rozdílné chování verzí Androidu a výrobců telefonů. Ověřit přepnutí z obrazovky vážení, fotografie a trenéra, návrat bez ztráty rozepsaného záznamu a zachování možnosti pořídit běžný snímek obrazovky. Na zařízeních bez podpory neslibovat skrytí. Zatím bez implementace.

## Priorita po 0.8.1

Pozastavit nové samostatné inovace. Nejdříve ověřit [profil, jídlo a trénink v jednom scénáři](CORE_ACCEPTANCE.md). N18 je schválená kontrola zachování historie jen pro čtení. N19 je odloženo. Dosavadní návrhy tím nejsou uzavřeny.

## Po vydání 0.8.2

Prioritou zůstává reprodukce hlášení z telefonu, jeden automatický cíl, třicet konkrétních dní a vyloučení potravin i podle volného textu. Samostatné inovace stojí. Stav a odchylky jsou v [inventáři](CORE_ACCEPTANCE.md).

## Schválený dlouhodobý program po 0.8.3

Před dalšími inovacemi ověřit vazbu týdenního hodnocení na recepty, porce a střídání základu, vytrvalosti, síly a odlehčení. Sledovat praktickou reakci na trénink v delším období. Vydání samo nepotvrzuje účinnost.

## Po 0.8.4
Prioritou je [společná akceptace](AUDIT_085.md). Návrh k posouzení po ověření jádra (P2, malý rozsah) • kontrola veřejných testovacích dat před odesláním. Varovat u ručně zapsaných vícedenních rozpisů a přiložených reportů. Kontrola musí fungovat lokálně bez výpisu hodnot a umožnit ověřené syntetické scénáře. Rizikem jsou falešné poplachy.

## Po 0.8.5
Schválené vedení hodinové sestavy má přednost. Porovnávat živý tep s osobním rozmezím nastaveným v Parmicu pro daný sport. Přenášet mezi obrazovkami vždy stejný stav časovače. Nové návrhy zatím neaktivovat.

## Výživa 0.8.7
Implementované pro ověření v kandidátovi jsou čtyři samostatné vstupy, bezpečnostní filtr, rozšířená nabídka jídel a odhad doby přípravy. FoodRulesTest ověřuje i měsíční rozpis při změně trendu. Výpočet pracuje se složením katalogu, neumí ověřit konkrétní etiketu ani křížovou kontaminaci. Zbývá kontrola na fyzickém telefonu a další rozšíření surovin s ověřeným složením.

## Priorita 0.8.8
Společný program má vyhodnocovat i změnu objemu zaznamenaných aktivit. Požadovaným důkazem je stejný starší profil před aktualizací a po ní, rozpis skutečných fází, počty různých receptů a přerušený přenos veřejného APK. Implementace je ve větvi cloud/coach88. Fyzický telefon, Garmin, hlas, vibrace a původ konkrétní síťové chyby vyžadují zvláštní ověření. Přednost má oprava těchto závad před novými moduly.

## Ověření dnešního plánu po 0.8.8
Ve větvi cloud/daily89 je propojený seznam tréninků, místní vysvětlení a obnova doporučení. DailyDecisionTest pokrývá chybějící data, překryv krátkých nocí, samostatné důvody k odpočinku a rezervaci. Pro vydání porovnej zobrazení před aktualizací a po přepočtu stejného modelového profilu. Původ konkrétního odpočinku na fyzickém telefonu zůstává bez místních údajů neověřený.

## Regenerace po 0.8.9
Větev cloud/sleep90 upravuje reakci na krátký a dělený spánek. Požadovaným důkazem je model čtyř týdnů střídání směn, kontrola duplicit, předchozí zátěže, bolesti a opožděného importu. V telefonu zbývá ověřit, zda konkrétní zdroj do Health Connect předává také denní spánek. Chybějící úseky nedoplňovat odhadem.

## Automatizace a integrace aktivit po 0.8.10
Větev cloud/activity91 integruje kalendář, přehled jídel a synchronizované aktivity. Ověřit rozdíl mezi kroky a doloženou procházkou, překryvy a zdroje, odmítnuté čtení vzdálenosti, zachování časovače a aktualizaci profilu. Úplnost exportu Garmin Connect a živé spojení musí potvrdit telefon.

### Historie aktivit a aktivní výdej
Implementováno v kandidátovi Preview 0.8.12. Filtry, detail se vzorky tepu a osobním pásmem, souhrny den/týden/měsíc a vazba na cíl. Ověření ActivityHistoryTest a ActivityPulseTest používá modelová data. Na telefonu ověřit dostupnost jednotlivých měření od Garminu v Health Connect, opakovaný import a shodu s hodinkami.

### Návraty k osmi minutám
Oprava po 0.8.12 ve větvi cloud/adapt93. Kritéria zahrnují rozlišení mezery v měření, omezené výdrže, krátkého i děleného spánku, předchozí zátěže, bolesti a vyžádaného zkrácení. Ověřit i stávající profil na emulátoru, sledovat zvlášť skutečné přenosy z telefonu.

### Směny a krátký spánek po PR #124
Větev cloud/sleep95 ověřuje třicet denních rozhodnutí s předchozími 28 dny historie. ShiftSleepMonthTest odděluje srovnání shodných vstupů a druhý průchod se simulovaným dokončováním nabízených sestav. Při QA na telefonu porovnat dobu probuzení, odpočinek po směně a pozdější import zdřímnutí proti skutečným záznamům. Výsledky nejsou lékařským hodnocením.

### Výdrž a propojení 31 dní po PR #126
EnduranceTest kontroluje postup po skutečných dokončeních, omezení, cíl, rozpočet, 124 porcí a návaznou stránku modelového ledna. ShiftSleepMonthTest porovnává dělený spánek a předchozí jízdy s duplicitním importem. Ověření aktualizace na emulátoru vést odděleně od fyzických hodinek, individuální reakce na zátěž a skutečného mobilního stahování.

### Návaznost výhledu na skutečná data po #127
Prioritou je oprava prázdných jídel a automatického volna. Future97Test a ProfileUpgrade97Test rozlišují odpočinek, uvolnění, chůzi a překážky v plánování jídel. Pro ověření konkrétního telefonu zjistit verzi z dialogu Proč tento plán a místní důvod prázdného dne. Osobní snímky ani uživatelský deník do repozitáře nepatří.

### Oprava rozpoznání omezení a zátěže
RestrictionCatalogTest ověřuje modelový profil, bezpečnost známých a neznámých výrazů, výměny, nákup podle gramáží a rozdílné zatížení po lehkých dnech. U aktualizace porovnat uložený text, výsledek staré verze a nového kandidáta. Stav konkrétního telefonu vést odděleně od emulátoru.

### Po 0.8.16 • čtyři oblasti
Rozpracováno pro společnou akceptaci: intenzita při únavě, pestřejší výběr jídel pro směny, výměna z detailu s rozpočtem a nákupem, týdenní vyhodnocení pohybu z Health Connect vůči příjmu. Důkaz z modelového profilu nenahrazuje kontrolu na telefonu se skutečným záznamem, živým tepem a hlasem při zamknutí.

### Praktické porce • schváleno po 0.8.17
Prioritou je použitelný týden jídel. Porovnej zachovaný výběr se smíšeným po potvrzení. Sleduj využití potravin, spotřebu podle připravené hmotnosti, bezpečnost a vyváženost dne. Počet receptů nestačí jako důkaz.

### Kuchařka a odpočet zásob • po 0.8.18
Schváleno pro integraci. Ověřit 31 dní, opakování, gramáže, nákup při výměně, výslovný zákaz ryb a ochranu dřívějších záznamů. Zdroje inspirace jsou v detailu a v [poznámkách ke katalogu](KUCHARKA.md). Testy neověřují chuť ani složení konkrétního výrobku.

### Vaření na dva dny • schváleno po 0.8.19
Prioritou je méně vaření při dodržení denních cílů. Před přijetím ověř týden skutečných receptů, jednu dávku pro sousední dny, oddělené denní živiny, změny omezení a nákup bez dvojí spotřeby. [Pravidla a ověření](../skills/parmic-nutrition/SKILL.md).

### Vyhodnocení obou poradců po 0.8.19
V každém kole porovnej na stejném profilu nákup a počet jídel podle hlavní suroviny i skutečnou náročnost hodinové sestavy. Zkontroluj, zda se při hledání vyšší energie neztratilo střídání bílkovin. Při opakované mírné únavě ověř pracovní intervaly, pauzy a omezení. Viz [zdroje a hranice doporučení](COACH_EVIDENCE.md).

Návrh k posouzení v rámci zpětné vazby #23 • odlišit při výměně „dnes nemám čas“ od „nechutná mi“. Kratší recept nabídnout při další podobné směně jen se souhlasem. Střední náročnost. Rizikem je zaměnit dočasné rozhodnutí za trvalé omezení. Ověřit možnost vrácení volby, žádné automatické zásahy do zdravotních omezení a lokální uložení.

### Kontrola párování a hlasových pokynů po 0.8.20
Při srovnání týdnů kontrolovat sacharidy a tuky každý den, stejnou porci ve dvojicích a čitelnost odhadů. U lehkého tréninku zkoušet i pozdní příchod hlasu, techniku cviku a pokyn při bolesti. Fyzický poslech vyžaduje český hlas na telefonu.
Po 0.8.21 • důvody výměn schváleny. Sleduj změnu celého menu, zrušený návrh a reset. Návrh k posouzení • nabídnout přímé vrácení chybného hodnocení před přepočtem. Malá pracnost, riziko nejasného stavu uloženého menu. Ověřit shodu návrhu po vrácení.
Námět k posouzení • zadat cenu balení a zváženou výtěžnost po vaření. Přínosem je snazší zadání ceny za kg hotového jídla. Malý rozsah. Ověřit záporné vstupy, gramy a rozdíl mezi účtenkou a spotřebou.
