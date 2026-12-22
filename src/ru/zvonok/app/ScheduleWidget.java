package ru.zvonok.app;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import static ru.zvonok.app.Book.*;

public final class ScheduleWidget extends AppWidgetProvider {
    static final int GREEN=0xFF65E68A,WHITE=0xFFFAFAFC,GRAY=0xFFB4B4BD;
    static final int[][] IDS={
        {R.id.a_room,R.id.a_name,R.id.a_range,R.id.a_hint,R.id.a_timer,R.id.a_row0,R.id.a_row1,R.id.a_row2,R.id.a_row3,R.id.a_row4,R.id.a_row5},
        {R.id.b_room,R.id.b_name,R.id.b_range,R.id.b_hint,R.id.b_timer,R.id.b_row0,R.id.b_row1,R.id.b_row2,R.id.b_row3,R.id.b_row4,R.id.b_row5}};
    static final int[] PAIRS={R.id.pair0,R.id.pair1,R.id.pair2};
    static final String TICK="ru.zvonok.app.REFRESH";
    private static AlarmManager.OnAlarmListener listener;
    static ComponentName component(Context c){return new ComponentName(c,ScheduleWidget.class);}
    static PendingIntent alarmIntent(Context c){
        return PendingIntent.getBroadcast(c,1,new Intent(c,ScheduleWidget.class).setAction(TICK),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static boolean precise(Context c){return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static void schedule(Context context,Moment m){
        Context c=context.getApplicationContext();
        AlarmManager alarms=c.getSystemService(AlarmManager.class);
        if(listener!=null){alarms.cancel(listener);listener=null;}
        PendingIntent pi=alarmIntent(c);
        if(m==null){alarms.cancel(pi);return;}
        long at=m.at(m.change)+300;
        if(precise(c)){
            try{alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);return;}
            catch(SecurityException ignored){}
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);
        // Best effort while this process is resident. The PendingIntent survives eviction.
        listener=()->refresh(c);
        try{alarms.setExact(AlarmManager.RTC,at,"schedule transition",listener,new Handler(Looper.getMainLooper()));}
        catch(SecurityException ignored){}
    }
    static void refresh(Context c){
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        int[] ids=manager.getAppWidgetIds(component(c));
        if(ids.length==0){schedule(c,null);return;}
        Book book=new Store(c).load();Moment m=new Moment(book,LocalDateTime.now());
        for(int id:ids){
            Bundle opt=manager.getAppWidgetOptions(id);
            int w=opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,310);
            int h=opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,215);
            if(Build.VERSION.SDK_INT>=31){
                ArrayList<android.util.SizeF> sizes=opt.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
                if(sizes!=null&&sizes.size()>0&&sizes.size()<=16){
                    Map<android.util.SizeF,RemoteViews> bySize=new LinkedHashMap<>();
                    for(android.util.SizeF size:sizes)bySize.put(size,draw(c,book,m,(int)size.getWidth(),(int)size.getHeight()));
                    manager.updateAppWidget(id,new RemoteViews(bySize));continue;
                }
            }
            manager.updateAppWidget(id,draw(c,book,m,w,h));
        }
        schedule(c,m);
    }
    @Override public void onReceive(Context c,Intent intent){
        String a=intent.getAction();
        if(TICK.equals(a)||Intent.ACTION_TIME_CHANGED.equals(a)||Intent.ACTION_DATE_CHANGED.equals(a)||
            Intent.ACTION_TIMEZONE_CHANGED.equals(a)||Intent.ACTION_BOOT_COMPLETED.equals(a)||
            Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)||"android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(a))refresh(c);
        else super.onReceive(c,intent);
    }
    @Override public void onDisabled(Context c){schedule(c,null);}
    @Override public void onUpdate(Context c,AppWidgetManager mgr,int[] ids){refresh(c);}
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager mgr,int id,Bundle changes){refresh(c);}
    static void text(RemoteViews r,int id,CharSequence value){r.setTextViewText(id,value);}
    static void visible(RemoteViews r,int id,boolean yes){r.setViewVisibility(id,yes?View.VISIBLE:View.GONE);}
    static void size(RemoteViews r,int id,float dp){r.setTextViewTextSize(id,TypedValue.COMPLEX_UNIT_DIP,dp);}
    static void timer(RemoteViews r,int id,long target){
        visible(r,id,target>0);
        r.setChronometerCountDown(id,true);
        r.setChronometer(id,SystemClock.elapsedRealtime()+Math.max(0,target-System.currentTimeMillis()),null,target>0);
    }
    static String compact(String name){
        switch(name){
            case "Русский язык":return "Русский";
            case "Физкультура":return "Физ-ра";
            case "Обществознание":return "Общество";
            case "Разговоры о важном":return "Разговоры";
            case "Вероятность и статистика":return "Вер. и стат.";
            case "Информатика":return "Информ.";
            case "Английский":return "Англ. язык";
            default:return name;
        }
    }
    static RemoteViews draw(Context c,Book book,Moment m,int width,int height){
        RemoteViews r=new RemoteViews(c.getPackageName(),R.layout.widget);
        boolean narrow=width<300,shorter=height<194,tiny=height<162;
        int pad=shorter?7:11;
        float dp=c.getResources().getDisplayMetrics().density;
        r.setViewPadding(R.id.widget,(int)((narrow?11:15)*dp),(int)(pad*dp),(int)((narrow?11:15)*dp),(int)(pad*dp));
        int extra=Math.min(6,Math.max(0,(height-200)/18));
        visible(r,R.id.head,!tiny);
        text(r,R.id.widget_title,book.demo?"Расписание · демо":"Расписание");
        text(r,R.id.date,human(m.day));
        if(narrow){size(r,R.id.date,10);size(r,R.id.widget_title,14);}
        for(int idx=0;idx<2;idx++){
            Plan p=m.school[idx];Slot active=p.active(m.t);
            Slot focus=active==null?p.next(m.t):active;
            boolean over=focus==null&&!p.isEmpty();
            if(over)focus=p.lastEntry().getValue();
            int[] ids=IDS[idx];
            text(r,ids[0],focus==null?"":focus.place().isEmpty()?"каб. —":focus.place());
            text(r,ids[1],focus==null?(book.known(GROUPS[idx],m.day)?"Выходной":"Нет данных"):(narrow||focus.name.length()>16?compact(focus.name):focus.name));
            size(r,ids[1],narrow||focus!=null&&focus.name.length()>14?13:15);
            text(r,ids[2],focus==null?"Открыть чат":focus.range());
            if(!tiny)visible(r,ids[2],true);
            text(r,ids[3],over?"Уроки закончились":focus==null?"":active!=null?"До конца":"До начала");
            visible(r,ids[3],focus!=null);
            if(focus!=null&&!over){
                int target=active==null?focus.start:focus.end;
                timer(r,ids[4],m.at(target));
                if(narrow||target-m.t>=60)size(r,ids[4],narrow?12:14);
                r.setTextColor(ids[4],active!=null?GREEN:WHITE);
            }else timer(r,ids[4],0);
            List<Slot> list=new ArrayList<>(p.values());
            int start=over?Math.max(0,list.size()-1-extra):list.indexOf(focus)+1;
            for(int j=0;j<6;j++){
                Slot x=j<extra&&start+j<list.size()?list.get(start+j):null;
                int id=ids[5+j];visible(r,id,x!=null&&x!=focus);
                if(x!=null){
                    String shortName=width<355?compact(x.name):x.name;
                    String suffix=x.room.isEmpty()?"":" · "+x.room;
                    if(narrow&&shortName.length()+suffix.length()>13)suffix="";
                    SpannableString line=new SpannableString(clock(x.start)+"  "+shortName+suffix);
                    line.setSpan(new ForegroundColorSpan(WHITE),7,7+shortName.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    text(r,id,line);
                }
            }
        }
        boolean waiting=m.bus>m.t;
        timer(r,R.id.bus_timer,waiting?m.at(m.bus):0);
        size(r,R.id.bus_timer,narrow||m.bus-m.t>=60?14:18);
        text(r,R.id.route,(width<395?"":"Автобус ")+m.route);
        if(width<395){size(r,R.id.route,12);r.setTextColor(R.id.route,WHITE);}
        visible(r,R.id.bus_status,!waiting);
        text(r,R.id.bus_status,m.bus==-2?"Нет данных":m.bus==-1?"Рейсов нет":"Сейчас");
        r.setTextColor(R.id.bus_status,m.bus==m.t?GREEN:GRAY);
        visible(r,R.id.bus_arrival,waiting&&!shorter);text(r,R.id.bus_arrival,"в "+clock(m.bus));
        text(r,R.id.dance,m.dance?"Да":"Нет");r.setTextColor(R.id.dance,m.dance?GREEN:WHITE);
        int limit=tiny?1:height<242?2:3;
        List<Slot> pairs=new ArrayList<>(m.pairs.values());
        Slot now=m.pairs.currentOrNext(m.t);int first=Math.max(0,Math.min(pairs.indexOf(now),pairs.size()-limit));
        for(int j=0;j<3;j++){
            boolean display=j<limit&&first+j<pairs.size();
            int id=PAIRS[j];visible(r,id,display||j==0);
            if(display){
                Slot x=pairs.get(first+j);
                size(r,id,narrow||x.name.length()>15?10:11);
                text(r,id,x.n+" · "+x.name);
                r.setTextColor(id,x==now?GREEN:WHITE);
            }else text(r,id,book.known(M,m.day)?"Нет занятий":"Нет расписания");
        }
        Intent open=new Intent(c,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        r.setOnClickPendingIntent(R.id.widget,PendingIntent.getActivity(c,2,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
        return r;
    }
}
