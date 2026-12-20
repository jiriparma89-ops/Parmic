package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class Preview70Test {
    @Test fun correctionsCannotOverwriteStoredShiftsForAmbiguousOrEmptyDays() {
        val original = parseShiftRows("1.12. R\n1.12.\n2.12. SD\n3.12. D", 2026)
        val saved = mapOf("2026-12-01" to "N", "2026-12-04" to "SD")
        val edited = original.confirmedCodes + mapOf("2026-12-01" to "R", "2026-12-04" to "V")
        assertEquals(saved.keys, protectedShiftChanges(saved, edited, original.uncertainCells, setOf("2026-12-04")))
        assertEquals(mapOf("2026-12-02" to "SD", "2026-12-03" to "D"), original.confirmedCodes)
    }

    @Test fun readOnlyPreviewKeepsHistoryAndRestoresOriginalWorkout() {
        val day = LocalDate.of(2026,12,2)
        val plan = GuidedPlan("Kolo", listOf(GuidedStep("Kolo",180,"Lehce")), "Volno")
        val session = GuidedSession.start(plan,day,1000L,3).encode()
        val diary = mapOf("foods" to """[{"day":"$day","name":"Jablko","kcal":80}]""",
            "workouts" to """[{"day":"$day","name":"Pás"}]""", "shifts" to """{"$day":"V"}""")
        val weights = mapOf(day.toString() to "85.4")
        val permissions = setOf("READ_STEPS","READ_SLEEP")
        val before = historyCheck(15, diary, weights, permissions)
        assertEquals("100",foodProduct("Nápoj",40.0,null)!!.portion("250",PortionBasis.VOLUME)!!.kcal)
        assertEquals("300",foodProduct("Jídlo",200.0,null)!!.portion("150",PortionBasis.MASS)!!.kcal)
        assertEquals(mapOf(day.toString() to "SD"),changedShifts(mapOf(day.toString() to "V"),
            parseShiftRows("2.12. SD",2026).confirmedCodes))
        assertEquals(before.copy(version=17), historyCheck(17, diary, weights, permissions))
        assertEquals(plan, GuidedSession.decode(session,3)!!.plan)
    }
}
