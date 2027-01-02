---
name: parmic-coaching
description: Kontrola adaptace připravovaného tréninku podle skutečně zvládnuté zátěže, reakcí, směn a zdravotních omezení.
---

# Osobní trenér • revize 2

1. Projdi [projektovou specifikaci](../../docs/PARMIC_DEVELOPMENT_SKILL.md), zdrojový kód trenéra, odborné podklady a testy. Rozliš obecné zásady, osobní omezení a lokální pravidla aplikace. U zdroje zapisuj verzi, použitelnost i meze. Automaticky nepřebírej cizí sestavy.
2. Vyhodnoť skutečné aktivity, aktuální směnu, spánek za 24 hodin, únavu, energii a koleno. Výhled nikdy nezapočítej jako výkon. Nepřičítej stejný pohyb z hodinek podruhé. Nedoplňuj chybějící tep ani spánek.
3. Respektuj omezení od lékaře, bolest, přetížení a nutnost odpočinku. Při bolesti zastavit. Při silné bolesti na hrudi nebo náhlé vážné dušnosti přivolat záchrannou službu. Nevyvozuj diagnózu ani příčinnou souvislost.
4. Pro vhodný den prověř zahřátí, hlavní část, zvolnění, přechod a sérii bezpečných cviků s pauzami. Zkontroluj techniku, polohu, vybavení, tempo řeči a rozsah tepu jen podle dostupných individuálních údajů.
5. Lokální pravidlo v Routine.kt redukuje intenzitu již navržené hodiny, pokud po nejméně dvou ze tří posledních potvrzených sestav 40 + 20 na stejném stroji za posledních 28 dní uživatel následující den uvedl mírnou únavu. Bez rychlých úseků, 20 s cvik a 40 s pauza. Jde o konzervativní volbu aplikace bez klinické validace. Jednorázová reakce nespouští toto pravidlo. Bezpečnostní omezení platí dál.
6. Porovnej skutečně generované výstupy na pásu a kole s různou historií, volno a směny, chybějící údaje a nepříznivou regeneraci. Ověř fáze, délku, srozumitelnost změny, zachování aktivního časovače a soulad hlasu s plánem. Rozliš JVM, emulátor a fyzické zařízení. Soukromá data nesdílej.

Odborné podklady a hranice doporučení najdeš v [revizi podkladů](../../docs/COACH_EVIDENCE.md).

## Rozvoj před dosažením hodiny

- Při porovnávání dokončených sestav kontroluj stroj, délku kardia i posilování samostatně. Změna sady cviků A/B neznamená jinou délku. Aktivní regeneraci nepočítej jako potvrzení kapacity.
- Po dvou hlášeních mírné únavy ze tří srovnatelných dokončení drž délku před dalším zvýšením, zvol lehčí tempo a 20/40 sekund. Nižší bezpečnostní strop má přednost. Ověř v BuildupFeedbackTest opravu hlášení i nesrovnatelný stroj.
- U čtyř technických úseků přehraj čtyři různé kontroly provedení z uložené sestavy. Při ztrátě schopnosti mluvit zpomal, při bolesti skonči. Test textu neověřuje reproduktor ani běh při zamknutí.
- Revize zdrojů 31. 12. 2026 • [CDC, měření intenzity](https://www.cdc.gov/physical-activity-basics/measuring/index.html) popisuje řeč jako orientační ukazatel intenzity. [AAOS, cvičení pro koleno](https://orthoinfo.aaos.org/en/recovery/knee-conditioning-program/) doporučuje necvičit přes bolest a konzultovat ji s lékařem či fyzioterapeutem. Ověřeny veřejné texty, bez přebírání obrázků nebo sestav. Tyto zdroje neurčují osobní tep, pooperační způsobilost ani prahy algoritmu. Držení délky i dávkování intervalů jsou místní heuristiky Parmicu.

## Revize 3 • vlny tempa a vedení okruhu

- Pouze při již povolených intervalech v hodinové sestavě pro kondici či celé tělo nabídni změnu délky úseků 3, 4, 5 a 4 minuty. Mezi nimi a po posledním vždy 4 minuty volně. Se zahřátím 5 minut a zklidněním 3 minuty vznikne 40 minut kardia. Rychlost ani osobní horní mez nezvyšuj. Dávkování je místní návrh aplikace. Při nepříznivé regeneraci a po intervalech má přednost lehký režim.
- Na začátku delších pauz před další sérií a posledním cvikem uveď pořadí podle skutečného kurzoru. Přeskočený cvik nikdy neoznačuj za dokončený. Ověř v WaveCoachTest.
- Kontrola zdrojů 31. 12. 2026 • [NHS sed s oporou](https://www.nhs.uk/live-well/exercise/strength-and-flexibility-exercises/sitting-exercises/) a veřejné ukázky Physitrack pro [rotaci paží](https://www.physitrack.com/exercise-library/how-to-perform-the-band-external-rotation-exercise), [zasunutí brady](https://www.physitrack.com/exercise-library/how-to-perform-the-chin-tuck-exercise-exercise) a [úklon](https://www.physitrack.com/exercise-library/how-to-perform-the-lateral-flexion-stretches). Ověřeny texty provedení, bez kopírování fotografií či videa. Původní ilustrace Parmicu a šetrné úpravy bez odporu nebo tlaku rukou. Úklon zůstává pouze v knihovně. Tyto ukázky nemohou potvrdit individuální zdravotní způsobilost.

## Revize 4 • zatížení z Garminu

- [Health Connect](https://developer.android.com/health-and-fitness/health-connect/data-types) a lokální knihovna 1.1.0, ověřeno 1. 1. 2027. ElevationGainedRecord je přírůstek ve výškových metrech. Oprávnění vyžádat odděleně, polohu nečíst. Při mezerách v úsecích nebo překryvu se tempo ani stoupání nepoužijí jako důkaz vyšší zátěže. Nula v úplném záznamu je odlišná od chybějící hodnoty.
- [CDC, měření intenzity](https://www.cdc.gov/physical-activity-basics/measuring/index.html), znovu ověřeno 1. 1. 2027. Rychlost a terén ukazují vnější zátěž. Pro jednotlivce upřednostni osobní meze, vnímanou námahu a schopnost mluvit. Přesné prahy v GarminEffort.kt jsou lokální heuristiky Parmicu bez klinické validace.
- Včerejší doložený výstup s převýšením, svižná delší aktivita či alespoň dvě minuty souvislých vyšších tepových vzorků mohou pouze zmírnit intenzitu. Při mezerách nad minutu začínej řadu znovu. Rozmezí pro spinning nepřenášej na venkovní cyklistiku. Včerejší data ověř v GarminEffortTest, včetně zachování délky, přeskočení duplicit a přednosti zdravotních omezení. Nevyvozuj zdravotní závěry a nezapočítej další kalorie ani minuty.

## Revize 5 • reakce za týden oproti předchozím třem týdnům

- Z pozorování po jediném zaznamenaném sportu denně porovnej stejný druh v posledních 7 a předchozích 21 dnech. Vynechej smíšené dny a chybějící spánek. Při dvou a více nepříznivých reakcích v nadpolovičním podílu tento týden a méně než polovině z alespoň tří starších pozorování zvol lehčí tempo. Uveď oba poměry. Nepříznivý signál zahrnuje krátký následný spánek, hlášenou únavu, málo energie nebo potíže s kolenem. Příčinu nelze z časové následnosti určit. Samotné pravidlo nezakazuje trénink, nepřidává minuty ani kalorie a nevyřazuje jiné bezpečnostní kontroly.
- Vychází z dřívější [rešerše NZIP, CDC a NHS](../../docs/COACH_EVIDENCE.md) o postupné zátěži a orientační zkoušce řečí. Hlas při volném úseku před dalším tempem připomene zkoušku řečí a před zklidněním již nenavádí ke zrychlení. Časová okna a počty reakcí jsou konzervativní heuristiky Parmicu bez klinické validace. Ověřit v ReactionTrendTest a zvlášť poslechem na telefonu.

## Revize 6 • hlášení i při výpadku měření

- Porovnání 7 a 21 dní dál vyžaduje doložený spánek. Samostatně zkontroluj dvě poslední jednoznačné aktivity stejné kategorie v předchozích sedmi dnech. Pokud po obou následující den existuje hlášení únavy, malé energie nebo bolesti, zmírni automatické tempo bez přidávání minut. Uveď skutečně hlášené příznaky. Chybějící hlášení nedokládá dobrou regeneraci. Samotné doplnění spánku neruší hlášení.
- Místní konzervativní pravidlo bez klinické validace vychází z omezení v revizích 2 a 5. Neurčuj příčinu potíží. Zachovej přednost aktuální bolesti, výrazné únavy a běžící sestavy. Ověř v ReactionTrendTest včetně duplicit a opravy hlášení.

## Revize 7 • poměr tempa a uvolnění během 40 + 20

- Nejprve ověř dnešní bezpečnost a schválení intervalů. Na pásu a kole posuzuj samostatně jen potvrzené intervalové hodiny 40 + 20 za 28 dní označené „akorát“ či „příliš lehké“. Regenerační, přeskočené či nenahlášené výkony, hodinky a kalendář samy o sobě postup nepotvrzují. Po těžkém hodnocení či hlášených potížích následující den nezařazuj dřívější sestavy jako důkaz pro zvýšení. Nepředpokládej dobrou regeneraci z chybějícího hlášení.
- Při již schválené hodině začni čtyřmi cykly 2 + 6 minut. Po jedné dobře hodnocené intervalové hodině za 14 dní lze přejít na 3 + 5. Dvě s odstupem nejméně týdne dovolí 4 + 4. Alespoň tři během nejméně 14 dní dovolí původních 5 + 3 nebo vlnu. Zachovej 5 minut zahřátí, 3 minuty zvolnění, osobní hranice, konverzační námahu a 20 minut silového bloku. Žádné postupné zrychlování stroje.
- Prahy jsou místní heuristika pro dávkování zátěže, nikoli fyziologické měření. Obecný rámec vychází z dřívější [rešerše NZIP, CDC a NHS](../../docs/COACH_EVIDENCE.md). Ověř v TempoProgressTest včetně střídání strojů, lehčí varianty, hlasu a neměnného spuštěného plánu.

### Osm týdnů v Tréninku
Porovnávej čas potvrzených sestav ve dvou 28denních obdobích. Záznamy se stejnou identitou započti jednou, podrobný záznam má přednost před starším denním souhrnem. Nezapočítej běžící ani přeskočené sestavy a nepřičítej souběžnou aktivitu hodinek. Minuty ukazují objem včetně pauz. Samy neprokazují změnu fyzické kondice. Ověř v obou motivech a otevři i týden bez záznamu.
