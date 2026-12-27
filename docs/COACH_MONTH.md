# Parmic · Redukční plán na 30 dní

Výstup funkcí `coachForToday` a `trainingWeek` pro testovací profil. Data jsou modelová. Rozpis začíná v pondělí 28. 12. 2026 a končí v úterý 26. 1. 2027.

Cíl Zhubnout z 90 na 80 kg za 200 dní, potvrzená výdrž 60 minut, denní rozpočet 2 080 kcal, věk 40 let, výška 180 cm, osobní pásmo chůze 105–125 tepů/min. Dnes 8 hodin zaznamenaného spánku, bez další aktivity a bolesti. Před 4 a 9 dny potvrzeno po 60 minutách kola s hodnocením Akorát.

**13 tréninků · 520 minut kardia · 260 minut posilování, pauz a zklidnění**

Dnešní sestava je připravená ke spuštění. Další dny jsou předběžné. Intervaly se znovu posuzují podle skutečně zvládnutých tréninků a regenerace.

![Třicet dní směn a tréninků](COACH_MONTH.svg)

## Jak směny mění počet tréninků

Stejný profil s výdrží 60 minut, stejná historie a stejných 30 dní. Test `ProfileCoachTest.thirteenIsNotAQuota` opakuje každou posloupnost od prvního dne. Po sestavě dlouhé alespoň 50 minut plánuje výhled den regenerace. Před noční a po noční dává přednost odpočinku. Při souběhu důvodů se vynechá jediný den.

| Opakovaný rozpis | Sestavy | Celkem | Dny bez sestavy |
|---|---:|---:|---:|
| Volno, noční, volno | 10 × 60 min | 600 min | 20 |
| Volno, ranní, noční, volno, krátká, dovolená, volno | 13 × 60 min | 780 min | 17 |
| Samé volné dny | 15 × 60 min | 900 min | 15 |

Ve všech třech případech se střídají pás a spinning i po dnech odpočinku. Plán opírá volbu intenzity o dvě potvrzené hodinové sestavy. Samotné naplánování další hodiny se do historie nepočítá.

## Stejná směna a různá regenerace

Test `ProfileCoachTest.sameShiftDifferentRecoveryAndAvailableTime` používá volný den ve 12 hodin. Řádky představují alternativní průběhy téhož dne.

| Spánek | Kroky | Výsledek | Důvod |
|---|---:|---|---|
| 8 h | 3 500 | 60 min, 4 × (5 min svižně + 3 min volně), síla 30/30 s | Dvě potvrzené hodiny bez nepříznivého hodnocení. |
| 6 h 45 min | 3 500 | 60 min, rovnoměrně, síla 20/40 s | Kratší spánek. Délka se zachová jen při dostatečné doložené kondici a bez dalšího varování. |
| 8 h | 13 500 | 60 min, rovnoměrně, síla 20/40 s | Vyšší počet kroků, bez svižných úseků. |
| 8 h | 13 500 | 40 min lehce | Volné okno končí za 40 minut. Kroky snižují intenzitu. |
| 8 h | 18 500 | Odpočinek | Vysoká zátěž chůzí. |
| 8 h | 3 500 | Odpočinek | Uživatel výslovně hlásí únavu. |
| 5 h | 3 500 | Odpočinek | Zaznamenaný spánek pod šest hodin. |

Časy a počty kroků jsou pravidla aplikace pro tento testovací profil. Skutečný snímek směn ani soukromý cíl nebyly k dispozici. Změnu cíle načítá plán přes datovaný CoreProfile a DailyGoal. Termín hubnutí sám nezvyšuje intenzitu.

## 28. prosince · 10.00–11.00 · pás a posilování vsedě

Po dvou zvládnutých hodinách střídáš tempo 5 a 3 min.

Lehce, 30 s pohybu a 30 s pauzy. Při bolesti skonči.<br>
den bez směny • Zhubnout. Čas spánku není zadaný.<br>
Health Connect v 09:00 • zatím bez záznamu<br>
Nejdelší dnešní záznam po odečtení známého bdění • nejvýše 8 h 0 min (test).<br>
Vlastní rozmezí pro chůzi 105–125 tep/min. Pouze při připojeném senzoru. Tep nedoháněj. Při únavě nebo bolesti kolene přestaň.<br>
Hrubý odhad za hodinu včetně pauz • 270–405 kcal při 90 kg. Skutečný výdej se může lišit.

| Od začátku | Délka | Krok | Vedení |
|---|---:|---|---|
| 00:00 | 300 s | 1 · Zahřátí | Jdi pomalu po rovině bez sklonu. Při bolesti kolene skonči. |
| 05:00 | 300 s | Tempo • 1/4 | Chůze 4–5 km/h, sklon nejvýš 1 %. Jen pokud můžeš mluvit v celých větách. Při bolesti zastav. |
| 10:00 | 180 s | Volně • 1/4 | Po rovině 3–4 km/h nebo pomaleji. |
| 13:00 | 300 s | Tempo • 2/4 | Chůze 4–5 km/h, sklon nejvýš 1 %. Jen pokud můžeš mluvit v celých větách. Při bolesti zastav. |
| 18:00 | 180 s | Volně • 2/4 | Po rovině 3–4 km/h nebo pomaleji. |
| 21:00 | 300 s | Tempo • 3/4 | Chůze 4–5 km/h, sklon nejvýš 1 %. Jen pokud můžeš mluvit v celých větách. Při bolesti zastav. |
| 26:00 | 180 s | Volně • 3/4 | Po rovině 3–4 km/h nebo pomaleji. |
| 29:00 | 300 s | Tempo • 4/4 | Chůze 4–5 km/h, sklon nejvýš 1 %. Jen pokud můžeš mluvit v celých větách. Při bolesti zastav. |
| 34:00 | 180 s | Volně • 4/4 | Po rovině 3–4 km/h nebo pomaleji. |
| 37:00 | 180 s | 3 · Zpomalení | Zpomal chůzi a zastav pás před sestoupením. |
| 40:00 | 60 s | 4 · Přechod ke kalistenice | Sedni si na pevnou židli. Nohy nech volně opřené, bez tlaku do kolen. Podle potřeby čas pozastav. |
| 41:00 | 30 s | Kroužení rameny • série 1/3, cvik 1/6 | Až 6× pomalu. Zvedni ramena, opisuj jimi pomalé kroužky dozadu a spusť je dolů. Zůstaň sedět. |
| 41:30 | 30 s | Pauza • série 1/3, cvik 1/6 | Odpočívej vsedě, dýchej volně. |
| 42:00 | 30 s | Podsazení pánve • série 1/3, cvik 2/6 | Až 6× pomalu. S chodidly na zemi jemně podsaď a narovnej pánev, ramena nech v klidu. |
| 42:30 | 30 s | Pauza • série 1/3, cvik 2/6 | Odpočívej vsedě, dýchej volně. |
| 43:00 | 30 s | Boxování vsedě • série 1/3, cvik 3/6 | Až 6× pomalu. Vsedě střídavě natáhni paže před sebe a vrať k hrudi. Nedopínej lokty. Bez kroků a kopů. |
| 43:30 | 30 s | Pauza • série 1/3, cvik 3/6 | Odpočívej vsedě, dýchej volně. |
| 44:00 | 30 s | Veslování naprázdno • série 1/3, cvik 4/6 | Až 6× pomalu. Vsedě zpevni trup. Bez závaží přitáhni lokty podél žeber dozadu, stáhni lopatky a předpaž. |
| 44:30 | 30 s | Pauza • série 1/3, cvik 4/6 | Odpočívej vsedě, dýchej volně. |
| 45:00 | 30 s | Přítahy dlaní k ramenům • série 1/3, cvik 5/6 | Až 6× pomalu. Lokty nech u těla, dlaně vpřed. Přibliž ruce k ramenům a pomalu je spusť. Volitelně s lehkou gumou pod chodidly, jen pokud pevně drží. |
| 45:30 | 30 s | Pauza • série 1/3, cvik 5/6 | Odpočívej vsedě, dýchej volně. |
| 46:00 | 30 s | Otáčení hrudníku • série 1/3, cvik 6/6 | Až 6× pomalu. Chodidla nech na místě. Pomalu otoč hrudník stranou a zpět. Střídej strany bez tahu za koleno. |
| 46:30 | 30 s | Pauza • série 1/3, cvik 6/6 | Odpočívej vsedě, dýchej volně. |
| 47:00 | 30 s | Kroužení rameny • série 2/3, cvik 1/6 | Až 6× pomalu. Zvedni ramena, opisuj jimi pomalé kroužky dozadu a spusť je dolů. Zůstaň sedět. |
| 47:30 | 30 s | Pauza • série 2/3, cvik 1/6 | Odpočívej vsedě, dýchej volně. |
| 48:00 | 30 s | Podsazení pánve • série 2/3, cvik 2/6 | Až 6× pomalu. S chodidly na zemi jemně podsaď a narovnej pánev, ramena nech v klidu. |
| 48:30 | 30 s | Pauza • série 2/3, cvik 2/6 | Odpočívej vsedě, dýchej volně. |
| 49:00 | 30 s | Boxování vsedě • série 2/3, cvik 3/6 | Až 6× pomalu. Vsedě střídavě natáhni paže před sebe a vrať k hrudi. Nedopínej lokty. Bez kroků a kopů. |
| 49:30 | 30 s | Pauza • série 2/3, cvik 3/6 | Odpočívej vsedě, dýchej volně. |
| 50:00 | 30 s | Veslování naprázdno • série 2/3, cvik 4/6 | Až 6× pomalu. Vsedě zpevni trup. Bez závaží přitáhni lokty podél žeber dozadu, stáhni lopatky a předpaž. |
| 50:30 | 30 s | Pauza • série 2/3, cvik 4/6 | Odpočívej vsedě, dýchej volně. |
| 51:00 | 30 s | Přítahy dlaní k ramenům • série 2/3, cvik 5/6 | Až 6× pomalu. Lokty nech u těla, dlaně vpřed. Přibliž ruce k ramenům a pomalu je spusť. Volitelně s lehkou gumou pod chodidly, jen pokud pevně drží. |
| 51:30 | 30 s | Pauza • série 2/3, cvik 5/6 | Odpočívej vsedě, dýchej volně. |
| 52:00 | 30 s | Otáčení hrudníku • série 2/3, cvik 6/6 | Až 6× pomalu. Chodidla nech na místě. Pomalu otoč hrudník stranou a zpět. Střídej strany bez tahu za koleno. |
| 52:30 | 30 s | Pauza • série 2/3, cvik 6/6 | Odpočívej vsedě, dýchej volně. |
| 53:00 | 30 s | Kroužení rameny • série 3/3, cvik 1/6 | Až 6× pomalu. Zvedni ramena, opisuj jimi pomalé kroužky dozadu a spusť je dolů. Zůstaň sedět. |
| 53:30 | 30 s | Pauza • série 3/3, cvik 1/6 | Odpočívej vsedě, dýchej volně. |
| 54:00 | 30 s | Podsazení pánve • série 3/3, cvik 2/6 | Až 6× pomalu. S chodidly na zemi jemně podsaď a narovnej pánev, ramena nech v klidu. |
| 54:30 | 30 s | Pauza • série 3/3, cvik 2/6 | Odpočívej vsedě, dýchej volně. |
| 55:00 | 30 s | Boxování vsedě • série 3/3, cvik 3/6 | Až 6× pomalu. Vsedě střídavě natáhni paže před sebe a vrať k hrudi. Nedopínej lokty. Bez kroků a kopů. |
| 55:30 | 30 s | Pauza • série 3/3, cvik 3/6 | Odpočívej vsedě, dýchej volně. |
| 56:00 | 30 s | Veslování naprázdno • série 3/3, cvik 4/6 | Až 6× pomalu. Vsedě zpevni trup. Bez závaží přitáhni lokty podél žeber dozadu, stáhni lopatky a předpaž. |
| 56:30 | 30 s | Pauza • série 3/3, cvik 4/6 | Odpočívej vsedě, dýchej volně. |
| 57:00 | 30 s | Přítahy dlaní k ramenům • série 3/3, cvik 5/6 | Až 6× pomalu. Lokty nech u těla, dlaně vpřed. Přibliž ruce k ramenům a pomalu je spusť. Volitelně s lehkou gumou pod chodidly, jen pokud pevně drží. |
| 57:30 | 30 s | Pauza • série 3/3, cvik 5/6 | Odpočívej vsedě, dýchej volně. |
| 58:00 | 30 s | Otáčení hrudníku • série 3/3, cvik 6/6 | Až 6× pomalu. Chodidla nech na místě. Pomalu otoč hrudník stranou a zpět. Střídej strany bez tahu za koleno. |
| 58:30 | 30 s | Pauza • série 3/3, cvik 6/6 | Odpočívej vsedě, dýchej volně. |
| 59:00 | 60 s | 6 · Zklidnění | Vsedě uvolni ramena, nech ruce na stehnech a klidně dýchej. |

## Integrační testy

Lokální JUnit na JVM pokrývá 37 testů v devíti třídách. Běh používá čisté funkce ze souboru CoachHealth a náhrady číselných konstant typů aktivit Health Connect. Nepoužívá senzor ani přístup k osobním údajům.

| Scénář | Kontrola |
|---|---|
| Regenerace | ProfileCoachTest ověřuje 3 600 sekund, osobní pásmo, 18 pracovních intervalů a obnovu časovače. |
| Směny | TrainingWeekTest a ProfileCoachTest kontrolují přechod roku, noční směny, volno a změnu rozpisu. |
| Spánek a kroky | Stejný volný den při pěti hodinách spánku znamená odpočinek. Při 13 500 krocích místo intervalů přijde lehká hodina. |
| Práce a rodinná jízda | LifeLoadTest ověřuje odpočinek po těžké práci a sjednocení překrytých časů jízdy a běhu. |
| Koleno | ProfileCoachTest a CombinedCoachTest zachovávají odpočinek při bolesti i přes potvrzenou výdrž. |
| Výpadek a synchronizace | LivePulseTest a LivePanelTest kontrolují stáří a kontinuitu vzorků. PostTrainingTest a GarminBaselineTest kontrolují pozdní synchronizaci, vysoký tep a duplicity. ProfileCoachTest ověřuje pokračování časovače při výpadku. Ze 48 minut pásu se připíše nejvýše 40 minut plánu. |
| Změna profilu | ProfileCoachTest mění cílovou hmotnost a výdrž od pátého dne. První čtyři dny zůstávají stejné. TrainingWindowPlanTest kontroluje kratší okno před spaním. |

### Co ověřit na telefonu

1. Na hodinkách zapnout vysílání tepu přes ANT+. Porovnat průběžný údaj s hodinkami a zobrazeným osobním pásmem. Odpojit signál a ověřit, že zmizí stará hodnota a běží odpočet.
2. Na zamčeném displeji projít změnou intervalu se zapnutým českým hlasem a vibracemi. Po návratu zkontrolovat pauzu, přeskočení a výměnu cviku.
3. Po ukončení synchronizovat Garmin dvakrát. Porovnat skutečnou délku a intenzitu se záznamem a ověřit jediné započtení. Při synchronizaci během tréninku se nesmí změnit právě běžící sestava.
