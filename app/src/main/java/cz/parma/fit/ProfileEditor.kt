package cz.parma.fit

import android.app.AlertDialog
import android.content.Context
import android.text.InputType
import android.widget.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal fun MainActivity.refreshProfileTrend(personal:PersonalHistory = PersonalHistory()) {
    val today=LocalDate.now()
    val prefs=diaryPrefs("parma_fit",Context.MODE_PRIVATE)
    val profile=profileOn(today,prefs.all) ?: return
    val history=weightHistory(diaryPrefs("parmic_manual_weight_kg",Context.MODE_PRIVATE).all,today)
    val trend=weightTrend(history,today)?.takeIf {
        today in history && it.recentKg in 40.0..300.0 && it.previousKg in 40.0..300.0 &&
            (!prefs.contains("profile.$today") || kotlin.math.abs(profile.currentKg-it.recentKg)<=3)
    }
    val tomorrow=today.plusDays(1)
    val closed=(1L..7L).map { today.minusDays(it) }
    val steps=if(personal.day==today && personal.zone==java.time.ZoneId.systemDefault())
        closed.mapNotNull { personal.steps[it] } else emptyList()
    val foods=prefs.all["foods"]
    val intake=if(trend==null || foods==null) emptyList() else closed.mapNotNull {
        MealIntake.read(it,foods,true)?.takeIf { meal -> meal.recorded.size>=3 }?.kcal
    }
    val edit=prefs.edit()
    if(trend!=null) edit.putString("profileTrend.$tomorrow","${trend.previousKg}|${trend.recentKg}")
    else edit.remove("profileTrend.$tomorrow")
    val adjustment=profile.adjustment(steps,intake,trend)
    if(adjustment!=null) edit.putString("budgetAdjustment.$tomorrow",adjustment.encode())
    else edit.remove("budgetAdjustment.$tomorrow")
    edit.apply()
}

internal fun MainActivity.editProfile(saved:()->Unit) {
    val today=LocalDate.now()
    val settings=diaryPrefs("parma_fit",Context.MODE_PRIVATE)
    val original=profileOn(today,settings.all)
    val target=diaryPrefs("parmic_weight_target",Context.MODE_PRIVATE).all["kg"] as? String
    val latest=weightHistory(diaryPrefs("parmic_manual_weight_kg",Context.MODE_PRIVATE).all,today).entries.firstOrNull()
    val oldBudget=if(original==null) DailyGoal.on(today,settings.all)?.kcal else original.manual
    val body=LinearLayout(this).apply {
        orientation=LinearLayout.VERTICAL
        val pad=(resources.displayMetrics.density*16).toInt()
        setPadding(pad,pad,pad,pad)
    }
    fun row()=LinearLayout(this).also { body.addView(it) }
    fun field(parent:LinearLayout,label:String,key:String,initial:Any?=null,decimal:Boolean=false):EditText {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        parent.addView(box,LinearLayout.LayoutParams(0,-2,1f))
        box.addView(TextView(this).apply { text=label })
        return EditText(this).apply {
            contentDescription=key
            inputType=InputType.TYPE_CLASS_NUMBER or (if(decimal)InputType.TYPE_NUMBER_FLAG_DECIMAL else 0)
            isSingleLine=true
            setText(initial?.toString().orEmpty())
            box.addView(this)
        }
    }
    val weights=row()
    val kg=field(weights,"Nyní (kg)","kg",original?.currentKg ?: latest?.value,true)
    val goal=field(weights,"Cíl (kg)","target",original?.targetKg ?: target,true)
    val a=row()
    val deadline=field(a,"Termín RRRRMMDD","deadline",original?.deadline?.format(DateTimeFormatter.BASIC_ISO_DATE))
    val capacity=field(a,"Zvládnu (min)","capacity",original?.capacity)
    val b=row()
    val age=field(b,"Věk (roky)","age",original?.age)
    val height=field(b,"Výška (cm)","cm",original?.height)
    val sex=RadioGroup(this).apply {orientation=RadioGroup.HORIZONTAL}
    val choices=listOf("Muž","Žena").map { label ->
        RadioButton(this).apply { text=label; id=android.view.View.generateViewId();sex.addView(this) }
    }
    original?.let { sex.check(choices[if(it.male)0 else 1].id) }
    body.addView(sex)
    fun select(labels:List<String>,i:Int)=Spinner(this).apply {
        adapter=ArrayAdapter(body.context,android.R.layout.simple_spinner_dropdown_item,labels)
        setSelection(i)
        body.addView(this)
    }
    val activity=select(listOf("Pohyb • málo","Pohyb • lehký","Pohyb • střední","Pohyb • vysoký"),original?.activity ?: 0)
    val kind=select(listOf("Automaticky podle hmotností")+GoalKind.entries.map { it.label },
        original?.kind?.takeIf { it==GoalKind.FITNESS || it==GoalKind.REGULARITY }?.let{it.ordinal+1} ?: 0)
    val mode=RadioGroup(this).also { body.addView(it) }
    fun modeButton(label:String)=RadioButton(this).apply {
        text=label
        id=android.view.View.generateViewId()
        mode.addView(this)
    }
    val automatic=modeButton("Automaticky podle cíle")
    val custom=modeButton("Ručně")
    val manualRow=row()
    val previous=oldBudget ?: (settings.all["lastManualKcal"] as? String)?.let(::parseBudget)
    val manual=field(manualRow,"Denní příjem (kcal)","manual",previous)
    mode.setOnCheckedChangeListener { _,id ->
        manualRow.visibility=if(id==custom.id) android.view.View.VISIBLE else android.view.View.GONE
    }
    mode.check(if(oldBudget==null) automatic.id else custom.id)
    val confirmation=CheckBox(this).apply { text="Omezení jsem zkontroloval(a)" }
    val excluded=original?.excluded.orEmpty().toMutableSet()
    val items=PantryItem.entries
    val restrictions=Button(this).apply {
        isAllCaps=false
        text="Vyloučit potraviny"
    }
    val current=TextView(this)
    fun update(){
        current.text=if(excluded.isEmpty()) "Bez výluk. Ověř alergie a omezení." else
            "Vyloučeno • "+excluded.joinToString { it.label }
        confirmation.isChecked=false
    }
    update()
    restrictions.setOnClickListener {
        val labels=items.map {
            when(it) {
                PantryItem.YOGURT -> "Mléko • jogurt"
                PantryItem.RYE -> "Lepek • žito i oves"
                else -> it.label
            }
        }+"Jiné omezení • zastavit návrhy"
        val checked=BooleanArray(labels.size) { i -> if(i<items.size) items[i] in excluded else excluded.size==items.size }
        AlertDialog.Builder(this).setTitle("Alergie a omezení")
            .setMultiChoiceItems(labels.toTypedArray(),checked) { _, index, value -> checked[index]=value }
            .setNegativeButton("Zrušit",null).setPositiveButton("Použít"){_,_->
                excluded.clear()
                items.forEachIndexed { index,item -> if(checked[index] || checked.last()) excluded.add(item) }
                if(PantryItem.RYE in excluded) excluded.add(PantryItem.OATS)
                update()
            }.show()
    }
    body.addView(restrictions)
    body.addView(current)
    body.addView(TextView(this).apply {
        text="Výživa • odděl potraviny čárkou. Alergie a intolerance jsou závazné. Při neznámém omezení zastavím návrhy. Oblíbené suroviny nemohou překonat zákaz."
    })
    fun foodText(label:String,key:String,initial:String):EditText {
        body.addView(TextView(this).apply { text=label })
        return EditText(this).apply {
            contentDescription=key
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions=imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO
            setText(initial)
            body.addView(this)
        }
    }
    val old=original?.foodRules ?: FoodRules()
    val notes=foodText("Další zákazy a dřívější omezení","Vlastní omezení",original?.customRestrictions.orEmpty())
    val allergies=foodText("Alergie • například mák, mandle","allergies",old.allergies)
    val intolerance=foodText("Intolerance • například laktóza","intolerances",old.intolerances)
    val avoid=foodText("Nechutná mi • vynechat z návrhů","avoidFoods",old.avoid)
    val prefer=foodText("Mám rád • upřednostnit","preferFoods",old.prefer)
    fun entered()=FoodRules(allergies.text.toString().trim(),intolerance.text.toString().trim(),
        avoid.text.toString().trim(),prefer.text.toString().trim())
    val review=TextView(this)
    fun reviewNotes(){
        review.text=entered().summary(notes.text.toString())
        confirmation.isChecked=false
    }
    val watcher=object:android.text.TextWatcher {
        override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
        override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {}
        override fun afterTextChanged(s:android.text.Editable?)=reviewNotes()
    }
    listOf(notes,allergies,intolerance,avoid,prefer).forEach { it.addTextChangedListener(watcher) }
    reviewNotes()
    body.addView(review)
    fun selectFoods(title:String, choices:List<PantryItem>, initial:Set<PantryItem>, mixed:Boolean=false):Set<PantryItem> {
        val selection = initial.toMutableSet()
        body.addView(Button(this).apply {
            isAllCaps=false
            fun label() {
                text = "$title (${selection.size})"+if(mixed && selection.isNotEmpty())
                    "\n"+selection.joinToString { it.label } else ""
            }
            if(mixed) body.addView(Button(body.context).apply {
                text="Přidat běžný výběr včetně kuřete a ryb"
                isAllCaps=false
                setOnClickListener {
                    AlertDialog.Builder(body.context).setTitle("Zkontroluj suroviny")
                        .setMessage(mixedMenu.joinToString("\n"){ it.label }+"\nZákazy mají přednost. "+labelCheck)
                        .setNegativeButton("Zrušit",null).setPositiveButton("Přidat"){_,_->
                            selection.addAll(mixedMenu)
                            confirmation.isChecked=false
                            label()
                        }.show()
                }
            })
            label()
            setOnClickListener {
                val checked = BooleanArray(choices.size) { choices[it] in selection }
                AlertDialog.Builder(body.context).setTitle(title)
                    .setMultiChoiceItems(choices.map { it.label }.toTypedArray(),checked) { _,i,b -> checked[i]=b }
                    .setNegativeButton("Zrušit",null).setPositiveButton("Použít") { _,_ ->
                        selection.clear()
                        choices.filterIndexedTo(selection) { i,_ -> checked[i] }
                        confirmation.isChecked=false
                        label()
                    }.show()
            }
        })
        return selection
    }
    body.addView(TextView(this).apply {
        text="Nové suroviny povol až po kontrole složení a stop alergenů. Výluky a neoblíbené suroviny mají přednost."
    })
    val extras=selectFoods("Maso, ryby a další suroviny • zkontrolovat",extraFoods.toList(),original?.menuFoods ?: mixedMenu,mixed=true)
    val favorites=selectFoods("Oblíbené potraviny",items,original?.favorites.orEmpty())
    val dislikes=selectFoods("Neoblíbené • vynechat",items,original?.dislikes.orEmpty())
    body.addView(confirmation)
    body.addView(TextView(this).apply {
        text="Zadej jen nedávno bezpečně zvládnuté minuty kombinovaného tréninku (0–60). Když nevíš, nech prázdné. Výluky se týkají katalogu. Zkontroluj složení výrobků i stopy alergenů. Při jiném omezení zastav návrhy. Výpočet Mifflin–St Jeor je odhad pro dospělé. Při těhotenství, kojení či léčebné dietě řeš příjem s odborníkem."
    })
    val dialog=AlertDialog.Builder(this).setTitle("Osobní profil")
        .setView(ScrollView(this).apply { addView(body) })
        .setNegativeButton("Zrušit",null).setPositiveButton("Uložit",null)
    fun store(p:CoreProfile){
        val edit=settings.edit().putString("profile.$today",p.encode())
        (p.manual ?: oldBudget)?.let { edit.putString("lastManualKcal",it.toString()) }
        edit.remove("profileTrend.${today.plusDays(1)}").remove("budgetAdjustment.${today.plusDays(1)}").apply()
        saved()
    }
    lateinit var shown:AlertDialog
    if(original!=null && !original.paused) body.addView(Button(this).apply {
        text="Pozastavit plán"
        setOnClickListener {
            AlertDialog.Builder(this@editProfile).setMessage("Pozastavit plán bez uložení rozepsaných změn?")
                .setNegativeButton("Zrušit",null).setPositiveButton("Pozastavit"){_,_->
                    if(today==LocalDate.now()) {
                        shown.dismiss()
                        store(original.copy(paused=true))
                    }
                }.show()
        }
    })
    shown=dialog.show()
    shown.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
        fun warn(msg:String){Toast.makeText(this,msg,Toast.LENGTH_LONG).show()}
        if(today!=LocalDate.now()) return@setOnClickListener warn("Změnil se den. Otevři profil znovu.")
        val from=parseWeightKg(kg.text.toString()) ?: return@setOnClickListener kg.setError("Zadej aktuální kg")
        val to=parseWeightKg(goal.text.toString()) ?: return@setOnClickListener goal.setError("Zadej cíl v kg")
        val date=runCatching { LocalDate.parse(deadline.text,DateTimeFormatter.BASIC_ISO_DATE) }.getOrNull()
            ?: return@setOnClickListener deadline.setError("Datum ve tvaru RRRRMMDD")
        if(sex.checkedRadioButtonId==-1) return@setOnClickListener warn("Vyber pohlaví pro výpočet výdeje.")
        val budget=if(automatic.isChecked) null else parseBudget(manual.text.toString())
        if(!automatic.isChecked && budget==null) return@setOnClickListener manual.setError("Zadej ruční příjem v kcal")
        if(!confirmation.isChecked) return@setOnClickListener warn("Potvrď kontrolu alergií a dalších omezení.")
        val selected=GoalKind.entries.getOrNull(kind.selectedItemPosition-1)
            ?: when { from>to -> GoalKind.LOSE; from<to -> GoalKind.GAIN; else -> GoalKind.MAINTAIN }
        val p=CoreProfile(from,to,date,age.text.toString().toIntOrNull() ?: 0,height.text.toString().toIntOrNull() ?: 0,
            choices.first().isChecked,activity.selectedItemPosition,capacity.text.toString().ifBlank { "0" }.toIntOrNull() ?: -1,
            excluded,budget,selected,customRestrictions=notes.text.toString().trim(),
            favorites=favorites,dislikes=dislikes,enabledExtras=extras,foodRules=entered(),noExtras=extras.isEmpty())
        p.error(today)?.let { return@setOnClickListener warn(it) }
        val later=p.alternativeDeadline(today)
        if(later==null) {
            shown.dismiss()
            store(p)
        } else {
            AlertDialog.Builder(this).setTitle("Mírnější tempo redukce")
                .setMessage("Při omezeném deficitu vychází cíl orientačně na ${later.format(weightCalendarDate)}. Posunout termín? Vývoj budeme ověřovat každý týden.")
                .setPositiveButton("Posunout") { _,_ ->
                    if(today==LocalDate.now()) { shown.dismiss(); store(p.copy(deadline=later)) }
                    else warn("Změnil se den. Otevři profil znovu.")
                }.setNegativeButton("Upravit",null).show()
        }
    }
}
