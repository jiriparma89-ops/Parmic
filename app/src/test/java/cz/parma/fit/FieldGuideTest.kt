package cz.parma.fit
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class FieldGuideTest {
    @Test fun pastMealsAndPastTrainingDoNotReappear(){
        val view=fieldGuide(LocalTime.of(17,10),listOf("12:30" to MealSlot.LUNCH.label,
            "17:00" to "Trénink","19:00" to MealSlot.DINNER.label),"Plán","SD","Vysoká","Lehce",true)
        assertTrue(view.first().startsWith("19:00"))
        assertTrue(view.last().contains("odpočiň"))
    }
    @Test fun missingPermissionHasNoImaginarySync(){
        val message=missingReading(true,false,null,null,true)
        assertTrue(message.contains("není povoleno"))
        assertFalse(message.contains("Poslední úspěšná"))
    }
    @Test fun noRecordsAndReadFailureAreDifferent(){
        assertTrue(missingReading(true,true,"15:30",null,false).contains("15:30"))
        assertTrue(missingReading(true,true,null,null,true).contains("selhalo"))
    }
}
