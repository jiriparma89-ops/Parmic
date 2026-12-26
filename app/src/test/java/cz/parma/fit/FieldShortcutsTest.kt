package cz.parma.fit

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class FieldShortcutsTest {
    private val today = LocalDate.of(2026,12,27)
    private fun meal(days: Long, kcal: Int = 308, extra: String = "") =
        """{"day":"${today.minusDays(days)}","meal":"Oběd","name":"Rýže","kcal":$kcal$extra}"""
    private fun choices(vararg rows: String) = familiarPortions(today,rows.joinToString(",","[","]"))

    @Test fun onlyRepeatedMatchingPortionsOnDistinctDaysAreOffered() {
        assertTrue(choices(meal(1),meal(1),meal(2,309),meal(91)).isEmpty())
        val favourite = choices(meal(1),meal(2)).single()
        assertEquals("308",favourite.food.kcal)
        assertNull(favourite.food.protein)
        assertTrue(choices(meal(1),meal(2),meal(0)).isEmpty())
        assertTrue(choices(meal(1),meal(2),"{}").isEmpty())
    }

    @Test fun photoCannotBypassReview() {
        val record = meal(1,extra=""","photo":"uri","portionGrams":70""")
        assertTrue(choices(record,meal(2)).isEmpty())
        val diary = mapOf("foods" to "[$record]")
        assertTrue(shiftOffers(today.atTime(12,0),diary,emptyMap<String,String>()).repeat!!.review)
    }

    @Test fun widgetShowsLoadOnlyByOptInAndDiscardsStaleEstimates() {
        val now = today.atTime(12,0).toInstant(ZoneOffset.UTC)
        fun summary(age: Long, consent: Boolean, busy: Boolean = false) =
            widgetSummary(now, ZoneOffset.UTC,"R",13500,now.minusSeconds(age),"Z",consent,busy).load
        assertEquals("",summary(0,false,true))
        assertEquals("Zátěž • zvýšená",summary(30,true))
        assertEquals("Zátěž • obnov kroky",summary(3600,true))
        assertEquals("Zátěž • bez údajů",summary(86400,true))
        assertEquals("Zátěž • náročný den",summary(0,true,true))
    }
}
