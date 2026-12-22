package ru.zvonok.app;

import android.content.*;
import org.json.*;
import java.util.*;

final class Store {
    private final SharedPreferences prefs;
    Store(Context context){prefs=context.getSharedPreferences("schedule-v1",Context.MODE_PRIVATE);}
    Book load(){
        try{return Book.decode(prefs.getString("current",""));}
        catch(Exception bad){
            try{return Book.decode(prefs.getString("previous",""));}
            catch(Exception ignored){return new Book();}
        }
    }
    void save(Book book){
        String previous=prefs.getString("current","");
        prefs.edit().putString("previous",previous).putString("current",book.encode()).apply();
    }
    boolean canUndo(){return prefs.contains("previous");}
    boolean undo(){
        if(!canUndo())return false;
        prefs.edit().putString("current",prefs.getString("previous","")).remove("previous").apply();
        return true;
    }
    JSONArray history(){
        try{return new JSONArray(prefs.getString("history","[]"));}catch(JSONException bad){return new JSONArray();}
    }
    void log(boolean me,String text){
        JSONArray history=history();
        while(history.length()>=24)history.remove(0);
        history.put(new JSONArray().put(me).put(text.length()>4000?text.substring(0,4000)+"…":text));
        prefs.edit().putString("history",history.toString()).apply();
    }
    void clearHistory(){prefs.edit().remove("history").apply();}
    void clear(){prefs.edit().clear().apply();}
}
