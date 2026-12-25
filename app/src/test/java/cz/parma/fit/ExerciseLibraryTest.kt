package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test
import java.net.URI

class ExerciseLibraryTest {
    @Test fun catalogHasDistinctDemosDescriptionsAndEasierAlternatives() {
        assertTrue(moves.size >= 30)
        assertEquals(moves.size, moves.distinctBy { it.id }.size)
        assertEquals(moves.size, moves.distinctBy { it.name }.size)
        assertEquals(moves.size, moves.distinctBy { it.video }.size)
        for (m in moves) {
            assertTrue(m.id.matches(Regex("[a-z0-9-]+")))
            assertTrue(m.name.isNotBlank() && m.muscle.isNotBlank() && m.difficulty.isNotBlank())
            assertTrue(m.focus in 0..3 && m.knee.isNotBlank())
            assertTrue(m.how.isNotBlank() && m.easier.isNotBlank() && m.easier != m.how)
            val video = URI(m.video)
            assertEquals("https",video.scheme)
            assertEquals("www.physitrack.com",video.host)
            assertTrue(video.path.startsWith("/exercise-library/how-to-perform-"))
        }
    }

    @Test fun everyFocusOffersASeatedFallbackWithoutAutoSelectingKneeLoadingMovements() {
        assertEquals(setOf("vsedě","vestoje","vleže"), moves.filter { it.safe }.map { it.position }.toSet())
        for (focus in 0..3)
            assertTrue(moves.count { it.safe && it.focus == focus && it.position == "vsedě" } >= 2)
        assertTrue(moves.filter { it.safe }.all { it.knee == "nízké" })
        for (id in listOf("standing-march","hip-extension","glute-bridge","heel-slides","straight-leg-raise"))
            assertFalse(moves.single { it.id == id }.safe)
    }
}
