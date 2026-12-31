# Ověření podkladů pro oba poradce • revize 1, 31. 12. 2026

Kontrola veřejných doporučení vývojářem. Nejde o individuální lékařské posouzení. Při další aktualizaci znovu ověř zdroj, cílovou skupinu a rozpory a uveď, které chování aplikace se změnilo. Webové texty ani zdravotní data uživatele se do služby třetí strany neposílají.

## Zátěž

- [NZIP a ČLS JEP, 13. 12. 2021](https://www.nzip.cz/clanek/732-lecba-obezity-pohybova-aktivita) doporučují postupnou, snesitelnou zátěž při redukci. Uvedené délky jsou orientační. Při omezení kolene má přednost individuální doporučení odborníka.
- [CDC](https://www.cdc.gov/physical-activity-basics/measuring/index.html) a [NHS pro dospělé 19 až 64 let](https://www.nhs.uk/live-well/exercise/physical-activity-guidelines-for-adults-aged-19-to-64/) se shodují v použití řeči pro orientační posouzení námahy. Při střední intenzitě lze mluvit, zpěv už je obtížný. Na lehký den volíme pohodlnou konverzaci. Z řeči nevyvozuj tep ani diagnózu.
- Pravidlo dvou reakcí ze tří za 28 dní je místní konzervativní heuristika Parmicu pro návrh lehčí hodiny. Není lékařskou hranicí ani důkazem příčiny únavy. Ověř v RepeatedMildTest i chybějící reakce, jiný stroj a rozjetý časovač.

## Obědy

- [NZIP, 21. 8. 2023](https://www.nzip.cz/clanek/1464-skladovani-potravin-v-chladnicce) rozlišuje teplotní zóny a uložení syrových surovin. Dodrž konkrétní pokyny na obalu a odděl syrové maso od připravených porcí.
- [FSA o chlazení](https://www.gov.uk/government/publications/how-to-chill-freeze-and-defrost-food-safely/how-to-chill-freeze-and-defrost-food-safely) a [ohřevu](https://www.gov.uk/government/publications/cooking-your-food/cooking-your-food) doporučuje rychlé zchlazení do dvou hodin, zbytky spotřebovat do 48 hodin a ohřívat jen jednou. Automatické páry LunchPrep vynechávají rýži. Kratší limit konkrétní suroviny má vždy přednost.
- Zkontroluj jednu porci na datum, dvě na vaření a žádnou třetí v nákupu. Ověř denní cíle a změnu směny v LunchPrepTest a SharedMenuTest. Aplikace nemá čidlo teploty ani důkaz, že se včera opravdu vařilo.

## Porovnání jídel • revize 2
Při kontrole 31. 12. 2026 jsme porovnali články NZIP o [tucích](https://www.nzip.cz/clanek/1416-tuky-lipidy-mastne-kyseliny), [bílkovinách](https://www.nzip.cz/clanek/1415-bilkoviny-proteiny) a [sacharidech](https://www.nzip.cz/clanek/1414-sacharidy-a-vlaknina). Pro pořadí návrhů používá aplikace stejné orientační váhy 9/4/4 kcal na gram jako při výpočtu cíle. Nemění tím energii uložených jídel. Porovnání až 96 variant a jeho prahy jsou technická volba Parmicu. Doporučení o tempu řeči jsme znovu ověřili v CDC a NHS. Otáčky a rychlost přebírá hlas z návrhu konkrétní fáze, nejde o měření hodinek.

### Revize 31. 12. 2026 • lokální preference
[NICE NG246](https://www.nice.org.uk/guidance/ng246/chapter/Physical-activity-and-diet) doporučuje přizpůsobit výběr chutím, okolnostem i rodinným financím. [WHO](https://www.who.int/news-room/fact-sheets/detail/healthy-diet) a [NHS Eatwell](https://www.nhs.uk/live-well/eat-well/food-guidelines-and-food-labels/the-eatwell-guide/) zdůrazňují pestrost uvnitř skupin i mezi nimi. Kontrolováno na veřejných stránkách. Vlastní interpretace v MealFeedback a BalancedMeals. Žádný z těchto zdrojů nestanoví koeficienty skóre, hranici dvou reakcí ani dobu platnosti. Bez stahování osobních dat či importu textů a fotografií.
