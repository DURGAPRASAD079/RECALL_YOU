package com.recallyou.app;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.graphics.Typeface;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.text.SimpleDateFormat;

public class MainActivity extends Activity {
    LinearLayout root, list;
    EditText taskInput, notesInput;
    ArrayList<JSONObject> tasks=new ArrayList<>();
    android.content.SharedPreferences prefs;
    static final String STORE="recallyou_store";
    static final int PICK_SOUND=41;
    static final String[] DAY_NAMES={"Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
    static final String[] CATEGORIES={"Study","College","Personal","Health","Work","Other"};
    Calendar draftDate=Calendar.getInstance();
    int draftHour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY), draftMinute=Calendar.getInstance().get(Calendar.MINUTE);
    int repeatMode=0, draftDuration=30;
    String draftCategory="Study", draftPriority="Medium", draftNotes="";
    boolean[] selectedDays=new boolean[7];
    CountDownTimer focusTimer;
    TextView focusStatus;

    @Override public void onCreate(Bundle b){
        super.onCreate(b); setTitle("RECALL YOU");
        prefs=getSharedPreferences("recallyou_store",0);load();
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);
        requestExactAlarmAccess(); showHome();
        if(getIntent()!=null&&getIntent().getBooleanExtra("push_time",false))handlePushIntent(getIntent());
        if(getIntent()!=null&&getIntent().getBooleanExtra("focus_task",false)){long id=getIntent().getLongExtra("task_id",-1);showTasks();startFocus(id);}
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(i.getBooleanExtra("push_time",false))handlePushIntent(i);if(i.getBooleanExtra("focus_task",false)){showTasks();startFocus(i.getLongExtra("task_id",-1));}}
    void handlePushIntent(Intent i){long id=i.getLongExtra("task_id",-1),at=i.getLongExtra("occurrence",0);i.removeExtra("push_time");showTasks();showPushTimeDialog(id,at);}
    @Override protected void onResume(){super.onResume();if(Build.VERSION.SDK_INT>=31){AlarmManager a=(AlarmManager)getSystemService(ALARM_SERVICE);if(a.canScheduleExactAlarms())for(JSONObject o:tasks)schedule(o);}}
    boolean isDark(){
        String mode=prefs==null?"system":prefs.getString("theme_mode","system");
        if("dark".equals(mode))return true;
        if("light".equals(mode))return false;
        int night=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    void showSettings(){
        String[] choices={"Follow phone settings","Light mode","Dark mode"};
        String current=prefs.getString("theme_mode","system");
        int checked="light".equals(current)?1:("dark".equals(current)?2:0);
        new AlertDialog.Builder(this).setTitle("Appearance")
          .setSingleChoiceItems(choices,checked,(d,w)->{
            String mode=w==1?"light":(w==2?"dark":"system");
            prefs.edit().putString("theme_mode",mode).apply();
            d.dismiss();showHome();
          }).setNegativeButton("Close",null).show();
    }
    int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    TextView text(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(isDark()?0xffF3F4F6:0xff111827);if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(0,dp(5),0,dp(5));return t;}
    Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(isDark()?0xff0F1115:Color.WHITE);b.setAllCaps(false);b.setTextSize(15);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(isDark()?0xff748FFC:0xff3B5BDB));return b;}
    LinearLayout page(){LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(dp(20),dp(24),dp(20),dp(24));p.setBackgroundColor(isDark()?0xff0F1115:0xffF7F8FA);return p;}
    LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(15),dp(12),dp(15),dp(12));c.setBackgroundColor(isDark()?0xff181C24:Color.WHITE);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);c.setLayoutParams(lp);return c;}
    void setPage(LinearLayout p){ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            sc.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
            });
        }
        sc.addView(p);setContentView(sc);root=p;
        getWindow().setStatusBarColor(isDark()?0xff0F1115:0xffF7F8FA);
        getWindow().setNavigationBarColor(isDark()?0xff0F1115:0xffF7F8FA);
        if(Build.VERSION.SDK_INT>=23)getWindow().getDecorView().setSystemUiVisibility(isDark()?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);}
    View space(int h){View v=new View(this);v.setLayoutParams(new LinearLayout.LayoutParams(1,dp(h)));return v;}
    String dateLabel(Calendar c){return new SimpleDateFormat("EEE, d MMM yyyy",Locale.getDefault()).format(c.getTime());}
    int completedToday(){int n=0;for(JSONObject o:tasks)if(isDoneForDate(o,System.currentTimeMillis()))n++;return n;}
    android.graphics.drawable.GradientDrawable rounded(int color,int stroke){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();
        d.setColor(color);d.setCornerRadius(dp(18));
        if(stroke>0)d.setStroke(dp(1),isDark()?0xff272D3A:0xffE5E7EB);
        return d;
    }
    void showHome(){
        LinearLayout p=page();
        p.setPadding(dp(18),dp(36),dp(18),dp(24));
        // Compact branded header, inspired by the reference's clear top bar.
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setOrientation(0);
        ImageView logo=new ImageView(this);logo.setImageResource(com.recallyou.app.R.drawable.recall_you_logo);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        header.addView(logo,new LinearLayout.LayoutParams(dp(52),dp(52)));
        LinearLayout brand=new LinearLayout(this);brand.setOrientation(1);brand.setPadding(dp(10),0,0,0);
        brand.addView(text("RECALL YOU",20,true));
        TextView tagline=text("Plan  •  Focus  •  Achieve",12,false);tagline.setTextColor(isDark()?0xff9CA3AF:0xff4B5563);brand.addView(tagline);
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView settings=text("⚙",25,true);settings.setGravity(Gravity.CENTER);settings.setTextColor(isDark()?0xff748FFC:0xff3B5BDB);
        header.addView(settings,new LinearLayout.LayoutParams(dp(44),dp(44)));settings.setOnClickListener(v->showSettings());
        p.addView(header);p.addView(space(22));

        TextView greeting=text("Good day!",24,true);p.addView(greeting);
        TextView sub=text("Make a little progress on what matters.",14,false);sub.setTextColor(isDark()?0xff9CA3AF:0xff4B5563);p.addView(sub);p.addView(space(16));

        LinearLayout hero=card();hero.setPadding(dp(18),dp(18),dp(18),dp(18));hero.setBackground(rounded(isDark()?0xff1E2746:0xffEDF2FF,1));
        LinearLayout heroTop=new LinearLayout(this);heroTop.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout progressText=new LinearLayout(this);progressText.setOrientation(1);
        progressText.addView(text("TODAY'S PROGRESS",12,true));
        int done=completedToday();progressText.addView(text(done+" completed",23,true));
        TextView total=text("out of "+tasks.size()+" saved tasks",13,false);total.setTextColor(isDark()?0xffC4CBE0:0xff4B5563);progressText.addView(total);
        heroTop.addView(progressText,new LinearLayout.LayoutParams(0,-2,1));
        TextView percent=text((tasks.isEmpty()?0:Math.round(done*100f/tasks.size()))+"%",26,true);percent.setTextColor(isDark()?0xff748FFC:0xff3B5BDB);heroTop.addView(percent);hero.addView(heroTop);
        p.addView(hero);p.addView(space(24));

        LinearLayout sectionHead=new LinearLayout(this);sectionHead.setGravity(Gravity.CENTER_VERTICAL);
        sectionHead.addView(text("Explore",18,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView all=text("VIEW ALL",11,true);all.setTextColor(isDark()?0xff748FFC:0xff3B5BDB);sectionHead.addView(all);all.setOnClickListener(v->showTasks());p.addView(sectionHead);p.addView(space(10));
        GridLayout actions=new GridLayout(this);actions.setColumnCount(2);
        addHomeTile(actions,"＋\nAdd Task",v->showAddTask());
        addHomeTile(actions,"☷\nMy Tasks",v->showTasks());
        addHomeTile(actions,"◷\nDaily Timeline",v->showTimeline(Calendar.getInstance()));
        addHomeTile(actions,"▦\nCalendar",v->showCalendar());
        addHomeTile(actions,"▤\nWeekly Report",v->showReport());
        addHomeTile(actions,"♫\nNotification Sound",v->soundSettings());
        LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(-1,-2);gp.bottomMargin=dp(22);p.addView(actions,gp);

        p.addView(text("Coming up",18,true));p.addView(space(8));addUpcoming(p);
        p.addView(space(8));
        LinearLayout footer=card();footer.setBackground(rounded(isDark()?0xff181C24:0xffffffff,1));
        footer.addView(text("Make time for what matters.",15,true));
        TextView foot=text("Your tasks, schedule and progress — all in one place.",12,false);foot.setTextColor(isDark()?0xff9CA3AF:0xff4B5563);footer.addView(foot);p.addView(footer);
        setPage(p);
    }
    void addHomeTile(GridLayout grid,String label,View.OnClickListener click){
        Button b=button(label);b.setTextSize(14);b.setMinHeight(dp(82));b.setPadding(dp(10),dp(14),dp(10),dp(14));b.setLineSpacing(dp(3),1f);b.setBackground(rounded(isDark()?0xff181C24:0xffffffff,1));b.setTextColor(isDark()?0xffF3F4F6:0xff111827);
        GridLayout.LayoutParams lp=new GridLayout.LayoutParams();lp.width=0;lp.height=-2;lp.columnSpec=GridLayout.spec(GridLayout.UNDEFINED,1f);lp.setMargins(dp(5),dp(5),dp(5),dp(5));grid.addView(b,lp);b.setOnClickListener(click);
    }

    void addUpcoming(LinearLayout p){
        ArrayList<JSONObject> todays=new ArrayList<>();long now=System.currentTimeMillis();
        for(JSONObject o:tasks){long at=occurrenceOnDate(o,now);if(at>=now-60*60*1000L&&!isDoneForDate(o,now))todays.add(o);}
        Collections.sort(todays,(a,b)->Long.compare(occurrenceOnDate(a,now),occurrenceOnDate(b,now)));
        if(todays.isEmpty()){p.addView(text("No upcoming tasks scheduled for today.",14,false));return;}
        int count=0;for(JSONObject o:todays){if(count++==3)break;LinearLayout c=card();c.addView(text(o.optString("name"),16,true));c.addView(text(new SimpleDateFormat("h:mm a",Locale.getDefault()).format(new Date(occurrenceOnDate(o,now))),13,false));p.addView(c);}
    }

    void showAddTask(){
        draftDate=Calendar.getInstance();draftHour=draftDate.get(Calendar.HOUR_OF_DAY);draftMinute=draftDate.get(Calendar.MINUTE);repeatMode=0;draftDuration=30;draftCategory="Study";draftPriority="Medium";draftNotes="";selectedDays=new boolean[7];selectedDays[weekdayIndex(draftDate)]=true;
        LinearLayout p=page();p.addView(text("CREATE A TASK",25,true));p.addView(text("Add the details and choose when RECALL YOU should remind you.",14,false));
        LinearLayout c=card();c.addView(text("TASK NAME",12,true));taskInput=new EditText(this);taskInput.setSingleLine(true);taskInput.setTextColor(isDark()?0xffF3F4F6:0xff111827);taskInput.setHintTextColor(isDark()?0xff9CA3AF:0xff4B5563);taskInput.setHint("e.g. Study SQL");c.addView(taskInput);
        c.addView(text("REPEAT",12,true));Spinner repeat=spinner(new String[]{"Once","Every day","Choose weekdays"});c.addView(repeat);
        Button days=button("SELECT WEEKDAYS");days.setVisibility(View.GONE);c.addView(days);days.setOnClickListener(v->chooseDaysForDraft());
        Button date=button("START DATE: "+dateLabel(draftDate));c.addView(date);date.setOnClickListener(v->new DatePickerDialog(this,(v1,y,m,d)->{draftDate.set(y,m,d);date.setText("START DATE: "+dateLabel(draftDate));},draftDate.get(Calendar.YEAR),draftDate.get(Calendar.MONTH),draftDate.get(Calendar.DAY_OF_MONTH)).show());
        Button time=button(timeText());c.addView(time);time.setOnClickListener(v->new TimePickerDialog(this,(v1,h,m)->{draftHour=h;draftMinute=m;time.setText(timeText());},draftHour,draftMinute,false).show());
        c.addView(text("EXPECTED DURATION",12,true));Spinner duration=spinner(new String[]{"15 minutes","30 minutes","45 minutes","1 hour","90 minutes","2 hours","3 hours"});c.addView(duration);int[] mins={15,30,45,60,90,120,180};duration.setSelection(1);duration.setOnItemSelectedListener(new SimpleSelect(pos->draftDuration=mins[pos]));
        repeat.setOnItemSelectedListener(new SimpleSelect(pos->{repeatMode=pos;days.setVisibility(pos==2?View.VISIBLE:View.GONE);date.setVisibility(pos==0||pos==1||pos==2?View.VISIBLE:View.GONE);}));
        p.addView(c);Button save=button("SAVE TASK");p.addView(save);save.setOnClickListener(v->saveDraftTask());Button cancel=button("CANCEL");p.addView(cancel);cancel.setOnClickListener(v->showHome());setPage(p);
    }
    interface Selected{void on(int p);}
    class SimpleSelect implements android.widget.AdapterView.OnItemSelectedListener{Selected s;SimpleSelect(Selected x){s=x;}public void onItemSelected(android.widget.AdapterView<?> a,View v,int p,long id){s.on(p);}public void onNothingSelected(android.widget.AdapterView<?> a){}}
    Spinner spinner(String[] values){Spinner s=new Spinner(this);ArrayAdapter<String>a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values){
        @Override public View getView(int pos,View convert,ViewGroup parent){TextView t=(TextView)super.getView(pos,convert,parent);t.setTextColor(isDark()?0xffF3F4F6:0xff111827);t.setPadding(dp(8),dp(12),dp(8),dp(12));return t;}
        @Override public View getDropDownView(int pos,View convert,ViewGroup parent){TextView t=(TextView)super.getDropDownView(pos,convert,parent);t.setTextColor(0xff111827);t.setBackgroundColor(0xffffffff);t.setPadding(dp(12),dp(12),dp(12),dp(12));return t;}
        };s.setAdapter(a);return s;}
    String timeText(){return String.format(Locale.getDefault(),"TIME: %02d:%02d",draftHour,draftMinute);}
    int weekdayIndex(Calendar c){int d=c.get(Calendar.DAY_OF_WEEK);return d==Calendar.SUNDAY?6:d-2;}
    void chooseDaysForDraft(){new AlertDialog.Builder(this).setTitle("Repeat on which weekdays?").setMultiChoiceItems(DAY_NAMES,selectedDays,(d,w,x)->selectedDays[w]=x).setPositiveButton("Done",null).show();}
    void saveDraftTask(){
        String name=taskInput.getText().toString().trim();if(name.isEmpty()){taskInput.setError("Enter a task name");return;}
        if(repeatMode==2){boolean any=false;for(boolean x:selectedDays)any|=x;if(!any){Toast.makeText(this,"Select at least one weekday",Toast.LENGTH_LONG).show();return;}}
        Calendar c=(Calendar)draftDate.clone();c.set(Calendar.HOUR_OF_DAY,draftHour);c.set(Calendar.MINUTE,draftMinute);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
        int[] days;if(repeatMode==0)days=new int[0];else if(repeatMode==1)days=new int[]{1,2,3,4,5,6,7};else{ArrayList<Integer>a=new ArrayList<>();for(int i=0;i<7;i++)if(selectedDays[i])a.add(i+1);days=new int[a.size()];for(int i=0;i<days.length;i++)days[i]=a.get(i);}
        JSONObject o=new JSONObject();try{o.put("id",System.currentTimeMillis());o.put("name",name);o.put("when",c.getTimeInMillis());o.put("done",false);o.put("days",new JSONArray());JSONArray a=new JSONArray();for(int d:days)a.put(d);o.put("days",a);o.put("category",draftCategory);o.put("duration",draftDuration);o.put("priority",draftPriority);o.put("notes","");o.put("completedDates",new JSONObject());o.put("overrides",new JSONObject());}catch(Exception ignored){}
        tasks.add(o);save();schedule(o);showHome();Toast.makeText(this,"Task saved",Toast.LENGTH_SHORT).show();
    }

    void showTasks(){
        LinearLayout p=page();p.addView(text("YOUR TASKS",25,true));p.addView(text("Manage, complete or reschedule your tasks.",14,false));
        Button back=button("← HOME");p.addView(back);back.setOnClickListener(v->showHome());list=new LinearLayout(this);list.setOrientation(1);p.addView(list);render();setPage(p);
    }
    void render(){
        if(list==null)return;list.removeAllViews();if(tasks.isEmpty()){list.addView(text("No tasks yet. Add your first task.",15,false));return;}
        long now=System.currentTimeMillis();ArrayList<JSONObject> sorted=new ArrayList<>(tasks);Collections.sort(sorted,(a,b)->Long.compare(nextDisplayTime(a,now),nextDisplayTime(b,now)));
        for(JSONObject o:sorted){
            long at=occurrenceOnDate(o,now);boolean done=isDoneForDate(o,now);boolean missed=at>0&&at<now&&!done;
            LinearLayout c=card();LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            CheckBox cb=new CheckBox(this);cb.setButtonTintList(android.content.res.ColorStateList.valueOf(0xff263b63));cb.setChecked(done);TextView name=text(o.optString("name"),17,true);name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));row.addView(cb);row.addView(name);c.addView(row);cb.setOnCheckedChangeListener((b,v)->markTaskDone(o,v));
            String repeat=repeatLabel(o);String time=new SimpleDateFormat("h:mm a",Locale.getDefault()).format(new Date(o.optLong("when")));
            c.addView(text(repeat+"  •  "+time+"  •  "+o.optInt("duration",30)+" min",14,false));
            if(missed)c.addView(text("MISSED • Needs attention",12,true));
            LinearLayout actions=new LinearLayout(this);Button focus=smallButton("Focus"),reschedule=smallButton("Reschedule"),del=smallButton("Delete");actions.addView(focus);actions.addView(reschedule);actions.addView(del);c.addView(actions);
            focus.setOnClickListener(v->startFocus(o.optLong("id")));reschedule.setOnClickListener(v->rescheduleTask(o));del.setOnClickListener(v->new AlertDialog.Builder(this).setMessage("Delete this task?").setPositiveButton("Delete",(d,w)->{cancelTaskAlarm(this,o);tasks.remove(o);save();render();}).setNegativeButton("Cancel",null).show());
            list.addView(c);
        }
    }
    Button smallButton(String s){Button b=button(s);b.setTextSize(12);b.setPadding(dp(3),0,dp(3),0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(42),1);lp.setMargins(dp(2),0,dp(2),0);b.setLayoutParams(lp);return b;}
    long nextDisplayTime(JSONObject o,long now){long at=occurrenceOnDate(o,now);return at>0?at:nextOccurrence(o,now);}
    String repeatLabel(JSONObject o){JSONArray a=o.optJSONArray("days");if(a==null||a.length()==0)return new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(new Date(o.optLong("when")));if(a.length()==7)return "Daily";StringBuilder s=new StringBuilder();for(int i=0;i<a.length();i++){int n=a.optInt(i);if(n>=1&&n<=7){if(s.length()>0)s.append(", ");s.append(DAY_NAMES[n-1].substring(0,3));}}return s.toString();}
    void rescheduleTask(JSONObject o){Calendar c=Calendar.getInstance();c.setTimeInMillis(o.optLong("when"));new DatePickerDialog(this,(v,y,m,d)->{c.set(y,m,d);new TimePickerDialog(this,(v2,h,mi)->{c.set(Calendar.HOUR_OF_DAY,h);c.set(Calendar.MINUTE,mi);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);try{o.put("when",c.getTimeInMillis());o.put("done",false);o.put("completedDates",new JSONObject());o.put("overrides",new JSONObject());}catch(Exception ignored){}save();schedule(o);render();Toast.makeText(this,"Task rescheduled",Toast.LENGTH_SHORT).show();},c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE),false).show();},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();}
    long focusRemaining, focusTotal;
    boolean focusRunning;
    FocusRing focusRing;
    Button focusPlay;
    class FocusRing extends View {
        float fraction=1f;
        android.graphics.Paint paint=new android.graphics.Paint(1);
        FocusRing(){super(MainActivity.this);}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)-dp(12);
            paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(10));paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setColor(isDark()?0xff272D3A:0xffDCE3F2);canvas.drawCircle(cx,cy,r,paint);
            paint.setColor(isDark()?0xff748FFC:0xff3B5BDB);
            canvas.drawArc(cx-r,cy-r,cx+r,cy+r,-90,360*fraction,false,paint);
            paint.setStyle(android.graphics.Paint.Style.FILL);paint.setTextAlign(android.graphics.Paint.Align.CENTER);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            paint.setColor(isDark()?0xffF3F4F6:0xff111827);paint.setTextSize(dp(42));
            canvas.drawText(focusClock(),cx,cy+dp(8),paint);
            paint.setColor(isDark()?0xff9CA3AF:0xff4B5563);paint.setTextSize(dp(12));canvas.drawText("TIME REMAINING",cx,cy+dp(34),paint);
        }
    }
    String focusClock(){long sec=(focusRemaining+999)/1000;return String.format(Locale.getDefault(),"%02d:%02d",sec/60,sec%60);}
    void updateFocus(){if(focusRing!=null){focusRing.fraction=focusTotal==0?0:(float)focusRemaining/focusTotal;focusRing.invalidate();}}
    void stopFocusTimer(){if(focusTimer!=null){focusTimer.cancel();focusTimer=null;}focusRunning=false;}
    void startFocus(long id){
        JSONObject o=findTask(id);if(o==null)return;
        stopFocusTimer();focusTotal=Math.max(1,o.optInt("duration",30))*60000L;focusRemaining=focusTotal;
        LinearLayout p=page();p.setGravity(Gravity.CENTER_HORIZONTAL);p.setPadding(dp(20),dp(40),dp(20),dp(24));
        Button back=button("← Your tasks");p.addView(back);back.setOnClickListener(v->{stopFocusTimer();showTasks();});
        p.addView(space(24));p.addView(text("FOCUS MODE",16,true));p.addView(space(16));
        focusRing=new FocusRing();int diameter=Math.min(dp(280),getResources().getDisplayMetrics().widthPixels-dp(48));p.addView(focusRing,new LinearLayout.LayoutParams(diameter,diameter));
        p.addView(space(16));TextView name=text(o.optString("name"),22,true);name.setGravity(Gravity.CENTER);p.addView(name);
        p.addView(space(18));focusPlay=button("Start focus");p.addView(focusPlay);
        focusPlay.setOnClickListener(v->{if(focusRunning){stopFocusTimer();focusPlay.setText("Resume");}else{if(focusRemaining<=0)focusRemaining=focusTotal;runFocus(o);}});
        Button reset=button("Restart");p.addView(reset);reset.setOnClickListener(v->{stopFocusTimer();focusRemaining=focusTotal;updateFocus();focusPlay.setText("Start focus");});
        setPage(p);updateFocus();
    }
    void runFocus(JSONObject o){
        stopFocusTimer();focusRunning=true;focusPlay.setText("Pause");
        focusTimer=new CountDownTimer(focusRemaining,250){
            public void onTick(long left){focusRemaining=left;updateFocus();}
            public void onFinish(){focusRemaining=0;focusRunning=false;updateFocus();focusPlay.setText("Start again");
                if(!isFinishing())new AlertDialog.Builder(MainActivity.this).setTitle("Focus session complete").setMessage("Mark this task as completed?").setPositiveButton("Mark done",(d,w)->{markTaskDone(o,true);showTasks();}).setNegativeButton("Not yet",null).show();}
        }.start();
    }
    @Override public void onBackPressed(){if(focusRing!=null && focusRing.isShown()){stopFocusTimer();focusRing=null;showTasks();}else super.onBackPressed();}

    JSONObject findTask(long id){for(JSONObject o:tasks)if(o.optLong("id")==id)return o;return null;}

    void showTimeline(Calendar day){
        LinearLayout p=page();p.addView(text("DAILY TIMELINE",25,true));p.addView(text(dateLabel(day),14,false));Button back=button("← HOME");p.addView(back);back.setOnClickListener(v->showHome());
        ArrayList<JSONObject> arr=new ArrayList<>();for(JSONObject o:tasks){long at=occurrenceOnDate(o,day.getTimeInMillis());if(at>0)arr.add(o);}Collections.sort(arr,(a,b)->Long.compare(occurrenceOnDate(a,day.getTimeInMillis()),occurrenceOnDate(b,day.getTimeInMillis())));
        if(arr.isEmpty())p.addView(text("No tasks scheduled for this day.",15,false));
        for(JSONObject o:arr){LinearLayout c=card();long at=occurrenceOnDate(o,day.getTimeInMillis());c.addView(text(new SimpleDateFormat("h:mm a",Locale.getDefault()).format(new Date(at))+"  •  "+o.optString("name"),17,true));c.addView(text(o.optInt("duration",30)+" minutes",13,false));if(at<System.currentTimeMillis()&&!isDoneForDate(o,at))c.addView(text("Missed / unfinished",12,true));p.addView(c);}setPage(p);
    }
    class ReportRing extends View {
        final int percent; final android.graphics.Paint paint=new android.graphics.Paint(1);
        ReportRing(int value){super(MainActivity.this);percent=value;setContentDescription(value+" percent completion");}
        @Override protected void onDraw(android.graphics.Canvas c){
            float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y)-dp(8);
            paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(dp(8));paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setColor(isDark()?0xff272D3A:0xffE5E7EB);c.drawCircle(x,y,r,paint);
            if(percent>0){paint.setColor(isDark()?0xff748FFC:0xff3B5BDB);c.drawArc(x-r,y-r,x+r,y+r,-90,percent*3.6f,false,paint);}
            paint.setStyle(android.graphics.Paint.Style.FILL);paint.setTextAlign(android.graphics.Paint.Align.CENTER);paint.setTextSize(dp(20));paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setColor(isDark()?0xffF3F4F6:0xff111827);c.drawText(percent+"%",x,y+dp(7),paint);
        }
    }
    class WeekGraph extends View {
        final int[] completed,scheduled; final String[] labels;
        final android.graphics.Paint paint=new android.graphics.Paint(1);
        WeekGraph(int[] c,int[] s,String[] l){super(MainActivity.this);completed=c;scheduled=s;labels=l;setContentDescription("Seven day task completion graph");}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            float w=getWidth(),h=getHeight(),left=dp(10),right=w-dp(10),bottom=h-dp(36),top=dp(28);
            int max=1;for(int n:scheduled)max=Math.max(max,n);
            float step=(right-left)/7f,bar=Math.min(dp(26),step*.58f);
            paint.setColor(isDark()?0xff9CA3AF:0xff4B5563);paint.setTextAlign(android.graphics.Paint.Align.CENTER);paint.setTextSize(dp(11));
            for(int i=0;i<7;i++){
                float x=left+step*(i+.5f),height=(bottom-top)*scheduled[i]/max,done=(bottom-top)*completed[i]/max;
                paint.setColor(isDark()?0xff272D3A:0xffE5E7EB);canvas.drawRoundRect(x-bar/2,bottom-Math.max(dp(3),height),x+bar/2,bottom,dp(5),dp(5),paint);
                if(done>0){paint.setColor(isDark()?0xff748FFC:0xff3B5BDB);canvas.drawRoundRect(x-bar/2,bottom-done,x+bar/2,bottom,dp(5),dp(5),paint);}
                paint.setColor(isDark()?0xffF3F4F6:0xff111827);canvas.drawText(completed[i]+"/"+scheduled[i],x,bottom-Math.max(dp(3),height)-dp(7),paint);
                paint.setColor(isDark()?0xff9CA3AF:0xff4B5563);canvas.drawText(labels[i],x,bottom+dp(20),paint);
            }
        }
    }
    void showReport(){
        LinearLayout p=page();p.addView(text("Weekly report",26,true));p.addView(text("Last 7 days",14,false));p.addView(space(12));
        int[] dc=new int[7],ds=new int[7];String[] labels=new String[7];int done=0,scheduled=0,missed=0;
        Calendar day=Calendar.getInstance();day.add(Calendar.DAY_OF_MONTH,-6);
        for(int i=0;i<7;i++){labels[i]=new SimpleDateFormat("EEE",Locale.getDefault()).format(day.getTime());long date=day.getTimeInMillis();
            for(JSONObject o:tasks){long at=occurrenceOnDate(o,date);if(at>0){ds[i]++;scheduled++;if(isDoneForDate(o,date)){dc[i]++;done++;}else if(at<System.currentTimeMillis())missed++;}}
            day.add(Calendar.DAY_OF_MONTH,1);
        }
        LinearLayout summary=card();summary.setBackground(rounded(isDark()?0xff181C24:0xffffffff,1));summary.addView(new ReportRing(scheduled==0?0:done*100/scheduled),new LinearLayout.LayoutParams(dp(96),dp(96)));summary.addView(text("Completion rate",14,false));
        summary.addView(text(done+" completed  •  "+scheduled+" scheduled",15,true));summary.addView(text(missed+" missed / unfinished",14,false));p.addView(summary);p.addView(space(14));
        LinearLayout graph=card();graph.setBackground(rounded(isDark()?0xff181C24:0xffffffff,1));graph.addView(text("Daily completion",18,true));graph.addView(text("Completed / scheduled",13,false));graph.addView(new WeekGraph(dc,ds,labels),new LinearLayout.LayoutParams(-1,dp(190)));p.addView(graph);
        Button back=button("← Home");p.addView(back);back.setOnClickListener(v->showHome());setPage(p);
    }
    int calendarMonthOffset=0;
    void showCalendar(){
        Calendar month=Calendar.getInstance();month.set(Calendar.DAY_OF_MONTH,1);month.add(Calendar.MONTH,calendarMonthOffset);
        LinearLayout p=page();p.addView(text("Calendar",26,true));LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        Button prev=button("‹"),next=button("›");bar.addView(prev,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=text(new SimpleDateFormat("MMMM yyyy",Locale.getDefault()).format(month.getTime()),19,true);title.setGravity(Gravity.CENTER);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));bar.addView(next,new LinearLayout.LayoutParams(dp(48),dp(48)));p.addView(bar);
        prev.setOnClickListener(v->{calendarMonthOffset--;showCalendar();});next.setOnClickListener(v->{calendarMonthOffset++;showCalendar();});p.addView(space(12));
        LinearLayout cal=card();cal.setBackground(rounded(isDark()?0xff181C24:0xffffffff,1));LinearLayout header=new LinearLayout(this);
        for(String wd:new String[]{"M","T","W","T","F","S","S"}){TextView t=text(wd,13,true);t.setGravity(Gravity.CENTER);header.addView(t,new LinearLayout.LayoutParams(0,dp(36),1));}cal.addView(header);
        int offset=(month.get(Calendar.DAY_OF_WEEK)+5)%7,days=month.getActualMaximum(Calendar.DAY_OF_MONTH);Calendar today=Calendar.getInstance();LinearLayout row=null;
        for(int i=0;i<42;i++){if(i%7==0){row=new LinearLayout(this);cal.addView(row,new LinearLayout.LayoutParams(-1,dp(52)));}int d=i-offset+1;
            if(d<1||d>days){row.addView(new View(this),new LinearLayout.LayoutParams(0,dp(52),1));continue;}
            Calendar date=(Calendar)month.clone();date.set(Calendar.DAY_OF_MONTH,d);int count=0;for(JSONObject o:tasks)if(occurrenceOnDate(o,date.getTimeInMillis())>0)count++;
            boolean isToday=dateKey(date.getTimeInMillis()).equals(dateKey(today.getTimeInMillis()));
            TextView cell=text(d+(count>0?"\n•":""),14,isToday);cell.setGravity(Gravity.CENTER);if(isToday){cell.setBackground(rounded(isDark()?0xff748FFC:0xff3B5BDB,0));cell.setTextColor(isDark()?0xff0F1115:0xffffffff);}
            row.addView(cell,new LinearLayout.LayoutParams(0,dp(50),1));cell.setOnClickListener(v->showTimeline(date));
        }p.addView(cal);p.addView(text("•  Scheduled task",13,false));Button back=button("← Home");p.addView(back);back.setOnClickListener(v->showHome());setPage(p);
    }
    void soundSettings(){String current=prefs.getString("sound_uri","");new AlertDialog.Builder(this).setTitle("Notification sound").setMessage(current.isEmpty()?"Default notification sound selected.":"A custom sound is selected.").setPositiveButton("Choose audio",(d,w)->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_SOUND);}).setNeutralButton("Use default",(d,w)->{prefs.edit().remove("sound_uri").apply();recreateChannel();Toast.makeText(this,"Default sound selected",Toast.LENGTH_SHORT).show();}).setNegativeButton("Cancel",null).show();}
    @Override protected void onActivityResult(int r,int c,Intent i){super.onActivityResult(r,c,i);if(r==PICK_SOUND&&c==RESULT_OK&&i!=null&&i.getData()!=null){Uri u=i.getData();try{getContentResolver().takePersistableUriPermission(u,i.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}prefs.edit().putString("sound_uri",u.toString()).apply();recreateChannel();}}
    void recreateChannel(){if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).deleteNotificationChannel("recallyou_reminders");}
    void requestExactAlarmAccess(){if(Build.VERSION.SDK_INT>=31){AlarmManager a=(AlarmManager)getSystemService(ALARM_SERVICE);if(!a.canScheduleExactAlarms())try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));}catch(Exception ignored){}}}
    void schedule(JSONObject o){scheduleTask(this,o);}
    static void scheduleTask(Context c,JSONObject o){scheduleTask(c,o,System.currentTimeMillis()-1000);}
    static void scheduleTask(Context c,JSONObject o,long after){
        long at=nextOccurrence(o,after);if(at<=0){cancelTaskAlarm(c,o);return;}
        Intent i=new Intent(c,ReminderReceiver.class);i.putExtra("title",o.optString("name"));int id=(int)(o.optLong("id")%Integer.MAX_VALUE);i.putExtra("id",id);i.putExtra("task_id",o.optLong("id"));i.putExtra("occurrence",at);i.putExtra("personal",false);
        PendingIntent pi=PendingIntent.getBroadcast(c,id,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        try{if(Build.VERSION.SDK_INT>=31&&!am.canScheduleExactAlarms())am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);else if(Build.VERSION.SDK_INT>=23)am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);else am.setExact(AlarmManager.RTC_WAKEUP,at,pi);}catch(Exception ex){am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi);}
    }
    static String dateKey(long m){return new SimpleDateFormat("yyyyMMdd",Locale.US).format(new Date(m));}
    static long occurrenceOnDate(JSONObject o,long dateMillis){
        Calendar day=Calendar.getInstance();day.setTimeInMillis(dateMillis);day.set(Calendar.HOUR_OF_DAY,0);day.set(Calendar.MINUTE,0);day.set(Calendar.SECOND,0);day.set(Calendar.MILLISECOND,0);
        long base=o.optLong("when");Calendar original=Calendar.getInstance();original.setTimeInMillis(base);
        JSONArray days=o.optJSONArray("days");if(days==null||days.length()==0){Calendar bd=(Calendar)original.clone();bd.set(Calendar.HOUR_OF_DAY,0);bd.set(Calendar.MINUTE,0);bd.set(Calendar.SECOND,0);bd.set(Calendar.MILLISECOND,0);if(bd.getTimeInMillis()!=day.getTimeInMillis())return 0;}
        else{int dow=day.get(Calendar.DAY_OF_WEEK),idx=dow==Calendar.SUNDAY?7:dow-1;boolean match=false;for(int j=0;j<days.length();j++)if(days.optInt(j)==idx)match=true;if(!match||day.getTimeInMillis()<startOfDay(base))return 0;}
        JSONObject overrides=o.optJSONObject("overrides");String key=dateKey(day.getTimeInMillis());if(overrides!=null&&overrides.has(key))return overrides.optLong(key);
        day.set(Calendar.HOUR_OF_DAY,original.get(Calendar.HOUR_OF_DAY));day.set(Calendar.MINUTE,original.get(Calendar.MINUTE));return day.getTimeInMillis();
    }
    static long startOfDay(long m){Calendar c=Calendar.getInstance();c.setTimeInMillis(m);c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c.getTimeInMillis();}
    static long nextOccurrence(JSONObject o,long after){
        long base=o.optLong("when");JSONArray days=o.optJSONArray("days");if(days==null||days.length()==0){long at=occurrenceOnDate(o,base);return at>after&&!isDoneForDate(o,at)?at:0;}
        Calendar c=Calendar.getInstance();c.setTimeInMillis(Math.max(after,base));c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
        for(int k=0;k<3660;k++){long at=occurrenceOnDate(o,c.getTimeInMillis());if(at>after&&!isDoneForDate(o,at))return at;c.add(Calendar.DAY_OF_MONTH,1);}return 0;
    }
    static boolean isRecurring(JSONObject o){JSONArray a=o.optJSONArray("days");return a!=null&&a.length()>0;}
    static boolean isDoneForDate(JSONObject o,long date){if(!isRecurring(o))return o.optBoolean("done",false);JSONObject a=o.optJSONObject("completedDates");return a!=null&&a.optBoolean(dateKey(date),false);}
    void markTaskDone(JSONObject o,boolean v){try{if(isRecurring(o)){JSONObject a=o.optJSONObject("completedDates");if(a==null)a=new JSONObject();a.put(dateKey(System.currentTimeMillis()),v);o.put("completedDates",a);}else o.put("done",v);}catch(Exception ignored){}save();schedule(o);render();}
    static void cancelTaskAlarm(Context c,JSONObject o){int id=(int)(o.optLong("id")%Integer.MAX_VALUE);Intent i=new Intent(c,ReminderReceiver.class);PendingIntent pi=PendingIntent.getBroadcast(c,id,i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE);if(pi!=null){((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).cancel(pi);pi.cancel();}}
    void showPushTimeDialog(long id,long at){JSONObject target=findTask(id);if(target==null)return;String[] opts={"15 minutes","30 minutes","45 minutes","1 hour","90 minutes","2 hours","Custom"};int[] m={15,30,45,60,90,120,0};new AlertDialog.Builder(this).setTitle("Push your schedule").setItems(opts,(d,w)->{if(w==6){EditText e=new EditText(this);e.setInputType(2);new AlertDialog.Builder(this).setTitle("Extra minutes").setView(e).setPositiveButton("Apply",(x,y)->{try{int n=Integer.parseInt(e.getText().toString());if(n>0&&n<=720)pushSchedule(id,at,n);}catch(Exception ignored){}}).setNegativeButton("Cancel",null).show();}else pushSchedule(id,at,m[w]);}).setNegativeButton("Cancel",null).show();}
    void pushSchedule(long id,long occurrence,int minutes){long date=startOfDay(occurrence),delta=minutes*60000L;for(JSONObject o:tasks){if(isDoneForDate(o,date))continue;long at=occurrenceOnDate(o,date);if(at>=occurrence&&at>0)try{JSONObject ov=o.optJSONObject("overrides");if(ov==null)ov=new JSONObject();ov.put(dateKey(date),at+delta);o.put("overrides",ov);}catch(Exception ignored){}}save();for(JSONObject o:tasks)schedule(o);render();Toast.makeText(this,"Today's remaining tasks moved by "+minutes+" minutes",Toast.LENGTH_LONG).show();}
    void save(){JSONArray a=new JSONArray();for(JSONObject o:tasks)a.put(o);prefs.edit().putString("tasks",a.toString()).apply();}
    void load(){try{JSONArray a=new JSONArray(prefs.getString("tasks","[]"));for(int i=0;i<a.length();i++)tasks.add(a.getJSONObject(i));}catch(Exception ignored){}}
    @Override public void onBackPressed(){showHome();}
}
