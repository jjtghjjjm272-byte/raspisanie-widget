package ru.zvonok.app;

import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;
import javax.xml.parsers.*;
import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class Office {
    static final int LIMIT=20*1024*1024;
    static String read(InputStream stream)throws Exception {
        Map<String,byte[]> files=new TreeMap<>();int total=0,count=0;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(stream))){
            for(ZipEntry e;(e=zip.getNextEntry())!=null;){
                if(++count>700)throw new IOException("Слишком много объектов в документе.");
                String key=e.getName();
                boolean take=key.equals("word/document.xml")||key.equals("xl/sharedStrings.xml")||key.matches("xl/worksheets/sheet[0-9]+\\.xml");
                ByteArrayOutputStream buf=new ByteArrayOutputStream();byte[] part=new byte[16384];
                for(int n;(n=zip.read(part))!=-1;){
                    total+=n;if(total>LIMIT)throw new IOException("Слишком большой документ. Оставь только листы с расписанием.");
                    if(take)buf.write(part,0,n);
                }
                if(take)files.put(key,buf.toByteArray());
            }
        }
        StringBuilder text=new StringBuilder();List<String> shared=new ArrayList<>();
        if(files.containsKey("word/document.xml")){
            parse(files.get("word/document.xml"),new Reader(){
                boolean run=false,cell=false;
                @Override public void startElement(String ns,String k,String q,Attributes a){
                    if(k.equals("t"))run=true;
                    if(k.equals("tc"))cell=true;
                    if(k.equals("tab"))text.append('\t');
                    if(k.equals("br"))text.append('\n');
                }
                @Override public void characters(char[] cs,int pos,int n){if(run)text.append(cs,pos,n);}
                @Override public void endElement(String ns,String k,String q){
                    if(k.equals("t"))run=false;
                    if(k.equals("p"))text.append(cell?' ':'\n');
                    if(k.equals("tc")){cell=false;text.append('\t');}
                    if(k.equals("tr")){if(text.length()>0&&text.charAt(text.length()-1)=='\t')text.setLength(text.length()-1);text.append('\n');}
                }
            });
        }else{
            if(files.containsKey("xl/sharedStrings.xml")){
                parse(files.get("xl/sharedStrings.xml"),new Reader(){
                    StringBuilder cell=new StringBuilder();boolean run;
                    @Override public void startElement(String ns,String k,String q,Attributes a){
                        if(k.equals("si"))cell.setLength(0);
                        if(k.equals("t"))run=true;
                    }
                    @Override public void characters(char[] cs,int pos,int n){if(run)cell.append(cs,pos,n);}
                    @Override public void endElement(String ns,String k,String q){
                        if(k.equals("t"))run=false;
                        if(k.equals("si"))shared.add(cell.toString());
                    }
                });
            }
            for(String file:files.keySet())if(file.startsWith("xl/worksheets/")){
                parse(files.get(file),new Reader(){
                    int col;String type;StringBuilder value=new StringBuilder();
                    boolean inside;
                    @Override public void startElement(String ns,String k,String q,Attributes attrs)throws SAXException{
                        if(k.equals("row"))col=0;
                        if(k.equals("c")){
                            String ref=attrs.getValue("r");type=attrs.getValue("t");value.setLength(0);
                            int idx=0;
                            if(ref!=null)for(int j=0;j<ref.length()&&Character.isUpperCase(ref.charAt(j));j++)idx=idx*26+ref.charAt(j)-64;
                            if(idx>256||text.length()>70000)throw new SAXException("Слишком большая таблица.");
                            if(idx==0)idx=col+1;
                            if(col>0)text.append('\t');
                            while(col<idx-1){text.append('\t');col++;}
                            col=idx;
                        }
                        if(k.equals("v")||k.equals("t"))inside=true;
                    }
                    @Override public void characters(char[] cs,int pos,int n){if(inside)value.append(cs,pos,n);}
                    @Override public void endElement(String ns,String k,String q){
                        if(k.equals("v")||k.equals("t"))inside=false;
                        if(k.equals("row"))text.append('\n');
                        if(k.equals("c")){
                            String v=value.toString().trim();
                            if("s".equals(type)&&v.matches("\\d+")){
                                int idx=Integer.parseInt(v);v=idx>=0&&idx<shared.size()?shared.get(idx):"";
                            }else if(type==null||"n".equals(type)){
                                if(v.matches("0?\\.\\d+"))v=Book.clock((int)Math.round(Double.parseDouble(v)*1440));
                                else if(v.endsWith(".0"))v=v.substring(0,v.length()-2);
                            }
                            text.append(v.replace('\n',' ').replace('\t',' '));
                        }
                    }
                });
                text.append('\n');
            }
        }
        if(text.length()==0)throw new IOException("Нужен файл XLSX или DOCX с текстом. Для скана подойдёт PDF или фото.");
        return text.toString().trim();
    }
    static abstract class Reader extends DefaultHandler {
        @Override public InputSource resolveEntity(String publicId,String systemId)throws SAXException{throw new SAXException("Внешние ссылки недоступны.");}
    }
    static void parse(byte[] bytes,Reader reader)throws Exception{
        if(bytes.length>8000000)throw new IOException("Уменьши размер таблицы.");
        String text=new String(bytes,StandardCharsets.UTF_8);
        if(text.contains("<!DOCTYPE")||text.contains("<!ENTITY")||text.indexOf('\0')>=0)throw new IOException("Этот формат XML не поддерживается.");
        SAXParserFactory factory=SAXParserFactory.newInstance();factory.setNamespaceAware(true);
        factory.newSAXParser().parse(new InputSource(new StringReader(text)),reader);
    }
}
