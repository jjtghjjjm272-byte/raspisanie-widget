package ru.zvonok.app;

import static ru.zvonok.app.Lang.*;
import static ru.zvonok.app.Book.*;
import java.util.*;
import java.time.*;
import java.util.regex.*;

/** Normalize long and wide spreadsheet layouts into the same row grammar as chat. */
final class Tables {
    static String expand(String text,LocalDate now){
        StringBuilder out=new StringBuilder();Map<Integer,String> columns=new TreeMap<>();
        boolean byGroup=false;
        for(String line:text.split("\\r?\\n")){
            if(line.trim().isEmpty())continue;
            String delim=line.indexOf('\t')>=0?"\\t":line.indexOf('|')>=0?"\\|":line.contains(";")?";":",";
            String[] cells=line.split(delim,-1);
            if(cells.length<2||delim.equals(",")&&cells.length<3||BUS.matcher(line).find()||DANCES.matcher(line).find()){
                out.append(line).append('\n');continue;
            }
            int gc=0,dc=0;Map<Integer,String> groups=new TreeMap<>(),days=new TreeMap<>();
            for(int i=0;i<cells.length;i++){
                String c=cells[i]=cells[i].replaceAll("^\\s*[\"«]|[»\"]\\s*$","").trim();
                String g=groupOf(c);Matcher m=DAY.matcher(c);
                if(!g.isEmpty()&&c.length()<16&&subject(c).isEmpty()){gc++;groups.put(i,g);}
                if(m.matches()){dc++;days.put(i,c);}
            }
            if(dc>=2||gc>=2){
                byGroup=gc>=2;columns=byGroup?groups:days;
                for(int i=0;i<cells.length;i++)if(!columns.containsKey(i)&&(!groupOf(cells[i]).isEmpty()||DAY.matcher(cells[i]).find()))out.append(cells[i]).append('\n');
                continue;
            }
            if(!columns.isEmpty()&&cells.length>Collections.min(columns.keySet())){
                StringBuilder prefix=new StringBuilder();
                for(int i=0;i<Collections.min(columns.keySet());i++){
                    String val=cells[i];
                    if(val.matches("\\d{1,2}"))val+=")";
                    prefix.append(val).append(" ");
                }
                for(Map.Entry<Integer,String> col:columns.entrySet()){
                    int idx=col.getKey();if(idx>=cells.length)break;
                    String item=cells[idx];
                    if(item.trim().isEmpty()||item.equals("-"))continue;
                    if(idx+1<cells.length&&!columns.containsKey(idx+1)&&cells[idx+1].matches("\\d{1,4}[а-я]?"))item+=" каб. "+cells[idx+1];
                    out.append(col.getValue()).append(' ').append(prefix).append(item).append('\n');
                }
                continue;
            }
            if(has(line,"предмет|день недели|номер урока")&&has(line,"кабинет|время|класс|день|начало"))continue;
            boolean row=delim.equals("\\t")||delim.equals("\\|")||has(line,"\\d{1,2}[.:]\\d{2}"+delim+"\\d{1,2}[.:]\\d{2}")||
                (cells.length>=3&&Arrays.stream(cells).anyMatch(v->v.matches("\\d{1,4}")));
            if(row){
                List<String> bits=new ArrayList<>();
                boolean num=false;
                for(int i=0;i<cells.length;i++){
                    String x=cells[i];
                    if(x.isEmpty())continue;
                    if(x.matches("[1-9]|1[0-2]")&&i<cells.length-1&&!num){x+=")";num=true;}
                    if(i==cells.length-1&&x.matches("\\d{1,4}[а-я]?"))x="каб. "+x;
                    bits.add(x);
                }
                out.append(String.join(" ",bits)).append('\n');
            }else out.append(line).append('\n');
        }
        return out.toString();
    }
}
