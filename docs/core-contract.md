# Společný plán a vlastnictví

Výchozí větev cloud/design82 obsahuje ověřené CI PR 102–105. Koordinátor vlastní MainActivity, SportShell, DailyAgenda, ShiftMeals, ochranu vstupních míst, integrační testy, distribuci a dokumentaci. Samostatné APK v A/B/C se nevydává.

A vlastní DailyGoal, GoalEditor, WeightEditor a profil. Vše v parma_fit podle dne, bez změny starých záznamů. Rozhraní Kotlin v cz.parma.fit

    internal data class CoreProfile(..., val targetKg:Double, val deadline:LocalDate, val excluded:Set<PantryItem>, val capacity:Int, ...)
    internal fun profileOn(day:LocalDate, settings:Map<String,*>):CoreProfile?
    internal fun MainActivity.editProfile(saved:()->Unit)
    internal fun profileSummary(day:LocalDate, settings:Map<String,*>):String

DailyGoal.on(day,settings) jediný zdroj druhu cíle a kcal, ruční hodnoty zachovat při přechodu, automatiku umožnit po potvrzení. capacity jsou nedávno bezpečně zvládnuté minuty kombinovaného tréninku 0 až 60. Každý profil má potvrzené výluky. Pro trend A dodá MainActivity.refreshProfileTrend() volané po vážení a při otevření.

B vlastní WeekPlan, DinnerPlannerDialog, ShiftPrep, související recepty. Rozhraní

    internal fun monthMeals(today:LocalDate, settings:Map<String,*>, kitchen:Map<String,*>):Map<LocalDate,Map<MealSlot,DinnerBatch>>

30 dní od dneška, bez automatického přepisu, omezení vždy podle profileOn, žádná nabídka bez profilu. Sdílená omezení i pro vstupní místa mimo plánovač zajistí koordinátor.

C vlastní DailyCoach, TrainingWeek, řízení kombinace. Rozšíří trainingWeek o poslední nepovinný parametr days:Int=7 (1..30). coachForToday přidá nepovinný profile:CoreProfile?=null před závěrečnou lambdu a zachová kompatibilitu. Dnešek vždy vychází z aktuální karty, budoucnost používá stejnou logiku a DailyGoal.on. Koordinátor spojí trainingWeek(days=30) a monthMeals podle dne v jedné projekci.
