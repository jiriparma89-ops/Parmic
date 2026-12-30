package cz.parma.fit

import kotlin.math.roundToInt

// Rounded reference estimates per 100 g, USDA FoodData Central, SR Legacy.
// Weights refer to the prepared ingredients named here. Oil is included only when listed.
internal enum class PantryItem(val label: String, val energy: Int, val protein: Double, val carbs: Double, val fat: Double) {
    RICE("Vařená bílá rýže", 130, 2.7, 28.2, 0.3),
    CHICKPEAS("Vařená cizrna", 164, 8.9, 27.4, 2.6),
    TOMATO("Rajčata", 18, 0.9, 3.9, 0.2),
    POTATO("Vařené brambory", 87, 1.9, 20.1, 0.1),
    CUCUMBER("Okurka", 15, 0.7, 3.6, 0.1),
    YOGURT("Bílý plnotučný jogurt (mléko)", 61, 3.5, 4.7, 3.3),
    OATS("Ovesné vločky (oves)", 379, 13.2, 67.7, 6.5),
    BANANA("Banán bez slupky", 89, 1.1, 22.8, 0.3),
    APPLE("Jablko se slupkou bez jádřince", 52, 0.3, 13.8, 0.2),
    EGG("Vejce natvrdo bez skořápky", 155, 12.6, 1.1, 10.6),
    RYE("Žitný chléb (lepek)", 259, 8.5, 48.3, 3.3),
    LENTILS("Vařená čočka", 116, 9.0, 20.1, 0.4),
    CHICKEN("Pečené kuřecí prso bez kůže", 165, 31.0, 0.0, 3.6),
    OIL("Olivový olej", 884, 0.0, 0.0, 100.0),
    COTTAGE("Cottage 4 % tuku (mléko)", 98, 11.1, 3.4, 4.3),
    SEEDS("Slunečnicová semínka loupaná", 584, 20.8, 20.0, 51.5),
    // USDA FoodData Central SR Legacy: prepared form, no added salt or fat.
    CARROT("Syrová mrkev", 41, 0.9, 9.6, 0.2),
    BROCCOLI("Vařená brokolice", 35, 2.4, 7.2, 0.4),
    BUCKWHEAT("Vařená pohanka", 92, 3.4, 19.9, 0.6),
    BLUEBERRY("Čerstvé borůvky", 57, 0.7, 14.5, 0.3),
    SALMON("Pečený losos atlantský z chovu", 206, 22.1, 0.0, 12.4),
    MUSHROOM("Vařené žampiony", 28, 3.6, 5.3, 0.5),
    SWEET_POTATO("Pečený batát bez slupky", 90, 2.0, 20.7, 0.2)
}

internal enum class Dinner(val label: String, private val instructions: String, val grams: Map<PantryItem,Int>, private val prep:Int?=null) {
    BOWL("Rýžová miska", "Rajčata nakrájej. Smíchej s teplou rýží a cizrnou.",
        mapOf(PantryItem.RICE to 160, PantryItem.CHICKPEAS to 120, PantryItem.TOMATO to 100)),
    SALAD("Cizrnový salát", "Nakrájej zeleninu, vmíchej cizrnu a spoj jogurtem.",
        mapOf(PantryItem.CHICKPEAS to 160, PantryItem.TOMATO to 120,
            PantryItem.CUCUMBER to 100, PantryItem.YOGURT to 80)),
    POTATOES("Brambory s okurkovým dipem", "Nastrouhej okurku a vmíchej do jogurtu. Podávej s bramborami a cizrnou.",
        mapOf(PantryItem.POTATO to 200, PantryItem.CUCUMBER to 100,
            PantryItem.YOGURT to 100, PantryItem.CHICKPEAS to 100)),
    OAT_BOWL("Vločky s jogurtem a banánem", "Vločky vmíchej do jogurtu, nech v chladu změknout a přidej plátky banánu.",
        mapOf(PantryItem.OATS to 70, PantryItem.YOGURT to 180, PantryItem.BANANA to 100)),
    FRUIT_YOGURT("Banánová rýže", "Uvařenou rýži nech krátce zchladnout a hned promíchej s rozmačkaným banánem a jogurtem.",
        mapOf(PantryItem.RICE to 180, PantryItem.BANANA to 120, PantryItem.YOGURT to 150)),
    SHIFT_BOX("Bramborový salát na směnu",
        "Vychladlé brambory a okurku nakrájej, promíchej s jogurtem. Krabičku uchovej v chladu.",
        mapOf(PantryItem.POTATO to 230, PantryItem.CUCUMBER to 100, PantryItem.YOGURT to 110)),
    OAT_PATTIES("Bramborové placičky s jogurtem",
        "Brambory rozmačkej, vmíchej vločky a lžíci jogurtu. Nech 5 minut odležet. Vytvaruj tenké placičky, opeč je z obou stran na suché nepřilnavé pánvi a podávej se zbylým jogurtem.",
        mapOf(PantryItem.POTATO to 200, PantryItem.OATS to 35, PantryItem.YOGURT to 100)),
    TOMATO_POTATO_BOWL("Brambory s rajčaty a jogurtem",
        "Uvařené brambory ohřej, rajčata a okurku nakrájej. Podávej se studeným jogurtem jako dip.",
        mapOf(PantryItem.POTATO to 250, PantryItem.TOMATO to 150,
            PantryItem.CUCUMBER to 100, PantryItem.YOGURT to 150)),
    APPLE_OATS("Jablečná ovesná kaše", "Vločky povař ve vodě, vmíchej nastrouhané jablko a přidej jogurt.",
        mapOf(PantryItem.OATS to 65, PantryItem.APPLE to 150, PantryItem.YOGURT to 120)),
    EGG_SPREAD("Chléb s vajíčkovou pomazánkou", "Vejce rozmačkej s jogurtem. Namaž na chléb a přidej okurku. Uchovej v chladu.",
        mapOf(PantryItem.RYE to 80, PantryItem.EGG to 50, PantryItem.YOGURT to 30, PantryItem.CUCUMBER to 80)),
    APPLE_CUP("Jogurt s jablkem do skleničky", "Jablko nakrájej do jogurtu, zasyp vločkami. Uzavři a uchovej v chladu.",
        mapOf(PantryItem.YOGURT to 140, PantryItem.APPLE to 100, PantryItem.OATS to 20)),
    LENTIL_EGG("Čočka s vejcem a chlebem", "Vařenou čočku prohřej, přidej půlky vejce. Podávej s chlebem a okurkou.",
        mapOf(PantryItem.LENTILS to 220, PantryItem.EGG to 100, PantryItem.RYE to 65, PantryItem.CUCUMBER to 100)),
    EGG_SALAD("Bramborový salát s vejcem", "Vychladlé brambory, vejce a okurku nakrájej na kostičky, spoj jogurtem. Uchovej v chladu.",
        mapOf(PantryItem.POTATO to 270, PantryItem.EGG to 100, PantryItem.CUCUMBER to 90, PantryItem.YOGURT to 75)),
    LENTIL_SOUP("Hustá čočková polévka s bramborem",
        "Vařenou čočku s nakrájenými bramborami zalij vodou, přidej rajčata, krátce povař a část rozmačkej. Podávej s žitným chlebem.",
        mapOf(PantryItem.LENTILS to 180, PantryItem.POTATO to 140, PantryItem.TOMATO to 80, PantryItem.RYE to 50)),
    APPLE_RICE("Jablečná rýže s jogurtem",
        "Do teplé vařené rýže vmíchej nastrouhané jablko, prohřej a podávej s jogurtem.",
        mapOf(PantryItem.RICE to 175, PantryItem.APPLE to 120, PantryItem.YOGURT to 100)),
    LENTIL_SPREAD("Žitný chléb s čočkovou pomazánkou",
        "Vařenou čočku rozmačkej s jogurtem a nasekaným rajčetem. Na směnu vezmi pomazánku v chladu a chléb zvlášť.",
        mapOf(PantryItem.LENTILS to 85, PantryItem.YOGURT to 35, PantryItem.TOMATO to 50, PantryItem.RYE to 55)),
    BANANA_CUP("Banánový kelímek s vločkami",
        "Banán rozmačkej, vmíchej do jogurtu s vločkami. Nech deset minut změknout v lednici. Na směnu vezmi v chladu.",
        mapOf(PantryItem.YOGURT to 200, PantryItem.BANANA to 85, PantryItem.OATS to 22)),
    EGG_ROLL("Žitný sendvič s vejcem a rajčetem",
        "Vejce a rajčata nakrájej na plátky. Vlož mezi krajíce chleba, zabal a uchovej v chladu.",
        mapOf(PantryItem.EGG to 65, PantryItem.RYE to 60, PantryItem.TOMATO to 60)),
    LENTIL_BOX("Čočková krabička s vejcem a okurkou",
        "Vychladlou čočku smíchej s jogurtem a nakrájenou okurkou. Přidej vejce a chléb zabal zvlášť. Uchovej v chladu.",
        mapOf(PantryItem.LENTILS to 150, PantryItem.EGG to 80, PantryItem.CUCUMBER to 90,
            PantryItem.YOGURT to 60, PantryItem.RYE to 55)),
    TRAINING_RICE("Rýže s čočkou a vejcem",
        "Čočku prohřej s krájenými rajčaty a trochou vody. Přidej čerstvě uvařenou rýži a nakrájené vejce.",
        mapOf(PantryItem.RICE to 145, PantryItem.LENTILS to 150, PantryItem.EGG to 80, PantryItem.TOMATO to 100)),
    FRUIT_RICE("Ovocná rýže s jablkem",
        "Čerstvě uvařenou rýži prohřej s nastrouhaným jablkem a rozmačkaným banánem.",
        mapOf(PantryItem.RICE to 175, PantryItem.APPLE to 120, PantryItem.BANANA to 85)),
    POTATO_BOX("Bramborová krabička s čočkou",
        "Brambory a okurku nakrájej. Smíchej s uvařenou čočkou a cizrnou. Rychle zchlaď a uchovej v chladu.",
        mapOf(PantryItem.POTATO to 180, PantryItem.CUCUMBER to 80, PantryItem.LENTILS to 120, PantryItem.CHICKPEAS to 90)),
    CHICKPEA_DIP("Cizrnový dip s okurkou",
        "Cizrnu rozmixuj s trochou vody na jemný dip. Okurku nakrájej na hranolky. Uchovej v chladu.",
        mapOf(PantryItem.CHICKPEAS to 115, PantryItem.CUCUMBER to 120)),
    OAT_APPLE_SEEDS("Ovesný pohár s jablkem a semínky",
        "Vločky nech v jogurtu v chladu změknout. Vmíchej nakrájené jablko a posyp semínky.",
        mapOf(PantryItem.OATS to 60, PantryItem.YOGURT to 140, PantryItem.APPLE to 100, PantryItem.SEEDS to 20)),
    SAVORY_TOAST("Topinky s cizrnovou pomazánkou",
        "Cizrnu rozmačkej s olejem a trochou vody. Natři na nasucho opečený chléb a přidej rajčata.",
        mapOf(PantryItem.RYE to 90, PantryItem.CHICKPEAS to 125, PantryItem.OIL to 10, PantryItem.TOMATO to 80)),
    COTTAGE_OATS("Vločky s cottage a jablkem",
        "Vločky zalij trochou horké vody. Po zchladnutí vmíchej cottage a nastrouhané jablko.",
        mapOf(PantryItem.OATS to 50, PantryItem.COTTAGE to 140, PantryItem.APPLE to 100)),
    CHICKEN_RICE("Kuře s rýží a rajčaty",
        "Prohřej propečené kuře a rýži. Přidej rajčata s olejem. Do krabičky rychle zchlaď a udržuj v chladu.",
        mapOf(PantryItem.CHICKEN to 115, PantryItem.RICE to 210, PantryItem.TOMATO to 100, PantryItem.OIL to 15)),
    CHICKEN_POTATO("Kuřecí salát s bramborami",
        "Vychladlé vařené brambory a propečené maso nakrájej. Přidej okurku a olej. Uchovej v chladu.",
        mapOf(PantryItem.CHICKEN to 110, PantryItem.POTATO to 250, PantryItem.CUCUMBER to 90, PantryItem.OIL to 18)),
    LENTIL_RICE("Čočka s rýží a semínky",
        "Prohřej čočku a rýži. Vmíchej olej a nakrájená rajčata. Posyp semínky.",
        mapOf(PantryItem.LENTILS to 180, PantryItem.RICE to 150, PantryItem.TOMATO to 80, PantryItem.SEEDS to 20, PantryItem.OIL to 10)),
    CHICKEN_BREAD("Žitné sendviče s kuřetem",
        "Na plátky chleba rozděl propečené maso a okurku. Zakápni olejem, přiklop a uchovej v chladu.",
        mapOf(PantryItem.RYE to 130, PantryItem.CHICKEN to 100, PantryItem.CUCUMBER to 100, PantryItem.OIL to 10)),
    COTTAGE_BREAD("Chléb s cottage a rajčaty",
        "Cottage rozetři na chléb, přidej rajčata a posyp semínky.",
        mapOf(PantryItem.RYE to 95, PantryItem.COTTAGE to 150, PantryItem.TOMATO to 80, PantryItem.SEEDS to 15)),
    COTTAGE_APPLE("Jablko s cottage",
        "Jablko nakrájej na kostičky, vmíchej cottage a posyp semínky. Přenes v chladu.",
        mapOf(PantryItem.APPLE to 120, PantryItem.COTTAGE to 150, PantryItem.SEEDS to 15)),
    OAT_SEEDS("Banánová kaše se semínky",
        "Vločky povař ve vodě. Přidej rozmačkaný banán, jogurt a semínka.",
        mapOf(PantryItem.OATS to 65, PantryItem.YOGURT to 140, PantryItem.BANANA to 100, PantryItem.SEEDS to 15)),
    APPLE_SEEDS("Jablko se semínky",
        "Jablko nakrájej. Semínka zabal zvlášť a přisyp až při jídle.",
        mapOf(PantryItem.APPLE to 155, PantryItem.SEEDS to 30)),
    RICE_CHICKPEA("Cizrnová miska s okurkou",
        "Do rýže vmíchej cizrnu, olej a nakrájenou okurku. Po přípravě rychle zchlaď a ulož do lednice.",
        mapOf(PantryItem.RICE to 150, PantryItem.CHICKPEAS to 160, PantryItem.CUCUMBER to 90, PantryItem.OIL to 15)),
    CHICKPEA_CAKES("Cizrnové placičky s vločkami",
        "Rozmačkej vařenou cizrnu, vmíchej jemně mleté vločky a trochu vody. Nech nabobtnat, vytvaruj tenké placičky a důkladně propeč na nepřilnavé pánvi. Podávej s okurkou.",
        mapOf(PantryItem.CHICKPEAS to 150, PantryItem.OATS to 70, PantryItem.CUCUMBER to 65)),
    BANANA_PANCAKES("Banánové lívance z vloček",
        "Banán rozmačkej, vmíchej jemně mleté vločky a trochu vody. Nech 5 minut nabobtnat. Malé lívance na suché nepřilnavé pánvi důkladně propeč z obou stran.",
        mapOf(PantryItem.OATS to 75, PantryItem.BANANA to 140)),
    SAVORY_OATS("Slaná kaše s čočkou a rajčaty",
        "Vločky povař ve vodě do změknutí. Vmíchej uvařenou čočku a nakrájená rajčata a společně prohřej.",
        mapOf(PantryItem.OATS to 65, PantryItem.LENTILS to 150, PantryItem.TOMATO to 100)),
    BREAKFAST_PAN("Snídaňová pánev s cizrnou",
        "Na nepřilnavé pánvi podus nakrájená rajčata s trochou vody. Přidej kostky vařených brambor a uvařenou cizrnu, důkladně prohřej.",
        mapOf(PantryItem.POTATO to 170, PantryItem.CHICKPEAS to 155, PantryItem.TOMATO to 85)),
    APPLE_PORRIDGE("Ovesná kaše s dušeným jablkem",
        "Jablko nastrouhej a podus ve vodě. Přisyp vločky, dolij vodu podle potřeby a povař do změknutí.",
        mapOf(PantryItem.OATS to 70, PantryItem.APPLE to 150)),
    LENTIL_CUP("Čočkový dip s rajčaty",
        "Uvařenou čočku rozmixuj s trochou vody a částí rajčat. Přidej zbylá rajčata na kostičky. Na směnu ulož do uzavřené nádobky v chladu.",
        mapOf(PantryItem.LENTILS to 160, PantryItem.TOMATO to 85)),
    RICE_BANANA("Banánová rýžová kaše",
        "Čerstvě vařenou rýži prohřej s trochou vody. Přidej rozmačkaný banán. Podávej ihned nebo rychle zchlaď a udržuj v chladu.",
        mapOf(PantryItem.RICE to 145, PantryItem.BANANA to 100)),
    CHICKPEA_APPLE("Křupavý salát s cizrnou a jablkem",
        "Nakrájej jablko a okurku na kostičky, promíchej s vychlazenou uvařenou cizrnou. Na směnu přenes v chladu.",
        mapOf(PantryItem.CHICKPEAS to 125, PantryItem.APPLE to 95, PantryItem.CUCUMBER to 65)),
    LENTIL_RICE_BOX("Rýžová krabička s čočkou",
        "Čerstvě uvařenou rýži a čočku rychle zchlaď v mělké nádobě. Přidej rajčata a okurku na kostičky. Udržuj v chladu a sněz do 24 hodin.",
        mapOf(PantryItem.RICE to 190, PantryItem.LENTILS to 175, PantryItem.TOMATO to 90, PantryItem.CUCUMBER to 65)),
    BANANA_BAKE("Pečené banánové řezy",
        "Banán rozmačkej, vmíchej vločky, semínka a trochu vody. Rozetři na pečicí papír, peč asi 20 minut při 180 °C a nakrájej.",
        mapOf(PantryItem.BANANA to 130, PantryItem.OATS to 70, PantryItem.SEEDS to 20), 25),
    POTATO_PAN("Bramborové rösti s vejcem",
        "Nastrouhej vychladlé brambory a spoj s namočenými vločkami. Opeč malé placky na suché nepřilnavé pánvi. Podávej s plátky vejce a rajčaty.",
        mapOf(PantryItem.POTATO to 170, PantryItem.OATS to 50, PantryItem.EGG to 100, PantryItem.TOMATO to 80), 15),
    CHICKEN_OATS("Kuřecí ovesná polévka",
        "Vločky povař ve vodě. Přidej trhané kuře a pokrájená rajčata, nech důkladně prohřát a posyp semínky.",
        mapOf(PantryItem.CHICKEN to 80, PantryItem.OATS to 70, PantryItem.TOMATO to 100, PantryItem.SEEDS to 15), 10),
    BERRY_MUESLI("Borůvkové müsli se semínky",
        "Vločky povař ve vodě, zasyp omytými borůvkami a posyp nasucho opraženými semínky.",
        mapOf(PantryItem.OATS to 75, PantryItem.BLUEBERRY to 130, PantryItem.SEEDS to 25), 10),
    BUCKWHEAT_PUDDING("Pohankový pudink s banánem",
        "Pohanku s banánem rozmixuj do hustého krému, vmíchej semínka a ozdob borůvkami. Uchovej v chladu.",
        mapOf(PantryItem.BUCKWHEAT to 180, PantryItem.BANANA to 105, PantryItem.SEEDS to 25, PantryItem.BLUEBERRY to 80), 5),
    CARROT_BOWL("Mrkvová kaše s banánem",
        "Do vařících se vloček přidej jemně nastrouhanou mrkev, vmíchej zralý rozmačkaný banán a posyp semínky.",
        mapOf(PantryItem.OATS to 75, PantryItem.CARROT to 90, PantryItem.BANANA to 100, PantryItem.SEEDS to 18), 10),
    MUSHROOM_PAN("Žampionová pánev s pohankou",
        "Žampiony opeč na oleji, přidej pohanku a prohřej. Navrch rozlož čtvrtky vařených vajec.",
        mapOf(PantryItem.BUCKWHEAT to 200, PantryItem.EGG to 100, PantryItem.MUSHROOM to 100, PantryItem.OIL to 15), 10),
    RICE_BALLS("Plněné rýžové koule s kuřetem",
        "Mírně zchladlou lepkavou rýži obal kolem kousků masa, vytvaruj kuličky. Přikusuj okurku. Rychle zchlaď, uchovej v chladu a sněz do 24 hodin.",
        mapOf(PantryItem.RICE to 160, PantryItem.CHICKEN to 90, PantryItem.CUCUMBER to 75), 10),
    EGG_TOMATO("Rajčata plněná vaječným krémem",
        "Z rajčat vyber dužinu a smíchej ji s rozmačkaným vejcem a cizrnou. Vrať do rajčat. Přenes v chladu.",
        mapOf(PantryItem.EGG to 100, PantryItem.TOMATO to 130, PantryItem.CHICKPEAS to 100), 10),
    LENTIL_SNACK("Čočkové krekry",
        "Čočku rozmixuj s mletými vločkami a trochou vody, tence rozetři na papír a peč asi 20 minut při 180 °C dokřupava. Podávej s okurkou.",
        mapOf(PantryItem.LENTILS to 110, PantryItem.OATS to 55, PantryItem.CUCUMBER to 85), 25),
    CARROT_DIP("Mrkvové hranolky s čočkovým hummusem",
        "Čočku s olejem a trochou vody rozmixuj na krém. Doplň proužky mrkve. Zabal odděleně a přenes v chladu.",
        mapOf(PantryItem.LENTILS to 175, PantryItem.CARROT to 125, PantryItem.OIL to 10), 5),
    BERRY_DRINK("Borůvkový nápoj s vločkami",
        "Vločky krátce povař a nech zchladnout. Rozmixuj s borůvkami, banánem a vodou. Vypij ihned.",
        mapOf(PantryItem.BLUEBERRY to 100, PantryItem.BANANA to 130, PantryItem.OATS to 50), 10),
    SWEET_SPREAD("Batátová pomazánka s cizrnou",
        "Batát rozmačkej s cizrnou na pomazánku. Podávej na kolečkách okurky. Přenes v chladu.",
        mapOf(PantryItem.SWEET_POTATO to 105, PantryItem.CHICKPEAS to 140, PantryItem.CUCUMBER to 80), 5),
    SALMON_POTATO("Losos s brokolicovým pyré",
        "Brambory rozmačkej s brokolicí a trochou horké vody. Podávej s prohřátým vykostěným lososem a zakápni olejem.",
        mapOf(PantryItem.SALMON to 150, PantryItem.POTATO to 220, PantryItem.BROCCOLI to 120, PantryItem.OIL to 10), 10),
    SALMON_RICE("Lososová miska s mrkví",
        "Rýži rozprostři do misky. Přidej kousky vykostěného lososa, nastrouhanou mrkev a plátky okurky. Podávej ihned.",
        mapOf(PantryItem.SALMON to 155, PantryItem.RICE to 200, PantryItem.CARROT to 90, PantryItem.CUCUMBER to 75), 5),
    MUSHROOM_RISOTTO("Žampionové rizoto s kuřetem",
        "Žampiony nakrájej, opeč na oleji a přidej rýži s masem. Podlij vodou a důkladně prohřej.",
        mapOf(PantryItem.RICE to 205, PantryItem.MUSHROOM to 110, PantryItem.CHICKEN to 130, PantryItem.OIL to 15), 15),
    BUCKWHEAT_BOX("Pohankový salát s kuřetem",
        "Pohanku a kuře rychle zchlaď. Přidej kostky rajčat, semínka a olej. Promíchej a přenes v chladu.",
        mapOf(PantryItem.BUCKWHEAT to 195, PantryItem.CHICKEN to 125, PantryItem.TOMATO to 110, PantryItem.OIL to 10, PantryItem.SEEDS to 20), 10),
    SWEET_CHICKEN("Batát s trhaným kuřetem",
        "Batát nakrájej na půlky a oblož trhaným masem a brokolicí. Prohřej, zakápni olejem a posyp semínky.",
        mapOf(PantryItem.SWEET_POTATO to 230, PantryItem.CHICKEN to 135, PantryItem.BROCCOLI to 115, PantryItem.OIL to 10, PantryItem.SEEDS to 15), 10),
    BROCCOLI_SOUP("Brokolicový krém s cizrnou",
        "Brokolici rozmixuj s bramborem a horkou vodou. Přidej cizrnu, důkladně prohřej a zakápni olejem.",
        mapOf(PantryItem.BROCCOLI to 130, PantryItem.POTATO to 165, PantryItem.CHICKPEAS to 175, PantryItem.OIL to 15), 10),
    MUSHROOM_LENTILS("Čočka na žampionech s vejcem",
        "Žampiony opeč na oleji, prohřej s čočkou. Navrch přidej plátky vejce a semínka.",
        mapOf(PantryItem.MUSHROOM to 110, PantryItem.LENTILS to 200, PantryItem.EGG to 100, PantryItem.OIL to 10, PantryItem.SEEDS to 20), 10),
    SALMON_CAKES("Lososové karbanátky",
        "Vykostěného lososa rozdrob, spoj s bramborem a jemně mletými vločkami. Vytvaruj placky, opeč na suché pánvi a doplň mrkvovým salátem.",
        mapOf(PantryItem.SALMON to 140, PantryItem.POTATO to 180, PantryItem.OATS to 45, PantryItem.CARROT to 85), 20),
    CHICKEN_BEAN("Kuřecí ragú s cizrnou",
        "Rajčata podus s trochou vody, přidej cizrnu, olej a kuře. Prohřej a část cizrny rozmačkej pro zahuštění. Na směnu rychle zchlaď a přenes v chladu.",
        mapOf(PantryItem.CHICKEN to 135, PantryItem.CHICKPEAS to 190, PantryItem.TOMATO to 140, PantryItem.OIL to 10), 15),
    EGG_BAKE("Zapečené brambory s čočkou",
        "Do zapékací nádoby střídej plátky brambor, čočku a kolečka vejce. Zakryj rajčaty a peč asi 20 minut při 180 °C.",
        mapOf(PantryItem.POTATO to 190, PantryItem.LENTILS to 150, PantryItem.EGG to 100, PantryItem.TOMATO to 90), 25),
    CHICKEN_PATTY("Kuřecí placičky se salátem",
        "Kuřecí maso rozmixuj s namočenými vločkami a částí vařené čočky. Na suché pánvi propeč placky. Zbylou čočku smíchej s okurkou. Na směnu přenes v chladu.",
        mapOf(PantryItem.CHICKEN to 110, PantryItem.OATS to 70, PantryItem.LENTILS to 130, PantryItem.CUCUMBER to 90), 15),
    SEED_RICE("Rýžový salát s vejcem a semínky",
        "Rýži rychle zchlaď, vmíchej pokrájené vejce, okurku a cizrnu. Posyp semínky, uchovej v chladu a sněz do 24 hodin.",
        mapOf(PantryItem.RICE to 170, PantryItem.EGG to 100, PantryItem.CHICKPEAS to 100, PantryItem.CUCUMBER to 85, PantryItem.SEEDS to 20), 10),
    CHICKPEA_POTATO_BOX("Bramborová krabička s cizrnovým krémem",
        "Uvařenou cizrnu rozmixuj s trochou vody. Přimíchej k vychlazeným kostkám vařených brambor. Přidej nakrájená rajčata. Přenes v chladu.",
        mapOf(PantryItem.POTATO to 210, PantryItem.CHICKPEAS to 175, PantryItem.TOMATO to 110)),
    CHICKPEA_CRUMBLE("Rajčata s cizrnovou drobenkou",
        "Rajčata nakrájej do malé zapékací mísy. Vmíchej celou cizrnu. Promni vločky s trochou vody na drobenku, posyp směs a peč asi 20 minut při 180 °C. Do krabičky rychle zchlaď a přenes v chladu.",
        mapOf(PantryItem.TOMATO to 140, PantryItem.CHICKPEAS to 185, PantryItem.OATS to 65), 25),
    COLD_SOUP("Okurková polévka s praženou cizrnou",
        "Okurku rozmixuj s jogurtem a trochou studené vody. Osušenou cizrnu opeč na suché pánvi. Přisyp vločky, nech je zezlátnout a nasyp do polévky až při podávání.",
        mapOf(PantryItem.CUCUMBER to 130, PantryItem.YOGURT to 140, PantryItem.CHICKPEAS to 155, PantryItem.OATS to 55), 12),
    OAT_WRAP("Ovesná placka s rajčatovou náplní",
        "Vločky rozmixuj s vodou na těsto a nech chvíli nabobtnat. Na nepřilnavé pánvi opeč tenké placky z obou stran. Naplň je nakrájenými rajčaty s jogurtem a přelož.",
        mapOf(PantryItem.OATS to 80, PantryItem.TOMATO to 100, PantryItem.YOGURT to 120), 15),
    BANANA_DRINK("Banánový koktejl s jogurtem",
        "Vločky umel najemno. Přidej nakrájený banán a jogurt. Rozmixuj s trochou vody dohladka a vypij čerstvé.",
        mapOf(PantryItem.BANANA to 110, PantryItem.OATS to 40, PantryItem.YOGURT to 130), 5),
    OAT_CRISPS("Ovesné krekry s okurkovým dipem",
        "Vločky rozemel, spoj s trochou horké vody a rozetři v tenké vrstvě na pečicí papír. Naznač čtverce a peč asi 18 minut při 180 °C do křupava. Nastrouhanou okurku smíchej s jogurtem a vezmi zvlášť v chladu.",
        mapOf(PantryItem.OATS to 60, PantryItem.CUCUMBER to 70, PantryItem.YOGURT to 100), 25),
    TOMATO_STEW("Rajská polévka s cizrnou",
        "Kostičky rajčat podus ve vodě a rozmixuj. Přidej celou cizrnu a vařenou rýži. Krátce vše důkladně provař a podávej horké.",
        mapOf(PantryItem.TOMATO to 140, PantryItem.CHICKPEAS to 170, PantryItem.RICE to 190), 15),
    SALMON_BOX("Pohanková krabička s lososem",
        "Vychlazeného lososa zbav kostí a rozděl na kousky. Vmíchej do studené pohanky s okurkou. Zakápni olejem a až do jídla uchovej v chladu.",
        mapOf(PantryItem.SALMON to 140, PantryItem.BUCKWHEAT to 210, PantryItem.CUCUMBER to 110, PantryItem.OIL to 10), 8),
    FISH_PIE("Rybí nákyp s batátovou peřinou",
        "Vykostěného lososa rozdrob do pekáčku s růžičkami brokolice. Batát rozmačkej s olejem a rozetři na rybu. Peč při 190 °C asi 20 minut do prohřátí.",
        mapOf(PantryItem.SALMON to 140, PantryItem.SWEET_POTATO to 215, PantryItem.BROCCOLI to 110, PantryItem.OIL to 10), 25),
    CHICKEN_WRAP("Kuřecí rolky v ovesné palačince",
        "Vločky rozmixuj s vodou a na nepřilnavé pánvi upeč tenké palačinky. Potři je cottage, přidej nudličky kuřete a nastrouhanou mrkev. Sroluj a na směnu přenes v chladu.",
        mapOf(PantryItem.CHICKEN to 110, PantryItem.OATS to 80, PantryItem.CARROT to 90, PantryItem.COTTAGE to 90), 18),
    BERRY_CREAM("Borůvkový krém s cottage",
        "Polovinu borůvek vyšlehej s cottage. Vločky nasucho krátce opraž. Na krém nasyp zbývající borůvky a vychladlé vločky.",
        mapOf(PantryItem.BLUEBERRY to 90, PantryItem.COTTAGE to 140, PantryItem.OATS to 45), 8),
    BUCKWHEAT_CAKES("Pohankové lívance s mrkví",
        "Rozmixuj pohanku s vločkami a trochou vody. Vmíchej jemně nastrouhanou mrkev. Na oleji opeč malé lívance z obou stran a podávej s cottage.",
        mapOf(PantryItem.BUCKWHEAT to 135, PantryItem.OATS to 45, PantryItem.CARROT to 70, PantryItem.COTTAGE to 110, PantryItem.OIL to 10), 20),
    STUFFED_SWEET("Batát plněný žampiony",
        "Batát podélně rozkroj a část dužiny vydlabej. Na oleji prohřej žampiony s cizrnou a vydlabanou dužinou. Naplň batát směsí a posyp semínky.",
        mapOf(PantryItem.SWEET_POTATO to 200, PantryItem.MUSHROOM to 90, PantryItem.CHICKPEAS to 150, PantryItem.OIL to 10, PantryItem.SEEDS to 15), 12);

    // Times assume prepared ingredients, not dry pulses or raw chicken.
    val prepMinutes: Int get() = prep ?: when (this) {
            CHICKPEA_CAKES, BANANA_PANCAKES, OAT_PATTIES -> 20
            BANANA_CUP, OAT_APPLE_SEEDS, OAT_BOWL, LENTIL_SOUP -> 15
            BREAKFAST_PAN, SAVORY_OATS, APPLE_PORRIDGE, APPLE_OATS, OAT_SEEDS, SAVORY_TOAST,
            LENTIL_RICE_BOX, CHICKPEA_POTATO_BOX, CHICKEN_POTATO, POTATO_BOX, CHICKPEA_DIP,
            CHICKEN_RICE, LENTIL_RICE, RICE_CHICKPEA, TRAINING_RICE, EGG_SALAD -> 10
            else -> 5
        }
    val method: String get() = "Asi $prepMinutes min z připravených surovin, bez započtení doby chlazení. $instructions"
}

internal data class DinnerBatch(val dish: Dinner, val portions: Int = 1, val perPlate: Map<PantryItem,Int> = dish.grams) {
    init {
        require(portions in 1..12 && perPlate.keys == dish.grams.keys && perPlate.values.all { it in 1..5000 })
    }

    private fun nutrient(value: (PantryItem) -> Double) =
        perPlate.entries.sumOf { (item,g) -> value(item) * g / 100 }.roundToInt()

    val kcal get() = nutrient { it.energy.toDouble() }
    val protein get() = nutrient { it.protein }
    val carbs get() = nutrient { it.carbs }
    val fat get() = nutrient { it.fat }

    fun encode() = listOf(dish.name, portions.toString(), dish.grams.keys.joinToString(",") { perPlate.getValue(it).toString() }).joinToString("|")

    companion object {
        fun decode(raw: String): DinnerBatch? = runCatching {
            val fields = raw.split('|')
            require(fields.size == 3)
            val dish = Dinner.valueOf(fields[0])
            val amounts = fields[2].split(',').map(String::toInt)
            require(amounts.size == dish.grams.size)
            DinnerBatch(dish, fields[1].toInt(), dish.grams.keys.zip(amounts).toMap())
        }.getOrNull()
    }
}

internal fun shoppingList(plan: List<DinnerBatch>, stock: Map<PantryItem,Int>) =
    PantryItem.entries.associateWith { item ->
        plan.sumOf { (it.perPlate[item] ?: 0) * it.portions } - (stock[item] ?: 0)
    }.filterValues { it > 0 }

internal fun suggestDinners(stock: Map<PantryItem,Int>) = listOf(
    Dinner.BOWL, Dinner.SALAD, Dinner.POTATOES, Dinner.SHIFT_BOX, Dinner.OAT_PATTIES,
    Dinner.TOMATO_POTATO_BOWL, Dinner.LENTIL_EGG, Dinner.EGG_SALAD, Dinner.LENTIL_SOUP
).map { DinnerBatch(it) }
    .sortedBy { shoppingList(listOf(it), stock).values.sum() }


// No assumption that an incomplete profile means “no allergies”.
internal fun DinnerBatch.allowedFor(excluded: Set<PantryItem>?, avoided:Set<Dinner> = emptySet()): Boolean =
    excluded != null && dish !in avoided && perPlate.keys.none { it in excluded }
