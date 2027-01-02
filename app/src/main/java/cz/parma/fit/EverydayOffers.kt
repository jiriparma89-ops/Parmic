package cz.parma.fit

// Tesco ČR. Usable cooked weights are planning estimates, not label claims.
internal val everydayOffers:Map<PantryItem,List<Shelf>> = mapOf(
    PantryItem.PEAS to listOf(Shelf("100579741","450 g mražený",405,27.90)),
    PantryItem.BULGUR to listOf(Shelf("100547250","500 g suchý",1250,26.90,true)),
    PantryItem.BEANS to listOf(Shelf("100547236","500 g suché",1100,34.90,true)),
    PantryItem.CAULIFLOWER to listOf(Shelf("100579745","450 g mražený",400,24.90)),
    PantryItem.QUARK to listOf(Shelf("130586082","250 g",250,19.90))
)

// Pollock yield after baking is estimated. Tuna uses the declared drained
// weight, not the net contents including brine. Neither is dry pantry stock.
internal val fishOffers:Map<PantryItem,List<Shelf>> = mapOf(
    PantryItem.POLLOCK to listOf(Shelf("100579670","400 g mraženého filé",300,91.90,observed="2. 1. 2027")),
    PantryItem.TUNA to listOf(Shelf("100758643","185 g včetně nálevu",130,45.90,observed="2. 1. 2027"))
)
