# Parmic • inventář a důkazy po 0.8.1

Původní zadání platí v plném rozsahu v odkazovaných issues včetně komentářů. Tato tabulka je kontrolní seznam k nim. Poslední veřejná základna při revizi je 0.8.1 (29). Novinky jsou ve společném kandidátu 0.8.2 (31). Technický build 30 nebyl zveřejněn. Výsledek sestavení, distribuce a testu uživatele musí mít vlastní doklad. Žádný nový scénář zatím nepotvrdil fyzický telefon.

## Reprodukce podle hlášení uživatele

- WeightEditor ukládal samotné kg do parmic_weight_target. Termín chyběl. CoreProfile přidává datum a omezenou projekci. Původní hodnota se předvyplní.
- DailyGoal.on četl dříve pouze ruční dailyGoal.DATUM. Nově má přednost potvrzený profil. Při migraci se dřívější ruční kcal předvyplní a uživatel může vymazáním pole zvolit automatiku. Energie z hodinek se nepřičítá dvakrát.
- TrainingWeek bez dnešní kombinace dával 10+4 ve volnu a 8+4 na ranní. Dvě volna a ranní dávají popsaných 28+12. Bez skutečného rozpisu nelze potvrdit, které větve nastaly na telefonu. Původní strop kombinace byl 52 minut. Hodina nyní vyžaduje odpovídající výdrž a dobrá data. Osm minut vyžaduje důvod.
- WeekPlan neměl vstup pro výluky. Nové návrhy čekají na potvrzení profilu. Při neznámém omezení zastav návrhy. Potravinové složení výrobků a stopy vyžadují kontrolu obalu. Zápis skutečně snědeného jídla není doporučením.

## Rozsah, stav kódu a požadovaný důkaz

|Zdroj|Implementace a mezery|Co ověřovat|
|---|---|---|
|#1, #6, #15, #20|0.8.1 má den, týden, měsíc a kumulativní kroky. Kandidát přidává společné datum a výběr v grafu.|Půlnoc, letní čas, kliknutí do grafu, historie a návrat na dnešek.|
|#2|EAN, Open Food Facts, g/ml, místní odhady a kontrola fotografie existují. Kandidát přidává opakování porcí. Plná česká databáze, Room, vlastní receptář, kCalori, kompletní makra v deníku a generativní rozpoznání nejsou doložené.|Reálný čárový kód, výpadek sítě, fotografie bez přenosu, potvrzení gramáže, žádná duplicita.|
|#3|Místní katalog, návrhy z potvrzených surovin, makra a postup, nově výluky. Chybí obecné generování, kompletní filtry vybavení, času a vlastní receptář.|Zakázaná surovina nesmí být v receptu ani náhradě. Ruční oprava a potvrzení foto odhadu.|
|#4|1–7 dní upravitelných, nákup, krabičky, zásoby, nově výhled 30 dní. Automatické expirace a všechny způsoby zadání zásob nedoložené.|Změnit jídlo a cíl, prověřit rozpočet, kopii, nákup a neměnnost skladu bez potvrzení.|
|#5, #19|Nový profil, BMI mantinely pro dospělé, odhad výdeje, makra, datum a odhad výhledu, ruční výjimka. Trend ze dvou týdenních průměrů. Výsledek není zdravotní záruka.|Čistý profil, přechod s ručním cílem, 85 kg s termínem, extrémní termín a změna trendu až od dalšího dne.|
|#7, #11|Kombinace, pauzy, zóny, odezva, vlastní váha, provoz bez ANT+, nový režim PÁS / KOLO a měsíční rozpis. Přímý přenos z Venu Sq a kompletní výkonová telemetrie nejsou doložené.|Volno s výdrží 60 min, únava, bolest, noční, pozdní synchronizace, uzamčení, hlas a vibrace.|
|#8, #17, #22|Kalendář a kontrolované OCR zůstávají, PDF jako podklad.|Vlastní fotografie, D, SD do 14 h, opakovaný kód, prázdno jen po potvrzení a nečitelná buňka bez přepsání.|
|#9, #13, #14, #18, #21|Samostatný kanál Preview s kontrolním součtem a podpisem. Stable neměnit.|Porovnat certifikát a manifest, aktualizovat přes 29, zkontrolovat hodnoty a oprávnění. Potvrzení Androidu na telefonu zvlášť.|
|#10, #16|Health Connect, původ, agregace, spánek přes půlnoc a fáze podle dostupnosti. Chybějící údaje mají vlastní stav. Čas přenosu hodinek není znám.|Porovnat s Garmin Connect na Venu Sq, dva importy, více zdrojů, opožděná noc a odebrané oprávnění.|
|#12|Design 2.0, widget, navigace, nově terén a diagnostika. Kompletní registr nápadů v aplikaci chybí.|Oba motivy, 320 dp, větší písmo, widget pouze se souhlasem, aktivní časovač při otočení.|
|#23|Společná projekce A/B/C, bez automatického přepisu deníku. Plán vychází z dnešního stavu, budoucí měření se nepředstírají.|CoreFlowTest, CoreProfileTest, MonthMealsTest, ProfileCoachTest, emulátor a následné fyzické ověření.|
|N01–N07, N09–N11, N16|Denní karta, slovní připravenost, změny směn, zdroje, tepové cíle, párování, souhrn, hodnocení, OCR a bezpečnostní omezení jsou v různém rozsahu v kódu.|Kontrola se skutečným rozpisem, nemocným kolenem a dostupnými daty hodinek.|
|N08, N12, N13, N15|Offline časovač a ilustrace fungují lokálně. Plná fronta synchronizace, kronika verzí, schránka nápadů a připomínky směn zůstávají otevřené.|Ponechat v původním registru do doložení samostatných scénářů.|
|N14, N18, N19|Šifrovaná kopie, potvrzená náhrada a otisky historie existují. N19 odloženo.|Špatné heslo, poškozený export, opakovaná obnova včetně profilu. Fyzický přenos souboru zbývá.|

[#1](https://github.com/jiriparma89-ops/Parmic/issues/1) 
[#2](https://github.com/jiriparma89-ops/Parmic/issues/2) 
[#3](https://github.com/jiriparma89-ops/Parmic/issues/3) 
[#4](https://github.com/jiriparma89-ops/Parmic/issues/4) 
[#5](https://github.com/jiriparma89-ops/Parmic/issues/5) 
[#6](https://github.com/jiriparma89-ops/Parmic/issues/6) 
[#7](https://github.com/jiriparma89-ops/Parmic/issues/7) 
[#8](https://github.com/jiriparma89-ops/Parmic/issues/8) 
[#9](https://github.com/jiriparma89-ops/Parmic/issues/9) 
[#10](https://github.com/jiriparma89-ops/Parmic/issues/10) 
[#11](https://github.com/jiriparma89-ops/Parmic/issues/11) 
[#12](https://github.com/jiriparma89-ops/Parmic/issues/12) 
[#13](https://github.com/jiriparma89-ops/Parmic/issues/13) 
[#14](https://github.com/jiriparma89-ops/Parmic/issues/14) 
[#15](https://github.com/jiriparma89-ops/Parmic/issues/15) 
[#16](https://github.com/jiriparma89-ops/Parmic/issues/16) 
[#17](https://github.com/jiriparma89-ops/Parmic/issues/17) 
[#18](https://github.com/jiriparma89-ops/Parmic/issues/18) 
[#19](https://github.com/jiriparma89-ops/Parmic/issues/19) 
[#20](https://github.com/jiriparma89-ops/Parmic/issues/20) 
[#21](https://github.com/jiriparma89-ops/Parmic/issues/21) 
[#22](https://github.com/jiriparma89-ops/Parmic/issues/22) 
[#23](https://github.com/jiriparma89-ops/Parmic/issues/23) 

## Následná revize 27. prosince

0.8.2 (31) vyšlo. Snímek uživatele ukazuje 2 482 kcal, směny N V V R R V V V od 27. 12., dvě krátké kombinace 10 + 4 a 8 + 4 a jen počet jídel v seznamu. Neobsahuje skutečnou uloženou výdrž, způsob výpočtu příjmu ani dalších 22 směn.

- #106 a issues #5, #19 přebírá editor režimu nad CoreProfile, omezenou úpravu výdeje a denní účinnost bez druhé databáze cíle.
- #107 a #110 pro #7 a #23 sjednocuje hodinové sestavy, zátěž a změny režimu. Při chybějící výdrži se zobrazuje budoucí cílová hodina s upozorněním, dnešní start stále vyžaduje bezpečné dávkování.
- #108 pro #2–4 rozšiřuje stávající plánovač na 30 dní včetně nákupů a expirací. Ruční omezení jsou součástí profilu. Slovník neověřuje etikety ani stopy. Při neznámém výrazu automatický výběr zastavit.
- PhoneMonthTest a ReductionMonthTest používají zkušební profil. Porovnat skutečnou aktualizaci emulátoru s původním APK a samostatně vyžádat ověření uživatelem. Dřívější mezery uvedené výše zůstávají otevřené, pokud pro ně chybí důkaz.

## Týdenní program po 0.8.3 (32)

#5, #7 a #23 • WeeklyProgramTest ověřuje uzavřené týdny, neúplná data, stagnaci, ruční výjimku, změnu porcí, kondici, sílu a ochranu rozjeté sestavy. Ověřit i přechod s historií, viditelnost rozboru a zachování oprávnění. Posouzení skutečného pokroku vyžaduje týdny používání na telefonu, nikoli výsledek simulace.
