package ru.zvonok.app;

import static ru.zvonok.app.Book.*;
import static ru.zvonok.app.Lang.*;
import java.util.*;
import java.util.regex.*;
import java.time.*;

/** Questions requiring reasoning across days, classes, or more than one schedule. */
final class Advice {
    static String answer(Book b,LocalDateTime now,String s,String group,String day,String subject,String prevGroup){
        LocalDate date=now.toLocalDate();int t=minute(now.toLocalTime());
        boolean selected=!day.isEmpty()&&!day.equals("0");
        if(selected){
            if(day.length()>1)date=LocalDate.parse(day);
            else date=date.plusDays((Integer.parseInt(day)-date.getDayOfWeek().getValue()+7)%7);
            if(!date.equals(now.toLocalDate()))t=0;
        }
        String k=date.toString();
        String g=group.isEmpty()?prevGroup:group;
        boolean bus=BUS.matcher(s).find();
        boolean both=has(s,"оба класса|обоих класс|мы оба|вместе|у обоих|оба свободны|обе группы|общая перемена|9\\s*г.*8\\s*б|8\\s*б.*9\\s*г");
        List<Integer> times=times(s);
        if(!times.isEmpty())t=times.get(0);
        if(DANCES.matcher(s).find()&&has(s,"когда (?:будут |у нас |у меня )?(?:ближайш|следующ|опять)|через сколько дней|сколько дней до")){
            for(int j=has(s,"следующ|опять")?1:0;j<=14;j++){
                String d=date.plusDays(j).toString();
                if(b.dancing(d))return "Танцы · "+human(d)+(j==0?"":j==1&&date.equals(now.toLocalDate())?" (завтра)":"")+".";
            }
            return "На ближайшие две недели танцы не записаны.";
        }
        if(!subject.isEmpty()&&!selected&&has(s,"когда|ближайш|следующ|в какие дни|на неделе|сколько раз")&&!bus){
            return find(b,date,t,g,subject,s);
        }
        if(bus||has(s,"успею на (?:9|11)|как уехать|на чем уехать")){
            boolean afterSchool=has(s,"после (?:последнего |всех )?(?:урок|школ|заняти|пар|учеб)|со школы|когда освобо|успе[ею]|после мужества");
            if(afterSchool||has(s,"до остановки|доехать|с учетом дороги")){
                if(g.isEmpty()&&afterSchool&&!both)return "Укажи класс, чтобы посчитать пересадку. Например, «Какой автобус после уроков у 9Г, если до остановки 7 минут?»";
                int departed=t;
                if(afterSchool){
                    for(String x:both?new String[]{A,B}:new String[]{g}){
                        Plan p=b.resolved(x,k);
                        if(p.isEmpty()||p.lastEntry().getValue().end<0)return x+" · не знаю время конца занятий на "+human(k).toLowerCase(RU)+".";
                        departed=Math.max(departed,p.lastEntry().getValue().end);
                    }
                }
                Matcher walk=rx("(?<![\\d:])(\\d{1,3})\\s*(?:мин|м\\b)").matcher(s);
                int extra=walk.find()?integer(walk,1):0;
                int at=departed+extra;
                if(at>=1440)return "До остановки получится дойти только на следующий день.";
                String r=routeOf(s);if(r.isEmpty())r=route(date,at);
                int trip=b.bus(r,k,at);
                String intro=human(k)+"\n"+(afterSchool?"Можно выйти в ":"Выход в ")+clock(departed)+(extra==0?" (без учёта дороги).":" · у остановки в "+clock(at)+".");
                if(trip<0)return intro+"\n"+(trip==-2?"Нужны времена рейсов №"+r.substring(1)+".":"У "+r+" после этого времени рейсов нет.");
                return intro+"\nАвтобус "+r+" в "+clock(trip)+(trip==at?" · без запаса времени.":" · запас "+left(trip-at)+".");
            }
            if(has(s,"какой (?:номер |будет |покажет |у меня )?(?:автобус|маршрут)")&&!times.isEmpty()){
                String r=route(date,t);
                return human(k)+" в "+clock(t)+" · "+(b.trips(r,k)==null?"автобус "+r+". Время рейсов пока не задано.":b.busMessage(r,k,t));
            }
        }
        if(both&&has(s,"освобод|законч|до скольки|домой|кто раньше|кто позже|общая перемена|пересекаются|одновремен|вместе")){
            Plan a=b.resolved(A,k),z=b.resolved(B,k);
            if(a.isEmpty()||z.isEmpty())return "Для сравнения нужно расписание обоих классов на "+human(k).toLowerCase(RU)+".";
            int ae=a.lastEntry().getValue().end,be=z.lastEntry().getValue().end;
            if(has(s,"перемен|пересекаются|одновремен")){
                int start=Math.max(t,Math.max(a.firstEntry().getValue().start,z.firstEntry().getValue().start));
                int end=Math.min(ae,be);
                for(int at=start;at<end;at++){
                    if(a.active(at)!=null||z.active(at)!=null)continue;
                    int stop=at+1;
                    while(stop<end&&a.active(stop)==null&&z.active(stop)==null)stop++;
                    return human(k)+" · общая перемена с "+clock(at)+" до "+clock(stop)+" ("+left(stop-at)+").";
                }
                return "Общих перемен до конца занятий не нашёл.";
            }
            return human(k)+"\n9Г · "+clock(ae)+"\n8Б · "+clock(be)+"\n"+(ae==be?"Заканчивают одновременно.":(ae<be?A:B)+" заканчивает на "+left(Math.abs(ae-be))+" раньше. Оба класса свободны с "+clock(Math.max(ae,be))+".");
        }
        if(has(s,"сколько (?:еще )?осталось (?:урок|пар|заняти)|осталось ли (?:урок|пар)|сколько (?:уроков|пар) (?:еще )?осталось|сколько (?:уроков|пар) еще")){
            StringBuilder sb=new StringBuilder(human(k));
            for(String target:g.isEmpty()?new String[]{A,B}:new String[]{g}){
                if(!b.known(target,k)){sb.append("\n").append(target).append(" · нет данных");continue;}
                Plan plan=b.resolved(target,k);int left=0;
                for(Slot x:plan.values())if(x.start>t)left++;
                if(!plan.isEmpty()&&plan.lastEntry().getValue().start<0)sb.append("\n").append(target).append(" · время не указано");
                else sb.append("\n").append(target).append(" · ").append(plan.active(t)==null?"впереди ":"после текущего занятия ещё ").append(left);
            }
            return sb.toString();
        }
        if(has(s,"сколько (?:длится |идет )?перемена|длинная перемена|какие перемены|все перемены|окна|перерыв между")){
            if(g.isEmpty())return "Для какого класса показать перемены? Например, «Какие перемены у 8Б?»";
            Plan p=b.resolved(g,k);StringBuilder sb=new StringBuilder();int prev=-1;
            for(Slot x:p.values()){
                if(prev>=0&&x.start>prev)sb.append("\n").append(clock(prev)).append("–").append(clock(x.start)).append(" · ").append(left(x.start-prev));
                prev=x.end;
            }
            return g+" · "+human(k)+(sb.length()==0?"\nНе нашёл перемен.":sb.toString());
        }
        if(has(s,"на недел[юе]|всю неделю|по дням|ближайшие 7 дней")&&!bus&&!DANCES.matcher(s).find()&&subject.isEmpty()){
            if(g.isEmpty())return "Для кого показать неделю? Например, «Расписание 9Г на неделю».";
            StringBuilder sb=new StringBuilder(g+" · ближайшие 7 дней");
            for(int i=0;i<7;i++){
                String d=date.plusDays(i).toString();sb.append("\n\n").append(human(d)).append("\n").append(b.known(g,d)?b.resolved(g,d).list():"Нет данных");
            }
            return sb.toString();
        }
        return null;
    }
    static String find(Book b,LocalDate date,int t,String group,String sub,String text){
        boolean list=has(text,"в какие дни|на неделе|сколько раз");
        List<String> rows=new ArrayList<>();int first=1440;
        for(int i=0;i<(list?7:15);i++){
            String key=date.plusDays(i).toString();
            for(String g:group.isEmpty()?GROUPS:new String[]{group}){
                for(Slot x:b.resolved(g,key).values()){
                    if(!x.name.equalsIgnoreCase(sub)&&!subject(x.name).equals(sub))continue;
                    if(!list&&i==0&&x.start>=0&&x.start<t)continue;
                    if(!list&&x.start>first)continue;
                    if(!list&&x.start<first){rows.clear();first=x.start;}
                    rows.add(g+" · "+human(key)+"\n"+x.line());
                }
            }
            if(!list&&!rows.isEmpty())break;
        }
        return rows.isEmpty()?"В загруженных данных не нашёл «"+sub+"» на ближайшие "+(list?7:15)+" дней.":(list?sub+" · занятий за 7 дней — "+rows.size()+"\n\n":"")+String.join("\n\n",rows);
    }
}
