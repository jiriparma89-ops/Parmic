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
