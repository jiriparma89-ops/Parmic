package cz.parma.fit

import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class WorkoutMeal(val slot: MealSlot, val end: LocalTime, val packed: Boolean) {
    val note get() = "Po tréninku v ${end.format(DateTimeFormatter.ofPattern("HH:mm"))} • " +
        slot.label.lowercase() + (if (packed) " do krabičky" else "") +
        ". V návrhu upřednostním jídlo s bílkovinami a sacharidy. Výdej z pohybu je odhad a rozpočet nezvyšuje."

    val choices get() = when (slot) {
        MealSlot.SNACK -> listOf(Dinner.EGG_ROLL, Dinner.BANANA_CUP, Dinner.LENTIL_SPREAD)
        MealSlot.BREAKFAST -> listOf(Dinner.BANANA_CUP, Dinner.EGG_SPREAD, Dinner.OAT_BOWL)
        else -> if (packed) listOf(Dinner.LENTIL_BOX, Dinner.EGG_SALAD)
            else listOf(Dinner.TRAINING_RICE, Dinner.LENTIL_BOX, Dinner.LENTIL_EGG)
    }
}

// One recent finish can steer an existing meal. Never add an extra meal or calorie allowance.
internal fun workoutMeal(day: LocalDate, now: Instant, zone: ZoneId, shift: String?,
    sessions: Map<String,*>, activity: CoachActivity?, intake: MealIntake?, foods: Any?): WorkoutMeal? {
    if (intake == null || now.atZone(zone).toLocalDate() != day || "running" in sessions) return null
    val garmin = activity?.completedRecords?.ifEmpty { activity.records }.orEmpty()
        .filter { it.completed && it.session.source == GARMIN_ORIGIN && it.session.minutes > 0 }
        .map { it.session.end }
    val end = (garmin + trainingWindows(sessions, day, zone).map { it.end })
        .filter { it <= now && it >= now.minusSeconds(3 * 3600) }
        .maxOrNull() ?: return null
    val local = end.atZone(zone)
    val noLaterMeals = runCatching {
        val rows = JSONArray((foods ?: "[]") as String)
        (0 until rows.length()).none {
            val row = rows.getJSONObject(it)
            val date = LocalDate.parse(row.getString("day").trim())
            date in local.toLocalDate()..day && (date > local.toLocalDate() ||
                LocalTime.parse(row.getString("time")) >= local.toLocalTime().withSecond(0).withNano(0))
        }
    }.getOrDefault(false)
    if (!noLaterMeals) return null
    val hour = now.atZone(zone).hour
    val night = shift in setOf("N","N2")
    val morning = shift in setOf("R","R2","SD")
    val preferred = when {
        hour < 5 -> MealSlot.SNACK
        hour < 10 -> MealSlot.BREAKFAST
        hour < 14 -> MealSlot.LUNCH
        night && hour >= 21 -> MealSlot.SNACK
        hour >= 17 || (night && hour >= 16) -> MealSlot.DINNER
        else -> MealSlot.SNACK
    }
    val slot = listOf(preferred, MealSlot.SNACK).firstOrNull { it !in intake.recorded } ?: return null
    return WorkoutMeal(slot, local.toLocalTime(), (night && hour >= 16) ||
        (morning && hour < (if (shift == "SD") 14 else 18)))
}
