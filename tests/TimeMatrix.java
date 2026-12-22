package ru.zvonok.app;

import static ru.zvonok.app.Book.*;
import java.util.*;
import java.time.*;

public class TimeMatrix {
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static String signature(Moment m){
        StringBuilder s=new StringBuilder(m.day).append(m.route).append(m.dance).append(m.bus).append(m.t==m.bus);
        for(Plan p:new Plan[]{m.school[0],m.school[1],m.pairs}){
            Slot x=p.currentOrNext(m.t);
            s.append('|').append(x==null?0:x.n).append(p.active(m.t)!=null);
        }
        return s.toString();
    }
    public static void main(String[] args)throws Exception{
        ZoneId zone=ZoneId.of("Asia/Irkutsk");TimeZone.setDefault(TimeZone.getTimeZone(zone));
        Book b=Book.example();b.demo=false;
        for(String route:new String[]{N,E}){
            TreeSet<Integer> trips=new TreeSet<>();
            for(int i=405;i<1390;i+=(route.equals(N)?12:23))trips.add(i);
            b.buses.put(key(route,"0"),trips);
        }
        String holiday="2027-01-01";
        b.edit(A,holiday,true);
        b.buses.put(key(N,holiday),new TreeSet<>());
        b.dance.put(key(D,holiday),false);
        b.edit(M,"3",true).put(1,new Slot(1,"ОФП","",1000,1110,false));
        b.validate();
        LocalDateTime start=LocalDate.of(2026,12,15).atStartOfDay();
        int transitions=0,minutes=28*24*60;
        Moment prev=null;String sig="";
        for(int i=0;i<minutes;i++){
            LocalDateTime time=start.plusMinutes(i);Moment m=new Moment(b,time);int w=time.getDayOfWeek().getValue();
            boolean tueFri=w==2||w==5;
            String bus=tueFri&&time.toLocalTime().getHour()>=19?"№9":"№11";
            check(m.route.equals(bus),"route "+time);
            check(m.dance==(tueFri&&!m.day.equals(holiday)),"dance "+time);
            check(m.bus<0||m.bus>=m.t,"negative timer "+time);
            check(m.change>m.t&&m.change<=1440,"invalid alarm "+time);
            check(m.at(m.change)>time.atZone(zone).toInstant().toEpochMilli(),"alarm in past");
            for(Plan p:m.school){
                if(p.isEmpty())continue;
                Slot active=p.active(m.t);
                if(active!=null)check(active.start<=m.t&&active.end>m.t,"active mismatch");
                Slot next=p.next(m.t);
                if(next!=null)check(next.start>m.t,"next mismatch");
            }
            String current=signature(m);
            if(prev!=null&&!current.equals(sig)){
                transitions++;
                check(prev.change==prev.t+1,"missing refresh between "+time.minusMinutes(1)+" and "+time);
            }
            sig=current;prev=m;
        }
        check(b.bus(N,holiday,1150)==-1,"empty trips");
        check(new Book().bus(E,"2",500)==-2,"missing trips");
        System.out.println("Time matrix: "+minutes+" minutes, "+transitions+" transitions");
    }
}
