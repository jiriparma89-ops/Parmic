package cz.parma.fit

import cz.parma.fit.PantryItem.*

// Only the public comparison price shown before discount on each product page.
// The promotional price is excluded. No claim about current branch availability.
// Estimated edible weights use the same yields as the Tesco catalogue.
private fun lidl(path:String, retail:String, usable:Int, reference:Double) =
    Shelf(path.substringAfterLast('/'),retail,usable,reference,
        store="Lidl ČR • před slevou",link="https://www.lidl.cz/p/$path",observed="2. 1. 2027")

internal val lidlOffers:Map<PantryItem,List<Shelf>> = mapOf(
    QUARK to listOf(lidl("pilos-polotucny-tvaroh/p11566299","250 g",250,19.90)),
    BROCCOLI to listOf(lidl("brokolice/p11151157","500 g syrové",350,39.90)),
    CUCUMBER to listOf(lidl("okurka-salatova/p11151055","1 kus salátové okurky",300,29.90))
)
