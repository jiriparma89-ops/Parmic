# Leden 2027 · trénink podle směn

[Podklad od koordinátora](https://github.com/jiriparma89-ops/Parmic/pull/107#issuecomment-8117955570) zahrnuje všech 31 směn. Ranní trvá od 6 do 18 hodin, noční od 18 do 6 hodin. Dovolená je volný den. Dne 6. a 16. ledna po nočních je v plánu spánek a úplný odpočinek.

**Výpočet používá skutečný rozpis a modelové údaje o kondici.** Z telefonu pochází rozpis a údaj 2 482 kcal. Pro reprodukci používá test profil koordinátora 95 → 85 kg za 200 dní a výdrž 60 minut. Dne 1. ledna model předpokládá osm hodin spánku, žádnou další aktivitu ani bolest a dvě zvládnuté hodiny na kole před 4 a 9 dny s hodnocením Akorát. Jde o výstup funkcí coachForToday a trainingWeek ověřený ve WeeklyTrainingTest. Aplikace dál zobrazuje průběžných 30 dní. Test počítá samostatně i 31. den.

![Kalendář podle rozpisu](JANUARY_TRAINING.svg)

| Období | Intervaly | Lehké | Sestavy celkem | Aktivní regenerace | Úplný odpočinek | Minuty včetně regenerace |
|---|---:|---:|---:|---:|---:|---:|
| 1.–30. ledna | 6 | 8 | 14 | 4 | 12 | 920 |
| 1.–31. ledna | 7 | 8 | 15 | 4 | 12 | 980 |
| Kontrola bez směn, 30 dní | 9 | 9 | 18 | 4 | 8 | 1160 |
| 1.–7. ledna | 2 | 1 | 3 | 1 | 3 | 200 |
| 8.–14. ledna | 1 | 2 | 3 | 1 | 3 | 200 |
| 15.–21. ledna | 2 | 1 | 3 | 1 | 3 | 200 |
| 22.–28. ledna | 1 | 3 | 4 | 1 | 2 | 260 |
| 29.–31. ledna | 1 | 1 | 2 | 0 | 1 | 120 |

## Proč se počty změnily

Dřívější podmínka po každé sestavě od 50 minut vyřadila celý další den. Ve 30 dnech volna tak vzniklo 15 sestav. Stejná výdrž s modelovou historií teď dovolí dvě hodiny ve dvou dnech za sebou, pokud druhá bude lehká. Po dvou takových dnech přichází uvolnění nebo volno podle zbývající zátěže. Po třech aktivních dnech následuje úplný odpočinek.

Plán zvažuje každý den i šest předchozích dní. Tabulka pro přehlednost seskupuje sedmidenní úseky od 1. ledna. Zátěž se na jejich hranicích nenuluje. Do plánovaných minut se počítá i uvolnění. To se nepočítá jako zvládnutá hodinová sestava.

- Intervaly zahrnují 5 minut zahřátí, čtyřikrát 5 minut svižně a 3 minuty volně a 3 minuty zpomalení. Potom 20 minut přechodu, cviků s vlastní vahou nebo volitelně gumou, pauz a zklidnění.
- Lehká hodina zachová čas a zvolní tempo. V posilovací části se střídá 20 sekund práce a 40 sekund pauzy.
- Aktivní regenerace znamená 16 minut velmi lehkého pohybu na jediném stroji a 4 minuty uvolnění. Při nepříznivé regeneraci se vynechá.

## Postupný rozvoj

Modelové stropy slouží k plánování, nejsou zdravotní normou ani povinným cílem. Při potvrzené výdrži 60 minut je výchozí rozpočet 220 minut za sedm dní. Dvě dobře zvládnuté hodiny za posledních 14 dní, z toho alespoň jedna za poslední týden, dovolí 260 minut. Při třech takových hodinách za týden a dvou v předchozím stoupne na 280 minut. Při čtyřech a třech na 300 minut. Zvyšování vyžaduje potvrzené výsledky. Budoucí plánované hodiny k němu nestačí.

Denní cíl a trend hmotnosti pocházejí ze společného datovaného profilu. Při příliš krátkém termínu, dosažení cíle, uplynutí termínu nebo obtížném tréninku se růst zastaví a strop klesne na 180 minut. Při rychlém poklesu či nárůstu váhového průměru má přednost kontrola regenerace. Skutečné aktivity, únavu, bolest a spánek posuzuje denní karta před spuštěním. Rozjetý časovač má vlastní uloženou sestavu.

## Denní rozpis

| Leden | Směna | Náplň | Důvod nebo zaměření |
|---:|---|---|---|
| 1. | volno | Intervaly · pás · 60 min | horní část těla vsedě 20 min |
| 2. | volno | Lehké kardio · spinning · 60 min | střed těla vsedě 20 min |
| 3. | volno | Regenerace · pás · 20 min | Po dvou dlouhých sestavách jen 20 min uvolnění. |
| 4. | noční | Odpočinek | Odpočinek před noční |
| 5. | noční | Odpočinek | Spánek mezi dvěma nočními. |
| 6. | volno | Odpočinek | Po noční nejdřív spánek. |
| 7. | volno | Intervaly · spinning · 60 min | kondice vsedě 20 min |
| 8. | ranní | Lehké kardio · pás · 60 min | celé tělo vsedě 20 min |
| 9. | ranní | Regenerace · spinning · 20 min | Po dvou dlouhých sestavách jen 20 min uvolnění. |
| 10. | ranní | Odpočinek | Po třech aktivních dnech dopřej tělu volno. |
| 11. | volno | Intervaly · pás · 60 min | horní část těla vsedě 20 min |
| 12. | volno | Lehké kardio · spinning · 60 min | střed těla vsedě 20 min |
| 13. | volno | Odpočinek | Do týdenního stropu se nevejde ani lehkých 20 minut. |
| 14. | noční | Odpočinek | Odpočinek před noční |
| 15. | noční | Odpočinek | Spánek mezi dvěma nočními. |
| 16. | volno | Odpočinek | Po noční nejdřív spánek. |
| 17. | volno | Intervaly · pás · 60 min | kondice vsedě 20 min |
| 18. | ranní | Lehké kardio · spinning · 60 min | celé tělo vsedě 20 min |
| 19. | ranní | Regenerace · pás · 20 min | Po dvou dlouhých sestavách jen 20 min uvolnění. |
| 20. | volno | Odpočinek | Po třech aktivních dnech dopřej tělu volno. |
| 21. | volno | Intervaly · spinning · 60 min | horní část těla vsedě 20 min |
| 22. | volno | Lehké kardio · pás · 60 min | střed těla vsedě 20 min |
| 23. | dovolená | Odpočinek | Do týdenního stropu se nevejde ani lehkých 20 minut. |
| 24. | dovolená | Intervaly · spinning · 60 min | kondice vsedě 20 min |
| 25. | volno | Lehké kardio · pás · 60 min | celé tělo vsedě 20 min |
| 26. | volno | Regenerace · spinning · 20 min | Po dvou dlouhých sestavách jen 20 min uvolnění. |
| 27. | ranní | Odpočinek | Po třech aktivních dnech dopřej tělu volno. |
| 28. | ranní | Lehké kardio · pás · 60 min | horní část těla vsedě 20 min |
| 29. | volno | Lehké kardio · spinning · 60 min | střed těla vsedě 20 min |
| 30. | volno | Odpočinek | Do týdenního stropu se nevejde ani lehkých 20 minut. |
| 31. | volno | Intervaly · pás · 60 min | kondice vsedě 20 min |

## Kontrola po dokončení a synchronizaci

Výhled čte délku dokončené sestavy z potvrzené historie, i když dnešní karta už ukazuje jen „Dokončeno“. Když Garmin doplní záznamy, přepočítá se výhled nad stejnými minutami jako denní doporučení. Započtou se jen dokončené úseky a překrývající se záznamy zabírají čas jednou.

| Modelový příklad | Započtená zátěž |
|---|---:|
| Hodina v Parmicu a dvě kopie prvních 40 minut z Garminu | 60 min |
| Totéž a dalších 30 minut práce o hodinu později | 90 min |
| Další záznam částečně překrývá konec hodiny a končí o 5 minut později | 65 min |
| Garmin začal o 10 minut dřív a skončil o 10 minut později | 80 min |

U neznámého překryvu se použije vyšší doložený denní součet. Výhled se při pozdním importu přepočte bez přepisování běžící sestavy. Dvě dokončené hodiny ve dvou dnech proto mohou změnit zítřejší návrh na aktivní regeneraci i bez hodinek.
