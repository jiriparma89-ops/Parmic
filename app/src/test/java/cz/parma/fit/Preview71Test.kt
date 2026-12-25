package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class Preview71Test {
    @Test fun eanPortionsAndDiaryShareOneSafeTotal() {
        val drink = foodProduct("Nápoj",40.0,null)!!.portion("250",PortionBasis.VOLUME)!!
        val food = foodProduct("Jídlo",200.0,null)!!.portion("150",PortionBasis.MASS)!!
        val meals = listOf(mealNumber(drink.kcal),mealNumber(food.kcal))
        assertEquals(400, diaryTotal(meals))
        assertEquals(401, diaryTotal(meals + listOf(0.3,0.3)))
        assertNull(diaryTotal(meals + listOf(null)))
        assertNull(diaryTotal(meals + Int.MAX_VALUE.toDouble()))
    }

    @Test fun ambiguousDaysRemainProtectedWhenOtherRowsAreCorrected() {
        val rows = parseShiftRows("1.12.D\n1.12. D\n2.12. SD\n2.12. SD\n3.12. D\n4.12. SD\n5.12. V",2026)
        assertEquals(listOf("D","SD","V"),rows.confirmedCodes.values.toList())
        val saved = mapOf("2026-12-01" to "N","2026-12-02" to "R")
        val edited = parseShiftRows("1.12. D\n2.12. SD",2026)
        assertEquals(saved.keys,protectedShiftChanges(saved,edited.confirmedCodes,rows.uncertainCells,emptySet()))
    }

    @Test fun chartAndTrainerShareCompletedMinutesAcrossSourcesAndMidnight() {
        val zone = java.time.ZoneId.of("Europe/Prague")
        val today = java.time.LocalDate.of(2026,12,24)
        val midnight = today.atStartOfDay(zone).toInstant()
        val now = midnight.plusSeconds(3600)
        val ride = WorkoutSession(midnight.minusSeconds(600),midnight.plusSeconds(1200),1,"watch")
        val records = listOf(ride,ride,ride.copy(source="phone"),ride.copy(end=now.plusSeconds(1)))
        val chart = activityMinutes(records,midnight.minusSeconds(86400),now,zone,now)
        val yesterday = today.minusDays(1)
        assertEquals(mapOf(yesterday to 10L,today to 20L),chart)
        assertEquals(coachHistory(now,zone,records,null).minutes[yesterday],chart[yesterday])
        assertEquals(mapOf(today to 20L),activityMinutes(records,midnight,now,zone,now))
    }
}
