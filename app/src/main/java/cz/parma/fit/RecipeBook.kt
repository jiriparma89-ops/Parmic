package cz.parma.fit

import android.app.AlertDialog
import java.time.LocalDate

internal val Dinner.inspiration:String get() {
    if(this==Dinner.MAIN_POLLOCK_MASH || this==Dinner.MAIN_POLLOCK_TOMATO)
        return "Vlastní recept Parmicu. Pečená ryba • USDA FoodData Central 173681 • https://fdc.nal.usda.gov/food-details/173681/nutrients"
    if(this==Dinner.MAIN_TUNA_RICE)
        return "Vlastní recept Parmicu. Tuňák po scezení podle etikety • https://nakup.itesco.cz/shop/cs-CZ/products/100758643"
    if(this==Dinner.VALUE_QUARK_PASTA)
        return "Vlastní recept Parmicu. Odhad podle USDA FoodData Central a etikety tvarohu • https://nakup.itesco.cz/shop/cs-CZ/products/130586082"
    if(this==Dinner.VALUE_BEAN_CHILLI || this==Dinner.VALUE_PEA_MASH || this==Dinner.VALUE_TURKEY_BULGUR)
        return "Vlastní recept Parmicu. Nutriční odhad podle USDA FoodData Central • https://fdc.nal.usda.gov/"
    val source=when {
        this==Dinner.VALUE_SPINACH_BAKE -> "NHS • https://www.nhs.uk/healthier-families/recipes/pasta-vegetable-cheese-wedges/"
        this==Dinner.VALUE_COD_PIE -> "NHS • https://www.nhs.uk/healthier-families/recipes/fabulous-fish-pie/"
        this==Dinner.VALUE_CHICKEN_PARCEL -> "NHS • https://www.nhs.uk/healthier-families/recipes/chicken-and-vegetable-parcels/"
        this==Dinner.VALUE_CHICKPEA_POT -> "NHS • https://www.nhs.uk/healthier-families/recipes/asaro-mpoto-mpoto-potato-casserole-pottage/"
        this==Dinner.VALUE_TURKEY_BAKE -> "Jíme Jinak • https://www.jimejinak.cz/cizrnova-pecinka/"
        this==Dinner.VALUE_STUFFED_POTATO -> "NHS • https://www.nhs.uk/healthier-families/recipes/chicken-and-tomato-jacket-potato/"
        this==Dinner.VALUE_LENTIL_PASTA -> "NHS • https://www.nhs.uk/healthier-families/recipes/veggie-spag-bol-recipe/"
        this==Dinner.VALUE_COD_HASH -> "NHS • https://www.nhs.uk/healthier-families/recipes/potato-and-poached-egg-hash/"
        this==Dinner.VALUE_PORK_PASTA -> "NHS • https://www.nhs.uk/healthier-families/recipes/perfect-pasta-and-tomato-sauce/"
        this==Dinner.MAIN_BEEF_PIE -> "Jíme Jinak • https://www.jimejinak.cz/kategorie/recepty/"
        this==Dinner.MAIN_TURKEY_STRIPS -> "Restart hubnutí • https://restarthubnuti.cz/kategorie/recepty/"
        this==Dinner.MAIN_MUSHROOM_CAPS || this==Dinner.MAIN_RICE_CROQUETTES ->
            "Jíme Jinak • https://www.jimejinak.cz/kategorie/recepty/"
        this in setOf(Dinner.AM_RICE_BAKE,Dinner.SN_CARROT_SPREAD,Dinner.SN_BERRY_GLASS) ->
            "Martina Jandová • https://www.martina-jandova.cz/recepty"
        this==Dinner.SN_FROZEN_BERRY -> "Kalorické Tabulky • https://www.kaloricketabulky.cz/recepty"
        name.startsWith("AM_") || name.startsWith("SN_") || name.startsWith("MAIN_") ->
            "NHS Healthier Families • https://www.nhs.uk/healthier-families/recipes/"
        else -> return "Vlastní recept Parmicu. Nutriční odhad podle USDA FoodData Central."
    }
    return "Tematická inspirace • $source\nVlastní postup a gramáže Parmicu. Nutriční odhad podle USDA FoodData Central."
}

internal fun CoreProfile.recipeBook():List<Dinner> {
    val exclusions=blocked
    val avoided=avoidedDishes
    return Dinner.entries.filter { it !in setOf(Dinner.COLD_SOUP,Dinner.CHICKEN_OATS,Dinner.TRAINING_RICE) &&
        DinnerBatch(it).allowedFor(exclusions,avoided) }
}

internal fun MainActivity.openRecipeBook() {
    val person=profileOn(LocalDate.now(),diaryPrefs("parma_fit",android.content.Context.MODE_PRIVATE).all) ?: return configure()
    val book=person.recipeBook().sortedBy { it.label }
    if(book.isEmpty()) {
        AlertDialog.Builder(this).setTitle("Žádné vhodné recepty").setMessage(person.foodNotice())
            .setPositiveButton("Profil"){_,_->configure()}.setNegativeButton("Zavřít",null).show()
        return
    }
    val rows=book.map { "${it.label}\n${it.prepMinutes} min • ≈ ${DinnerBatch(it).kcal} kcal" }
    val list=AlertDialog.Builder(this).setTitle("Recepty podle profilu • ${book.size}")
        .setItems(rows.toTypedArray(),null).setNegativeButton("Zavřít",null).show()
    list.listView.setOnItemClickListener { _,_,index,_ ->
        val dish=book[index]
        if(profileOn(LocalDate.now(),diaryPrefs("parma_fit",android.content.Context.MODE_PRIVATE).all)!=person) {
            list.dismiss()
            openRecipeBook()
        } else AlertDialog.Builder(this).setTitle(dish.label).setMessage(DinnerBatch(dish).recipeText())
            .setNegativeButton("Zpět",null).show()
    }
}
