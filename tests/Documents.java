package ru.zvonok.app;
import java.io.*;
import java.util.zip.*;
import java.time.*;
import java.nio.charset.StandardCharsets;
import static ru.zvonok.app.Book.*;

public class Documents {
    static String read(String... parts)throws Exception{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        try(ZipOutputStream zip=new ZipOutputStream(data)){
            for(int i=0;i<parts.length;i+=2){
                zip.putNextEntry(new ZipEntry(parts[i]));zip.write(parts[i+1].getBytes(StandardCharsets.UTF_8));zip.closeEntry();
            }
        }
        return Office.read(new ByteArrayInputStream(data.toByteArray()));
    }
    static String docCell(String label){return "<w:tc><w:p><w:r><w:t>"+label+"</w:t></w:r></w:p></w:tc>";}
    static void validate(String text,String g,String day,String name,int t,String room)throws Exception{
        Planner p=new Planner(new Book(),LocalDate.of(2026,12,22),"","");
        p.parse(text);
        Slot s=p.book.resolved(g,day).get(1);
        if(s==null||!s.name.equals(name)||s.start!=t||!s.room.equals(room))throw new AssertionError(text+"\n"+p.preview());
    }
    public static void main(String[] args)throws Exception{
        String word=read("word/document.xml","<w:document xmlns:w=\"urn:word\"><w:body><w:tbl><w:tr>"+docCell("9Г")+docCell("Пятница")+docCell("1")+docCell("Химия")+docCell("09:00")+docCell("09:45")+docCell("105")+"</w:tr></w:tbl></w:body></w:document>");
        validate(word,A,"5","Химия",540,"105");
        String sheet=read("xl/sharedStrings.xml","<sst><si><t>8Б</t></si><si><r><t>Физи</t></r><r><t>ка</t></r></si></sst>",
            "xl/worksheets/sheet1.xml","<worksheet><sheetData><row><c r=\"A1\" t=\"s\"><v>0</v></c><c r=\"B1\" t=\"inlineStr\"><is><t>Среда</t></is></c><c r=\"C1\"><v>1</v></c><c r=\"D1\" t=\"s\"><v>1</v></c><c r=\"E1\"><v>0.375</v></c><c r=\"F1\"><v>0.40625</v></c><c r=\"G1\"><v>208</v></c></row></sheetData></worksheet>");
        validate(sheet,B,"3","Физика",540,"208");
        validate("8Б;пт;1;Русский язык;08:30;09:15;207",B,"5","Русский язык",510,"207");
        validate("9Г,понедельник,1,Русский язык,08:30,09:15,105",A,"1","Русский язык",510,"105");
        System.out.println("Documents: DOCX, XLSX, two CSV delimiters");
    }
}
