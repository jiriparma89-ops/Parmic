import cz.parma.fit.*;
import java.util.*;
import java.time.*;
import kotlin.ranges.IntRange;
import java.nio.file.*;
class Model86 {
 public static void main(String[] args) throws Exception {
   var day=LocalDate.of(2030,4,5);
   var p=CoreProfileKt.profileOn(day,Map.of("profile."+day,"1|95.0|85.0|"+day.plusDays(200)+"|40|180|true|1|60|||LOSE|false"));
   var time=LocalTime.of(11,30);
   var zone=ZoneId.of("Europe/Prague");
   var a=new CoachActivity(time,false,new CoachSleep(480,"Testovací spánek"),List.of(),null,false,null,true,List.of(),null,List.of(),new SleepSignals(),List.of(),List.of(),false,List.of());
   var r=new CoachRecovery(false,false,new IntRange(103,124),CoachMode.AUTO,false,null,false,new IntRange(105,126));
   var settings=new HashMap<String,String>();
   for(int i:new int[]{4,9}) {
     var d=day.minusDays(i);
     settings.put("completed."+d,"WALK:60");
     settings.put("mix."+d,"40:20:0");
     settings.put("effort."+d,"RIGHT");
   }
   var plan=DailyCoachKt.coachForToday(day,time,zone,"V","V",GoalKind.LOSE,a,false,r,null,List.of(),Map.of(),p,settings::get).getPlan();
   System.out.println(plan.getTitle());
   if(plan.getTotalSeconds()!=3600) throw new AssertionError(plan);
   var session=GuidedSession.Companion.start(plan,day,0,0,null).toggle(0);
   Files.writeString(Path.of("model86.json"),session.encode());
 }
}
