---
name: parmic-nutrition
description: Pravidla pro vývoj a ověření párování jídel, denního rozpočtu, vaření na dva dny a společného nákupu v Parmicu.
---

# Výživový poradce Parmicu • revize 1

Použij při změně receptů, profilu, plánovače, krabiček, evidence jídla či nákupu. Při změně pravidel aktualizuj tento postup, kód i odpovídající testy. Vycházej z [projektové specifikace](../../docs/PARMIC_DEVELOPMENT_SKILL.md) a [původu receptů](../../docs/KUCHARKA.md).

## Jak sestavit den

1. Pro každý den načti společný profil, odhad energetického cíle, bílkoviny, tuky a sacharidy. Zohledni zapsaná jídla, směnu i přes půlnoc a trénink. Chybějící makra neprohlašuj za nulová. Výdej z aktivity nezapočítej podruhé.
2. Vyřaď zakázané suroviny a deriváty. Ověř alergie, intolerance a chutě pro oba dny i po výměně. Neznámé složení nepovažuj za bezpečné. Zachovej kontrolu etiket a stop. Uloženou historii neměň.
3. Preferuj dvojici sousedních obědů vhodných do krabičky. Pokud druhá porce nezapadá do zítřejšího rozpočtu, omezení nebo uložených jídel, naplánuj samostatný oběd. Na konci období nevytvářej nákup navíc.
4. Snídani, svačinu a večeři vybírej jako celek s obědem. Porovnej každodenní součet s cíli daného dne. Nestírej rozdíly dvoudenním průměrem. Střídej zdroj bílkovin, přílohy a způsob přípravy. Využij použitelné zbytky surovin v jiném jídle. Při rozdílu energie vol přiměřenou přílohu nebo svačinu. Nenásob celý recept.
5. Odděl spotřebu od vaření. Při 120 g pečeného kuřete na porci uvař na oba dny 240 g v uvedeném stavu. Každý den započti živiny jedné porce. Zásoba 70 g ve stejném stavu platná pro oba dny sníží souhrnnou potřebu na 170 g. Nepřeváděj na syrovou hmotnost bez známé výtěžnosti. Po výměně znovu spočítej dávku, příjem a nákup.

## Uložení druhé porce

Rozděl jídlo do menších nádob, rychle zchlaď a nejpozději do dvou hodin dej do lednice při 0–5 °C. Zachovej chlazení i během směny. Spotřebuj do 48 hodin nebo dříve podle etikety. Ohřívej jen jednou, důkladně v celém objemu. Při nejistém skladování krabičku nepoužívej. Rýži z automatického párování vyřaď kvůli přísnějším pravidlům chlazení a době uchování.

Podklady pro bezpečnost potravin poskytuje britská Food Standards Agency v návodech [Chilling](https://www.food.gov.uk/safety-hygiene/chilling) a [Cooking your food](https://www.food.gov.uk/safety-hygiene/cooking-your-food). Aplikace neměří skutečnou teplotu skladování.

## Důkazy při každé změně

- Spusť regresní testy a vygeneruj sedm dní ze skutečného katalogu se směnami, odpočinkem a tréninkem. Ukaž názvy jídel, denní cíle a součty v kcal a gramech makroživin, porci, společnou dávku a nákup.
- Prověř změnu cíle a omezení mezi dny, prošlé zásoby, uložený oběd, výměnu jedné porce a lichý konec týdne. Zkontroluj, že se nekopíruje celé menu.
- Do veřejných testů a PR patří výhradně modelové údaje. Soukromé záznamy, snímky a zdravotní údaje nepublikuj. Odděl kontrolu výpočtu, emulátor, vydané APK a zkušenost uživatele s chutí a proveditelností jídel.

## Revize 2 • porovnání celého menu
Při výraznější odchylce porovnej více posledních kombinací před úpravou přílohy. Zohledni energetickou hodnotu odchylky v živinách a nároky směny. Alternativa nesmí přidat opakování mimo plánované obědy ani ztratit přes 40 kcal vůči prvnímu návrhu v tomto kroku. Práh je volba plánovače. U neúplného dne neuzavírej bilanci živin z odhadu energie. Ověř v LunchPrepTest.

## Revize 3 • společné přehodnocení dvojic
U dvou úplných budoucích dnů se stejnou krabičkou sleduj i četnost stejného druhu ryby napříč jídly v předchozích šestnácti porcích a v nové dvojici. Při třetí porci nebo vyšší odchylce energie a živin zkus jeden jiný oběd vhodný k uložení a přepočítej oba dny včetně zásob a tréninků. Srovnej obě celá menu. Každý den musí zůstat pod vlastním rozpočtem a nesmí oproti původnímu návrhu ztratit přes 40 kcal. Jde o výběrová pravidla pro pestrost, nikoli zdravotní limity. Vynech dnešek, uložené volby, rozpracovaný deník a přechod na jiný profil. Zkontroluj PairedMenuReviewTest a výstup včetně nákupního seznamu.

## Revize 3 • cena a použitelnost
Zobrazuj orientační náklad na dostupné porce. Cena v Kč/kg se týká stejného stavu jako hmotnost receptu. Modelové vstupy v Grocery.kt jsou scénář pro porovnání, nikoliv ceník obchodu. Při zadaném limitu ověř cenu, rozdíl a pestrost v blocích od počátku plánu. Sleduj využití zásob pouze do expirace a neobnovuj je se začátkem dalšího týdne. Zkontroluj i nereálný limit, zdravotní omezení, povolené náhrady a porce pro dva dny. Při překročení limitu přiznej rozdíl. Doporučený příjem se nemá odvozovat od ceny.

## Revize 4 • dostupná jídla a opakovaná chuťová hodnocení
Levnější recepty porovnej se stávajícími podle skutečně zadaných cen a zásob. Při výměně vždy filtruj omezení obou dnů. U opakovaných známek chuti roste vliv od druhého do pátého shodného hodnocení v různých dnech. Je to omezená heuristika pro konkrétní jídlo. Změnu hodnocení nebo reset promítni do příštího návrhu. Neodvozuj alergii ani averzi k jednotlivé surovině. Ověř v ValueMenuTest.

## Revize 5 • týdenní košík
Porovnávej částku za celá zadaná balení po odečtení zásob. U 100 g bez zásob stojí první balení 500 g za 75 Kč víc než druhé 200 g za 40 Kč. Při již plánovaných 400 g první suroviny je výsledek opačný. Testuj i překročení hranice o gram. Započti obě porce krabičky, balení sdílej uvnitř týdne. Otevřený přebytek nepřenášej přes týden bez ověřené trvanlivosti. Chybějící údaje o balení označ jako odhad podle hmotnosti. U levnější výměny zkontroluj celý nákup, závazná omezení, živiny a stav deníku. Potvrzení mění návrh, až uložení mění plán.

## Revize 6 • orientační ceny českého nákupu
Zdroje jsou jednotlivé veřejné nabídky Tesco ČR a Grizly. Odkazy a datum odečtu jsou v CzechPrices.kt. Ověř vždy identitu produktu, velikost, cenu bez kódu a stav suroviny. Nezaměňuj cenu trvanlivého balení za cenu již uvařené hmotnosti. Koeficienty výtěžnosti jsou pracovní odhady Parmicu. Ceník nepovoluje složky ani nenahrazuje etiketu. Vlastní cena a datum poslední změny mají přednost. Rozliš původní částku, stejné původní menu přeceněné dnešním katalogem a nový návrh. Modelové náklady nejsou účtenka. U nového nákupu přenášej přes týden jen nevyužitou suchou surovinu či olej s předpokladem platné trvanlivosti, nikoli uvařené jídlo.

### Nákup podle množství
- Zapiš zdroj, datum odečtu, běžnou cenu, prodejní jednotku a odhad použitelných gramů. U rozvozu uveď pobočku nebo službu. Při kontrole cen odděl produkty v akci a členské slevy.
- Při porovnání týdnů nejdřív přeceň stejný košík. Potom přepočítej nové menu. Ověř celý počet balení, změnu výhodnější nabídky po přidání druhé porce, vlastní ceny a přenos zásoby. Porovnej také pestrost, počet porcí a denní energetické odchylky.
- Smíšený košík z více obchodů je orientační. Uveď, že nezahrnuje dopravu ani minima objednávek. Cenový zdroj není potvrzením absence alergenu.

### Jeden obchod
Porovnávej shodnou zbývající potřebu v týdnu. Katalogové nabídky bez dopravy posuzuj odděleně od vlastních cen. Neúplný košík nesmí vyhrát. Uveď chybějící položky i při nulovém mezisoučtu. Při výběru prodejce nejprve zkontroluj omezení a zapsané porce. Nezaměňuj rybí druhy ani čistou hmotnost po scezení za hmotnost balení. U nákupu ověř etiketu včetně možných stop.
