package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class RoutineTest {
    private val today = LocalDate.of(2026,12,25)
    private fun original(strength: Int = 12, easy: Boolean = false) =
        mixedPlan("Teď",CoachMode.WALK,Mix(40,strength,0),easy,"Test")
    private fun plan(log: Map<String,String> = emptyMap(), strength: Int = 12, easy: Boolean = false) =
        adaptRoutine(original(strength,easy),today,log::get)

    @Test fun onlyConfirmedDaysAdvanceFocusAndNormalTimingNeverStartsTabata() {
        val log = mutableMapOf<String,String>()
        for (focus in 0..3) {
            val day = today.plusDays(focus.toLong())
            val base = original()
            val coached = adaptRoutine(base,day,log::get)
            assertEquals(focus,coached.focus)
            assertEquals(coached,adaptRoutine(base,day,log::get))
            assertEquals(coached,adaptRoutine(coached,day,log::get))
            assertEquals(base.steps.take(3),coached.steps.take(3))
            assertEquals(3120,coached.totalSeconds)
            assertEquals(10,coached.steps.count { it.moveId != null })
            assertTrue(coached.steps.none { "Tabata" in it.title })
            assertTrue(coached.steps.mapNotNull { it.moveId }.all { id ->
                moves.single { it.id == id }.let { it.safe && it.position == "vsedě" && it.focus == focus }
            })
            log["focus.$day"] = focus.toString()
        }
    }

    @Test fun tabataRequiresOptInCapacityAndRecoveryAndConsumesExactlyFourMinutes() {
        val log = mapOf("tabata" to "true")
        val coached = plan(log)
        val block = coached.steps.drop(4).take(16)
        assertEquals(240,block.sumOf { it.seconds })
        assertTrue(block.chunked(2).all { it[0].seconds == 20 && it[1].seconds == 10 })
        assertTrue("8/8" in block.last().title)
        assertEquals(3120,coached.totalSeconds)
        assertTrue(plan(log,4).steps.none { "Tabata" in it.title })
        val easy = plan(log,easy=true)
        assertTrue(easy.steps.none { "Tabata" in it.title })
        assertEquals(40,easy.steps[5].seconds)
    }

    @Test fun ratingsAndNextDayResponseExcludeAffectedMovementsAndKeepDuration() {
        val ids = plan().steps.mapNotNull { it.moveId }.distinct()
        val previous = today.minusDays(1)
        val adverse = mapOf("focus.$previous" to "3","moves.$previous" to ids.joinToString(","),
            "response.$today" to "TIRED","tabata" to "true")
        val disliked = mapOf("rating.${ids[0]}" to "PAIN","rating.${ids[1]}" to "HARD")
        for (settings in listOf(adverse,disliked)) {
            val revised = plan(settings)
            assertTrue(revised.steps.none { it.moveId in ids || "Tabata" in it.title })
            assertEquals(3120,revised.totalSeconds)
        }
        assertTrue(plan(moves.associate { "rating.${it.id}" to "PAIN" }).steps.isEmpty())
    }

    @Test fun explicitPostureConsentNeverAdmitsRiskyMovementsAndSwapKeepsRound() {
        val log = mapOf("standing" to "true","lying" to "true")
        val options = allowedMoves(log::get)
        assertTrue(options.all { it.safe })
        for (focus in 0..3) {
            val ids = plan(log + ("focus.${today.minusDays(1)}" to focus.toString())).steps.mapNotNull { it.moveId }
            val group = options.filter { it.id in ids }
            assertEquals(1,group.map { it.position }.distinct().size)
            assertEquals(2,group.size)
        }
        val step = plan().steps[4]
        val other = options.first { it.position == "vsedě" && it.id != step.moveId }
        val replaced = step.replaceWith(other)
        assertTrue("1/10" in replaced.title && other.name in replaced.title)
        assertEquals(other.id,replaced.moveId)
        assertEquals(step.seconds,replaced.seconds)
    }

    @Test fun enabledPosturesActuallyRotateButNeverDuringOneBlock() {
        val log = mutableMapOf("standing" to "true","lying" to "true")
        val sequence = (0L..3L).map { offset ->
            val day = today.plusDays(offset)
            val routine = adaptRoutine(original(), day, log::get)
            val ids = routine.steps.mapNotNull { it.moveId }.toSet()
            log["focus.$day"] = routine.focus.toString()
            log["moves.$day"] = ids.joinToString(",")
            moves.filter { it.id in ids }.map { it.position }.distinct().single()
        }
        assertEquals(listOf("vsedě","vestoje","vleže","vsedě"),sequence)
        val light = plan(mapOf("standing" to "true","lying" to "true"),easy=true)
        assertTrue(light.steps.mapNotNull { it.moveId }.all { id -> moves.single { it.id == id }.position == "vsedě" })
    }
}
