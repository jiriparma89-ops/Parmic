package cz.parma.fit

import kotlin.math.roundToInt

// USDA SR Legacy, nutrient 1079 in g per 100 g. Last column is the FDC ID.
// Keep missing values distinct from measured or reference zero.
private val fiber100 = mapOf(
    PantryItem.RICE to 0.4, // 169757
    PantryItem.CHICKPEAS to 7.6, // 173757
    PantryItem.TOMATO to 1.2, // 170457
    PantryItem.POTATO to 1.8, // 170440
    PantryItem.CUCUMBER to 0.5, // 168409
    PantryItem.YOGURT to 0.0, // 171284
    PantryItem.OATS to 10.1, // 173904
    PantryItem.BANANA to 2.6, // 173944
    PantryItem.APPLE to 2.4, // 171688
    PantryItem.EGG to 0.0, // 173424
    PantryItem.RYE to 5.8, // 172684
    PantryItem.LENTILS to 7.9, // 172421
    PantryItem.CHICKEN to 0.0, // 171477
    PantryItem.OIL to 0.0, // 171413
    PantryItem.COTTAGE to 0.0, // 172179
    PantryItem.SEEDS to 8.6, // 170562
    PantryItem.CARROT to 2.8, // 170393
    PantryItem.BROCCOLI to 3.3, // 169967
    PantryItem.BUCKWHEAT to 2.7, // 170686
    PantryItem.BLUEBERRY to 2.4, // 171711
    PantryItem.SALMON to 0.0, // 175168
    PantryItem.MUSHROOM to 2.2, // 169252
    PantryItem.SWEET_POTATO to 3.3, // 168483
    PantryItem.PASTA to 1.8, // 168928
    PantryItem.TURKEY to 0.0, // 171496
    PantryItem.POLLOCK to 0.0, // 173681
    PantryItem.TUNA to 0.0, // 173709, plain tuna in water
    PantryItem.COD to 0.0, // 171956
    PantryItem.PEPPER to 2.1, // 170108
    PantryItem.SPINACH to 2.4, // 168463
    PantryItem.ONION to 1.7, // 170000
    PantryItem.GARLIC to 2.1, // 169230
    PantryItem.BEEF to 0.0, // 174028
    PantryItem.PORK to 0.0, // 168250
    PantryItem.PEAS to 4.5, // 170017
    PantryItem.BULGUR to 4.5, // 170287
    PantryItem.BEANS to 7.4, // 175194
    PantryItem.CAULIFLOWER to 2.7, // 170399
    PantryItem.QUARK to 0.0, // plain milk and starter, no plant ingredients
)
internal val DinnerBatch.fiberTenths:Int? get() {
    var sum=0.0
    for ((item, grams) in perPlate) sum += grams * (fiber100[item] ?: return null)
    return (sum / 10).roundToInt()
}
