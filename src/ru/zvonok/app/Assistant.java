package ru.zvonok.app;

import static ru.zvonok.app.Lang.*;
import static ru.zvonok.app.Book.*;
import java.util.*;
import java.util.regex.*;
import java.time.*;

final class Assistant {
    static final String HELP="Можно прислать фото, PDF, таблицу или текст. Сначала покажу, что нашёл. После подтверждения обновлю виджет.\n\nПримеры сообщений\n\n9Г вторник\n1. Алгебра 08:30–09:15 каб. 204\n2. Русский язык 09:25–10:10 каб. 307\n\n8Б завтра 2 урок физика каб. 212\n\nМужество пятница\n1 пара Строевая\n2 пара Тактика\n\nАвтобус 9 19:10, 19:42, 20:05\nАвтобус 11 15:10, 15:30\n\nЗвонки 08:30–09:15, 09:25–10:10\n\nМожно спросить «Во сколько домой у 9Г?», «А у 8Б?» или написать «Отмени завтра второй урок у 9Г». День недели повторяется, дата действует один раз.";
    final IntentModel model;
    String lastGroup="",lastDay="",lastIntent="",lastSubject="";
    int lastN;
    Assistant(IntentModel model){this.model=model;}
    static class Reply {
        final String text;
        final Book draft;
        String group="",day="",original="",intent="";
        boolean askGroup;
        Reply(String msg){text=msg;draft=null;}
        Reply(Planner plan){text=plan.preview();draft=plan.book;group=plan.group;day=plan.day;}
    }
    void remember(Reply r){if(!r.group.isEmpty())lastGroup=r.group;if(!r.day.isEmpty()&&!r.day.equals("0"))lastDay=r.day;}
    Reply reply(Book b,String input,LocalDateTime now,boolean document){
        try{return respond(b,input.trim(),now,document);}
        catch(Planner.Missing ex){Reply r=new Reply(ex.getMessage());r.askGroup=true;r.original=input;return r;}
        catch(IllegalArgumentException ex){return new Reply(ex.getMessage()==null?"Проверь формат расписания.":ex.getMessage());}
    }
    Reply respond(Book b,String input,LocalDateTime now,boolean document){
        if(input.length()>70000)return new Reply("Слишком большой текст. Пришли расписание частями.");
        if(input.isEmpty())return new Reply("Пришли текст или выбери файл с расписанием.");
        LocalDate today=now.toLocalDate();int t=minute(now.toLocalTime());
        String s=low(input);
        String g=groupOf(s);
        String d=dayOf(s,today);
        String sub=subject(s);
        boolean bus=BUS.matcher(s).find(),dance=DANCES.matcher(s).find(),bells=Planner.BELL_WORD.matcher(s).find();
        boolean q=has(s,"\\?|(?<!\\p{L})(?:что|ч[ое]|когда|где|куда|котор[а-я]*|скольк[оа]|скок[ао]|как[а-я]*|почему|зачем|кто|кабик|ли|покажи|расскажи|найди|будут ли|есть ли|подскажи|через|напомни|остал[а-я]*|идет|долго|во скольк[оа]|сейчас|щас|следом|следующ[а-я]*)(?!\\p{L})");
        boolean commands=Planner.CHANGE.matcher(s).find()||Planner.CANCEL.matcher(s).find();
        boolean explicitEdit=has(s,"(?:замени|поменяй|отмени|отменил|убери|убрать|сдвин|добавь|исправь|поставь|перенеси|запиши|запомни|удали|новое расписание|вместо)");
        boolean hasTime=TIME.matcher(s).find();
        int n=number(noDay(GROUP.matcher(s).replaceAll(" ")).trim());
        String rm=room(TIME.matcher(s).replaceAll(" "));
        boolean multiline=s.contains("\n")||s.contains("\t");
        boolean follow=has(s,"^(а |и |тогда |теперь |еще |у них|а\\b)")||s.matches("(?s).*(?:тоже|там|это же|так же)\\??$");
        IntentModel.Prediction pred=model.classify(s.substring(0,Math.min(450,s.length())));
        String intent=pred.label;
        if(!document&&!multiline&&!hasTime&&(has(s,"^\\s*(?:помощь|справка|инструкция|пример|привет|приветик|что ты умеешь|команды|как (?:добавить|загрузить|настроить|пользоваться|импортировать))")||intent.equals("help")&&pred.sure()&&!commands&&g.isEmpty()&&n==0&&sub.isEmpty()&&!dance&&!bus)){
            return new Reply(HELP);
        }
        if(!document&&!hasTime&&!commands&&intent.equals("thanks")&&pred.sure()&&g.isEmpty()&&sub.isEmpty()&&!bus&&!dance&&!multiline)return new Reply("Пожалуйста! Если что-то изменится, просто напиши сюда.");
        boolean mutation=document||multiline||explicitEdit&&!has(s,"как (?:изменить|перенести|отменить|добавить)")||
            !q&&(commands||hasTime||!rm.isEmpty()&&!bus||!sub.isEmpty()&&(!g.isEmpty()||!d.isEmpty()||n>0)&&!has(s,"\\bесть\\b|\\bкогда\\b|\\bбудет ли\\b")||
            dance&&!d.isEmpty()&&has(s,"\\bда\\b|\\bнет\\b|вторник[а-я]*.*пятниц|пятниц[а-я]*.*вторник")||
            g.equals(M)&&n!=0||has(s,";|\\t"));
        if(mutation){
            boolean useContext=!document&&!multiline&&(commands||n!=0||!rm.isEmpty()||follow);
            Planner p=new Planner(b,today,useContext?lastGroup:"",useContext&&d.isEmpty()?lastDay:"");
            p.parse(input);
            Reply r=new Reply(p);r.original=input;return r;
        }
        String computed=Advice.answer(b,now,s,g,d,sub,lastGroup);
        if(computed!=null){
            if(!g.isEmpty())lastGroup=g;
            lastDay=d;lastSubject=sub;lastIntent=sub.isEmpty()?"list":"find";lastN=0;
            return new Reply(computed);
        }
        if(has(s,"\\bзвонк[а-я]*\\b|\\bзвонок\\b")&&has(s,"расписание|покажи|список|все звонки")){
            String dd=d.isEmpty()?today.toString():d;
            StringBuilder sb=new StringBuilder("Звонки"+(g.isEmpty()?"":" · "+g)+"\n"+human(dd));
            for(int i=1;i<=8;i++){int[] p=b.period(g,dd,i);if(p[0]>=0)sb.append("\n").append(i).append(". ").append(clock(p[0])).append("–").append(clock(p[1]));}
            return new Reply(sb.toString());
        }
        if(!sub.isEmpty()&&!has(s,"кабинет|\\bгде\\b|куда|\\bкаб\\b"))intent="find";
        else if(has(s,"домой|до скольки (?:учимся|занятия|уроки)|когда (?:закончатся|кончатся) (?:уроки|пары)|освобо|последний урок"))intent="finish";
        else if(has(s,"во сколько (?:начинаются|начнутся)|к скольки|на первый|начало уроков"))intent="begin";
        else if(has(s,"сколь[кг][оа] (?:сегодня |завтра |у [^ ]+ )?(?:уроков|пар\\b|предметов|занятий)"))intent="count";
        else if(has(s,"до (?:конца|звонка|перемены)|когда звонок|осталось|сколько еще|когда перемена"))intent="end";
        else if(has(s,"дальше|следующ|после перемены|потом"))intent="next";
        else if(has(s,"кабинет|\\bкаб\\b|где|куда"))intent="room";
        else if(has(s,"сейчас|щас|\\bща\\b|идет")||hasTime)intent="current";
        else if(n>0)intent="find";
        else if(has(s,"расписание|покажи|список|по урокам|по парам"))intent="list";
        else if((follow||!d.isEmpty()&&g.isEmpty())&&!lastIntent.isEmpty()&&sub.isEmpty()&&clean(noDay(GROUP.matcher(s).replaceAll(" ")).replaceAll("[? ,]","")).matches("(?:а|у|ау|и|тогда|атогда|аесли)?")){
            intent=lastIntent;sub=lastSubject;n=lastN;
        }else if(!pred.sure()||intent.equals("edit")||intent.equals("thanks")||intent.equals("help"))intent="list";
        if(!sub.isEmpty()&&!intent.equals("room"))intent="find";
        if(dance&&sub.isEmpty())intent="dance";
        if(bus&&sub.isEmpty())intent="bus";
        if(intent.equals("bus")&&has(s,"девят|одиннадц|автобус|маршрут|рейс")==false&&!bus&&!follow)intent="list";
        if(intent.equals("dance")&&!dance&&!follow)intent="list";
        if(g.isEmpty()&&(follow||!lastGroup.isEmpty()&&!has(s,"все классы|всех классов|оба класса|обоих классов|общ[еий]")))g=lastGroup;
        if(d.isEmpty())d=follow&&!lastDay.isEmpty()?lastDay:today.toString();
        if(d.length()==1)d=today.plusDays((Integer.parseInt(d)-today.getDayOfWeek().getValue()+7)%7).toString();
        LocalDate when=LocalDate.parse(d);
        boolean todayOnly=today.equals(when);
        if(hasTime)t=times(s).get(0);
        else if(!todayOnly)t=0;
        if(!g.isEmpty())lastGroup=g;
        lastDay=d;lastIntent=intent;lastSubject=sub;lastN=n;
        if(intent.equals("dance")){
            if(has(s,"когда|дни|недел")&&!has(s,"завтра|сегодня")){
                List<String> days=new ArrayList<>();for(int i=1;i<=7;i++)if(b.dancing(""+i))days.add(DAYS[i].toLowerCase(RU));
                return new Reply(days.isEmpty()?"В недельном расписании танцев нет.":"Танцы · "+String.join(", ",days)+".");
            }
            return new Reply(human(d)+" · танцы "+(b.dancing(d)?"есть.":"не запланированы."));
        }
        if(intent.equals("bus")){
            String route=routeOf(s);if(route.isEmpty())route=route(when,t);
            TreeSet<Integer> trips=b.trips(route,d);
            return new Reply(human(d)+"\n"+(trips==null?"Для автобуса "+route+" пока нет времени рейсов. Пришли, например, «Автобус "+route.substring(1)+" 19:10, 19:35».":
                has(s,"расписание|покажи|все рейсы|все автобусы")||!todayOnly&&!hasTime?"Автобус "+route+"\n"+tripList(trips):b.busMessage(route,d,t)));
        }
        if(has(s,"все классы|всех классов|оба класса|обоих классов")){g="";lastGroup="";}
        if(s.contains("9")&&s.contains("8")&&GROUP.matcher(s).find()&&has(s,"9\\s*г.*8\\s*б|8\\s*б.*9\\s*г"))g="";
        if(!q&&g.isEmpty()&&d.equals(today.toString())&&!pred.sure()&&sub.isEmpty()&&!has(s,"сегодня|расписан|урок|звонок|кабинет|пары|учеб|предмет|домой|по школе"))
            return new Reply("Не понял сообщение. Я помогаю с уроками, парами, танцами и автобусами. Нажми «Примеры» или уточни класс, день и занятие.");
        StringBuilder text=new StringBuilder(human(d));
        String[] groups=g.isEmpty()?GROUPS:new String[]{g};
        for(String target:groups){
            String response=answer(b,target,d,t,intent,sub,n,todayOnly||hasTime);
            if(g.isEmpty()&&!b.known(target,d)&&!intent.equals("list"))continue;
            text.append("\n\n").append(target).append(" · ").append(response);
        }
        if(text.toString().equals(human(d)))text.append("\nПока нет расписания. Пришли текст или файл, и я составлю его.");
        if(g.isEmpty()&&intent.equals("list"))text.append("\n\nТанцы · ").append(b.dancing(d)?"Да":"Нет");
        return new Reply(text.toString());
    }
    static String answer(Book b,String g,String d,int time,String intent,String filter,int n,boolean current){
        if(!b.known(g,d))return "Нет данных. Пришли расписание.";
        Plan p=b.resolved(g,d);if(p.isEmpty())return "Занятий нет.";
        Slot active=p.active(time),next=p.next(time),x=active==null?next:active;
        if(intent.equals("count"))return "Всего занятий — "+p.size()+".";
        if(intent.equals("finish")||intent.equals("begin")){
            boolean first=intent.equals("begin");Slot at=first?p.firstEntry().getValue():p.lastEntry().getValue();
            if(at.start<0)return "Время пока не указано. "+at.line();
            return (first?"Начало в "+clock(at.start):"Конец в "+clock(at.end))+" · "+at.label()+".";
        }
        if(!filter.isEmpty()){
            List<String> hits=new ArrayList<>();
            for(Slot slot:p.values())if(slot.name.equalsIgnoreCase(filter)||subject(slot.name).equals(filter))hits.add(slot.line());
            return hits.isEmpty()?"В расписании нет предмета «"+filter+"».":String.join("\n",hits);
        }
        if(n!=0)return p.containsKey(n)?p.get(n).line():"Занятия №"+n+" нет.";
        if(intent.equals("list")||!current&&!intent.equals("next"))return "Расписание\n"+p.list();
        if(intent.equals("next"))x=next;
        if(x==null)return p.lastEntry().getValue().start<0?"Время не указано.\n"+p.list():"На сегодня всё.";
        if(x==active)return "Сейчас "+x.line()+"\nДо конца "+left(x.end-time)+".";
        return (intent.equals("next")?"Дальше ":"Ближайшее занятие ")+x.line()+(current?"\nДо начала "+left(x.start-time)+".":"");
    }
}
