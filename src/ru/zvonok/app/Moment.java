package ru.zvonok.app;

import java.time.*;
import static ru.zvonok.app.Book.*;

final class Moment {
    final LocalDate date;
    final String day,route;
    final int t,bus,change;
    final boolean dance;
    final Plan[] school;
    final Plan pairs;
    Moment(Book book,LocalDateTime now){
        date=now.toLocalDate();day=date.toString();t=minute(now.toLocalTime());
        school=new Plan[]{book.resolved(A,day),book.resolved(B,day)};
        route=Book.route(date,t);bus=book.bus(route,day,t);
        dance=book.dancing(day);pairs=book.resolved(M,day);
        int next=1440;
        if(!route.equals(Book.route(date,1439)))next=1140;
        if(bus>=t)next=Math.min(next,bus==t?t+1:bus);
        for(Plan p:new Plan[]{school[0],school[1],pairs})for(Slot x:p.values()){
            if(x.start>t)next=Math.min(next,x.start);
            if(x.end>t)next=Math.min(next,x.end);
        }
        change=next;
    }
    long at(int minute){
        return date.atStartOfDay().plusMinutes(minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
