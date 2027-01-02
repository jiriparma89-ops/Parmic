package cz.parma.fit

import cz.parma.fit.PantryItem.*

// Public Wolt storefronts, Prague, 1–2 Jan 2027. Regular prices only, excluding
// delivery and service charges. A sold unit may have an approximate weight.
// Usable grams follow the same estimated cooked/peeled yields as CzechPrices.
private const val pragueWolt = "https://wolt.com/cs/cze/prague/venue/"
private const val secondDay="2. 1. 2027"
private fun albert(slug:String,size:String,grams:Int,price:Double,dry:Boolean=false,observed:String=checkedPrices) =
    Shelf(slug,size,grams,price,dry,"Albert Sokolovská • Wolt","${pragueWolt}albert-sokolovska/$slug",observed=observed)
private fun penny(slug:String,size:String,grams:Int,price:Double,dry:Boolean=false,observed:String=checkedPrices) =
    Shelf(slug,size,grams,price,dry,"PENNY Vyšehrad • Wolt","${pragueWolt}penny-praha-vysehrad/$slug",observed=observed)

internal val chainOffers:Map<PantryItem,List<Shelf>> = mapOf(
    APPLE to listOf(
        albert("jablka-golden-delicious-itemid-fbcc831f2bcb614ad97c89c6","cca 230 g s jádřincem",207,9.18),
        penny("jablko-crimson-snow-odruda-crimson-snow-itemid-5ef195acfe2d22abf3463423","1 kg s jádřinci",900,59.90)
    ),
    OATS to listOf(
        albert("bily-mlyn-ovesne-vlocky-jemne-itemid-ea02b95d7affaa12bf8d102d","500 g",500,24.90,true,secondDay),
        penny("karlova-koruna-ovesne-vlocky-500g-itemid-a71ba5649672d90105927a8a","500 g",500,11.90,true,secondDay)
    ),
    BULGUR to listOf(
        albert("gustona-bulgur-psenicny-itemid-d2a29fbd283eb03d3c0fd553","500 g suchý",1250,29.90,true),
        penny("gustito-bulgur-psenicny-hruby-500g-itemid-b9cad8fe7c1e38244d44ecf8","500 g suchý",1250,26.90,true,secondDay)
    ),
    BUCKWHEAT to listOf(
        albert("albert-pohanka-loupana-itemid-0a6bc9a216a673bb033f3294","500 g suché",1250,35.90,true),
        penny("gustito-pohanka-500g-itemid-a3d3a1831db9eacbb825edb8","500 g suché",1250,33.90,true,secondDay)
    ),
    LENTILS to listOf(
        albert("albert-cocka-cervena-cela-itemid-1daa8210cdf5be7bac7773ba","500 g suché červené čočky",1150,33.90,true)
    ),
    QUARK to listOf(
        albert("albert-tvaroh-polotucny-itemid-30239d5af56bbd655d15088b","250 g",250,19.90,observed=secondDay),
        penny("karlova-koruna-tvaroh-polotucny-250g-itemid-fd66d3a6ea2a4472d5766e6e","250 g",250,19.90,observed=secondDay)
    ),
    BROCCOLI to listOf(
        albert("albert-brokolice-itemid-5277be3de2ae290cc0f3eb2d","350 g mražená",310,34.90,observed=secondDay),
        penny("mraziva-cerstvost-brokolice-450g-itemid-ce499c3205dcb07401240175","450 g mražená",398,29.90,observed=secondDay)
    ),
    PEAS to listOf(
        penny("mlady-hrasek-450g-itemid-29f21ccc022f49ee9e6249cb","450 g mražený",405,27.90,observed=secondDay)
    ),
    SPINACH to listOf(
        albert("albert-spenat-sekany-itemid-1fe213defd1f6dde5b5e513e","400 g mražený",302,29.90,observed=secondDay),
        penny("nowaco-spenat-listovy-400-g-itemid-97d0e1b19d9b11324accdda9","400 g mražený",302,31.90,observed=secondDay)
    ),
    POLLOCK to listOf(
        penny("gran-mare-filety-z-tresky-aljasske-bez-kuze-475g-itemid-9229dbf9432ea030746e813c","475 g mražené filety bez kůže",356,109.90,observed=secondDay)
    ),
    YOGURT to listOf(
        penny("karlova-koruna-jogurt-bily-s-bifidokulturou-150g-itemid-50bdb0ca510735e234b70f78","150 g",150,6.90),
        penny("karlova-koruna-jogurt-bily-s-bifidokulturou-500g-itemid-d1d2742f98763e52f2fd3fae","500 g",500,21.90)
    ),
    CHICKEN to listOf(
        albert("nature-s-promise-bio-kureci-prsni-rizky-itemid-8cfa1415c45ad32efbb921e2","300 g syrové BIO",225,189.00,observed=secondDay),
        penny("dobre-maso-kureci-prsni-rizek-itemid-63675c7880e5100223ebdc67","cca 590 g syrové",442,106.14)
    ),
    OIL to listOf(
        albert("nature-s-promise-bio-olej-olivovy-extra-panensky-itemid-604b3db73a82c7812527cc6c","500 ml",455,179.00,true)
    ),
    BANANA to listOf(
        albert("banany-itemid-eb8b15c39404edbc3e977425","cca 210 g se slupkou",136,10.48)
    ),
    BLUEBERRY to listOf(
        albert("albertova-trznice-boruvky-vanicka-itemid-29b237a07e065829f196d2ad","125 g",125,59.90)
    ),
    RICE to listOf(
        penny("penny-ryze-dlouhozrnna-loupana-1kg-itemid-0e4b28d8c5e796eed4a31582","1 kg suché",2500,29.90,true,secondDay),
        albert("gustona-ryze-loupana-sypana-itemid-c1fc2b62b1f550b6fe1719b5","1 kg suché",2500,29.90,true),
        albert("gustona-ryze-dlouhozrnna-loupana-v-saccich-itemid-896a7f40e67432c62003792c","400 g suché",1000,19.90,true)
    ),
    CHICKPEAS to listOf(
        albert("gustona-cizrna-cela-itemid-14c2027ac7ccfe127c0eda42","500 g suché",1100,33.90,true)
    ),
    EGG to listOf(
        albert("ceska-chut-vejce-z-podestylky-velikost-m-itemid-c9ec7dc85e2350c27e6a618a","18 ks M",900,99.90,observed=secondDay),
        penny("karlova-koruna-cerstva-vejce-l-6-ks-itemid-7456a5d7239ac52629a954b2","6 ks L",342,32.90),
        penny("karlova-koruna-cerstva-vejce-m-10-ks-itemid-4d50fe3010949b59dde5608f","10 ks M",500,49.90)
    ),
    SWEET_POTATO to listOf(
        albert("bataty-itemid-8a94e8659a474a802e955f9d","cca 600 g syrové",456,35.94)
    ),
    ONION to listOf(
        albert("cibule-kuchynska-cervena-itemid-d8592a71be010879356e1f56","cca 100 g červená",90,3.69),
        albert("nature-s-promise-bio-cibule-kuchynska-zluta-itemid-0ca9f959267791be2c88ec8a","500 g žlutá",450,39.90)
    ),
    TOMATO to listOf(
        albert("albertova-trznice-rajcata-cherry-ovalna-itemid-28c31bed0891a9386582f520","250 g cherry",250,35.00)
    ),
    POTATO to listOf(
        albert("brambory-konzumni-pozdni-varny-typ-a-itemid-d29f8848826b2f7355aef7ed","2 kg syrové",1700,49.90)
    )
)
