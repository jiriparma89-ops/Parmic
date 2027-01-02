package cz.parma.fit

import cz.parma.fit.PantryItem.*

// Public Wolt storefronts, Prague, 1 Jan 2027. Regular prices only, excluding
// delivery and service charges. A sold unit may have an approximate weight.
// Usable grams follow the same estimated cooked/peeled yields as CzechPrices.
private const val pragueWolt = "https://wolt.com/cs/cze/prague/venue/"
private fun albert(slug:String,size:String,grams:Int,price:Double,dry:Boolean=false) =
    Shelf(slug,size,grams,price,dry,"Albert Sokolovská • Wolt","${pragueWolt}albert-sokolovska/$slug")
private fun penny(slug:String,size:String,grams:Int,price:Double) =
    Shelf(slug,size,grams,price,false,"PENNY Vyšehrad • Wolt","${pragueWolt}penny-praha-vysehrad/$slug")

internal val chainOffers:Map<PantryItem,List<Shelf>> = mapOf(
    YOGURT to listOf(
        penny("karlova-koruna-jogurt-bily-s-bifidokulturou-150g-itemid-50bdb0ca510735e234b70f78","150 g",150,6.90),
        penny("karlova-koruna-jogurt-bily-s-bifidokulturou-500g-itemid-d1d2742f98763e52f2fd3fae","500 g",500,21.90)
    ),
    CHICKEN to listOf(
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
        albert("gustona-ryze-loupana-sypana-itemid-c1fc2b62b1f550b6fe1719b5","1 kg suché",2500,29.90,true),
        albert("gustona-ryze-dlouhozrnna-loupana-v-saccich-itemid-896a7f40e67432c62003792c","400 g suché",1000,19.90,true)
    ),
    CHICKPEAS to listOf(
        albert("gustona-cizrna-cela-itemid-14c2027ac7ccfe127c0eda42","500 g suché",1100,33.90,true)
    ),
    EGG to listOf(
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
