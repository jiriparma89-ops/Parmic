package cz.parma.fit

import java.time.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class EnduranceTest {
    private val first=LocalDate.of(2027,1,1)
    private val profile=CoreProfile(95.0,85.0,first.plusDays(200),40,180,true,1,0,setOf(PantryItem.SEEDS))
    private fun day(minutes:Int, strength:Int=20, state:CoachRecovery=CoachRecovery(), two:Boolean=true,
        cap:Int=0):Pair<GuidedPlan,CoachActivity> {
        val log=mutableMapOf<String,String>()
        val nights=(0L..13L).map { age ->
            val date=first.minusDays(age)
            val end=date.atTime(7,0).toInstant(ZoneOffset.UTC)
            if(age==3L || two && age==6L){
                log["completed.$date"]="BIKE:${40+strength}"
                log["mix.$date"]="40:$strength:0"
            }
            SleepEntry(end.minusSeconds(if(age==0L) minutes*60L else 460L*60),end,"model",end)
        }
        val activity=coachWeekSnapshot(first.atTime(14,0).toInstant(ZoneOffset.UTC),ZoneOffset.UTC,nights,emptyList(),emptyList())!!
        val result=coachForToday(first,LocalTime.of(14,0),ZoneOffset.UTC,"V","V",GoalKind.LOSE,
            activity,false,state,null,emptyList(),emptyMap(),profile.copy(capacity=cap),log::get)
        return result.plan to activity
    }

    @Test fun unratedWithRecoveryAndNoManualCapacity(){
        for(s in 12..20 step 2){
            val p=day(460,s).first
            assertEquals(p.summary, minOf(60,42+s),p.totalSeconds/60)
            assertEquals(40,p.mix?.cardio)
            assertEquals(minOf(20,s+2),p.mix?.strength)
        }
        val mild=day(400).first
        assertEquals(mild.summary,3600,mild.totalSeconds)
        assertTrue(mild.easy)
        assertTrue(day(400,state=CoachRecovery(lowEnergy=true)).first.totalSeconds<3600)
        assertTrue(day(400,two=false).first.totalSeconds<3600)
        assertEquals(0,day(460,state=CoachRecovery(pain=true)).first.totalSeconds)
        assertTrue(day(460,cap=20).first.totalSeconds<=1200)
    }

    @Test fun proofCannotComeFromReplaysOrAdverseResponses(){
        val d=first.minusDays(3)
        val c=Completion(d,CoachMode.WALK,60,Effort.RIGHT,Mix(40,20,0))
        val pair=listOf(c,c.copy(day=d.minusDays(3)))
        assertNull(sustainedMix(first,listOf(c,c),null){null})
        assertNull(sustainedMix(first,pair,null){if(it.endsWith(".energy")) "LOW" else null})
        assertNull(sustainedMix(first,pair.map { it.copy(recovery=true) },null){null})
        assertNull(sustainedMix(first,pair.map { it.copy(rating=null) },null){null})
    }

    @Test fun januaryWithSharedGoalAndMeals(){
        val (today,data)=day(460)
        val shifts=JSONObject()
        for(i in -1L..62L) shifts.put(first.plusDays(i).toString(),
            listOf("V","R","V","SD","V","N","V","V")[Math.floorMod(i,8L).toInt()])
        val settings=mapOf("profile.${first.minusDays(12)}" to profile.encode(),"shifts" to shifts.toString())
        val log=mutableMapOf<String,String>()
        for(age in listOf(3L,6L)){
            val d=first.minusDays(age)
            log["completed.$d"]="BIKE:60"
            log["mix.$d"]="40:20:0"
        }
        fun page(i:Int)=combinedMonth(first,today,settings,log,emptyMap<String,String>(),null,
            offset=i,count=31,history=data.history)
        val rows=page(0)
        assertEquals(31,rows.size)
        assertSame(today,rows.first().training.plan)
        assertEquals(first.plusDays(31),page(31).first().training.day)
        assertTrue(rows.drop(1).any { it.training.plan.totalSeconds==3600 })
        rows.forEachIndexed { i,row ->
            val p=row.training.plan
            assertEquals(first.plusDays(i.toLong()),row.training.day)
            assertEquals(GoalKind.LOSE,row.goal?.kind)
            assertEquals(row.summary(),4,row.meals.size)
            assertTrue(row.meals.values.all { PantryItem.SEEDS !in it.perPlate })
            assertTrue(row.meals.values.sumOf { it.kcal }<=requireNotNull(row.goal?.kcal))
            if(p.totalSeconds==3600) {
                assertEquals(40,p.mix?.cardio)
                assertEquals(20,p.mix?.strength)
            }
            assertNotEquals(480,p.totalSeconds)
            java.io.File("build/reports/Jan96-$i.txt").apply {
                parentFile.mkdirs()
                writeText(row.summary()+"\n\n"+row.detail())
            }
            println("jan|$i|${row.training.shift}|${p.totalSeconds/60}|${row.goal?.kcal}|${row.meals.values.sumOf { it.kcal }}|${p.title}")
        }
    }
}
