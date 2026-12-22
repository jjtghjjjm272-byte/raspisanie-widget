package ru.zvonok.app;

import android.content.*;
import android.database.*;
import android.graphics.*;
import android.graphics.pdf.*;
import android.media.ExifInterface;
import android.net.*;
import android.os.*;
import android.provider.OpenableColumns;
import com.googlecode.tesseract.android.*;
import java.util.*;
import java.io.*;
import java.nio.charset.*;
import java.util.regex.*;

final class ImportFile {
    private final Context c;
    private TessBaseAPI api;
    String label="Файл";boolean scanned;
    int confidence=100;
    ImportFile(Context c){this.c=c.getApplicationContext();}
    static long copy(InputStream input,OutputStream output,long max)throws IOException{
        byte[] chunk=new byte[32768];long total=0;
        for(int n;(n=input.read(chunk))!=-1;){total+=n;if(total>max)throw new IOException("Файл слишком большой. Ограничение — 24 МБ.");output.write(chunk,0,n);}
        return total;
    }
    String read(Uri uri)throws Exception{
        if(uri==null||!"content".equals(uri.getScheme()))throw new IOException("Выбери файл через приложение «Файлы».");
        ContentResolver resolver=c.getContentResolver();
        try(Cursor row=resolver.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(row!=null&&row.moveToFirst()&&!row.isNull(0))label=row.getString(0);
        }catch(RuntimeException ignored){}
        String name=label.toLowerCase(Locale.ROOT);
        String type=resolver.getType(uri);if(type==null)type="";
        File file=File.createTempFile("schedule",".tmp",c.getCacheDir());
        try{
            try(InputStream input=resolver.openInputStream(uri);FileOutputStream os=new FileOutputStream(file)){
                if(input==null||copy(input,os,24*1024*1024)==0)throw new IOException("Файл пуст.");
            }
            String text;
            if(type.equals("application/pdf")||name.endsWith(".pdf"))text=pdf(file);
            else if(type.startsWith("image/")||name.matches(".*\\.(jpe?g|png|webp|heic|bmp)"))text=image(file);
            else if(name.matches(".*\\.(docx|xlsx)")||type.contains("openxmlformats"))text=Office.read(new FileInputStream(file));
            else if(name.matches(".*\\.(doc|xls|odt|ods)"))throw new IOException("Пересохрани файл как DOCX, XLSX, CSV или PDF.");
            else{
                if(file.length()>450000)throw new IOException("Слишком большой текст. Пришли расписание частями.");
                byte[] b=new byte[(int)file.length()];
                try(DataInputStream d=new DataInputStream(new FileInputStream(file))){d.readFully(b);}
                if(b.length>2&&(b[0]==-1&&b[1]==-2||b[1]==-1&&b[0]==-2))text=new String(b,StandardCharsets.UTF_16);
                else{
                    text=new String(b,StandardCharsets.UTF_8);
                    if(text.indexOf('\ufffd')>=0)text=new String(b,Charset.forName("windows-1251"));
                }
                if(text.indexOf('\0')>=0)throw new IOException("Поддерживаю текст, фото, PDF, CSV, DOCX и XLSX.");
            }
            if(text==null||text.trim().isEmpty())throw new IOException("Текст не читается. Попробуй более чёткое фото без полей и бликов.");
            if(text.length()>70000)throw new IOException("Больше 70 000 знаков. Загрузи файл по частям.");
            return text.trim();
        }finally{
            file.delete();
            if(api!=null){api.recycle();api=null;}
        }
    }
    private void init()throws IOException{
        if(api!=null)return;
        File root=new File(c.getFilesDir(),"ocr"),dir=new File(root,"tessdata");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Недостаточно места для распознавания.");
        for(String lang:new String[]{"rus","eng"}){
            String name=lang+".traineddata";File dest=new File(dir,name);
            if(dest.length()>1000000)continue;
            File part=new File(dir,name+".part");
            try(InputStream in=c.getAssets().open(name);FileOutputStream out=new FileOutputStream(part)){copy(in,out,15000000);}
            if(!part.renameTo(dest))throw new IOException("Не удалось подготовить распознавание.");
        }
        api=new TessBaseAPI();
        if(!api.init(root.getAbsolutePath(),"rus+eng"))throw new IOException("Не удалось открыть языковые модели.");
        api.setVariable("preserve_interword_spaces","1");
    }
    private String pdf(File f)throws Exception{
        try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer pdf=new PdfRenderer(fd)){
            if(pdf.getPageCount()>6)throw new IOException("Оставь в PDF до 6 страниц с расписанием.");
            StringBuilder sb=new StringBuilder();
            for(int i=0;i<pdf.getPageCount();i++){
                try(PdfRenderer.Page page=pdf.openPage(i)){
                    if(Build.VERSION.SDK_INT>=35){
                        String text=nativeText(page);
                        if(text.trim().length()>=20&&text.matches("(?s).*\\p{L}.*\\n.*\\p{L}.*")){sb.append(text).append('\n');continue;}
                    }
                    float scale=2200f/Math.max(page.getWidth(),page.getHeight());
                    Bitmap bitmap=Bitmap.createBitmap(Math.max(1,(int)(page.getWidth()*scale)),Math.max(1,(int)(page.getHeight()*scale)),Bitmap.Config.ARGB_8888);
                    bitmap.eraseColor(Color.WHITE);
                    page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    sb.append(recognize(bitmap)).append('\n');
                }
            }
            return sb.toString();
        }
    }
    @android.annotation.TargetApi(35)
    static String nativeText(PdfRenderer.Page page){
        StringBuilder text=new StringBuilder();
        try{
            for(android.graphics.pdf.content.PdfPageTextContent part:page.getTextContents())text.append(part.getText()).append('\n');
        }catch(RuntimeException ignored){}
        return text.toString();
    }
    private String image(File file)throws Exception{
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getPath(),opts);
        if(opts.outWidth<10||opts.outHeight<10)throw new IOException("Не удалось открыть фотографию.");
        opts.inJustDecodeBounds=false;opts.inSampleSize=1;opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
        while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>3050)opts.inSampleSize*=2;
        Bitmap source=BitmapFactory.decodeFile(file.getPath(),opts);
        if(source==null)throw new IOException("Выбери другое изображение.");
        int degrees=0;
        try{int orientation=new ExifInterface(file.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);degrees=orientation==6?90:orientation==8?-90:orientation==3?180:0;}catch(IOException ignored){}
        int largest=Math.max(source.getHeight(),source.getWidth());
        float factor=Math.min(3f,largest<1500?1650f/largest:largest>2300?2300f/largest:1f);
        Matrix matrix=new Matrix();matrix.setScale(factor,factor);matrix.postRotate(degrees);
        Bitmap scaled=Bitmap.createBitmap(source,0,0,source.getWidth(),source.getHeight(),matrix,true);
        if(source!=scaled)source.recycle();
        return recognize(scaled);
    }
    private String recognize(Bitmap src)throws IOException{
        scanned=true;init();
        int w=src.getWidth(),h=src.getHeight(),dark=0,samples=0;
        for(int y=0;y<h;y+=17)for(int x=0;x<w;x+=17){
            int p=src.getPixel(x,y);if(Color.alpha(p)>100&&Color.green(p)<115)dark++;samples++;
        }
        boolean invert=dark>samples*.55;
        float gain=invert?-1.35f:1.35f,offset=invert?298:-42;
        float r=.299f*gain,g=.587f*gain,b=.114f*gain;
        ColorMatrix cm=new ColorMatrix(new float[]{r,g,b,0,offset,r,g,b,0,offset,r,g,b,0,offset,0,0,0,1,0});
        Paint paint=new Paint();paint.setColorFilter(new ColorMatrixColorFilter(cm));
        Bitmap page=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        page.eraseColor(Color.WHITE);new Canvas(page).drawBitmap(src,0,0,paint);src.recycle();
        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
        api.setImage(page);String text=api.getUTF8Text();int score=api.meanConfidence();
        if(text==null)text="";
        if(score<60||text.trim().length()<12){
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
            api.setImage(page);String alt=api.getUTF8Text();int other=api.meanConfidence();
            if(alt!=null&&alt.length()>text.length()/2&&other>score){text=alt;score=other;}
        }
        api.clear();page.recycle();
        confidence=Math.min(confidence,score);
        return tidy(text);
    }
    static String tidy(String text){
        return text.replaceAll("(?m)^\\s*[|]\\s*","").replaceAll("(?m)[|]\\s*$","")
                .replaceAll("(?im)(?<![\\p{L}\\d])(?:9|Э|э|Я|q|g)\\s*[-«\"]?\\s*[гГrG](?![\\p{L}\\d])","9Г")
                .replaceAll("(?im)(?<![\\p{L}\\d])[8ВB]\\s*[-«\"]?\\s*[бБbB](?![\\p{L}\\d])","8Б")
                .replaceAll("(?im)^(?:8|В|B)\\s*6(?=\\s+(?:класс|п[нтоя]|вт|с[рбу]|чт|расписание)|\\s*:?$)","8Б")
                .replaceAll("(?<![\\p{L}\\d])(?:З|з)(?=\\d{2}\\b)","3")
                .replaceAll("(?m)^\\s*[IlІ](?=[.)]\\s*\\p{L})","1")
                .replaceAll("(?<=\\d)[;꞉](?=\\d\\d\\b)",":")
                .replaceAll("(?<=[0-9:])[ОOоo](?=\\d|\\b)","0")
                .replaceAll("(?m)^[ОOоo](?=\\d[.:])","0")
                .replaceAll("(?m)^([1-9])[,.]\\s*(?=\\p{L})","$1. ")
                .replaceAll("(?m)[ \\t]{4,}","\t").trim();
    }
}
