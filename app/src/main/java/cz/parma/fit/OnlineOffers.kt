package cz.parma.fit

import cz.parma.fit.PantryItem.*

// Prague 7 snapshot on the offer date. No membership discount, delivery or minimum order.
// For loose goods use the displayed approximate piece price, not a kilogram.
// Usable grams are estimated recipe yields, not product composition claims.
private fun rohlik(path:String,retail:String,usable:Int,czk:Double,dry:Boolean=false,observed:String=checkedPrices) =
    Shelf(path.substringBefore('-'),retail,usable,czk,dry,"Rohlík.cz","https://www.rohlik.cz/$path",observed=observed)

internal val onlineOffers:Map<PantryItem,List<Shelf>> = mapOf(
    PASTA to listOf(rohlik("1440351-kitchin-fusilli-n-160","500 g suché • možné stopy sóji a hořčice",1100,15.90,true)),
    LENTILS to listOf(rohlik("1455386-kitchin-cocka","500 g suché • možné stopy lepku a sóji",1150,33.90,true)),
    BUCKWHEAT to listOf(rohlik("1455388-kitchin-pohanka","500 g suché • možné stopy lepku a sóji",1250,33.90,true)),
    CHICKPEAS to listOf(rohlik("1360979-arax-cizrna-kabuli","500 g suché • možné stopy lepku",1100,47.90,true,"2. 1. 2027")),
    BEANS to listOf(rohlik("1361033-arax-fazole-cervena","500 g suché • možné stopy lepku",1100,50.90,true,"2. 1. 2027")),
    BULGUR to listOf(rohlik("1455389-kitchin-bulgur","500 g suchý • možné stopy sóji",1250,26.90,true,"2. 1. 2027")),
    OATS to listOf(rohlik("1289229-emco-vlocky-ovesne-jemne","500 g",500,30.90,true,"2. 1. 2027")),
    EGG to listOf(rohlik("1453870-milujeme-vejce-cerstva-podestylkova-vejce-m","18 ks M",900,99.90,observed="2. 1. 2027")),
    QUARK to listOf(rohlik("1469746-miil-tvaroh-polotucny","250 g",250,19.90,observed="2. 1. 2027")),
    RYE to listOf(rohlik("1412576-alnatura-bio-celozrnny-zitny-chleb","500 g • možné stopy vlčího bobu",500,50.90,observed="2. 1. 2027")),
    APPLE to listOf(rohlik("1411171-bio-jablka-cervena-baleni","cca 1,33 kg s jádřinci",1197,119.47,observed="2. 1. 2027")),
    MUSHROOM to listOf(rohlik("1325279-zampiony-bile-platky-vanicka","200 g syrové",140,49.90,observed="2. 1. 2027")),
    PEAS to listOf(rohlik("1419931-agro-jesenice-cesky-hrasek","350 g mražený",315,24.90,observed="2. 1. 2027")),
    CAULIFLOWER to listOf(rohlik("1422488-agro-jesenice-kvetak","350 g mražený",311,29.90,observed="2. 1. 2027")),
    SPINACH to listOf(rohlik("1419936-agro-jesenice-cesky-spenat-listovy-sekany","400 g mražený",302,19.90,observed="2. 1. 2027")),
    BROCCOLI to listOf(rohlik("1419927-agro-jesenice-brokolice-ruzicka","350 g mražené růžičky",310,23.50,observed="2. 1. 2027")),
    CARROT to listOf(rohlik("1289717-mrkev-prana-cerstva-baleni","1 kg",950,24.90)),
    TOMATO to listOf(rohlik("1296929-rajcata-cherry-na-vetvicce-vanicka","500 g na větvičce",475,114.90)),
    POTATO to listOf(rohlik("1298781-brambory-konzumni-pozdni-salatove-typ-a-baleni","2 kg syrové",1700,49.90)),
    ONION to listOf(rohlik("1298821-cibule-zluta-sit","1 kg",900,24.90)),
    GARLIC to listOf(rohlik("1316077-cesnek-cesky-baleni-200-g","200 g se slupkou",170,59.90)),
    CUCUMBER to listOf(rohlik("1354613-okurka-polni-1-ks","cca 210 g",200,25.10)),
    PEPPER to listOf(rohlik("1350165-paprika-cervena-1-ks","cca 230 g",188,27.16)),
    SWEET_POTATO to listOf(rohlik("1350677-batat-sladka-brambora-oranzomasa-volna-1-ks","cca 220 g syrové",167,13.11)),
    BANANA to listOf(rohlik("1375865-banany-baleni","cca 700 g se slupkou",450,34.88)),
    BLUEBERRY to listOf(rohlik("1317247-boruvky-baleni","125 g",125,49.90)),
    YOGURT to listOf(
        rohlik("1406908-miil-kremovy-jogurt-bily-3-7-tuku","150 g",150,7.90),
        rohlik("1406914-miil-kremovy-jogurt-bily-3-7-tuku","400 g",400,17.52),
        rohlik("1318657-hollandia-selsky-jogurt-bily","1 kg",1000,89.90)
    ),
    COTTAGE to listOf(
        rohlik("1442421-miil-cottage-syr","200 g",200,28.90),
        rohlik("1485289-meggle-cottage-cheese-xxl-prirodni","380 g",380,60.90)
    ),
    SALMON to listOf(rohlik("1311671-fjoru-asc-losos-obecny-2-porce-s-kuzi-feeding-revolution","400 g filet s kůží",280,319.90)),
    COD to listOf(rohlik("1353065-fjoru-msc-treska-obecna-filet-bez-kuze","cca 380 g filet bez kůže",285,352.51)),
    CHICKEN to listOf(rohlik("1353879-kureci-prsni-rizky-od-ceskeho-vyrobce","cca 550 g syrové",412,121.01)),
    TURKEY to listOf(rohlik("1448017-kruti-prsni-rizek-platky-od-ceskeho-vyrobce","cca 670 g syrové",502,196.52)),
    PORK to listOf(rohlik("1410323-ceska-veprova-panenka","cca 640 g syrové",480,222.89)),
    RICE to listOf(rohlik("1454462-kitchin-ryze-dlouhozrnna","1 kg suché",2500,29.90,true)),
    OIL to listOf(rohlik("1471336-kitchin-extra-panensky-olivovy-olej","750 ml",682,159.90,true))
)
