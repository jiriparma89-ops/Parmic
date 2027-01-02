# Parmic – trvalá vývojová skill / zdroj pravdy
Verze zadání: 2026-12-13. Zdroj: dostupná projektová historie rozhovorů, uživatelem potvrzené požadavky a aktuální GitHub repo. Tento soubor je pracovní specifikace, nikoliv tvrzení, že funkce již existují.

## Poslání a zásady asistenta
- Rozvíjej Parmic (Parma Fit), nativní aplikaci pro Android, jako osobního asistenta pro kondici, cíle, trénink, stravovací energetickou bilanci, pracovní směny a regeneraci.
- V tomto projektu řeš jen Parmic; nezaměňuj jej s jinými podnikatelskými, školními nebo rodinnými tématy.
- Na začátku relevantní práce si přečti tento soubor, README, aplikaci, PR a GitHub Actions. Aktualizuj seznam požadavků při každém novém nápadu. Nepovažuj samotný úspěšný build za otestovanou funkčnost.
- Uživatel ovládá především mobil a nechce potřebovat PC, terminál, ruční manipulaci se soubory ani opakované stahování pro běžné používání.
- Rozlišuj vždy: NAVRŽENO, VE VÝVOJI (větev/PR), BUILD OK, OVĚŘENO NA ZAŘÍZENÍ, SLOUČENO DO MAIN, VYDÁNO, NAINSTALOVÁNO. Neodvozuj poslední dvě položky z CI.
- Při úpravách nikdy nemaž funkční části, dodrž stabilitu, kompatibilitu Android/Health Connect, datové soukromí a čitelnost na menší obrazovce. Testuj, uváděj omezení a změny.

## Potvrzené požadavky uživatele – inventář
### A. Data Garmin / Health Connect
- Využívat aktuální data, zejména kroky a záznamy aktivit Garmin Connect (v praxi přes povolenou integraci Health Connect, pokud Garmin dodává příslušné datové typy; netvrdit, že přímé Garmin API existuje).
- Aktualizovat automaticky při otevření aplikace, při návratu do popředí, a kde to systém dovolí i průběžně; ukazovat čas poslední synchronizace a případné zpoždění.
- Řešit rozdílné počty kroků mezi Garminem a Parmic: zdroje, agregace, časová zóna, duplicity, půlnoc a latence synchronizace. Stanovit preferovaný zdroj a deduplikaci. Jasně vysvětlit odchylku.
- Hodinový sloupcový graf kroků a přehledy den/týden/měsíc; záznamy aktivit (druh, trvání, tep, kalorie, výkon/dostupné metriky). Nezobrazovat data, která zdroj neposkytuje.

### B. Vzhled a ovládání
- Tmavá moderní grafika blízká zvyklostem Garmin Connect; přehledný dashboard, čitelné karty, cyan akcent, orientace na rychlý pohled.
- Data se mají zobrazit ihned po otevření, bez stahování siluety nebo jiného obrázku a bez ručního spouštění synchronizace.
- Jednoduchá mobilní navigace; nejméně ručních kroků, jasné chybové stavy a oprávnění.
- V aplikaci vlastní přehled 'Plán vývoje' / 'Nápady': navrženo, rozpracováno, hotovo, historie verzí; umožnit zaznamenat nový nápad.

### C. Variabilní cíle a energetická bilance
- Nefixovat cíle na zhubnutí o 10 kg; uživatel kdykoli upraví typ cíle, hodnotu, termín a intenzitu (např. redukce, kondice, udržení, aktivita).
- Podle cíle, skutečného výdeje, dostupné zátěže a pokroku adaptovat doporučenou aktivitu/tréninky a orientační příjem kalorií; transparentní vysvětlení změn, žádné automatické agresivní omezení kalorií.
- Umožnit sledovat pokrok, historii změn cílů a ruční korekci doporučení.

### D. Tréninkové plánování
- Naplánovat kolo, rotoped / spinning a běžecký pás (případně další druhy aktivit).
- KAŽDÝ naplánovaný trénink musí mít konkrétní doporučení (typ, délka, intenzita, tepové zóny, rozcvičení, vyjetí, očekávaný účel) podle cíle, kondice, směn a regenerace.
- Využívat skutečnou tepovou frekvenci z Garmin/Health Connect, pokud je dostupná, a vyhodnotit plán versus realita (čas v zónách, tepová odezva, absolvováno/úpravy).
- Zpětně upravovat budoucí doporučení podle záznamů aktivit; nezdvojovat cvičení ručně zadávaná a importovaná.
- Tepové zóny pokud možno individualizovat podle známých parametrů, neodvozovat přesné maximum tepu bez vstupů; nepředstírat lékařskou bezpečnost. Uživatel má fyzická omezení, tréninky musí jít přizpůsobit a musí být přepínatelné na nízkou zátěž.

### E. Směny a regenerace
- Položka 'Nahrát rozpis směn' a import **z fotografie** (galerie/fotoaparát); OCR na zařízení pokud možné, nikoli naslepo potvrdit chybná data.
- Náhled rozpoznaných směn, ruční opravy, potvrzení importu, kalendář s denními/nočními/volnými dny.
- Pracovat s 12hodinovými směnami (např. 6–18, 18–6), spánkem po noční a variabilní dostupností času. Nesmí být natvrdo jediný rozpis.
- Trénink dle plánované směny a reálného zotavení: po noční volnější nebo odpočinek, přesun doporučení při změně směn; uživatel může plán přepsat.
- Neztotožňovat počet kroků s připraveností; využívat dostupné údaje o spánku, tepu a poslední zátěži transparentně.

### F. Distribuce a automatické aktualizace
- Uživatel chce používání bez počítače a minimální počet kliknutí.
- Kontrola nové verze přímo z aplikace, informování o ní a jednoduchá bezpečná instalace. Android zpravidla vyžaduje potvrzení instalace mimo obchod; nikdy neslibovat bezobslužnou silent instalaci, pokud není skutečně podporována.
- Releases/APK musí skutečně existovat a být stažitelné, verzování a podpis APK musí být konzistentní. Neposílat uživatele na build artefakt, který vypršel, bez upozornění.
- Preferovat jeden stabilní distribuční kanál a jasnou informaci o nainstalované a dostupné verzi.

## Ověřený technický stav z GitHubu (2026-12-13)
- main: změny dashboardu podobného Garmin, hodinového grafu, obnovení Health Connect při otevření, kontrola verze aplikace a oznámení o aktualizaci; odpovídající CI buildy úspěšné. Neznamená to automaticky instalaci do telefonu.
- PR #6: denní/týdenní/měsíční navigace, **sloučeno do main 2026-12-13**; ověření výsledné integrace stále vyžadováno.
- PR #7: plán versus aktivity a tep Health Connect, **sloučeno do main 2026-12-13**; ověření výsledné integrace stále vyžadováno.
- PR #8: fotografie rozpisu směn / on-device OCR, kontrola, kalendář, **sloučeno do main 2026-12-13**; ověření výsledné integrace stále vyžadováno.
- Buildy tří původních vývojových větví byly úspěšné. Po sloučení je potřeba potvrdit nový build main a otestovat na telefonu; zatím není potvrzeno vydání APK.
- V době kontroly nebyl dostupný nejnovější GitHub Release endpoint; nevyvozuj, že aktualizační APK je vydáno.
- Navazující PR #6, #7, #8 byly sloučeny v pořadí #6 → #7 → #8. Nyní je hlavní úkol kontrola společného sestavení, vydání testovací verze a test na zařízení.

## Produktový backlog a pořadí
P0: sjednotit data a zabránit dvojím krokům; čerstvost a stav synchronizace; stabilní dashboard; přístupná vydání a aktualizace; správná oprávnění.
P1: integračně otestovat sloučené PR #6-8; naplánovaný trénink s doporučením a tepem; směnový import s kontrolou a přesunem plánů.
P2: uživatelsky proměnné cíle a kalorická adaptace; porovnání tréninků s Garmin aktivitami; regenerace a personalizace.
P3: vlastní produktový roadmap/idea inbox v aplikaci, historie a anotace doporučení.

## Testy a definice hotovo
- Test realistických kroků v hodinách vs denní součet včetně dvojitých zdrojů, opožděné synchronizace a přechodu půlnoci.
- Test telefonního vzhledu, okamžitého náběhu, bez nutnosti jakéhokoli ručního stahování dekorativních obrázků.
- Test kalendáře směn: noční přes půlnoc, OCR chybné symboly, různé šablony a ruční oprava.
- Test tréninku: každý naplánovaný záznam má doporučení; nedostupná srdeční frekvence se bezpečně ošetří; importované a plánované aktivity se správně párují.
- Test změny cíle uprostřed plánu a přepočtu kalorií bez vymazání historie.
- Test update-check bez release, se starší a novější verzí, podpis APK, upgrade bez ztráty dat.
- Vydání až po úspěšném CI, ověření instalace a funkčním provozu na telefonu.

## Způsob budoucí práce
1. Přečíst zdejší specifikaci a nejnovější projektovou historii; nové uživatelovy tipy přidat do inventáře s datem a prioritou.
2. Zkontrolovat GitHub main, PR, Actions a Releases, a podat pravdivý stav.
3. Navrhnout nejmenší bezpečný krok, upravit kód ve větvi, sestavit/testovat, kontrolovat rizika.
4. Výsledek zaznamenat: změny kódu, testy, stav sloučení, dostupnost APK a postup pro Android.
5. Oddělit návrh od realizace; neprohlašovat automatický vývoj mimo aktivně spuštěnou práci.


## Dodatečně nalezené původní požadavky (GitHub issues #2–#5, 2026-12-13)
Tyto položky byly v předchozí rekapitulaci neúplné a NESMÍ se vynechat:
- Potraviny: vyhledávání ve vhodné otevřené databázi, EAN/čárové kódy, kalorie a makroživiny, lokální oblíbené, vlastní recepty, výběr gramáže. Open Food Facts s uvedením zdroje a licencí; USDA pouze v rozsahu povolení/API; bez neoprávněného scrapingu.
- Fotografie jídla: AI návrh ingrediencí a porcí s potvrzením a úpravou uživatelem; fotografie neodesílat externě bez informovaného souhlasu; nedávat klíče AI do APK.
- AI receptář: návrhy z domácích surovin (text, později foto), počet porcí, čas, alergeny, nutriční hodnoty a chybějící ingredience, uložení do jídelního deníku.
- Chytrý kalorický rozpočet: kolik dnes zbývá, makra, plán 1–7 dní, zásoby a expirace, nákupní seznam, vaření na více dní. Nezdvojovat cvičební kalorie.
- Můj cíl: volitelné měnitelné cíle a přiměřený kalorický plán, historie váhy, úprava na základě trendů. Původní -10 kg je jen příklad, nikdy fixní pravidlo.
- Směnový den versus kalendářní den: volitelné přiřazení jídel přes půlnoc; zůstatky, historie a skutečně odtrénované aktivity se při změně směn neztrácejí.
- Cvičení přizpůsobitelné zdravotním limitům a bolesti: nízkozátěžová alternativa, možnost odmítnutí či přesunutí; nevnucovat běh jako povinnou aktivitu.

## Distribuční blokátor: stabilní podpis
- GitHub Actions sestavuje debug APK, který je podepsaný dočasným debug klíčem. Debug klíč různých runnerů se může lišit: samotné vytvoření GitHub Release negarantuje hladký upgrade bez odinstalace.
- Pro stabilní aktualizace je potřeba spravovaný stálý release keystore a bezpečné GitHub Secrets, verzování a ověřené instalační scénáře. Nikdy nezveřejňovat soukromý klíč ani heslo do repozitáře.
- Při změně podpisu vysvětlit riziko ztráty lokálních dat a navrhnout bezpečnou migraci/export.
- Průběžné CI z hlavní větve není totéž jako vydaný a nainstalovaný release.

## Můj cíl a příjem (14. 12. 2026, #4 a #5, ve vývoji)

Uživatel může zvolit udržování, hubnutí, přibírání, kondici nebo pravidelný pohyb. Volitelný ruční cíl příjmu platí od dne změny. Úprava ve stejném dni nahradí dnešní nastavení, dřívější dny zůstanou zachované. Denní rozpočet vychází pouze ze zapsaných jídel. Chybějící hodnoty se nepovažují za nulové. Starší verze ukládaly i nevyplněné bílkoviny jako nulu, zpětně je nelze rozlišit.

Zbývá ověřit v Preview změnu cíle při prohlížení historie, pozastavení, doplnění jídla po půlnoci a uchování dat po aktualizaci. Odhad výdeje, práce s cílovou hmotností, výpočet maker a adaptivní trénink zůstávají samostatnými úkoly.

## Revize po zkušenosti s Preview 0.8.1

Přednost má jediný praktický scénář z [inventáře](CORE_ACCEPTANCE.md). Profil účinný od dne změny sdílí DailyGoal.on, trenér, domácí kuchyně a výhled na třicet dní. Vydání a ověření uživatelem sleduj odděleně. Dřívější požadavky výše i původní issues zůstávají v platnosti. Nezaváděj další samostatný cíl ani paralelní tréninkovou logiku. Při změnách kontroluj ruční výjimky, běžící časovač, historii a nedostupná měření. O vydání rozhoduje koordinátor.

## Kontrola po 0.8.2 (31)

Zachovat společný CoreProfile a DailyGoal.on při převzetí #106–108 a #110. V původním profilu musí být možné přepnout z ručních kcal na Automaticky podle cíle bez ručního smazání hodnoty. Potvrzená výdrž platí pro celou kombinaci. Hodinový cíl v kalendáři při neověřené výdrži není potvrzení schopnosti cvičit hodinu. Základní kontrola je 40 minut kardia a 20 minut vedené sestavy, výměna pásu a spinningu, skutečná regenerace a ochrana rozjeté sestavy. Frekvence se řídí rozpisem a zátěží, žádná kvóta 13 tréninků.

Ověřit vlastní text omezení i pro uložené porce, záměny, krabičky a nákup. Neznámé složení nebo omezení nesmí být vydáváno za bezpečné. Zkontrolovat změnu termínu, trend vážení a příchod aktivity při běžícím časovači. Doklady verzovat v inventáři.

## Program po Preview 0.8.3

Pro redukci je společným základem CoreProfile a DailyGoal.on. Po sedmi uzavřených dnech vyhodnocuj skutečnou změnu týdenního průměru proti očekávanému tempu, zapsané porce, kroky, spánek, zátěž a reakci na dokončené sestavy. Možné souvislosti neprezentuj jako diagnózu. Chybějící údaje nesmějí zvyšovat náročnost ani vést ke snížení příjmu. Jediná stagnace nestačí. Manuální kcal zachovej. Dny již uzavřené nebo rozběhnutou sestavu neměň. Další fáze v kalendáři jsou podmíněné úspěchem předchozího týdne.

## Integrace po 0.8.4
Zachovat týdenní vyhodnocení #113 a jeden profil při propojení #114 a #115. Při nevhodném termínu nabídnout mírnější alternativu. Po 30 dnech umožnit listování do termínu bez restartu týdenní zátěže. Zkontrolovat stejné APK při čisté instalaci, po 0.8.2 a 0.8.4. Veřejné scénáře a výstupy smějí používat výhradně smyšlené rozpisy. [Přehled akceptace](AUDIT_085.md).

## Vedení podle aktuální fáze po 0.8.5
Propojit přípravu dne, plán do cílového termínu a službu časovače. U potvrzené výdrže rozdělit 40 minut kardia a 20 minut posilování včetně přechodu, pauz a zklidnění. Evidovat styl až po dokončení. Vhodné sestavy na stejném stroji střídat podle předchozího průběhu, omezení kolene a regenerace mají přednost. Osobní tep musí odpovídat konkrétnímu sportu. Při zvolnění ho nedohánět a nepřenášet zónu z kardia na cviky. Nezahajovat druhý časovač a zachovat starší uložené kroky.

Ověřit na modelovém plánu jednotlivé hranice, pokyny, pauzu, obnovení, techniku s volitelnou gumou i bez ní. Skutečně slyšitelnou češtinu, vibrace, stabilitu po uzamčení a tep z hodinek potvrdit na zařízení samostatně.

## Výživový profil od 0.8.7
Ověř přechod profilů 1–3 na 4 bez ztráty starých zákazů. Rozliš alergii, intoleranci a chuť. Neznámé zdravotní omezení zastaví návrhy i nákup. Neznámá preference nesmí zastavit sestavení plánu. Přednost má vždy zákaz. Kontroluj konkrétní porci i její náhradu, krabičku na druhý den a nákup podle profilu platného pro datum konzumace. Neoznačuj výrobek za bezpečný podle názvu. Při změně katalogu zkontroluj také mapování dosud nepřítomných surovin v Restrictions.kt. Testuj jen na syntetických datech.

## Osobní kouč po 0.8.7
Při aktualizaci ověř profil s potvrzenou hodinovou výdrží a starším dokončením 8 + 4 minut bez hodnocení. Krátká sestava není měření maxima. Posuzuj dnešní kartu i budoucí volný den, zkontroluj bolest, nízkou energii, krátký spánek a skutečně nastavený nízký limit. Kondiční rozvoj nesmí vycházet z naplánovaných minut. V týdenním rozboru porovnávej doložený objem pohybu, příjem, vážení a regeneraci. Zpozornět při výrazném nárůstu objemu nebo nedostatečném příjmu. Termín podle několika průměrů je orientační, datum cíle neměň bez vědomí uživatele.

V měsíčním scénáři počítej odlišné recepty, nikoli odlišné porce. Ověř celý průběh tréninků, rozpočet, omezení, přenos do krabiček a nákup. Výslovné potréninkové doporučení smí vycházet jen ze skutečného dokončení. Při výpadku stahování otestuj pokračování od správného bajtu, plnou odpověď serveru a kontrolu celého souboru před instalací. Rozlišuj test sítě, emulátor a telefon.

## Diagnostika dnešního tréninku
Na existujícím profilu porovnej dnešní kartu, seznam v záložce Trénink a výhled. Prázdný ruční deník nevypovídá o automatickém plánu. Při hlášení odpočinku ověř v telefonu „Proč tento plán?“, zejména instalovanou verzi včetně kódu, datum, důvod, směny, výdrž, ruční volbu a dostupnost měření. Důkaz o vydání na GitHubu nepotvrzuje instalaci. Nepřenášej osobní výpis do veřejných reportů. Přepočet nesmí změnit historii, rezervaci ani spuštěnou sestavu. Chybějící měření ani tutéž lehkou výstrahu ze dvou výpočtů nepovažuj za dva důvody k odpočinku.

## Regenerace při směnách
Rozlišuj hlavní spánek, součet dokončených úseků v posledních 24 hodinách a trend za 7 a 28 dní podle data probuzení. Odečítej známé bdění, slučuj překryvy a uváděj horní mez. Bez dnešního záznamu nezvyšuj zátěž na základě včerejšího spánku. Krátký spánek sám neurčuje univerzální délku. Volná chůze nebo kolo zahrnuje zahřátí, snadné tempo, zpomalení, uvolnění a zklidnění. Při dlouhodobém deficitu navrhni změnu regenerace. Při bolesti, hlášené únavě či vážném deficitu zachovej odpočinek. Ověř celý průchod přes týdenní i osobní pravidla včetně časovače a rozpracované sestavy. Délky jsou návrhy Parmicu, nikoli zdravotní měření.

## Zátěž po 0.8.10
Ověř viditelný automatický trénink, kalendář i plán jídel bez sestavování. Vlastní plán je dostupný v rozšířených možnostech. Ověř upgrade bez udělení volitelného čtení vzdálenosti. Importovaný tep je historický. Vzdálenost a odhad aktivního výdeje musí mít stejný zdroj a patřit do jednoznačného časového okna. Bez dalších údajů nedělit celodenní výdej mezi sporty. Zvlášť testuj chůzi před spuštěním, duplicitní a opožděný import a souběh s časovačem. Další aktivity ovlivňují náročnost bez přičtení kalorií nebo minut.

### Historie aktivit
SportFeed čte Health Connect a místní deník bez zápisu. Dnes, Trénink a Statistiky používají sportEntries a sportTotals. Celá aktivita patří ke dni zahájení. Nesčítat kroky, celodenní výdej ani překrývající se zdroje. Spárovaný časovač a hodinky sdílejí jednu kartu. Energetický odhad není příplatek ke kalorickému rozpočtu. Testovat i zpožděný import, neúplné měření, ruční pohyb bez časů a přelom roku. Historický graf není živý signál.

### Audit automatických osmi minut po 0.8.12
- DailyCoach dříve slučoval chybějící směnu, předchozí směnu, spánek či aktivity, krátkou chůzi, lehčí režim podle historie, kratší spánek, ranní směnu, večer a blízkost spaní do dvou minut mezi dvěma tříminutovými úseky. Odlišuj mezeru v měření od hlášené bolesti a únavy. Při známé výdrži ber pro opatrný návrh v úvahu směnu, předchozí zátěž a týdenní rezervu. Bez výdrže nepředepisuj hodinu. Nedoháněj redukční cíl při riziku.
- CoachProgression nesmí po hodnocení HARD přidávat práci nebo po starém RIGHT opakovat automatických osm minut. Při opakované špatné reakci na stejnou sestavu kontroluj i pozdní přepočet v DailyCoach. LifeLoad a PersonalHistory nesmí zahazovat původní časový limit, přičítat kroky ani měnit běžící časovač.
- TrainingWeek řeší neznámou směnu a kapacitu pod 12 minut samostatně. TrainingWindowPlan dříve nabídl stejná dvě kola v celém okně 8–11 minut. Osm minut celkem má smysl při výslovném omezení uživatelem nebo malé dostupné kapacitě či čase. Osmiminutový díl delší sestavy a uložený záznam nejsou nové osmiminutové tréninky.
- ShiftMonthAuditTest porovnává existující modelový profil, původní záznam 8+4, 30 denních přepočtů a jejich výhledy včetně jídel. Importy jsou syntetické, nesmí být prezentovány jako skutečná data hodinek.

Na volný den s ověřenou aktivitou, dvěma záznamy spánku alespoň 7 h a bez varovných signálů může při lehkém týdenním režimu část omezeného času připadnout na cviky vsedě. Minuty se nepřidávají. Test musí rozlišit výchozí měsíční výhled od průběžných denních rozhodnutí.

### Krátký spánek ve směnném provozu
Délka hlavního spánku, pokrytí posledních 24 hodin a trend za 7/28 dní jsou související údaje. Nesčítat je jako tři nezávislé signály pro zákaz pohybu. Při deficitu držet nízkou intenzitu a nabídnout podporu regenerace. Dělený spánek sám neodemyká intenzivní hodinovou sestavu. Zachovat ochranu při bolesti, únavě, zvýšeném tepu, malé energii s krátkým spánkem a velké skutečné zátěži. Po noční vyžadovat doložený spánek po konci směny. Dny bez sestavy musí mít konkrétní důvod. Pro test používat výhradně syntetický rozpis.

### Doložená výdrž po PR #126
Porovnat dvě různé dokončené kombinace za 14 dní, nejnovější v posledním týdnu. Při doloženém následném spánku není nutné hodnotit každý výkon. Nepřenášet odhad z kalendáře zpět jako důkaz. Ověřit přechody 40+12 až 40+20 po dvou minutách i lehkou hodinu při mírně kratší noci. Zachovat výslovný limit profilu, nízkou energii, obtíže a týdenní ochrany. Při dlouhodobém deficitu s doplněným spánkem se z oddělených záznamů Garminu může odvodit jen mírná změna lehkého kardia, nikdy důkaz zvládnutého posilování. Testovat krajní den i návaznou stránku společného 31denního plánu a automatická jídla.

### Kontrola aktualizace z Preview 0.8.14
Kontrolovat původní uložený profil a číslo sestavení. Porovnat dnešek s výhledem po hodinové sestavě, ranní směnu, staré záznamy 8+4, opakovaný import chůze a ručně omezenou výdrž. Chůze sama nedokládá intervaly ani sílu. Neznámé složení nebo nevyřešenou alergii nikdy neobcházet. Při prázdném menu rozlišit nečitelný deník, chybu zásob, poškozenou porci, omezení, nedostatek rozpočtu a již zaznamenaná jídla. Uložená data neměnit. Vydání ověřit na syntetickém profilu odděleně od fyzického telefonu.

### Katalog a měsíční regenerace po 0.8.15
Při aktualizaci zachovat text i typ všech omezení. Ověřit diakritiku, celé výrazy, pády a odvozené názvy. Neznámé zdravotní omezení musí zastavit automatický výběr. Při rozšiřování katalogu surovin ověřit i termíny, které dosud neměly přímý zdroj. Nepoužívat neověřené směsi. Neoblíbenou úpravu jídla vyhodnocovat odděleně od suroviny a zachovat ochranu při náhradách a nákupu. Ověřit 31 dní, návaznost výdrže, spánku, energie a skutečné zátěže. Pouhý počet dvou aktivních dní není důvod k odpočinku.

### Společná kontrola po 0.8.16
- Na stejném dni ověř cestu kalendář → jídlo → recept → výměna. Zkontroluj rozdíl energie a nový košík ještě před uložením. Zrušení návrhu nesmí změnit historii.
- Porovnej 31 dní bez dalších surovin a s výslovně povolenými surovinami. Pestrost sleduj podle receptů i zdrojů bílkovin. Při veřejném testu použij výhradně náhradní profil.
- Rozliš mírnou a výraznou únavu i starší záznam bez stupně. Týdenní příjem prověř také u pohybu zaznamenaného pouze v Health Connect.

### Výživa po 0.8.17
Kontroluj celý týden včetně směn, výměn a nákupu. Ověř gastronomické poměry, běžnou velikost jedné porce, dávku do krabiček a denní makra. Náhrada nesmí růst na dvojnásobek kvůli volnému rozpočtu. Doplňková svačina je samostatný návrh mimo nákup, dokud ji uživatel nepřidá. Stará volba potravin zůstává beze změny. Nový profil vyžaduje kontrolu omezení před uložením. U těstovin prověř pšenici, lepek, složení i stopy.

### Kuchařka po 0.8.18
Ověř alespoň 100 různých aktivních receptů bez výluk. Detail uvádí stav suroviny při vážení, porci, dávku a zdroj. Porovnej součet chybějících zásob s košíkem po odečtení starších porcí a spotřebě zásob. Směna může využít stejné jídlo připravené na dva dny. Nový explicitně prázdný výběr se ukládá zvlášť. Staré profily bez položek neměly údaj o důvodu prázdného seznamu. Používají běžnou nabídku se všemi výslovnými omezeními. Neprázdný seznam zůstává uzavřený.

### Párování jídel po 0.8.19
Podle [výživové skill](../skills/parmic-nutrition/SKILL.md) preferuj jeden oběd na dva dny. Při každé změně prověř oba denní rozpočty a makra odděleně, omezení, bezpečné skladování, odlišná ostatní jídla a společný nákup po odečtení zásob. Dolož konkrétní týden včetně posledního samostatného oběda.

Po 0.8.20 sleduj při ověření obou poradců odchylku denních živin, střídání jídel, praktickou přípravu oběda i shodu hlasu se spuštěným tréninkem. Testovací zdroje, soukromé modely a fyzický telefon vyhodnocuj odděleně.
Pro hodnocení, opravy a reset použij [skill adaptace](../skills/parmic-adaptation/SKILL.md) a porovnej stejné vstupy před a po dvou reakcích.
Po 0.8.22 • ověř společný nákup po týdnech, přenos nevyčerpaných zásob, střídání bílkovin, proměnlivé intervaly, zvýraznění svalů a čitelnost siluety v obou vzhledech.

- Preview 0.8.24 • týdenní nákup po baleních, oddělení plánovaných a dokončených partií, volitelné stoupání z Health Connect. Důkazy vyžadují oddělené testy výpočtu, aktualizace a fyzického zařízení.

- 0.8.25 • offline katalog českých cen, evidence skutečně zapsaných jídel, reakce 7/21 dní a grafy cviků. Prověř změnu nákladů na stejném nákupním základě i instalaci přes 0.8.24.

- 0.8.26 • Porovnej nabídky pro skutečnou týdenní spotřebu po odečtu zásob. Ověř cenu v seznamu proti výběru v plánovači, u nových surovin zkontroluj také skupinové alergeny.
