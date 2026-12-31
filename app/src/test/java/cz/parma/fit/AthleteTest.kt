package cz.parma.fit
import org.junit.Assert.*
import org.junit.Test

class AthleteTest {
    @Test fun everyDiagramHasAnIdentifiedRegion() {
        moves.forEach {
            assertTrue(it.id,muscleMap(it.id).isNotEmpty())
            assertTrue(it.id,exercisePose(it.id).isNotEmpty())
        }
        assertTrue(muscleMap("unknown").isEmpty())
        assertTrue(ZoneBody.ARM in muscleMap("wall-press"))
        assertTrue(ZoneBody.NECK in muscleMap("seated-chin-glide"))
    }
}
