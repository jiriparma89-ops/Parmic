import cz.parma.fit.*;
import java.util.*;
import java.time.*;
import org.json.*;
class Report84 {
 public static void main(String[] args) {
   var day=LocalDate.of(2026,12,27);
   System.out.println("# Parmic 0.8.4 • týdenní rozhodnutí\n\nModelové scénáře výpočtu aplikace. Testovací profil 95 → 85 kg, 200 dní, 40 let, muž, 180 cm, lehký pohyb, potvrzená výdrž 60 minut. V každém případě je dnešek stejný. Záznamy jsou simulované.\n");
   for(String scenario:List.of("Dvě stagnace","Příjem nad cílem","Méně pohybu","Bez hodinek","Zvládnuté tréninky","Krátký spánek","Rychlý pokles")){
     var s=new HashMap<String,String>();
     var log=new HashMap<String,String>();
     var kg=new HashMap<LocalDate,Double>();
     var steps=new HashMap<LocalDate,Long>();
     var sleep=new HashMap<LocalDate,Long>();
     s.put("profile."+day.minusDays(21),"1|95.0|85.0|"+day.plusDays(179)+"|40|180|true|1|60|||LOSE|false");
     var food=new JSONArray();
     for(int i=1;i<=21;i++){
       var date=day.minusDays(i);
       kg.put(date,i<=7 && scenario.equals("Rychlý pokles")?93.:95.);
       if(!scenario.equals("Bez hodinek")){
         steps.put(date,i<=7 && scenario.equals("Méně pohybu")?5000L:8000L);
         sleep.put(date,i<=7 && scenario.equals("Krátký spánek")?305L:470L);
       }
       if((i==2||i==5)&&scenario.equals("Zvládnuté tréninky")){
         log.put("completed."+date,"WALK:60"); log.put("effort."+date,"RIGHT");log.put("mix."+date,"40:20:1");
       }
       for(String label:List.of("Snídaně","Svačina","Oběd","Večeře"))
          food.put(new JSONObject().put("day",date.toString()).put("meal",label).put("kcal",scenario.equals("Příjem nad cílem")?600:550));
     }
     s.put("foods",food.toString());
     var p=WeeklyProgramKt.programReview(day,s,log,kg,new PersonalHistory(day,ZoneId.systemDefault(),steps,Map.of(),Map.of(),sleep));
     s.put("program."+day,p.encode());
     var plan=CoreProfileKt.energyPlan(day,s);
     System.out.println("## "+scenario+"\n\n**"+plan.getKcal()+" kcal • "+p.getPhase().getLabel()+"**\n\n"+p.getReport().replace("\n","  \n")+"\n\n"+p.getPhase().getAim()+"\n");
   }
 }
}
