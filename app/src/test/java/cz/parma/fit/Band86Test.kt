package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class Band86Test {
    private val day=LocalDate.of(2030,5,8)
    private fun hour(settings:Map<String,String>,variant:Int) =
        adaptRoutine(mixedPlan("Teď",CoachMode.WALK,Mix(40,20,variant),false,""),day,settings::get)
    @Test fun seatedStrengthIncludesAnOptionalBandWithMatchingOfflineDiagram() {
        for (move in moves) {
            val guide = exercisePose(move.id)
            assertEquals(move.optionalBand!=null,guide.any { it.optionalBand })
            if(move.optionalBand!=null) assertTrue(move.safe && move.position=="vsedě")
        }
        for (variant in 0..1) for (focus in 0..3) {
            val plan=hour(mapOf("focus.${day.minusDays(1)}" to focus.toString()),variant)
            assertEquals(3600,plan.totalSeconds)
            assertTrue(plan.steps.any { "lehkou gumu" in it.description })
            for (step in plan.steps.filter { "lehkou gumu" in it.description }) {
                assertTrue("Volitelně" in step.description && "Při bolesti skonči" in step.description)
                assertTrue("série" in step.title && "× pomalu" in step.description)
                assertTrue(exercisePose(step.moveId!!).any { it.optionalBand })
            }
        }
    }

    @Test fun rejectionAlwaysWinsOverBandSelection() {
        val rejected=mapOf("rating.elbow-arom" to "PAIN","rating.seated-rows" to "HARD")
        for (variant in 0..1) {
            val plan=hour(rejected,variant)
            assertEquals(3600,plan.totalSeconds)
            assertFalse(plan.steps.any { "lehkou gumu" in it.description || "rating.${it.moveId}" in rejected })
        }
    }
}
