package ru.zvonok.app;
import java.io.*;
import java.util.*;
public class CheckModel {
    public static void main(String[] args)throws Exception{
        IntentModel classifier=new IntentModel(new FileInputStream("assets/ru.intent"));
        boolean test=args.length==0;
        if(test)args=new String[]{
            "finish:во сколько сегодня сваливаем домой","finish:а во сколько я освобожусь","finish:до скольки в школе завтра",
            "end:скока еще до звонка","end:когда у 9г кончится урок","end:много до конца урока",
            "next:што у 8б дальше","next:что у нас после этого урока","next:какой следующий предмет",
            "current:чо у нас щас идет","current:а что сейчас у 9г","current:сейчас какая пара у мужества",
            "begin:завтра к скольки нам в школу","begin:во сколько начинается первый урок завтра",
            "count:сколько у 9г уроков завтра будет","count:а сколько занятий у 8 б",
            "room:подскажи куда бежать на математику","room:кабинет по физике какой","room:в каком каб у нас химия",
            "dance:мы сегодня идем на танцы","dance:а танцы то будут в пятницу",
            "bus:когда уже приедет моя девятка","bus:автобус 11 долго ждать","bus:когда там ближайший рейс",
            "list:че у 8б по предметам завтра","list:а завтра что по урокам","list:расписание на вторник 9г",
            "find:каким уроком будет у нас алгебра","find:когда русский язык","find:география есть завтра",
            "help:прив как пользоваться","help:подскажи как загрузить фотку","thanks:ясно спс","thanks:огромное спасибо",
            "edit:замени физику на русский","edit:убери третью пару","edit:поменяй время начала второго урока"
        };
        int correct=0;
        for(String item:args){
            int colon=item.indexOf(':');String s=item.substring(colon+1);
            IntentModel.Prediction p=classifier.classify(s);
            if(colon>0&&item.substring(0,colon).equals(p.label))correct++;
            else System.out.printf(Locale.US,"%s -> %s (%.2f, margin %.2f)%n",item,p.label,p.score,p.margin);
        }
        if(test){
            System.out.println("Intent classification: "+correct+"/"+args.length);
            if(correct<args.length*0.85)throw new AssertionError("Intent regression");
        }
    }
}
