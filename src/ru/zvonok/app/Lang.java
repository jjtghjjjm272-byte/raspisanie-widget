package ru.zvonok.app;

import static ru.zvonok.app.Book.*;
import java.util.*;
import java.util.regex.*;
import java.time.*;

final class Lang {
    static Pattern rx(String s){return Pattern.compile(s,Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE|("Dalvik".equals(System.getProperty("java.vm.name"))?0:Pattern.UNICODE_CHARACTER_CLASS));}
    static String low(String s){return s.toLowerCase(RU).replace('ё','е').replace('\u00a0',' ').replace('−','-').replace('—','-').replace('–','-');}
    static String clean(String s){return s.replaceAll("^[\\s,:|.\\-•/;()№]+|[\\s,:|.\\-•/;()]+$","").replaceAll("\\s+"," ");}
    static boolean has(String text,String pattern){return rx(pattern).matcher(text).find();}
    static final Pattern GROUP=rx("(?<![\\p{L}\\d])(?:(?:9|девят(?:ый|ого|ом))\\s*[-«\"“]?\\s*(?:г|g|r)|(?:8|восьм(?:ой|ого|ом))\\s*[-«\"“]?\\s*(?:б|b)|мужеств(?:о|а|е|у|ом)|муж-во)[»\"”]?(?![\\p{L}\\d])");
    static final String[] WD={"ежедневно|каждый день|на каждый день|все дни","пн|пон|понедельник[ауе]?м?|понедельникам","вт|вторник[ауе]?м?|вторникам","ср|сред[ауые]|средам","чт|четв|четверг[ауе]?м?|четвергам","пт|пятниц[ауые]|пятницам","сб|суббот[ауые]|субботам","вс|воскресень[еяю]|воскресеньям"};
    static final String[] MONTHS={"январ","феврал","март","апрел","ма[йя]","июн","июл","август","сентябр","октябр","ноябр","декабр"};
    static final Pattern DAY=rx("(?<![\\p{L}\\d])(?:(?:на|во?|по|к|за)\\s+)?("+String.join("|",WD)+"|сегодня|завтра|послезавтра|вчера)(?![\\p{L}\\d])");
    static final Pattern DATE_TOKEN=rx("(?<![\\d.:/])(?:на\\s+)?(?:(\\d{4})-(\\d{1,2})-(\\d{1,2})|(\\d{1,2})[./](\\d{1,2})[./](\\d{2,4})|(\\d{1,2})\\s+("+String.join("|",MONTHS)+")[а-я]*(?:\\s+(20\\d\\d))?)(?!\\d)");
    static final Pattern SHORT_DATE=rx("(?<!\\d)(?:(?:на|дата)\\s+|^)([0-3]?\\d)[./]([01]?\\d)(?=\\s+[^\\d-]|\\s*[,:]|$)");
    static final Pattern TIME=rx("(?<![\\d./:])(\\d{1,2})\\s*[.ч:]\\s*(\\d{2})(?![\\d./:])");
    static final Pattern BUS=rx("(?<!\\p{L})(?:автобус[а-я]*|авт[.]?|маршрут(?:ка|ку|а|ки|ы)?|рейс[а-я]*|девятк[ауи]|одиннадцатый)(?!\\p{L})|№\\s*(?:9|11)(?!\\d)");
    static final Pattern ROUTE=rx("(?<![\\d.:])(?:№|номер|n|#)?\\s*(9|11)(?:-?(?:ка|ки|ку|й|ый))?(?!\\d|[.:]\\d{2}(?!:)|\\s*[гg])");
    static final Pattern DANCES=rx("(?<![а-я])(?:танц[а-я]*|хореограф[а-я]*|танцевальн[а-я]*)(?![а-я])");
    static final String[] ORD={"перв","втор","трет","четверт","пят","шест","седьм","восьм","девят","десят","одиннадцат","двенадцат"};
    static final Pattern ORDER=rx("(?<![\\p{L}\\d])(?:("+String.join("|",ORD)+")(?:ый|ой|ая|ого|ого|ю|ую|ое|ьей|ий|ьего|ье|ья|ью|ьем|ого|ому|ом|ым|им|ем|ой|ей|ую|ого|ым)|(?:урок[а-я]*|пар[а-я]*|занятие)\\s*№?\\s*(1[0-2]|[1-9])(?![\\d:.])|(1[0-2]|[1-9])\\s*(?:-?(?:й|я|ый|ое|ая|ом|м|го|ую))?\\s*(?:урок[а-я]*|пар[а-я]*|занятие)|(?:на\\s+)?(1[0-2]|[1-9])-?(?:й|я|ый|ая|ом|м|го|ую))(?!\\p{L}|\\s+(?:медицинская\\s+)?помощ)");
    static final Pattern LEAD=rx("^\\s*[#№]?\\s*(1[0-2]|[1-9])(?:[.)\\]:\\-]|\\s+)(?!\\d{2}(?:\\s|$|-))\\s*(?:(?:урок|пара)\\s*)?");
    static final Pattern ROOM=rx("(?<!\\p{L})(?:каб(?:инет)?[еау]?\\.?|ауд(?:итория|итории)?\\.?|комн\\.?|класс[еа]?|кабик|к\\.)\\s*[№#:-]?\\s*(\\d{1,4}(?:[-/]?\\d{1,3})?[а-яa-z]?|[а-яa-z]\\-?\\d{1,4}|спорт\\s*зал|акт[.]?\\s*зал|улица|тир|мастерская)(?!\\d)");
    static final Pattern TAIL_ROOM=rx("(?:\\s+|\\(|№|/|,)(?:в\\s+)?(?:№\\s*)?(\\d{1,4}(?:[-/]\\d{1,4})?[а-яa-z]?|[а-яa-z]\\-?\\d{1,4}|спорт\\s*зал|акт[.]?\\s*зал|улица|тир|мастерская)\\s*\\)?\\s*$");
    static String groupOf(String s){
        Matcher m=GROUP.matcher(low(s));if(!m.find())return "";
        String x=m.group();return x.startsWith("9")||x.startsWith("д")?A:x.startsWith("8")||x.startsWith("в")?B:M;
    }
    static String routeOf(String s){
        s=low(s);
        if(s.contains("девятк"))return N;
        if(s.contains("одиннадцат"))return E;
        Matcher m=ROUTE.matcher(s);return m.find()?(m.group(1).equals("9")?N:E):"";
    }
    static int weekday(String s){for(int i=0;i<WD.length;i++)if(s.matches(WD[i]))return i;return -1;}
    static String dayOf(String raw,LocalDate now){
        String s=low(raw);Matcher m=DATE_TOKEN.matcher(s);
        try{
            if(m.find()){
                if(m.group(1)!=null)return LocalDate.of(integer(m,1),integer(m,2),integer(m,3)).toString();
                if(m.group(4)!=null)return LocalDate.of(m.group(6).length()==2?2000+integer(m,6):integer(m,6),integer(m,5),integer(m,4)).toString();
                int month=1;while(month<12&&!m.group(8).matches(MONTHS[month-1]))month++;
                return LocalDate.of(m.group(9)==null?now.getYear():integer(m,9),month,integer(m,7)).toString();
            }
            m=SHORT_DATE.matcher(s);
            if(m.find()&&integer(m,2)>0&&integer(m,2)<=12)return LocalDate.of(now.getYear(),integer(m,2),integer(m,1)).toString();
            m=DAY.matcher(s);
            if(!m.find())return "";
            String day=m.group(1);int w=weekday(day);
            if(w>=0){
                if(w>0&&has(s,"следующ|в эту|в этот|ближайш")){
                    int delta=(w-now.getDayOfWeek().getValue()+7)%7;
                    if(s.contains("следующ")&&w>now.getDayOfWeek().getValue())delta+=7;
                    return now.plusDays(delta==0&&s.contains("следующ")?7:delta).toString();
                }
                return ""+w;
            }
            return now.plusDays(day.equals("послезавтра")?2:day.equals("завтра")?1:day.equals("вчера")?-1:0).toString();
        }catch(DateTimeException e){throw new IllegalArgumentException("Проверь дату. Например, 25.12.2026.");}
    }
    static String noDay(String s){
        s=DATE_TOKEN.matcher(s).replaceAll(" ");
        Matcher m=SHORT_DATE.matcher(s);
        if(m.find()&&integer(m,2)>0&&integer(m,2)<=12)s=m.replaceFirst(" ");
        return DAY.matcher(s).replaceAll(" ").replaceAll("следующ(?:ую|ий|ее)|ближайш(?:ий|ую)|в эту|в этот"," ");
    }
    static int integer(Matcher m,int i){return Integer.parseInt(m.group(i));}
    static int ordinal(Matcher m){
        if(m.group(1)!=null){for(int i=0;i<ORD.length;i++)if(m.group(1).equals(ORD[i]))return i+1;}
        for(int i=2;i<=5;i++)if(m.group(i)!=null)return integer(m,i);
        return 0;
    }
    static int number(String s){Matcher m=LEAD.matcher(s);if(m.find())return integer(m,1);m=ORDER.matcher(s);return m.find()?ordinal(m):0;}
    static ArrayList<Integer> times(String s){
        ArrayList<Integer> out=new ArrayList<>();Matcher m=TIME.matcher(s);
        while(m.find()){
            int h=integer(m,1),v=integer(m,2);if(h>=24||v>=60)throw new IllegalArgumentException("Неверное время "+m.group()+". Нужен формат 08:30.");
            out.add(h*60+v);
        }
        return out;
    }
    static String room(String s){
        Matcher m=ROOM.matcher(s);if(m.find())return m.group(1);
        m=TAIL_ROOM.matcher(s);if(m.find())return m.group(1);
        return "";
    }
    static final LinkedHashMap<String,String> SUBJECTS=new LinkedHashMap<>();
    static void add(String name,String pattern){SUBJECTS.put(name,pattern);}
    static {
        add("Разговоры о важном","разговор[а-я]* (?:о )?важн[а-я]*|ров");
        add("Русский язык","рус(?:ск[а-я]*|с|ск)?(?:[. ]+яз[а-я]*)?|русяз");
        add("Английский","англ[а-я]*(?:[. ]+яз[а-я]*)?|ино(?:странн[а-я]*)?[. ]*яз[а-я]*|инглиш");
        add("Немецкий","немецк[а-я]*(?: язык)?|нем[. ]*яз[а-я]*");
        add("Литература","литератур[а-я]*|литр[ауеы]?|лит-?р[ауеы]?|лит");
        add("Алгебра","алгебр[а-я]*|алг");
        add("Геометрия","геометри[а-я]*|геом");
        add("Математика","математик[а-я]*|матеш[а-я]*|матем|матан|мат-?ка|мат");
        add("Вероятность и статистика","вероятност[а-я]*(?: и статистик[а-я]*)?|вис");
        add("Физкультура","физ(?:ическ[а-я]* культ[а-я]*|культ[а-я]*|[. -]*р[аыеу]|к[а-я]*)|ф-?р[аыеу]|фк");
        add("Физика","физик[а-я]*|физ");
        add("Химия","хими[а-я]*|хим");
        add("Биология","биологи[а-я]*|биол|био");
        add("География","географ[а-я]*|геогр|геог|гео");
        add("История","истори[а-я]*|ист");
        add("Обществознание","обществ[а-я]*|общага|общ");
        add("Информатика","информ[а-я]*|инф[ауые]?|икт");
        add("Технология","технологи[а-я]*|труд[а-я]*|техн");
        add("Музыка","музык[а-я]*|муз");
        add("ИЗО","изо|рисовани[а-я]*");
        add("ОБЗР","обзр");add("ОБЖ","обж");add("Классный час","кл(?:ассн[а-я]*)?[. ]+час[а-я]*");
        add("Строевая","строев[а-я]*(?: подготовк[а-я]*)?");
        add("Огневая","огнев[а-я]*(?: подготовк[а-я]*)?");
        add("Тактика","тактик[а-я]*|тактическ[а-я]*(?: подготовк[а-я]*)?");
        add("Первая помощь","перв[а-я]* помощь|первая мед[. ]*помощь");
        add("Стрельба","стрельб[а-я]*");
        add("ОФП","офп");add("НВП","нвп");add("РХБЗ","рхбз");add("ВПП","впп");add("СФП","сфп");add("ПМП","пмп");
    }
    static final LinkedHashMap<String,Pattern> PATTERNS=new LinkedHashMap<>();
    static {for(Map.Entry<String,String> e:SUBJECTS.entrySet())PATTERNS.put(e.getKey(),rx("(?<!\\p{L})(?:"+e.getValue()+")(?!\\p{L})"));}
    static String subject(String s){
        int pos=Integer.MAX_VALUE;String match="";
        for(Map.Entry<String,Pattern> e:PATTERNS.entrySet()){
            Matcher m=e.getValue().matcher(s);
            if(m.find()&&m.start()<pos){pos=m.start();match=e.getKey();}
        }
        if(match.isEmpty())for(String w:low(s).split("[^а-я]+"))if(w.length()>=5){
            for(String name:SUBJECTS.keySet()){
                String alias=low(name).split(" ")[0];
                if(alias.length()>=5&&similar(w,alias))return name;
            }
        }
        return match;
    }
    static boolean similar(String a,String b){
        if(Math.abs(a.length()-b.length())>1)return false;
        int i=0;while(i<Math.min(a.length(),b.length())&&a.charAt(i)==b.charAt(i))i++;
        if(i==Math.min(a.length(),b.length()))return true;
        if(a.length()!=b.length())return a.length()>b.length()?a.substring(i+1).equals(b.substring(i)):a.substring(i).equals(b.substring(i+1));
        return a.substring(i+1).equals(b.substring(i+1))||i+1<a.length()&&a.charAt(i)==b.charAt(i+1)&&b.charAt(i)==a.charAt(i+1)&&a.substring(i+2).equals(b.substring(i+2));
    }
    static String name(String raw){
        String s=clean(raw);
        if(s.isEmpty())return "";
        String alias=subject(s);
        if(!alias.isEmpty()&&(PATTERNS.get(alias).matcher(s).matches()||!s.contains(" ")))return alias;
        return cap(s);
    }
}
