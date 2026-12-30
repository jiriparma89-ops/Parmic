package cz.parma.fit

import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class Future97Test {
    private val first=LocalDate.of(2028,2,1)
    private val profile=CoreProfile(92.0,84.0,first.plusDays(200),43,175,true,1,0,emptySet())
    private val settings=mapOf("profile.$first" to profile.encode(),
        "shifts" to JSONObject().apply { for(i in -1L..31L)
            put(first.plusDays(i).toString(),if(i%3L==1L) "R" else "V") }.toString())
    private val hour=mixedPlan("Dnes",CoachMode.WALK,Mix(40,20,0),true,"")

    @Test fun projectedHourCanLeadToGentleRecovery(){
        val rows=trainingWeek(first,hour,settings,days=31)
        assertSame(hour,rows.first().plan)
        assertTrue(rows[1].plan.activeRecovery)
        assertEquals(1200,rows[1].plan.totalSeconds)
        assertTrue(rows.drop(1).none { it.plan.mix?.cardio==8 && !it.plan.activeRecovery })
        assertTrue(rows.drop(1).zipWithNext().any { (a,b)-> a.plan.totalSeconds==3600 && b.plan.activeRecovery })
    }

    @Test fun watchWalkIsNotIntervalOrStrengthProof(){
        val baseline=GarminBaseline(CoachMode.WALK,47,24)
        val rows=trainingWeek(first,null,settings,days=31,garmin=baseline)
        val walks=rows.filter { "Garmin" in it.plan.note }
        assertTrue(walks.isNotEmpty())
        assertTrue(walks.all { it.plan.easy && it.plan.mode==CoachMode.WALK && it.plan.mix?.strength==4 })
        val capped=trainingWeek(first,null,settings+("profile.$first" to profile.copy(capacity=14).encode()),garmin=baseline)
        assertTrue(capped.all { it.plan.totalSeconds<=840 })
    }
}
