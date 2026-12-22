package ru.zvonok.app;

import org.json.*;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;

/** Weekly plans and one-day snapshots. A missing plan differs from an explicitly empty one. */
final class Book {
    static final String A="9Г", B="8Б", M="Мужество", D="Танцы", N="№9", E="№11", BELL="Звонки";
    static final String[] GROUPS={A,B,M};
    static final String[] DAYS={"Ежедневно","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота","Воскресенье"};
    static final Locale RU=new Locale("ru");
    static final int[] DEFAULTS={510,565,620,675,730,785,840,895,950,1005,1060,1115};
    static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMMM",RU);
    static String cap(String s){return s.isEmpty()?s:s.substring(0,1).toUpperCase(RU)+s.substring(1);}
    static String clock(int m){return (m<0)?"—":(m<600?"0":"")+m/60+":"+(m%60<10?"0":"")+m%60;}
    static String left(int m){return m>=60?m/60+" ч"+(m%60==0?"":" "+m%60+" мин"):Math.max(0,m)+" мин";}
    static int minute(LocalTime t){return t.getHour()*60+t.getMinute();}
    static String human(String day){
        if(day.length()==1)return DAYS[Integer.parseInt(day)];
        LocalDate d=LocalDate.parse(day);
        return DAYS[d.getDayOfWeek().getValue()]+", "+d.format(DATE);
    }
    static String week(LocalDate date){return ""+date.getDayOfWeek().getValue();}
    static String route(LocalDate day,int time){
        int w=day.getDayOfWeek().getValue();
        return ((w==2||w==5)&&time>=1140)?N:E;
    }
    static class Slot {
        final int n,start,end;
        final String name,room;
        final boolean auto;
        Slot(int n,String name,String room,int start,int end,boolean auto){
            this.n=n; this.name=name.trim(); this.room=room.trim(); this.start=start; this.end=end; this.auto=auto;
            if(n<1||n>12||this.name.length()>72||this.room.length()>32||this.name.isEmpty()||
              start< -1||end>1440||((start==-1)?end!=-1:end<=start))throw new IllegalArgumentException("Проверь номер, время и название занятия.");
        }
        Slot(JSONArray a)throws JSONException{this(a.getInt(0),a.getString(1),a.getString(2),a.getInt(3),a.getInt(4),a.getBoolean(5));}
        JSONArray json(){return new JSONArray().put(n).put(name).put(room).put(start).put(end).put(auto);}
        String range(){return start<0?"":clock(start)+"–"+clock(end);}
        String place(){return room.isEmpty()?"":room.matches("\\d.*")?"каб. "+room:room;}
        String label(){return name+(room.isEmpty()?"":" · "+place());}
        String line(){return n+". "+(start<0?"":range()+"  ")+label();}
    }
    static class Plan extends TreeMap<Integer,Slot>{
        Plan(){}
        Plan(Plan original){super(original);}
        Slot active(int t){for(Slot s:values())if(t>=s.start&&t<s.end)return s;return null;}
        Slot next(int t){for(Slot s:values())if(t<s.start)return s;return null;}
        Slot currentOrNext(int t){Slot x=active(t);return x!=null?x:next(t);}
        String list(){
            StringBuilder sb=new StringBuilder();
            for(Slot x:values()){if(sb.length()>0)sb.append('\n');sb.append(x.line());}
            return isEmpty()?"Занятий нет":sb.toString();
        }
        void check(){
            int prior=-1;
            for(Slot x:values()){
                if(x.start<0)continue;
                if(x.start<prior)throw new IllegalArgumentException("Занятие №"+x.n+" пересекается с предыдущим. Проверь время или номер.");
                prior=x.end;
            }
        }
    }
    final TreeMap<String,Plan> plans=new TreeMap<>();
    final TreeMap<String,TreeSet<Integer>> buses=new TreeMap<>();
    final TreeMap<String,Boolean> dance=new TreeMap<>();
    boolean demo;
    Book(){}
    static String key(String group,String day){return group+"@"+day;}
    static String group(String key){return key.substring(0,key.indexOf('@'));}
    static String day(String key){return key.substring(key.indexOf('@')+1);}
    static <T> T lookup(Map<String,T> map,String group,String day){
        T v=map.get(key(group,day));
        if(v==null&&day.length()>1)v=map.get(key(group,week(LocalDate.parse(day))));
        return v==null?map.get(key(group,"0")):v;
    }
    boolean known(String g,String day){return lookup(plans,g,day)!=null;}
    Plan get(String g,String day){
        Plan p=lookup(plans,g,day);
        return p==null?new Plan():p;
    }
    Plan edit(String g,String day,boolean reset){
        String k=key(g,day);
        if(reset||!plans.containsKey(k))plans.put(k,reset?new Plan():new Plan(get(g,day)));
        return plans.get(k);
    }
    static String bells(String g){return BELL+(g.isEmpty()?"":" "+g);}
    int[] period(String g,String day,int n){
        if(n<1||n>12)throw new IllegalArgumentException("Укажи номер занятия от 1 до 12.");
        for(String b:new String[]{bells(g),BELL}){
            if(g.equals(M)&&b.equals(BELL))continue;
            Slot x=get(b,day).get(n);
            if(x!=null)return new int[]{x.start,x.end};
        }
        if(g.equals(M))return new int[]{-1,-1};
        return new int[]{DEFAULTS[n-1],DEFAULTS[n-1]+45};
    }
    Plan resolved(String g,String day){
        Plan out=new Plan();
        for(Slot x:get(g,day).values()){
            if(x.auto){
                int[] times=period(g,day,x.n);
                x=new Slot(x.n,x.name,x.room,times[0],times[1],true);
            }
            out.put(x.n,x);
        }
        return out;
    }
    boolean dancing(String day){
        Boolean v=lookup(dance,D,day);
        if(v!=null)return v;
        String w=day.length()>1?week(LocalDate.parse(day)):day;
        return w.equals("2")||w.equals("5");
    }
    TreeSet<Integer> trips(String route,String day){return lookup(buses,route,day);}
    int bus(String r,String day,int t){
        TreeSet<Integer> set=trips(r,day);
        if(set==null)return -2;
        Integer next=set.ceiling(t);
        return next==null?-1:next;
    }
    static String tripList(SortedSet<Integer> xs){
        if(xs==null)return "Нет расписания";
        if(xs.isEmpty())return "Нет рейсов";
        StringBuilder s=new StringBuilder();
        for(int x:xs){if(s.length()>0)s.append(", ");s.append(clock(x));}
        return s.toString();
    }
    String busMessage(String r,String day,int t){
        int n=bus(r,day,t);
        return "Автобус "+r+" · "+(n==-2?"нужны времена рейсов":n==-1?"сегодня рейсов больше нет":n==t?"сейчас":clock(n)+", через "+left(n-t));
    }
    void validate(){
        Set<String> days=new HashSet<>();
        for(int i=1;i<=7;i++)days.add(""+i);
        for(String k:plans.keySet())days.add(day(k));
        for(String d:days)for(String g:GROUPS)resolved(g,d).check();
        for(String k:plans.keySet())if(group(k).startsWith(BELL))plans.get(k).check();
    }
    String summary(String k){
        String d=day(k),g=group(k),head=g+" · "+human(d);
        if(g.equals(N)||g.equals(E))return head+"\n"+tripList(trips(g,d));
        if(g.equals(D))return head+" · "+(dancing(d)?"Да":"Нет");
        return head+"\n"+resolved(g,d).list();
    }
    String encode(){
        try{
            JSONObject o=new JSONObject(),p=new JSONObject(),b=new JSONObject(),a=new JSONObject();
            for(Map.Entry<String,Plan> e:plans.entrySet()){
                JSONArray list=new JSONArray();
                for(Slot x:e.getValue().values())list.put(x.json());
                p.put(e.getKey(),list);
            }
            for(String k:buses.keySet())b.put(k,new JSONArray(buses.get(k)));
            for(String k:dance.keySet())a.put(k,dance.get(k));
            return o.put("version",1).put("demo",demo).put("plans",p).put("bus",b).put("dance",a).toString();
        }catch(JSONException bad){throw new IllegalStateException(bad);}
    }
    static Book decode(String json)throws JSONException{
        Book out=new Book();
        if(json==null||json.isEmpty())return out;
        JSONObject o=new JSONObject(json);
        if(o.optInt("version")!=1)throw new JSONException("Неизвестный формат");
        out.demo=o.optBoolean("demo",false);
        JSONObject p=o.getJSONObject("plans"),b=o.getJSONObject("bus"),a=o.getJSONObject("dance");
        for(Iterator<String> it=p.keys();it.hasNext();){
            String k=it.next(); Plan plan=new Plan(); JSONArray arr=p.getJSONArray(k);
            for(int i=0;i<arr.length();i++){Slot x=new Slot(arr.getJSONArray(i));plan.put(x.n,x);}
            out.plans.put(k,plan);
        }
        for(Iterator<String> it=b.keys();it.hasNext();){
            String k=it.next();TreeSet<Integer> t=new TreeSet<>();JSONArray ar=b.getJSONArray(k);
            for(int i=0;i<ar.length();i++)t.add(ar.getInt(i));
            out.buses.put(k,t);
        }
        for(Iterator<String> it=a.keys();it.hasNext();){String k=it.next();out.dance.put(k,a.getBoolean(k));}
        return out;
    }
    Book copy(){try{return decode(encode());}catch(JSONException ex){throw new IllegalStateException(ex);}}
    static Book example(){
        Book s=new Book();s.demo=true;
        for(int w=1;w<=7;w++){
            for(String g:GROUPS){
                String[] names=g.equals(A)?new String[]{"Алгебра","Русский язык","Физика","История","Английский","Геометрия"}:
                    g.equals(B)?new String[]{"Биология","История","География","Литература","Химия","Физкультура"}:
                    new String[]{"Строевая","Первая помощь"};
                Plan p=s.edit(g,""+w,true);
                for(int i=0;i<names.length;i++){
                    int m=g.equals(M)?-1:DEFAULTS[i]+(g.equals(B)?15:0);
                    p.put(i+1,new Slot(i+1,names[i],g.equals(M)?"":""+(g.equals(B)?301+i:204+i),m,m<0?-1:m+45,false));
                }
            }
        }
        for(String r:new String[]{N,E}){
            TreeSet<Integer> t=new TreeSet<>();for(int m=371;m<1400;m+=r.equals(N)?18:22)t.add(m);
            s.buses.put(key(r,"0"),t);
        }
        return s;
    }
}
