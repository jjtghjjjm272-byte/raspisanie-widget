package ru.zvonok.app;

import static ru.zvonok.app.Lang.*;
import static ru.zvonok.app.Book.*;
import java.util.*;
import java.util.regex.*;
import java.time.*;

/** Extract a tentative transaction. Only the UI can commit it, after preview. */
final class Planner {
    final LocalDate today;
    final Book book;
    final LinkedHashSet<String> changed=new LinkedHashSet<>();
    final LinkedHashSet<String> warnings=new LinkedHashSet<>();
    String group="",day="",special="",busDay="";
    final Set<String> seen=new HashSet<>(),patches=new HashSet<>();
    final Map<String,Integer> counters=new HashMap<>();
    final Map<String,Set<Integer>> written=new HashMap<>();
    int rows,ignored;
    static final Pattern CHANGE=rx("(?<!\\p{L})(?:замен[аи][а-я]*|смени|меняй|меняем|обнови[а-я]*|исправ[а-я]*|добав[а-я]*|измени[а-я]*|постав[а-я]*|перенес[а-я]*|сдвин[а-я]*|запиши|запомни|новое расписание|поменя[а-я]*|поменялся|будет|теперь|вместо|удал[ия][а-я]*|убер[иу]|убрать|отмен[а-я]*|сними|переставь|поставить|загрузи|укажи)(?!\\p{L})");
    static final Pattern CANCEL=rx("отмен[а-я]*|убер[иу]|убрать|сними|удал[ия][а-я]*|не будет|нет уроков|уроков нет|нет занятий|занятий нет|выходной|каникулы|пары нет|нет пар|нет рейсов|рейсов нет|нет танцев|танцев нет");
    static final Pattern BELL_WORD=rx("(?<!\\p{L})(?:расписание\\s+)?(?:звонк[а-я]*|звонок|время уроков|начало уроков)(?!\\p{L})");
    static final Pattern MANY=rx("(?<=\\s)(?=(?:[1-9]|1[012])[.)]\\s*[а-яa-z])");
    static final Pattern SPLIT=rx("\\s*(?:;|\\n|\\r|•|\\|\\||→)\\s*");
    static final Pattern METADATA=rx("^(?:расписани[ея]|уроки|класс|пары|учебн[а-я]+ (?:день|недел[а-я]*)|время|предмет|кабинет|занятия|дата|день недели|номер|каб|смена|на|для|с|№|[\\s\\d.:/(),-])+$");
    static final Pattern HEADER=rx("(?<!\\p{L})(?:расписание(?: занятий| уроков)?|занятия|уроки|класс[ауе]?|группа|пары|для|на сегодня|пожалуйста|у нас|в школе|сегодня|завтра)(?!\\p{L})");
    static final Pattern NOISE=rx("(?<!\\p{L})(?:там|а|у|в|во|на|по|с|к|из|это|до|со|и|плиз|пж|нужно|пусть|тут|время|начало|конец|урок[а-я]*|пар(?:а|ы|ой|е|у|ами|ам)?|заняти[еяй]|для|нам|мне|еще)(?!\\p{L})");
    static final Pattern SHIFT=rx("(?:на\\s+)?(\\d{1,3})\\s*(мин[а-я]*|час[а-я]*)");
    static final Pattern SWAP=rx("(?:поменя[йт][а-я]*|переставь|обменяй)\\s*(?:местами)?\\s*(?:уроки|пары)?\\s*(\\d{1,2})\\s*(?:и|с|,|на)\\s*(\\d{1,2})");
    static final Pattern LIST_DELIM=rx("\\s*,\\s*(?=(?:\\d{1,2}[.)]\\s*)?[а-яa-z](?!аб|уд))");
    Planner(Book old,LocalDate now,String g,String d){today=now;book=old.demo?new Book():old.copy();group=g;day=d;}
    String preview(){
        StringBuilder out=new StringBuilder();
        for(String key:changed){
            if(out.length()>0)out.append("\n\n");
            out.append(book.summary(key));
        }
        if(ignored>0)warnings.add("Не разобрано строк: "+ignored+". Проверь список.");
        for(String warning:warnings)out.append("\n\n").append(warning);
        return out.toString();
    }
    void parse(String input){
        if(input.length()>70000)throw new IllegalArgumentException("Для одного сообщения выбери до 70 000 знаков.");
        String text=low(input).replace("\u200b","").replace("\ufeff","").replaceAll("(?<=\\d)[꞉：](?=\\d)",":")
            .replaceAll("(?<=\\d)\\s*\\|\\s*(?=\\d{1,2}[.:])"," ")
            .replaceAll("(?m)^\\s*[-*#]+\\s*","").replaceAll("(?i)\\b0?([1-9])\\s*[-]?\\s*(?:урок|пара)\\s*[.:]?\\s*(?=\\d{1,2}[.:])","$1) ");
        text=Tables.expand(text,today);
        for(String raw:SPLIT.split(text)){
            if(raw.trim().isEmpty())continue;
            if(++rows>900)throw new IllegalArgumentException("Слишком много строк. Пришли расписание частями.");
            String s=raw.trim().replaceAll("\\s+"," ");
            if(s.length()>1800){ignored++;continue;}
            if(BUS.matcher(s).find()||DANCES.matcher(s).find()){
                read(s);continue;
            }
            s=s.replaceAll("(?<!\\d),(?=\\s*(?:9\\s*г|8\\s*б|мужество)\\b)","\n");
            s=s.replaceAll("\\s+и\\s+(?=(?:9\\s*г|8\\s*б|мужество)\\b)","\n");
            s=s.replaceAll("\\s+(?=(?:9г|8б|мужество)\\s*:)(?<= )","\n");
            s=s.replaceAll(",\\s*(?=\\d{1,2}(?:[.)]\\s*\\p{L}|\\s*(?:урок|пара)))","\n");
            if(!CHANGE.matcher(s).find()&&has(s,"\\d+\\s*(?:урок|пара).*\\d+\\s*(?:урок|пара)"))
                s=s.replaceAll("(?<=\\p{L}|\\d)\\s+(?=\\d{1,2}\\s*(?:урок|пара)\\s+\\p{L})","\n");
            if(!CHANGE.matcher(s).find()&&!BELL_WORD.matcher(s).find()&&s.contains(",")&&!s.matches(".*,(?:\\s*каб\\.?|\\s*ауд\\.?|\\s*класс).*")){
                s=s.replaceAll(",\\s*(?=\\p{L})","\n");
            }
            for(String piece:MANY.matcher(s).replaceAll("\n").split("\n"))if(!piece.trim().isEmpty())read(piece.trim());
        }
        if(changed.isEmpty()){
            if(!group.isEmpty()&&day.isEmpty())throw new IllegalArgumentException("Добавь день недели или дату и список занятий.");
            throw new IllegalArgumentException("Не нашёл занятий. Например, «9Г вторник 1. Алгебра 08:30–09:15 каб. 204».");
        }
        // A complete numbered list replaces one day. Individual corrections are patches.
        for(Map.Entry<String,Set<Integer>> entry:written.entrySet()){
            String k=entry.getKey();Set<Integer> indices=entry.getValue();
            if(patches.contains(k)||ignored>0||group(k).startsWith(BELL))continue;
            boolean full=indices.size()>=2&&Collections.max(indices)==indices.size();
            if(full&&book.plans.get(k).keySet().retainAll(indices))
                warnings.add("Новый список заменит старые занятия для "+group(k)+" · "+human(day(k))+".");
        }
        book.validate();
    }
    String useDay(){
        if(day.isEmpty()){
            day=today.toString();
            warnings.add("День не указан. Изменения только на сегодня, "+today.format(DATE)+".");
        }
        return day;
    }
    void read(String orig){
        String s=orig.trim()
            .replaceAll("(?:кабинет|каб\\.?|аудитори[юя])\\s+(?:у\\s+)?(\\d{1,2})(?:-го)?\\s+(?:урока|урок|пары|пара)\\s+(?:на|в)\\s+(\\d{1,4}[а-я]?)","$1 урок каб. $2")
            .replaceAll("(?:кабинет|каб\\.?|аудитори[юя])\\s+(?:у\\s+)?([а-я]+)\\s+(?:урока|урок|пары|пара)\\s+(?:на|в)\\s+(\\d{1,4}[а-я]?)","$1 урок каб. $2")
            .replaceAll("(?<![\\d:.])(\\d{1,4}[а-я]?)\\s+(?:каб(?:инет[еа]?)?|аудитории)(?!\\p{L})","каб. $1")
            .replaceAll("(?<!\\p{L})в\\s+спорт\\s*зале(?!\\p{L})","спортзал")
            .replaceAll("(?<!\\p{L})в\\s+актовом\\s+зале(?!\\p{L})","акт. зал");
        String g=groupOf(s),d=dayOf(s,today);
        if(!g.isEmpty()){
            special="";
            group=g; s=GROUP.matcher(s).replaceAll(" ");
        }
        if(!d.isEmpty()){day=d;s=noDay(s);}
        if(DANCES.matcher(orig).find()){
            special="";boolean on=!has(orig,"\\bнет\\b|\\bне\\b|отмен|убер|без танц|не будет|минус|выключ");
            Matcher matcher=DAY.matcher(orig);Set<String> ds=new LinkedHashSet<>();
            while(matcher.find()&&d.length()<=1){int w=weekday(matcher.group(1));if(w>0)ds.add(""+w);}
            if(ds.size()>1&&on&&!has(orig,"добав|еще|тоже")){
                for(int w=1;w<=7;w++)if(!ds.contains(""+w)&&book.dancing(""+w))dance(""+w,false);
            }
            if(ds.isEmpty())ds.add(useDay());for(String dd:ds)dance(dd,on);
            return;
        }
        if(BUS.matcher(orig).find()&&!BELL_WORD.matcher(orig).find()){
            special=routeOf(orig);busDay=d.isEmpty()?"0":d;
            if(special.isEmpty())throw new IllegalArgumentException("Какой маршрут записать? Укажи «Автобус 9» или «Автобус 11» и время рейсов.");
            if(d.length()==1){
                Matcher days=DAY.matcher(orig);boolean done=false;
                while(days.find()){
                    int w=weekday(days.group(1));if(w>=0){busDay=""+w;saveBus(orig);done=true;}
                }
                if(done)return;
            }
            saveBus(orig); return;
        }
        if(special.equals(N)||special.equals(E)){
            if(!d.isEmpty())busDay=d;
            if(g.isEmpty()&&!BELL_WORD.matcher(s).find()&&subject(s).isEmpty()){saveBus(s);return;}
            special="";
        }
        if(BELL_WORD.matcher(s).find()){
            special=bells(g);day=d.isEmpty()?"0":d;s=BELL_WORD.matcher(s).replaceAll(" ");
        }
        s=HEADER.matcher(s).replaceAll(" ");
        s=clean(s.replaceAll("(?<!\\p{L})(?:у|для|на|в|во|по)\\s*(?=:|$)",""));
        if(s.isEmpty()||METADATA.matcher(s).matches()&&times(s).isEmpty()&&!CANCEL.matcher(orig).find())return;
        if(special.startsWith(BELL)){
            ArrayList<Integer> tt=times(s);
            if(tt.isEmpty())return;
            int n=number(TIME.matcher(s).replaceAll(" "));
            boolean ranges=has(s,"\\d\\s*(?:-|до)\\s*\\d")||tt.size()==2&&n!=0;
            if(ranges&&tt.size()%2!=0)throw new IllegalArgumentException("Укажи начало и конец каждого звонка.");
            String k=key(special,useDay());
            if(n==0)n=counters.getOrDefault(k,0)+1;
            for(int i=0;i<tt.size();i+=ranges?2:1){
                int start=tt.get(i),end=ranges?tt.get(i+1):start+45;
                store(special,day,new Slot(n,"Звонок","",start,end,false),false);
                n++;
            }
            return;
        }
        if(group.isEmpty()){
            if(!subject(s).isEmpty()||TIME.matcher(s).find()||ORDER.matcher(s).find()||LEAD.matcher(s).find())
                throw new Missing("Для кого это расписание? Выбери группу, и я разберу сообщение.");
            ignored++;return;
        }
        if(day.equals("0"))day="";
        String dd=useDay(),k=key(group,dd);
        boolean edit=CHANGE.matcher(s).find()||CANCEL.matcher(orig).find()||has(orig,"в спортзале|в актовом зале");
        Plan old=book.resolved(group,dd);
        Matcher sw=SWAP.matcher(s);
        if(sw.find()){
            int a=integer(sw,1),b=integer(sw,2);
            if(!old.containsKey(a)||!old.containsKey(b))throw new IllegalArgumentException("Проверь номера, для обмена нужны оба занятия.");
            Slot first=old.get(a),second=old.get(b);
            store(group,dd,new Slot(a,second.name,second.room,first.start,first.end,first.auto),true);
            store(group,dd,new Slot(b,first.name,first.room,second.start,second.end,second.auto),true);
            return;
        }
        ArrayList<Integer> tt=times(s);
        if(tt.size()>2)throw new IllegalArgumentException("Отдели каждый урок новой строкой. В одной строке вижу больше двух отметок времени.");
        String rest=clean(TIME.matcher(s).replaceAll(" "));
        String rm=room(rest);
        if(!rm.isEmpty()){
            if(ROOM.matcher(rest).find())rest=ROOM.matcher(rest).replaceAll(" ");
            else rest=TAIL_ROOM.matcher(rest).replaceFirst(" ");
        }
        rest=clean(rest);
        int n=number(rest);
        if(n==0&&rest.matches("[1-9]|1[012]"))n=Integer.parseInt(rest);
        String noIndex=LEAD.matcher(ORDER.matcher(rest).replaceAll(" ")).replaceFirst(" ");
        if(n==0&&edit){
            Matcher numeral=rx("(?:удали|отмени|убери|измени|поменяй|замени|перенеси)\\s+№?\\s*(1[012]|[1-9])\\b").matcher(rest);
            if(numeral.find()){n=integer(numeral,1);noIndex=numeral.replaceFirst(" ");}
        }
        String existing=subject(rest);
        if(n==0&&(!existing.isEmpty()&&(edit||!rm.isEmpty()&&tt.isEmpty()&&has(orig,"кабинет|теперь|новый|в спортзале|в актовом зале|в \\d{2,4}\\s*(?:$|каб)")))){
            for(Slot x:old.values())if(x.name.equalsIgnoreCase(existing)){n=x.n;break;}
        }
        if(CANCEL.matcher(orig).find()){
            if(n==0&&!existing.isEmpty())throw new IllegalArgumentException("Не вижу «"+existing+"» в этот день. Укажи номер занятия.");
            if(n==0&&!has(orig,"выходной|каникул|заняти|все|уроков нет|нет уроков|пары нет|нет пар|уроки отмен|отменены уроки"))
                throw new IllegalArgumentException("Какое занятие отменить? Напиши номер или предмет.");
            Plan target=book.edit(group,dd,n==0);
            if(n!=0&&target.remove(n)==null)throw new IllegalArgumentException("Нет занятия №"+n+" в этот день.");
            changed.add(k);seen.add(k);return;
        }
        Matcher sh=SHIFT.matcher(rest);
        if(sh.find()&&has(rest,"позже|раньше|сдвин|перенес")){
            int delta=integer(sh,1)*(sh.group(2).startsWith("час")?60:1)*(rest.contains("раньше")?-1:1);
            for(Slot x:old.values())if((n==0||x.n==n)&&x.start>=0)
                store(group,dd,new Slot(x.n,x.name,x.room,x.start+delta,x.end+delta,false),true);
            return;
        }
        if(n==0&&tt.size()>0)for(Slot x:old.values())if(x.start==tt.get(0)){n=x.n;break;}
        if(n==0&&edit&&has(rest,"кабинет|каб\\.|перенес|вместо")&&!existing.isEmpty()&&old.isEmpty()&&tt.isEmpty())
            throw new IllegalArgumentException("Для этого дня пока нет расписания. Укажи номер и название занятия.");
        if(n==0)n=has(rest,"добав")&&!old.isEmpty()?old.lastKey()+1:counters.getOrDefault(k,0)+1;
        if(n>12)throw new IllegalArgumentException("Больше 12 занятий за день. Добавь заголовок следующего дня.");
        Slot prev=old.get(n);
        String raw=noIndex.replaceAll("(?:->|=>|(?<!\\p{L})на(?!\\p{L}))\\s*"," на ").trim();
        if(has(raw,"вместо")){
            int divider=raw.indexOf("вместо");
            String[] sides={raw.substring(0,divider),raw.substring(divider+6)};
            if(!subject(sides[0]).isEmpty()){
                String from=subject(sides[1]);
                for(Slot x:old.values())if(x.name.equals(from)){n=x.n;prev=x;break;}
                raw=sides[0];
            }else if(!existing.isEmpty()){
                Matcher match=PATTERNS.get(existing).matcher(sides[1]);raw=match.replaceFirst("");
            }
        }else if(edit&&has(raw,"\\sна\\s")&&!has(raw,"на (?:час|мин)"))raw=raw.substring(raw.lastIndexOf(" на ")+4);
        raw=CHANGE.matcher(raw).replaceAll(" ");
        raw=NOISE.matcher(raw).replaceAll(" ").replaceAll("(?<!\\p{L})(?:новый|новом|замену|меняется|кабинет|каб|уроком|урок|был[аио]?|стала?|будут|будем|делаем|стоит|проведи|вторую|проведут|кабинете|новое)(?!\\p{L})"," ");
        raw=clean(raw.replaceAll("[|#]"," "));
        if(raw.matches("\\d+"))raw="";
        String title=name(raw);
        if(!existing.isEmpty()&&edit&&matchesJustSubject(raw,existing))title=existing;
        if(title.isEmpty()&&prev!=null&&(!rm.isEmpty()||!tt.isEmpty()))title=prev.name;
        if(title.isEmpty()||!has(title,"\\p{L}")||title.length()>72){
            if(!rm.isEmpty()||!tt.isEmpty())throw new IllegalArgumentException("Не вижу названия для занятия №"+n+". Добавь предмет.");
            ignored++;return;
        }
        if(!edit&&tt.isEmpty()&&rm.isEmpty()&&title.contains(" ")&&subject(title).isEmpty()&&!group.equals(M)&&!LEAD.matcher(s).find()&&!ORDER.matcher(s).find()){
            ignored++;return;
        }
        if(edit&&prev!=null&&rm.isEmpty())rm=prev.room;
        int from=-1,to=-1;boolean auto=tt.isEmpty();
        if(!tt.isEmpty()){
            from=tt.get(0);to=tt.size()==2?tt.get(1):from+(edit&&prev!=null&&prev.start>=0?prev.end-prev.start:45);
            if(tt.size()==1)warnings.add("Для начала без времени окончания использовал длительность занятия или 45 минут.");
        }else if(prev!=null&&(edit||prev.name.equals(title))){from=prev.start;to=prev.end;auto=prev.auto;}
        if(auto&&!group.equals(M)&&book.get(bells(group),dd).get(n)==null&&book.get(BELL,dd).get(n)==null)warnings.add("Часть времени взята из стандартных звонков. Их можно поменять в чате.");
        store(group,dd,new Slot(n,title,rm,from,to,auto),edit);
    }
    boolean matchesJustSubject(String raw,String existing){
        return PATTERNS.get(existing).matcher(raw).replaceAll("").trim().matches("(?:по|для|у|будет|занятие|урок|теперь|новый|\\s|[.,:-])*");
    }
    void store(String g,String d,Slot x,boolean edit){
        String k=key(g,d);
        if(edit)patches.add(k);
        Set<Integer> w=written.computeIfAbsent(k,z->new HashSet<>());
        if(!w.add(x.n)&&!edit)throw new IllegalArgumentException("Дважды указано занятие №"+x.n+" для "+g+" · "+human(d)+". Проверь строки.");
        Plan p=book.edit(g,d,false);
        p.put(x.n,x);counters.put(k,x.n);seen.add(k);changed.add(k);
    }
    void dance(String dd,boolean on){String k=key(D,dd);book.dance.put(k,on);changed.add(k);}
    void saveBus(String text){
        String s=noDay(text);
        List<Integer> tt=times(s);boolean cancel=CANCEL.matcher(s).find();
        if(tt.isEmpty()&&!cancel)return;
        String k=key(special,busDay);
        if(!seen.contains(k)){
            TreeSet<Integer> before=book.trips(special,busDay);
            book.buses.put(k,(before!=null&&(has(s,"добав|еще")||cancel&&!tt.isEmpty()))?new TreeSet<>(before):new TreeSet<>());
        }
        TreeSet<Integer> list=book.buses.get(k);
        if(cancel){if(tt.isEmpty())list.clear();else list.removeAll(tt);}else list.addAll(tt);
        seen.add(k);changed.add(k);
    }
    static class Missing extends IllegalArgumentException {Missing(String message){super(message);}}
}
