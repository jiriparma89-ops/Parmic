package cz.parma.fit

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WeightForecastTest {
    private val today = LocalDate.of(2026, 1, 3)
    private fun weeks(vararg means: Double) = (0..27).associate {
        today.minusDays(it.toLong()) to means[it / 7]
    }

    @Test fun eitherDirectionWithAChangedGoal() {
        val falling = weeks(80.0, 80.5, 81.0, 81.5)
        assertEquals(WeightForecast.Weeks(6, 11), weightForecast(falling, today, 76.0))
        assertEquals(WeightForecast.Unstable, weightForecast(falling, today, 84.0))
        assertEquals(WeightForecast.Weeks(6, 11), weightForecast(weeks(80.0, 79.5, 79.0, 78.5), today, 84.0))
        assertEquals(WeightForecast.NearTarget, weightForecast(falling, today, 80.2))
    }

    @Test fun invalidTargetAndMeasurementsCannotProduceAProjection() {
        val history = weeks(80.0, 80.5, 81.0, 81.5).toMutableMap()
        for (target in listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, -1.0)) {
            assertEquals(WeightForecast.InvalidTarget, weightForecast(history, today, target))
        }
        listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, -1.0).forEachIndexed { index, value ->
            history[today.minusDays(index.toLong())] = value
        }
        assertEquals(WeightForecast.Sparse, weightForecast(history, today, 76.0))
    }

    @Test fun nearButOutsideTargetDoesNotPromiseZeroWeeks() {
        assertEquals(WeightForecast.Weeks(1, 1),
            weightForecast(weeks(80.0, 80.5, 81.0, 81.5), today, 79.7))
    }

    @Test fun singleWeekLabelDoesNotMisrepresentLaterWeek() {
        assertTrue(WeightForecast.Weeks(1, 1).explanation().contains("prvního týdne"))
        assertTrue(WeightForecast.Weeks(2, 2).explanation().contains("2 týdnů"))
        assertTrue(WeightForecast.Weeks(6, 11).explanation().contains("6–11"))
    }

    @Test fun noProjectionForSparseOrOldMeasurements() {
        val history = weeks(80.0, 80.5, 81.0, 81.5).toMutableMap()
        repeat(4) { history.remove(today.minusDays(7L + it)) }
        history[today.minusDays(28)] = 82.0
        history[today.plusDays(1)] = 79.5
        assertEquals(WeightForecast.Sparse, weightForecast(history, today, 76.0))
    }

    @Test fun noExtrapolationOfPlateauReversalOutlierOrRapidChange() {
        for (history in listOf(weeks(80.0, 80.0, 80.0, 80.0), weeks(80.0, 80.5, 80.1, 81.0),
                weeks(80.0, 80.2, 80.9, 81.0), weeks(80.0, 82.0, 84.0, 86.0))) {
            assertEquals(WeightForecast.Unstable, weightForecast(history, today, 76.0))
        }
        assertEquals(WeightForecast.TooFar, weightForecast(weeks(80.0, 80.5, 81.0, 81.5), today, 65.0))
    }
}
