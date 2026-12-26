package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class ExercisePoseTest {
    @Test fun everyLibraryEntryHasItsOwnOfflineGuide() {
        val diagrams = moves.map { exercisePose(it.id) }
        assertTrue(diagrams.size >= 34)
        assertEquals(moves.size, diagrams.distinct().size)
        for ((index, strokes) in diagrams.withIndex()) {
            val name = moves[index].id
            assertEquals(name, Ink.entries.toSet(), strokes.map { it.ink }.toSet())
            assertEquals(name, 1, strokes.count { it.ink == Ink.HEAD })
        }
    }

    @Test fun diagramsUseVisibleSegmentsAndArrowDirectionsInsideTheViewport() {
        for (move in moves) for ((ink,p) in exercisePose(move.id)) {
            assertEquals(move.id, 0, p.size % 2)
            assertTrue(move.id, p.chunked(2).all { (x,y) -> x in 4..116 && y in 4..112 })
            if (ink == Ink.HEAD) {
                assertEquals(2,p.size)
                assertTrue(move.id, p[0] in 9..111 && p[1] in 9..107)
            } else {
                assertTrue(move.id, p.size >= 4)
                assertTrue(move.id, p.chunked(2).zipWithNext().all { (a,b) -> a != b })
            }
        }
    }

    @Test fun unknownAndOlderIdsCannotBorrowADifferentDiagram() {
        assertTrue(exercisePose("").isEmpty())
        assertTrue(exercisePose("unknown").isEmpty())
    }
}
