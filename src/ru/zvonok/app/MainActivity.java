package ru.zvonok.app;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import android.widget.LinearLayout.LayoutParams;
import java.time.*;
import java.util.concurrent.*;
import org.json.*;
import static ru.zvonok.app.Book.*;

public final class MainActivity extends Activity {
    static final int F=LayoutParams.MATCH_PARENT,W=LayoutParams.WRAP_CONTENT;
    static final int BG=0xff0b0b0f,PANEL=0xff1a1b20,PILL=0xff222328,BORDER=0xff33353b,PRIMARY=0xfffafafd,MUTED=0xffaaabb6,GREEN=0xff6ae79a;
    static final int FILE=21;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final Handler handler=new Handler(Looper.getMainLooper());
    Store store;
    Book book;
    Assistant assistant;
    LinearLayout root,thread,messages,quick,draftControls,previewBox;
    ScrollView scroll;
    EditText field;
    FrameLayout preview;
    TextView title,subtitle,busyLabel;
    ImageButton send;
    View pending,actions;
    Assistant.Reply draft;
    boolean busy,restoring;
    String pendingText="";
    long lastRefresh;
    final Runnable tick=new Runnable(){
        public void run(){refreshCard();handler.postDelayed(this,60400-System.currentTimeMillis()%60000);}
    };
    int dp(int size){return Math.round(size*getResources().getDisplayMetrics().density);}
    LayoutParams lp(int w,int h){return new LayoutParams(w,h);}
    LayoutParams weighted(){return new LayoutParams(0,W,1);}
    LinearLayout stack(boolean horiz){
        LinearLayout l=new LinearLayout(this);l.setOrientation(horiz?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(horiz)l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    GradientDrawable bg(int color,int radius,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(Math.max(1,dp(1)),border);return d;
    }
    TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        return t;
    }
    TextView button(String s,boolean accent,Runnable click){
        TextView b=label(s,14,accent?BG:PRIMARY,true);pad(b,14,9);
        b.setGravity(Gravity.CENTER);b.setMinHeight(dp(38));b.setSingleLine(true);b.setEllipsize(TextUtils.TruncateAt.END);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x27ffffff),bg(accent?GREEN:PILL,22,accent?0:BORDER),null));
        b.setOnClickListener(v->click.run());return b;
    }
    ImageButton icon(int id,String description,Runnable click){
        ImageButton b=new ImageButton(this);b.setImageResource(id);b.setContentDescription(description);pad(b,9,9);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x40ffffff),bg(id==R.drawable.ic_send?GREEN:PANEL,22,0),null));
        b.setOnClickListener(v->click.run());return b;
    }
    void gap(LinearLayout parent,int n){parent.addView(new Space(this),lp(dp(n),dp(n)));}
    void add(LinearLayout parent,View view,int top){
        LayoutParams p=lp(F,W);p.topMargin=dp(top);parent.addView(view,p);
    }
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);store=new Store(this);book=store.load();
        try{assistant=new Assistant(new IntentModel(getAssets().open("ru.intent")));}
        catch(Exception ex){throw new IllegalStateException("Отсутствует модель",ex);}
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        root=stack(false);root.setBackgroundColor(BG);
        if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((view,insets)->{
            Insets b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            view.setPadding(b.left,b.top,b.right,b.bottom);return insets;
        });
        LinearLayout bar=stack(true);bar.setPadding(dp(16),dp(10),dp(14),dp(10));
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_app);logo.setClipToOutline(true);logo.setBackground(bg(PANEL,18,0));
        bar.addView(logo,lp(dp(44),dp(44)));gap(bar,10);
        LinearLayout captions=stack(false);title=label("Звонок",21,PRIMARY,true);
        subtitle=label("Помощник по расписанию",12,MUTED,false);subtitle.setSingleLine(true);subtitle.setEllipsize(TextUtils.TruncateAt.END);
        captions.addView(title);gap(captions,2);captions.addView(subtitle);
        bar.addView(captions,weighted());gap(bar,4);
        bar.addView(icon(R.drawable.ic_calendar,"Расписание по дням",()->agenda(LocalDate.now())),lp(dp(40),dp(40)));
        gap(bar,8);bar.addView(icon(R.drawable.ic_dots,"Настройки",this::menu),lp(dp(40),dp(40)));
        root.addView(bar,lp(F,W));
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        thread=stack(false);thread.setPadding(dp(14),dp(4),dp(14),dp(10));
        scroll.addView(thread,new FrameLayout.LayoutParams(F,W));
        root.addView(scroll,new LayoutParams(F,0,1));
        previewBox=stack(false);preview=new FrameLayout(this);
        previewBox.addView(preview,lp(F,dp(224)));
        preview.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)preview.post(this::refreshCard);});
        LinearLayout addWidget=stack(true);pad(addWidget,4,0);
        TextView widgetLabel=label("Виджет",13,MUTED,true);addWidget.addView(widgetLabel,weighted());
        TextView pin=label("＋  На главный экран",14,GREEN,true);pad(pin,4,12);pin.setOnClickListener(v->pin());addWidget.addView(pin);
        previewBox.addView(addWidget,lp(F,W));thread.addView(previewBox,lp(F,W));
        messages=stack(false);thread.addView(messages,lp(F,W));
        busyLabel=label("",13,MUTED,false);pad(busyLabel,20,6);busyLabel.setVisibility(View.GONE);root.addView(busyLabel,lp(F,W));
        draftControls=stack(false);pad(draftControls,14,6);root.addView(draftControls,lp(F,W));
        draftControls.setVisibility(View.GONE);
        HorizontalScrollView suggestions=new HorizontalScrollView(this);suggestions.setHorizontalScrollBarEnabled(false);suggestions.setOverScrollMode(View.OVER_SCROLL_NEVER);
        quick=stack(true);pad(quick,14,4);suggestions.addView(quick,new FrameLayout.LayoutParams(W,W));
        chip("Сегодня",()->sendText("Покажи расписание на сегодня для всех классов"));
        chip("Завтра",()->sendText("Покажи расписание на завтра для всех классов"));
        chip("Уроки",this::lessonTemplate);chip("Автобусы",this::busTemplate);chip("Примеры",()->sendText("Примеры"));
        chip("Танцы",()->sendText("Есть ли сегодня танцы?"));chip("Звонки",this::bellTemplate);
        root.addView(suggestions,lp(F,W));actions=suggestions;
        LinearLayout input=stack(true);input.setGravity(Gravity.BOTTOM);input.setBackground(bg(PANEL,25,BORDER));pad(input,5,5);
        input.addView(icon(R.drawable.ic_clip,"Прикрепить расписание",this::choose),lp(dp(40),dp(40)));
        field=new EditText(this);field.setBackground(null);field.setHint("Напиши или прикрепи файл");field.setHintTextColor(0xff93959e);
        field.setTextColor(PRIMARY);field.setTextSize(15);field.setMaxLines(5);field.setMinHeight(dp(40));field.setGravity(Gravity.CENTER_VERTICAL);
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(70000)});
        field.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);field.setPadding(dp(4),dp(8),dp(6),dp(8));
        input.addView(field,weighted());
        send=icon(R.drawable.ic_send,"Отправить",this::submit);input.addView(send,lp(dp(40),dp(40)));
        LayoutParams ip=lp(F,W);ip.setMargins(dp(14),dp(7),dp(14),dp(12));root.addView(input,ip);
        setContentView(root);refreshCard();
        JSONArray hist=store.history();
        if(hist.length()==0)welcome();
        else{
            restoring=true;for(int i=0;i<hist.length();i++){
                JSONArray row=hist.optJSONArray(i);if(row!=null)bubble(row.optBoolean(0),row.optString(1),false);
            }restoring=false;
        }
        if(state!=null){
            assistant.lastGroup=state.getString("group","");assistant.lastDay=state.getString("day","");
            field.setText(state.getString("field",""));
            String proposal=state.getString("draft","");
            if(!proposal.isEmpty())process(proposal,false,false);
        }else receive(getIntent());
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putString("field",field.getText().toString());out.putString("group",assistant.lastGroup);out.putString("day",assistant.lastDay);
        if(!pendingText.isEmpty()&&pendingText.length()<=30000)out.putString("draft",pendingText);
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);receive(intent);}
    @Override public void onResume(){super.onResume();handler.removeCallbacks(tick);tick.run();ScheduleWidget.refresh(this);}
    @Override public void onPause(){handler.removeCallbacks(tick);super.onPause();}
    @Override public void onDestroy(){worker.shutdownNow();handler.removeCallbacksAndMessages(null);super.onDestroy();}
    void receive(Intent i){
        if(!Intent.ACTION_SEND.equals(i.getAction()))return;
        Uri u=i.getParcelableExtra(Intent.EXTRA_STREAM);
        if(u!=null){load(u);return;}
        CharSequence s=i.getCharSequenceExtra(Intent.EXTRA_TEXT);if(s!=null)fill(s.toString());
    }
    void chip(String text,Runnable run){
        TextView b=button(text,false,run);b.setMinHeight(dp(34));b.setTextSize(13);pad(b,13,7);quick.addView(b);gap(quick,7);
    }
    void refreshCard(){
        int width=preview.getWidth();if(width<=0)width=getResources().getDisplayMetrics().widthPixels-dp(28);
        int w=(int)(width/getResources().getDisplayMetrics().density);
        RemoteViews rv=ScheduleWidget.draw(this,book,new Moment(book,LocalDateTime.now()),w,224);
        View card=rv.apply(this,preview);card.setOnClickListener(v->agenda(LocalDate.now()));
        preview.removeAllViews();preview.addView(card,new FrameLayout.LayoutParams(F,F));
        subtitle.setText(book.demo?"Пример · данные вымышлены":"Помощник по расписанию");
        subtitle.setTextColor(book.demo?0xffffca76:MUTED);
    }
    void welcome(){
        TextView h=label("Добавим расписание?",21,PRIMARY,true);pad(h,4,0);add(messages,h,10);
        TextView msg=label("Пришли фото, таблицу или текст. Я разберу уроки, кабинеты и время, а ты проверишь результат.",15,MUTED,false);
        pad(msg,4,0);msg.setLineSpacing(dp(2),1);add(messages,msg,9);
        LinearLayout row=stack(true);TextView pick=button("Выбрать файл",true,this::choose);
        row.addView(pick);gap(row,9);row.addView(button("Демо",false,this::demo));
        add(messages,row,14);
    }
    void bottom(){
        if(restoring)return;
        scroll.post(()->{if(!isDestroyed())scroll.fullScroll(View.FOCUS_DOWN);});
    }
    void bubble(boolean me,String text,boolean persist){
        if(persist)store.log(me,text);
        LinearLayout row=stack(false);row.setGravity(me?Gravity.END:Gravity.START);
        TextView b=label(text,15,me?0xffe6fdef:PRIMARY,false);b.setTextIsSelectable(true);b.setLineSpacing(dp(2),1);
        b.setMaxWidth(Math.max(dp(210),getResources().getDisplayMetrics().widthPixels-dp(60)));
        b.setBackground(bg(me?0xff1c3e31:PANEL,18,0));pad(b,14,12);
        row.addView(b,lp(W,W));add(messages,row,10);
        while(messages.getChildCount()>30)messages.removeViewAt(0);bottom();
    }
    void hideKeyboard(){
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(),0);field.clearFocus();
    }
    void fill(String text){
        field.setText(text);field.setSelection(field.length());field.requestFocus();
        field.post(()->getSystemService(InputMethodManager.class).showSoftInput(field,InputMethodManager.SHOW_IMPLICIT));
    }
    void submit(){
        String s=field.getText().toString().trim();if(busy)return;
        if(s.isEmpty()){toast("Напиши сообщение или выбери файл.");return;}
        field.setText("");hideKeyboard();
        if(draft!=null&&s.matches("(?iu)да|ок|сохрани|применить|запиши|подтверждаю")){commit();return;}
        if(!pendingText.isEmpty()&&s.matches("(?iu)отмена|нет|не надо")){dismissDraft();toast("Изменения отменены");return;}
        if(s.matches("(?iu)отмени последнее|верни как было|отмени изменения|отмена|назад")){undo();return;}
        if(draft==null&&!pendingText.isEmpty()&&!Lang.groupOf(s).isEmpty()&&s.length()<32){
            String old=pendingText;dismissDraft();process(s+"\n"+old,true,true);return;
        }
        sendText(s);
    }
    void sendText(String s){if(!busy){hideKeyboard();process(s,false,true);}}
    void busy(String text){
        busy=!text.isEmpty();busyLabel.setVisibility(busy?View.VISIBLE:View.GONE);busyLabel.setText(text);
        send.setEnabled(!busy);send.setAlpha(busy?.45f:1f);
    }
    void process(String s,boolean file,boolean echo){
        dismissDraft();
        if(echo)bubble(true,s.length()>800?s.substring(0,796)+"…":s,true);
        busy("Разбираю расписание…");
        Book snapshot=book;
        worker.execute(()->{
            try{
                Assistant.Reply reply=assistant.reply(snapshot,s,LocalDateTime.now(),file);
                runOnUiThread(()->{
                    if(isDestroyed())return;busy("");
                    if(snapshot!=book){toast("Расписание изменилось. Повтори сообщение.");return;}
                    if(reply.draft!=null||reply.askGroup)showDraft(reply,s);
                    else{bubble(false,reply.text,true);if(file||s.contains("\n"))offerEdit(s);}
                });
            }catch(RuntimeException ex){runOnUiThread(()->{if(!isDestroyed()){busy("");bubble(false,"Не смог разобрать сообщение. Проверь текст и попробуй ещё раз.",false);offerEdit(s);}});}
        });
    }
    void offerEdit(String original){
        TextView edit=button("Исправить текст",false,()->fill(original));add(messages,edit,8);bottom();
    }
    void showDraft(Assistant.Reply r,String s){
        pendingText=s;draft=r.draft==null?null:r;
        LinearLayout panel=stack(false);panel.setBackground(bg(PANEL,21,BORDER));pad(panel,15,15);pending=panel;
        panel.addView(label(r.askGroup?"Уточни группу":"Проверь изменения",17,GREEN,true));
        TextView content=label(r.text,14,PRIMARY,false);content.setLineSpacing(dp(3),1);content.setTextIsSelectable(true);add(panel,content,10);
        add(messages,panel,10);actions.setVisibility(View.GONE);draftControls.setVisibility(View.VISIBLE);
        LinearLayout row=stack(true);
        if(r.askGroup){
            for(String target:GROUPS){
                TextView b=button(target,false,()->process(target+"\n"+s,true,false));pad(b,9,9);
                row.addView(b,target.equals(M)?new LayoutParams(0,W,1.8f):weighted());gap(row,6);
            }
        }else{
            row.addView(button("Применить",true,this::commit),weighted());gap(row,8);
            row.addView(button("Исправить",false,()->{dismissDraft();fill(s);}),weighted());gap(row,8);
        }
        row.addView(icon(R.drawable.ic_close,"Отменить",this::dismissDraft),lp(dp(40),dp(40)));
        draftControls.addView(row,lp(F,W));bottom();
    }
    void dismissDraft(){
        pendingText="";draft=null;
        if(pending!=null){messages.removeView(pending);pending=null;}
        draftControls.removeAllViews();draftControls.setVisibility(View.GONE);actions.setVisibility(View.VISIBLE);
    }
    void commit(){
        if(draft==null)return;
        assistant.remember(draft);
        Book next=draft.draft;dismissDraft();store.save(next);book=next;
        refreshCard();ScheduleWidget.refresh(this);
        bubble(false,"Готово. Расписание и виджет обновлены.",true);
        TextView undo=button("Вернуть как было",false,()->{if(book==next)undo();else toast("Эта запись уже изменилась.");});
        add(messages,undo,8);bottom();
    }
    void undo(){
        if(busy)return;dismissDraft();
        if(!store.undo()){toast("Нет изменений для отмены");return;}
        book=store.load();refreshCard();ScheduleWidget.refresh(this);bubble(false,"Вернул предыдущее расписание.",true);
    }
    void choose(){
        if(busy)return;
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        picker.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/*","text/*","application/pdf","application/vnd.ms-excel","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet","application/vnd.openxmlformats-officedocument.wordprocessingml.document","application/octet-stream"});
        try{startActivityForResult(picker,FILE);}catch(ActivityNotFoundException ex){toast("Открой файл и нажми «Поделиться» → «Звонок».");}
    }
    @Override public void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==FILE&&result==RESULT_OK&&data!=null&&data.getData()!=null)load(data.getData());
    }
    void load(Uri uri){
        if(busy)return;
        String context=field.getText().toString().trim();
        hideKeyboard();dismissDraft();busy("Читаю файл на телефоне…");
        worker.execute(()->{
            ImportFile source=new ImportFile(this);
            try{
                String text=source.read(uri);
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    busy("");field.setText("");
                    bubble(true,"Файл · "+source.label,true);
                    if(source.scanned)bubble(false,source.confidence<70?"Часть текста на фото плохо читается. Проверь особенно время и кабинеты.":"Распознал текст. Перед сохранением проверь время и кабинеты.",false);
                    process(context.isEmpty()?text:context+"\n"+text,true,false);
                });
            }catch(Exception|OutOfMemoryError|LinkageError bad){
                runOnUiThread(()->{
                    if(isDestroyed())return;busy("");
                    bubble(false,bad instanceof java.io.IOException&&bad.getMessage()!=null&&!bad.getMessage().contains("/")?bad.getMessage():"Не получилось прочитать файл. Попробуй чёткое фото или вставь текст.",false);
                });
            }
        });
    }
    void options(String header,String[] choices,java.util.function.IntConsumer listener){
        new AlertDialog.Builder(this).setTitle(header).setItems(choices,(d,i)->listener.accept(i)).show();
    }
    void pin(){
        AppWidgetManager manager=AppWidgetManager.getInstance(this);
        if(manager.isRequestPinAppWidgetSupported()){
            try{if(manager.requestPinAppWidget(ScheduleWidget.component(this),null,null))return;}catch(RuntimeException ignored){}
        }
        new AlertDialog.Builder(this).setTitle("Добавить виджет")
            .setMessage("Удерживай пустое место на главном экране. Выбери «Виджеты» → «Звонок» → «Расписание». Растяни карточку вниз, чтобы видеть следующие уроки.")
            .setPositiveButton("Понятно",null).show();
    }
    void confirm(String heading,String message,String action,Runnable run){
        new AlertDialog.Builder(this).setTitle(heading).setMessage(message).setNegativeButton("Отмена",null)
            .setPositiveButton(action,(d,i)->run.run()).show();
    }
    void menu(){
        if(busy)return;
        options("Звонок",new String[]{"Добавить виджет","Смотреть расписание","Звонки","Автобусы","Точность таймеров","Пример виджета","Отменить последнее изменение","Очистить чат","Удалить все данные","О помощнике"},i->{
            switch(i){
                case 0:pin();break;
                case 1:agenda(LocalDate.now());break;
                case 2:bellTemplate();break;
                case 3:busTemplate();break;
                case 4:timers();break;
                case 5:demo();break;
                case 6:undo();break;
                case 7:confirm("Очистить переписку?","Расписание и настройки останутся.","Очистить",()->{
                    dismissDraft();store.clearHistory();messages.removeAllViews();welcome();assistant.lastGroup="";assistant.lastDay="";assistant.lastIntent="";
                });break;
                case 8:confirm("Удалить все данные?","Расписание, рейсы и сообщения будут удалены с этого устройства. Вернуть их не получится.","Удалить",()->{
                    store.clear();finish();startActivity(new Intent(this,MainActivity.class));ScheduleWidget.refresh(this);
                });break;
                default:new AlertDialog.Builder(this).setTitle("О помощнике")
                    .setMessage("Звонок 1.0\n\nЛокальная модель распознаёт вопросы о расписании. Имена, время и номера сверяются с правилами. Это специализированный помощник, он может ошибаться.\n\nФото и PDF распознаются на телефоне. Доступа к интернету у приложения нет. Время автобусов считается по твоим записям, без GPS.\n\nЗвонки по умолчанию начинаются в 08:30, урок длится 45 минут, перемена — 10 минут. Уточнить можно в чате.\n\nРаспознавание текста — Tesseract4Android, Tesseract и tessdata_fast, Apache 2.0.")
                    .setPositiveButton("Закрыть",null).show();
            }
        });
    }
    void timers(){
        boolean allowed=ScheduleWidget.precise(this);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(allowed?"Точные обновления включены":"Точные обновления")
            .setMessage(allowed?"Карточка переключается при смене уроков и рейсов. Отсчёт ведётся на главном экране. Ограничения энергосбережения могут задерживать обновление.":
                "Секунды отсчитывает сам виджет. Чтобы Android не задерживал смену урока и маршрута, разреши «Будильники и напоминания» для «Звонка». Звук и уведомления не включатся.")
            .setNegativeButton("Закрыть",null);
        if(!allowed&&Build.VERSION.SDK_INT>=31)b.setPositiveButton("Настроить",(d,i)->{
            try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}
            catch(ActivityNotFoundException bad){toast("Открой настройки приложений → Специальный доступ.");}
        });
        b.show();
    }
    void demo(){
        if(busy)return;
        if(book.demo){undo();return;}
        if(!book.plans.isEmpty()||!book.buses.isEmpty()||!book.dance.isEmpty()){
            Book sample=Book.example();
            FrameLayout panel=new FrameLayout(this);
            View card=ScheduleWidget.draw(this,sample,new Moment(sample,LocalDateTime.now()),300,260).apply(this,panel);
            card.setOnClickListener(null);
            panel.addView(card,new FrameLayout.LayoutParams(F,dp(260)));
            new AlertDialog.Builder(this).setTitle("Пример с вымышленными данными").setView(panel).setPositiveButton("Закрыть",null).show();
            return;
        }
        confirm("Попробовать на примере?","Покажу вымышленные уроки и рейсы с пометкой «демо». Вернуться можно через «Отменить последнее изменение». Первая настоящая запись начнёт новое расписание.","Показать",()->{
            dismissDraft();store.save(Book.example());book=store.load();refreshCard();ScheduleWidget.refresh(this);
            scroll.smoothScrollTo(0,0);toast("Включён пример. Данные вымышлены.");
        });
    }
    void lessonTemplate(){
        options("Чьё расписание?",GROUPS,i->{
            String[] days={"Сегодня","Завтра","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота","Воскресенье"};
            options("Когда?",days,j->fill(GROUPS[i]+" "+days[j].toLowerCase(Book.RU)+"\n1"+(i==2?" пара ":". ")));
        });
    }
    void bellTemplate(){
        options("Звонки",new String[]{"Общие для классов","Только 9Г","Только 8Б","Только «Мужество»","Посмотреть звонки"},i->{
            if(i==4){sendText("Покажи расписание звонков");return;}
            fill("Звонки"+(i==0?"":" "+GROUPS[i-1])+"\n1. ");
        });
    }
    void busTemplate(){
        options("Автобусы",new String[]{"Ближайший автобус","Ввести рейсы №9","Ввести рейсы №11","Все рейсы №9","Все рейсы №11","Как выбирается маршрут"},i->{
            switch(i){
                case 0:sendText("Когда ближайший автобус?");break;
                case 1:case 2:fill("Автобус "+(i==1?9:11)+" ");break;
                case 3:case 4:sendText("Все рейсы автобуса "+(i==3?9:11));break;
                default:bubble(false,"Во вторник и пятницу с 19:00 до полуночи показываю №9. В остальное время — №11. Пришли время прибытия на свою остановку. Например, «Автобус 9 вт 19:15, 19:45». Без дня недели рейсы повторяются ежедневно.",false);
            }
        });
    }
    void agenda(LocalDate date){
        String d=date.toString();LinearLayout body=stack(false);pad(body,18,16);
        AlertDialog dlg=new AlertDialog.Builder(this).create();
        LinearLayout nav=stack(true);
        nav.addView(button("‹",false,()->{dlg.dismiss();agenda(date.minusDays(1));}),lp(dp(44),dp(40)));
        TextView dateLabel=label(human(d),16,PRIMARY,true);dateLabel.setGravity(Gravity.CENTER);
        dateLabel.setOnClickListener(v->new DatePickerDialog(this,(pick,y,m,day)->{dlg.dismiss();agenda(LocalDate.of(y,m+1,day));},date.getYear(),date.getMonthValue()-1,date.getDayOfMonth()).show());
        nav.addView(dateLabel,weighted());nav.addView(button("›",false,()->{dlg.dismiss();agenda(date.plusDays(1));}),lp(dp(44),dp(40)));body.addView(nav);
        for(String g:GROUPS){
            LinearLayout panel=stack(false);panel.setBackground(bg(PANEL,18,BORDER));pad(panel,13,12);
            LinearLayout head=stack(true);head.addView(label(g,17,GREEN,true),weighted());
            head.addView(icon(R.drawable.ic_edit,"Изменить "+g,()->{dlg.dismiss();fill(g+" "+d+"\n");}),lp(dp(35),dp(35)));panel.addView(head);
            TextView detail=label(book.known(g,d)?book.resolved(g,d).list():"Нет данных",14,PRIMARY,false);
            detail.setLineSpacing(dp(4),1);add(panel,detail,4);add(body,panel,10);
        }
        add(body,label("Танцы · "+(book.dancing(d)?"Да":"Нет"),16,PRIMARY,true),16);
        for(String r:new String[]{N,E}){
            add(body,label("Автобус "+r,14,GREEN,true),15);
            add(body,label(tripList(book.trips(r,d)),14,PRIMARY,false),5);
        }
        add(body,button("Закрыть",false,dlg::dismiss),20);
        ScrollView sc=new ScrollView(this);sc.addView(body);dlg.setView(sc);
        dlg.show();Window w=dlg.getWindow();if(w!=null){w.setBackgroundDrawable(bg(BG,26,BORDER));w.setLayout((int)(getResources().getDisplayMetrics().widthPixels*.95),W);}
    }
}
