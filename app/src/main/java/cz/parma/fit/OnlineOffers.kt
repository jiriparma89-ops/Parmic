package cz.parma.fit

import cz.parma.fit.PantryItem.*

// Snapshot on checkedPrices. No membership discount, delivery or minimum order.
// For loose goods use the displayed approximate piece price, not a kilogram.
// Usable grams are estimated recipe yields, not product composition claims.
private fun rohlik(path:String,retail:String,usable:Int,czk:Double,dry:Boolean=false) =
    Shelf(path.substringBefore('-'),retail,usable,czk,dry,"Rohlík.cz","https://www.rohlik.cz/$path")

internal val onlineOffers:Map<PantryItem,List<Shelf>> = mapOf(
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
