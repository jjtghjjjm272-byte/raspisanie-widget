package ru.zvonok.app;
import java.io.*;
import java.util.*;
import java.time.*;
import static ru.zvonok.app.Book.*;

public class Scenarios {
    static Assistant ai; static int checks,errors;
    static LocalDateTime time=LocalDateTime.of(2026,12,22,8,50);
    static Book book=new Book();
    static void ok(boolean b,String m){checks++;if(!b){System.out.println("FAIL "+m);errors++;}}
    static Assistant.Reply ask(String input){
        return ai.reply(book,input,time,false);
    }
    static void put(String msg,String... should){
        Assistant.Reply r=ask(msg);
        ok(r.draft!=null,"No draft: "+msg+" -> "+r.text);
        if(r.draft!=null){book=r.draft;ai.remember(r);}
        for(String x:should)ok(r.text.contains(x),msg+" missing "+x+" -> "+r.text);
    }
    static void query(String msg,String... should){
        Assistant.Reply r=ask(msg);
        ok(r.draft==null,"Question mistaken for a write: "+msg+" -> "+r.text);
        for(String x:should)ok(r.text.contains(x), msg+" missing "+x+" -> "+r.text);
    }
    public static void main(String[] args)throws Exception{
        ai=new Assistant(new IntentModel(new FileInputStream("assets/ru.intent")));
        if(args.length>0){for(String msg:args){
            Assistant.Reply r=ask(msg.replace("\\n","\n").replace("\\t","\t"));
            System.out.println((r.draft==null?"? ":"+ ")+msg+"\n"+r.text);
            if(r.draft!=null){book=r.draft;ai.remember(r);}
        }return;}
        ok(route(time.toLocalDate(),1139).equals(E),"Tue 18:59");
        ok(route(time.toLocalDate(),1140).equals(N),"Tue 19:00");
        ok(route(time.toLocalDate().plusDays(3),1140).equals(N),"Fri 19:00");
        ok(route(time.toLocalDate().plusDays(1),1140).equals(E),"Wed 19:00");
        ok(book.dancing("2")&&book.dancing("5")&&!book.dancing("1"),"dance");
        put("9Г вторник\n1. Алгебра 08:30–09:15 каб. 204\n2. Русский язык 09:25–10:10 каб. 307\n3. Физика 10:20–11:05 105","Алгебра · каб. 204","Русский язык · каб. 307","Физика · каб. 105");
        put("8б ВТ: биология 202, история 302, алгебра 11","Биология · каб. 202","История · каб. 302","Алгебра · каб. 11");
        put("Мужество вторник\n1 пара Строевая\n2 пара Тактика","1. Строевая","2. Тактика");
        put("автобус 9 19:10 19:35 19:10","19:10, 19:35");
        put("автобус 11: 08:54, 15:10, 15:30","08:54");
        query("какой урок сейчас у 9г?","Алгебра","204","25 мин");
        query("а у 8б?","Биология","202");
        query("сколько до звонка у 9г","25 мин");
        query("что у 8б дальше?","История","302");
        query("где у 9г физика?","105");
        query("во сколько домой у 9г?","11:05");
        query("сколько у 9г уроков?","3");
        query("сколько до автобуса?","4 мин");
        query("какая вторая пара у Мужества?","Тактика");
        query("сегодня танцы есть?","есть");
        query("есть ли танцы завтра?","не запланированы");
        query("география есть завтра?","Нет данных");
        put("завтра 9г физика 11:00-11:45 каб 302","11:00–11:45","Физика · каб. 302");
        put("9г сегодня замени второй урок на химию каб 113","Химия · каб. 113");
        query("что вторым уроком у 9г сегодня","Химия","113");
        put("у 9г сегодня отмени третий урок","Химия");
        query("сколько уроков сегодня у 9г?","2");
        ok(book.resolved(A,"2").size()==3,"Date edit leaked to week");
        put("сегодня 9г поменяй местами 1 и 2","1. 08:30–09:15  Химия","2. 09:25–10:10  Алгебра");
        put("сегодня 9г 2 урок кабинет 401","Алгебра · каб. 401");
        put("сегодня у 9г сдвинь все уроки на 10 минут позже","08:40–09:25","09:35–10:20");
        put("Мужество пятница 1 пара Стрельба 2. Тактика","Стрельба","Тактика");
        put("Танцы завтра да","Да");
        query("завтра есть танцы?","есть");
        put("Отмени танцы сегодня","Нет");
        query("есть ли сегодня танцы?","не запланированы");
        put("автобус №9 пт 19:05; 20:10","19:05, 20:10");
        put("Звонки 8Б 08:20–09:05, 09:15–10:00, 10:15–11:00","10:15");
        ok(book.resolved(B,"2").get(1).start==500,"8Б bells");
        put("9Г пн\n08:30 Алгебра\n09:25 Русский язык\n10:20 Физика\n11:15 История\n12:10 Английский\n13:05 Геометрия","6. 13:05–13:50  Геометрия");
        put("8Б пн\n1. Физ-ра спортзал\n2. лит-ра 312","Физкультура","Литература");
        put("9Г 25.12.2026\n1. Инфа каб 301\n2. Математка 210","Информатика","Математика");
        put("Класс;День;Номер;Предмет;Начало;Конец;Кабинет\n9Г;четверг;1;Химия;08:10;08:55;301\n8Б;четверг;1;История;09:15;10:00;203","Химия · каб. 301","История · каб. 203");
        put("8Б\n№\tПятница\tСуббота\n1\tМатематика 222\tЛитература 112\n2\tИстория 414\tРусский 303","Суббота","История · каб. 414","Русский язык · каб. 303");
        put("Понедельник\n№\tВремя\t9Г\t8Б\n1\t08:00-08:45\tБиология 5\tХимия 105","Биология · каб. 5","Химия · каб. 105");
        put("9Г среда 1. алгебра 209 2. русский 203 3. геометрия 111","Геометрия · каб. 111");
        query("9Г среда 1. Химия 08:30-09:20\n2. Алгебра 09:00-09:50","пересекается");
        query("8б в четверг 1. История 25:00-25:45","Неверное время");
        query("9г 31.02.2027 физика 08:10-08:50","дату");
        query("покажи расписание на четверг у 9г","Химия");
        query("какой автобус в пятницу в 19:01?","№9","19:05");
        query("сколько до автобуса в 18:59 во вторник?","№11");
        query("есть ли у меня завтра география?","География");
        Book restored=Book.decode(book.encode());
        ok(restored.get(A,"2").size()==3,"persistence");
        ok(restored.trips(N,"5").size()==2,"bus persistence");
        System.out.println("Assistant: "+(checks-errors)+"/"+checks+" checks passed");
        if(errors!=0)throw new AssertionError(errors+" failed");
    }
}
