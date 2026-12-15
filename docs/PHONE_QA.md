# Parmic Preview na zkušebním telefonu

**Stav k 15. 12. 2026 — všechny scénáře čekají na ověření.** Níže jsou očekávané výsledky. [Přehled sestavení](PREVIEW_QA_2026-12-14.md) pomůže vybrat kandidáta. Před testem zkontrolujte, které změny konkrétní APK obsahuje. Funkci chybějící v dané verzi označte jako blokovanou.

Použijte testovací telefon, fiktivní deník, rozpis bez osobních údajů a vlastní testovací účty. Nastavte češtinu a pásmo Europe/Prague. Zapište datum a čas. Dnes označuje místní kalendářní den. Pro porovnání s Garmin Connect je nutný skutečný zdroj Garmin. Simulované záznamy dokládají jen práci s Health Connect. Do veřejných hlášení nedávejte zdravotní záznamy, fotografie, přístupové údaje ani obsah soukromých deníků.

## 1. Aktualizace a kontrola historie

| ID | Postup | Očekávaný výsledek |
|---|---|---|
| U1 | Před instalací porovnejte na obou APK balíček, verzi, versionCode a otisk SHA-256 podpisového certifikátu. Ověřte také součet souboru proti zveřejněnému součtu. | Obě mají balíček `cz.parma.fit.preview`, stejný certifikát a nové APK má vyšší versionCode. Každý soubor odpovídá svému kontrolnímu součtu. Při neshodě zastavte test bez odinstalace. |
| U2 | Ve starší verzi uložte dvě různá jídla, dnešní SD, zítřejší N, plán 20 min a podle dostupnosti cíl a dvě vážení. Poznamenejte hodnoty, dny a stav oprávnění. Zavřete a znovu otevřete aplikaci. Spusťte aktualizaci a nejprve ji zrušte v Androidu. | Verze, obsah, počet záznamů a oprávnění zůstanou stejné. |
| U3 | Spusťte instalaci prověřeného APK přes stávající aplikaci. Po potvrzení v Androidu otevřete Preview dvakrát. Porovnejte celý obsah z U2 včetně jednotek, dat a oprávnění. | Nová verze se otevře bez pádu. Každý záznam je čitelný právě jednou a na správném místě. Změnu oprávnění zdokumentujte. Druhá instalace vedle původní není úspěšný upgrade. |
| U4 | Odděleně na starší verzi použijte kontrolu vydání v aplikaci. Potřebujete skutečné novější Preview v Releases. Přerušte stahování, poté pokus zopakujte. | Neúplný soubor se nenabídne instalátoru. Při úspěchu odpovídá kanál, balíček, podpis a verze. Instalaci potvrzuje uživatel. Zopakujte porovnání U3. Bez vydání ponechte U4 blokované. |
| N1 | V sestavení s N18 si poznamenejte souhrn U2 před aktualizací a porovnejte jej po U3. Otevřete kontrolu dvakrát a zavřete ji. | Kontrola jen čte deník a oprávnění. Počty odpovídají U2. Zobrazení nezmění obsah, nevyžádá oprávnění, nenabídne automatickou opravu a neukáže souhrn na zamčené obrazovce. |
| N2 | Zvlášť vyzkoušejte první instalaci bez srovnání, prázdný deník, odebrané oprávnění a testovací sestavení s nečitelným záznamem. Nepoškozujte instalaci se skutečnými daty. | Chybějící srovnání, skutečná nula, nečitelná data a chybějící přístup se dají odlišit. Bez podkladu se nezobrazí potvrzení shody. Nic se nemaže ani neodesílá. |

Při ztrátě dat, rozdílu podpisů, nevysvětleném přepsání historie nebo přenosu bez souhlasu zastavte vydání. Zachovejte původní instalaci a lokální důkazy. Nečistěte data a nezkoušejte vynutit downgrade.

## 2. Health Connect, směny a trénink

| ID | Postup | Očekávaný výsledek |
|---|---|---|
| G1 | Po synchronizaci hodinek porovnejte stejný uzavřený den v Garmin Connect, Health Connect a Parmic. Zaznamenejte čas čtení, čas záznamu, zdroje a prioritu. Opakujte po synchronizaci opožděné aktivity. | Parmic odpovídá agregaci Health Connect. Garmin se uvádí jen u doloženého zdroje. Čas načtení je odlišen od času záznamu. Rozdíl proti Garminu vyčíslete a ověřte po obnovení. |
| G2 | Na izolovaném dni připravte 300 a 500 kroků v různých hodinách. Přidejte stejných 300 ze druhého zdroje ve stejném intervalu. Rychle přepínejte mezi dny. | Při deduplikované hodnotě 800 v Health Connect je v Parmic 800. Křivka končí na denním součtu. Při rozporných hodinách se místo zavádějícího grafu zobrazí vysvětlení. Starší odpověď nepřepíše nový den. |
| G3 | Porovnejte den bez záznamů se skutečnou naměřenou nulou. Odeberte pouze oprávnění ke krokům a ponechte spánek. Vraťte se do aplikace. | Odliší se chybějící data, naměřená nula a chybějící souhlas. Starý graf zmizí a povolený spánek zůstane dostupný. |
| S1 | Vyfotografujte řádek s očíslovanými dny 1–14, postupně R, N, SD, D, prázdnou buňkou a nečitelným znakem. Do pátého dne předem uložte R. Zkontrolujte náhled, zrušte jej, poté opakujte s ruční opravou a potvrzením. | Zrušení nic nezmění. SD končí ve 14 h, D je dovolená bez směny. Doplnění volna nezasáhne dříve uloženou ranní ani ruční opravu. Nejasný den vyžaduje kontrolu. |
| S2 | Zopakujte import s dvojím číslem 12, poté s prohozenými 12 a 13 a nakonec bez čísla 6. | Nejednoznačná hlavička nevede k tichému posunu směn. Chybějící den se automaticky nedoplní. Po opětovném otevření sedí měsíc i data. |
| H1 | Připravte spánek od 22 h do 6 h a druhou relaci od 10 h do 12 h v den probuzení. Vložte kopii první relace z dalšího zdroje. | Na dni probuzení je 10 hodin zaznamenaných intervalů včetně bdění. Předchozí večer se nezapočte podruhé. Zdroj posledního záznamu odpovídá druhé relaci. |
| H2 | Otevřete den se skutečnými fázemi, např. 40 minut REM, pak den bez fází. Porovnejte sedm dní včetně chybějícího dne. | Uvedené fáze odpovídají zdroji. Chybějící fáze se nedopočítávají. Den bez záznamu se odlišuje od nuly. Změna záznamu se nevydává za čas synchronizace hodinek. |
| T1 | Před 10 h bez únavy, bolesti nebo krátkého záznamu spánku nastavte včera V, dnes postupně R, SD, D, V, N. Povolte čtení aktivit a použijte den bez aktivity či plánu. Pak nastavte včera N a dnes V. | R dovolí lehký pohyb nejdřív v 19 h, SD v 15 h, D a V v 10 h. Před noční a po ní má přednost odpočinek. Doporučení obsahuje důvod. |
| T2 | Uložte vlastní plán. Zvolte „Dnes odpočívat“, obnovte aplikaci a vraťte doporučení. Zaznamenejte dnešní aktivitu, obnovte údaje a poté odeberte přístup k aktivitám. | Odmítnutí přežije restart bez smazání plánu. Po aktivitě se další zátěž nepřidá. Bez oprávnění je stav výslovně neověřený. Plán se nevydává za splněný trénink. |
| T3 | Připravte dvě stejně možné aktivity pro jediný plán a vzorky tepu z jiného zdroje. Poté zopakujte s jedinou odpovídající aktivitou a tepem ze stejného zdroje. | Nejednoznačná shoda se nepotvrdí automaticky. Cizí tep se nepřipojí. U jediné shody ověřte délku a průměr jen ze vzorků během aktivity. |

## 3. Výživa, hmotnost a plocha

| ID | Postup | Očekávaný výsledek |
|---|---|---|
| E1 | Rozepsané jídlo ponechte v editoru. Spusťte skener, zrušte jej, poté načtěte EAN a zavřete dialog bez odeslání. Vyzkoušejte také ruční vstup 4006381333932. | Skener pouze vyplní kód. Před potvrzením nevznikne dotaz na Open Food Facts. Chybná kontrolní číslice se odmítne. Deník a rozepsané jídlo zůstanou beze změny. Síťovou část posuzujte podle testovacího protokolu požadavků. |
| E2 | Ručně zadejte platný EAN z obalu. Odešlete jej nejprve offline a pak online. U výrobku s údaji na 100 g ověřte 150 g. | Po chybě lze pokračovat ručně. Výsledek uvádí zdroj a odpovídá 1,5násobku hodnot na 100 g po zaokrouhlení. Chybějící údaje či rozdíly proti etiketě zkontrolujte před uložením. Pouhé předvyplnění nezapíše jídlo. |
| M1 | Při rozepsaném jídle nastavte 100 g vařené rýže v zásobách, plán na tři dny, jednu večeři s rýží po 150 g ve dvou porcích a všechna ostatní jídla bez rýže. Poté změňte počet porcí na jednu. | Nákup rýže klesne z 200 g na 50 g. Zásoba zůstane 100 g. Rozepsané jídlo i deník jsou beze změny. |
| V1 | Zadejte za tři různé dny minulého sedmidenního období 80 kg a za dva dny aktuálního 79,5 kg. Přidejte třetí den s 79,5 kg a opravte jej na 79,8 kg. | Nejprve chybějí data pro trend. Po opravě jsou průměry 80 a 79,6 kg. Oprava nezaloží duplicitní měření. |
| W1 | Přidejte widget před souhlasem, povolte jej v aplikaci, načtěte dnešek a upravte směnu. Otevřete včerejšek a vraťte se na plochu. | Bez souhlasu se data nezobrazí. Po povolení je vidět dnešní datum, směna, počet kroků a čas čtení. Včerejší údaj nenahradí dnešní. |
| W2 | Odeberte přístup ke krokům a vraťte se do aplikace. Na testovacím telefonu ověřte po obnovení také změnu místního dne a pásma. Vypněte zobrazení na ploše. | Po obnovení nezůstanou neplatné kroky označené za dnešní. Po vypnutí widget skryje kroky i směnu. |

## Třetí etapa

Pro N18 použijte [Preview 0.6.3 (9)](https://github.com/jiriparma89-ops/Parmic/actions/runs/49439619390) a následně [0.6.4 (10)](https://github.com/jiriparma89-ops/Parmic/actions/runs/49439783419). V první verzi před instalací nové klepněte na **Kontrola historie před a po aktualizaci → Uložit souhrn**. V druhé verzi porovnejte výsledek i původní záznamy. Při přechodu přímo z 0.6.2 žádný souhrn ještě neexistuje. Bez výchozího souhrnu nelze zachování dat automaticky vyhodnotit.

| ID | Postup | Očekávaný výsledek |
|---|---|---|
| F1 | Vyberte fotku obalu s textem „ovesné vločky“. Otevřete kontrolu surovin, zrušte ji a pak zkuste 50 g. | Rozpoznání v telefonu neodešle fotografii. Zobrazené shody ověřte, gramáž se neodhadne sama. Zrušení nic nezapíše. |
| M2 | Upravte oběd sedmého dne a uložte. Zkraťte plán na jeden den, uložte a vraťte sedm dní. | Uložený sedmý den se neztratil. Nákup počítá všechny porce vybraných dnů, denní souhrn jen jednu porci každého jídla. |
| V2 | Zadejte čtyři měření v každém ze čtyř týdnů. Ověřte rovnoměrný pohyb k cíli a poté změňte směr cíle. | U stabilního trendu v povoleném rozsahu je vidět interval týdnů. Při pohybu od cíle odhad chybí, měření zůstávají. |
| G4 | Přepněte na měsíc, klepněte na den grafu, otočte telefon a stiskněte Dnes. | Otevře se správný den, volba přežije otočení, Dnes vrátí denní přehled. |
| T4 | Nastavte vlastní rozmezí pro chůzi, zapněte únavu a pak bolest kolene. Porovnejte synchronizované vzorky se zdrojem. | Únava či bolest vede k odpočinku. Podíl vzorků v rozmezí není vydáván za dobu v zóně ani za živý tep. |

## Záznam jednoho pokusu

Pro každý scénář vyplňte vlastní řádek. Výsledek může být **prošlo**, **selhalo**, **blokováno** nebo **neprovedeno**. Při blokaci uveďte konkrétní chybějící předpoklad.

| ID | Datum, čas a pásmo | Telefon, Android, Health Connect | Verze, versionCode, commit, zdroj APK | Oprávnění a vstupy | Pozorovaný výsledek | Stav a důkaz či překážka |
|---|---|---|---|---|---|---|
| | | | | | | |
