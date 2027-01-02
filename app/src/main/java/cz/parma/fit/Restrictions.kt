package cz.parma.fit

import java.text.Normalizer

// Match entire terms only. An unrecognised ingredient or condition must not silently pass.
private fun term(value:String)=Normalizer.normalize(value.trim().lowercase(),Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"),"").replace(Regex("\\s+")," ")

private val ingredients=buildMap<String,Set<PantryItem>> {
    fun names(item:PantryItem,vararg terms:String){
        (terms.toList()+item.label).forEach { put(term(it),setOf(item)) }
    }
    names(PantryItem.BULGUR,"bulgur","pšeničný bulgur")
    names(PantryItem.QUARK,"tvaroh","tvarohu","polotučný tvaroh")
    names(PantryItem.PEAS,"hrách","hrášek","hrachu","hrášku","zelený hrášek")
    names(PantryItem.BEANS,"fazole","fazol","fazolí","červené fazole","fazole červené","kidney")
    names(PantryItem.CAULIFLOWER,"květák","květáku","karfiol")
    names(PantryItem.CARROT,"mrkev","mrkve")
    names(PantryItem.BROCCOLI,"brokolice","brokolici")
    names(PantryItem.BUCKWHEAT,"pohanka","pohanku")
    names(PantryItem.BLUEBERRY,"borůvka","borůvky","borůvek")
    names(PantryItem.SALMON,"losos","lososa","losos atlantský","ryba","ryby","rybí maso","mořské ryby")
    names(PantryItem.MUSHROOM,"žampion","žampiony","houba","houby")
    names(PantryItem.SWEET_POTATO,"batáty","batát","sladké brambory","sladký brambor")
    names(PantryItem.PASTA,"těstoviny","špagety","nudle","pasta")
    names(PantryItem.CHICKEN,"maso","drůbež","drůbeží maso")
    for(word in listOf("vegetarián","vegetariánská strava","vegetariánství","vegetarian"))
        put(term(word),setOf(PantryItem.CHICKEN,PantryItem.SALMON,PantryItem.COD,PantryItem.TUNA,PantryItem.POLLOCK,PantryItem.TURKEY,PantryItem.PORK,PantryItem.BEEF))
    names(PantryItem.CHICKEN,"kuře","kuřecí","kuřecí maso")
    names(PantryItem.PORK,"vepřové","vepřové maso","vepřová panenka","vepřové panenky","vepřové maso libové","pork")
    names(PantryItem.BEEF,"hovězí","hovězí maso","mleté hovězí","hovězí mleté maso","beef")
    for(word in listOf("červené maso","savčí maso")) put(term(word),setOf(PantryItem.BEEF,PantryItem.PORK))
    names(PantryItem.COD,"treska obecná")
    names(PantryItem.POLLOCK,"treska aljašská","aljašská treska","pollock","filé z tresky aljašské")
    names(PantryItem.TUNA,"tuňák","tuňáka","tuňák pruhovaný","tuňák ve vlastní šťávě","tuna")
    for(word in listOf("treska","tresku","tresky","tresčí maso"))
        put(term(word),setOf(PantryItem.COD,PantryItem.POLLOCK))
    names(PantryItem.TURKEY,"krůta","krůtí","krůtí maso")
    names(PantryItem.PEPPER,"paprika","papriky","červená paprika")
    names(PantryItem.SPINACH,"špenát","špenátu")
    names(PantryItem.ONION,"cibule","cibuli")
    names(PantryItem.GARLIC,"česnek","česneku")
    for(word in listOf("ryba","ryby","rybí maso","mořské ryby")) put(term(word),setOf(PantryItem.COD,PantryItem.SALMON,PantryItem.TUNA,PantryItem.POLLOCK))
    put("maso",setOf(PantryItem.CHICKEN,PantryItem.TURKEY,PantryItem.BEEF,PantryItem.PORK))
    for(word in listOf("drůbež","drůbeží maso")) put(term(word),setOf(PantryItem.CHICKEN,PantryItem.TURKEY))
    names(PantryItem.OIL,"olej")
    names(PantryItem.COTTAGE,"cottage")
    names(PantryItem.SEEDS,"semínka","slunečnice","slunečnicová semínka")
    names(PantryItem.RICE,"rýže","rýži")
    names(PantryItem.CHICKPEAS,"cizrna","cizrnu")
    names(PantryItem.TOMATO,"rajče","rajčata","rajčatům")
    names(PantryItem.POTATO,"brambor","brambory")
    names(PantryItem.CUCUMBER,"okurka","okurky","okurku")
    names(PantryItem.YOGURT,"jogurt")
    names(PantryItem.OATS,"oves","ovesné vločky","vločky")
    names(PantryItem.BANANA,"banán","banány")
    names(PantryItem.APPLE,"jablko","jablka")
    names(PantryItem.EGG,"vejce","vajíčko","vajíčka","vaječný bílek")
    names(PantryItem.RYE,"žito","žitný chléb","chléb","chleba")
    for(word in listOf("lepek","celiakie","gluten","pšenice","semolina","durum","pšeničná mouka")) put(term(word),setOf(PantryItem.RYE,PantryItem.OATS,PantryItem.PASTA,PantryItem.BULGUR))
    put("lusteniny",setOf(PantryItem.LENTILS,PantryItem.CHICKPEAS,PantryItem.PEAS,PantryItem.BEANS))
    put("ovoce",setOf(PantryItem.APPLE,PantryItem.BANANA,PantryItem.BLUEBERRY))
    // No direct source in this catalog. Exclude bread with unspecified add-ins.
    for(name in listOf("mák","mák setý","ořechy","skořápkové plody","vlašský ořech","vlašské ořechy",
        "lískový ořech","lískové ořechy","mandle","kešu","arašídy","arašíd","pistácie","pekanové ořechy",
        "para ořechy","makadamové ořechy","jahoda","jahody","kiwi","hruška","hrušky","broskev","broskve",
        "pomeranč","pomeranče","švestka","švestky","třešně","sezam")) put(term(name),emptySet())
    names(PantryItem.LENTILS,"čočka","čočku","čočky","čočce")
    // Only whole aliases. No mixed fruit products or unspecified bread.
    for(name in listOf(
        "ananas","ananasu","ananasem","ananasy","ananasů","ananasům","ananasech",
        "ananasovník","ananasovník chocholatý","pineapple","ananasový džus","ananasová šťáva",
        "ananasový koncentrát","sušený ananas","kompotovaný ananas","bromelain","bromelin",
        "meruňka","meruňky","meruňku","meruňce","meruňkou","meruněk","meruňkám","meruňkách","meruňkami",
        "meruňka obecná","marhule","marhuľa","marhuľu","apricot","apricots",
        "meruňkové jádro","meruňková jádra","meruňkový olej","meruňkový džem","meruňkové pyré",
        "meruňkový nektar","sušené meruňky","meruňková šťáva","meruňkový kompot",
        "máku","mákem","maková semínka","makový olej","ořechů","ořechy stromové",
        "mandlí","mandlová mouka","mandlový olej","buráky","arašídové máslo","arašídů",
        "jahod","jahodu","broskví","broskev obecná","hrušku","sezamu","tahini"
    )) put(term(name),emptySet())
    for(name in listOf("laktóza","laktózu","mléko","mléčné výrobky","intolerance laktózy","mléčná bílkovina","syrovátka","kasein","mléka","mléčné bílkoviny","sušené mléko"))
        put(term(name),setOf(PantryItem.YOGURT,PantryItem.COTTAGE,PantryItem.QUARK))
    for(name in listOf("vajec","vaječný žloutek","vaječná bílkovina","bílek","žloutek"))
        put(term(name),setOf(PantryItem.EGG))
}

private val hummusNames=setOf("humus","hummus","humusu","hummusu","humusem","hummusem","houmous","hummous","cizrnovy dip","cizrnova pomazanka")
private val hummusDishes=setOf(Dinner.CHICKPEA_DIP,Dinner.CARROT_DIP,Dinner.SAVORY_TOAST,
    Dinner.CHICKPEA_POTATO_BOX,Dinner.SWEET_SPREAD)
private fun String.terms()=split(',', ';','\n').map { it.trim() }.filter { it.isNotEmpty() }
internal val CoreProfile.avoidedDishes:Set<Dinner> get()=
    if(foodRules.avoid.terms().any { term(it) in hummusNames }) hummusDishes else emptySet()

internal data class Restrictions(val items:Set<PantryItem>,val unknown:List<String>) {
    val blocked get()=if(unknown.isEmpty()) items else PantryItem.entries.toSet()
    fun notice()=when {
        unknown.isNotEmpty() -> "Neověřené omezení • "+unknown.joinToString()+". Návrhy a nákup jsou zastavené."
        items.isNotEmpty() -> "Vynechám • "+items.joinToString { it.label }+". Ověř složení a stopy na obalu."
        else -> "Zkontroluj složení výrobků i možné stopy alergenů."
    }
}

internal fun restrictions(text:String):Restrictions {
    val blocked=mutableSetOf<PantryItem>()
    val unknown=mutableListOf<String>()
    for(value in text.split(',', ';','\n').map { it.trim() }.filter { it.isNotEmpty() }) {
        val key=term(value).removePrefix("alergie na ").removePrefix("intolerance na ").removePrefix("bez ")
        val mapped=ingredients[key]
        if(mapped==null) unknown.add(value) else blocked.addAll(mapped)
    }
    return Restrictions(blocked,unknown)
}

private val kitchenBasics=setOf(PantryItem.POLLOCK,PantryItem.TUNA,PantryItem.PEAS,PantryItem.BULGUR,PantryItem.BEANS,PantryItem.CAULIFLOWER,PantryItem.QUARK,
    PantryItem.BEEF,PantryItem.PORK,PantryItem.COD,PantryItem.TURKEY,PantryItem.SPINACH,
    PantryItem.PEPPER,PantryItem.GARLIC,PantryItem.ONION)
internal val extraFoods = kitchenBasics + setOf(PantryItem.CHICKEN, PantryItem.OIL, PantryItem.COTTAGE, PantryItem.SEEDS,
    PantryItem.CARROT, PantryItem.BROCCOLI, PantryItem.BUCKWHEAT, PantryItem.BLUEBERRY,
    PantryItem.SALMON, PantryItem.MUSHROOM, PantryItem.SWEET_POTATO, PantryItem.PASTA)

// An explicit empty selection is persisted separately from the legacy default.
internal val mixedMenu = kitchenBasics + setOf(PantryItem.CHICKEN, PantryItem.SALMON, PantryItem.OIL,
    PantryItem.CARROT, PantryItem.BROCCOLI, PantryItem.COTTAGE, PantryItem.PASTA, PantryItem.BLUEBERRY)

internal data class FoodRules(
    val allergies:String="", val intolerances:String="", val avoid:String="", val prefer:String=""
) {
    fun encode(other:String)=org.json.JSONArray(listOf(other,allergies,intolerances,avoid,prefer)).toString()
    companion object {
        fun decode(raw:String):Pair<String,FoodRules>{
            val a=org.json.JSONArray(raw)
            require(a.length()==5)
            val fields=(0..4).map { a.getString(it) }
            return fields[0] to FoodRules(fields[1],fields[2],fields[3],fields[4])
        }
    }
}

internal const val labelCheck="Ověř složení na etiketě i možné stopy alergenu. Při nejistotě výrobek nepoužij."

internal fun FoodRules.medical(other:String)=restrictions(listOf(other,allergies,intolerances).joinToString(","))
internal val CoreProfile.medical get()=foodRules.medical(customRestrictions)
internal val CoreProfile.menuFoods get() = when {
    noExtras -> emptySet()
    enabledExtras.isEmpty() -> mixedMenu
    else -> enabledExtras
}
internal val CoreProfile.blocked: Set<PantryItem> get() {
    val strict=excluded+medical.blocked
    val dairy=if(PantryItem.YOGURT in strict) setOf(PantryItem.COTTAGE,PantryItem.QUARK) else emptySet()
    // The catalog has no complete bill of ingredients for purchased bread.
    val composite=if(excluded.isNotEmpty() || customRestrictions.isNotBlank() ||
        foodRules.allergies.isNotBlank() || foodRules.intolerances.isNotBlank()) setOf(PantryItem.RYE) else emptySet()
    return strict+dairy+composite+dislikes+restrictions(foodRules.avoid).items+(extraFoods-menuFoods)
}

internal val CoreProfile.preferred get()=(favorites+restrictions(foodRules.prefer).items)-blocked

internal val CoreProfile.canReuseDiary get() = excluded.isEmpty() && dislikes.isEmpty() &&
    customRestrictions.isBlank() && foodRules.allergies.isBlank() && foodRules.intolerances.isBlank() &&
    foodRules.avoid.isBlank()

internal fun FoodRules.summary(other:String):String=buildString {
    val limits=medical(other)
    if(allergies.isNotBlank()) appendLine("Alergie • $allergies")
    if(intolerances.isNotBlank()) appendLine("Intolerance • $intolerances")
    if(other.isNotBlank()) appendLine("Další zákazy • $other")
    if(avoid.isNotBlank()) appendLine("Nechutná mi • $avoid")
    if(prefer.isNotBlank()) appendLine("Preferuji • $prefer")
    if(limits.unknown.isNotEmpty()) appendLine(limits.notice())
    val taste=restrictions((avoid.terms().filterNot { term(it) in hummusNames }+prefer.terms()).joinToString(","))
    if(taste.unknown.isNotEmpty()) appendLine("Mimo katalog chutí • "+taste.unknown.joinToString())
    append(labelCheck)
}

internal fun CoreProfile.foodNotice()=buildString {
    val skipped=blocked-(extraFoods-menuFoods)
    if(skipped.isNotEmpty() && medical.unknown.isEmpty()) appendLine("Vynechám • "+skipped.joinToString { it.label })
    if(PantryItem.RYE in blocked && !canReuseDiary) appendLine("Chléb může mít další přísady, proto ho vynechávám.")
    if(noExtras && medical.unknown.isEmpty())
        appendLine("V profilu nejsou povolené další suroviny. Pro kuře, rybu či těstoviny zkontroluj výběr v části Maso, ryby a další suroviny.")
    if(!noExtras && enabledExtras.isEmpty() && medical.unknown.isEmpty())
        appendLine("Běžný výběr podle omezení. Suroviny můžeš změnit v profilu.")
    append(foodRules.summary(customRestrictions))
}
