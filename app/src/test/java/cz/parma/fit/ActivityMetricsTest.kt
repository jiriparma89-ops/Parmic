package cz.parma.fit

import androidx.health.connect.client.records.ExerciseSessionRecord as Session
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class ActivityMetricsTest {
    private val start=Instant.parse("2028-07-04T23:40:00Z")
    private fun at(min:Int)=start.plusSeconds(min*60L)
    private val walk=WorkoutSession(start,at(30),Session.EXERCISE_TYPE_WALKING,GARMIN_ORIGIN)
    private fun slice(from:Int,to:Int,value:Double)=ActivitySlice(GARMIN_ORIGIN,at(from),at(to),value)

    @Test fun walkAcrossMidnightUsesOnlyDistinctRecordedSegmentsAndNoLiveClaims(){
        val first=slice(0,10,700.0)
        val rows=matchActivityMetrics(listOf(walk,walk),
            listOf(first,slice(10,30,1500.0),first,first.copy(source="phone",value=810.0)),
            listOf(slice(0,30,120.0),slice(0,30,120.0)),at(40))
        assertEquals(1,rows.size)
        assertEquals(ActivityMetrics(ActivityValue(2200.0,false),ActivityValue(120.0,false)),rows[walk])
        val label=activityDetails(walk,rows[walk],ZoneOffset.UTC)
        for(part in listOf("Chůze","4. 7. 23:40–5. 7. 00:10","30 min","Garmin Connect","synchronizovaný",
            "2,20 km","odhad","120 kcal")) assertTrue(label,label.contains(part))
    }

    @Test fun overlappingTotalsAndDifferentSourcesAreNeverAddedOrProrated(){
        val summary=slice(0,30,800.0)
        for(rows in listOf(listOf(summary,slice(1,10,100.0)),listOf(summary,summary.copy(value=900.0)),
            listOf(summary.copy(source="phone")),listOf(slice(-40,60,30.0)),listOf(slice(0,30,Double.NaN)))) {
            val result=matchActivityMetrics(listOf(walk),rows,emptyList(),at(40))
            assertEquals(ActivityMetrics(null,null),result[walk])
        }
        val run=walk.copy(type=Session.EXERCISE_TYPE_RUNNING,start=at(10))
        assertTrue(matchActivityMetrics(listOf(walk,run),listOf(summary),emptyList(),at(40)).isEmpty())
        assertNull(matchActivityMetrics(listOf(walk),listOf(summary),emptyList(),at(20))[walk])
        assertTrue("Běh" in activityDetails(run,null,ZoneOffset.UTC))
    }

    @Test fun adjacentSessionsAndPartialEnergyKeepSeparateAttribution(){
        val bike=walk.copy(start=at(30),end=at(60),type=Session.EXERCISE_TYPE_BIKING)
        val energy=listOf(slice(0,30,111.0),slice(31,60,210.0))
        val rows=matchActivityMetrics(listOf(walk,bike),emptyList(),energy,at(60))
        assertEquals(ActivityValue(111.0,false),rows[walk]?.activeKcal)
        assertEquals(ActivityValue(210.0,true),rows[bike]?.activeKcal)
        val label=activityDetails(bike,rows[bike],ZoneOffset.UTC)
        for(part in listOf("Venkovní cyklistika","část záznamu","Vzdálenost –")) assertTrue(label,part in label)
    }
}
