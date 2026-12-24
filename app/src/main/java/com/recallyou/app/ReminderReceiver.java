package com.recallyou.app;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReminderReceiver extends BroadcastReceiver {
 public static final String ACTION_DONE="com.recallyou.app.ACTION_DONE";
 public static final String ACTION_LATER="com.recallyou.app.ACTION_LATER";
 @Override public void onReceive(Context c,Intent i){
  long taskId=i.getLongExtra("task_id",-1L);
  long occurrence=i.getLongExtra("occurrence",System.currentTimeMillis());
  if(ACTION_DONE.equals(i.getAction()) || ACTION_LATER.equals(i.getAction())){
   updateFromAction(c,taskId,occurrence,ACTION_DONE.equals(i.getAction()));
   NotificationManager manager=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
   manager.cancel(i.getIntExtra("id",1));
   return;
  }
  String title=i.getStringExtra("title");if(title==null)title="Task reminder";
  NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
  if(Build.VERSION.SDK_INT>=26){
   NotificationChannel channel=new NotificationChannel("recallyou_reminders","RECALL YOU reminders",NotificationManager.IMPORTANCE_HIGH);
   String sound=c.getSharedPreferences("recallyou_store",0).getString("sound_uri","");
   if(!sound.isEmpty())channel.setSound(Uri.parse(sound),new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
   nm.createNotificationChannel(channel);
  }
  int notificationId=i.getIntExtra("id",1);
  Intent open=new Intent(c,MainActivity.class);open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  PendingIntent content=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,"recallyou_reminders"):new Notification.Builder(c).setPriority(Notification.PRIORITY_HIGH);
  b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("RECALL YOU").setContentText("It's time for: "+title).setContentIntent(content).setAutoCancel(true);
  Intent push=new Intent(c,MainActivity.class);push.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  push.putExtra("push_time",true);push.putExtra("task_id",taskId);push.putExtra("occurrence",occurrence);
  PendingIntent pushPi=PendingIntent.getActivity(c,(int)(taskId%Integer.MAX_VALUE)+100000,push,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Intent focus=new Intent(c,MainActivity.class);focus.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  focus.putExtra("focus_task",true);focus.putExtra("task_id",taskId);
  PendingIntent focusPi=PendingIntent.getActivity(c,(int)(taskId%Integer.MAX_VALUE)+400000,focus,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  b.addAction(new Notification.Action.Builder(null,"Start Focus",focusPi).build());
  b.addAction(new Notification.Action.Builder(null,"Push Time",pushPi).build());
  b.addAction(new Notification.Action.Builder(null,"Done",actionPi(c,ACTION_DONE,taskId,occurrence,notificationId,200000)).build());
  b.addAction(new Notification.Action.Builder(null,"Remind in 10 min",actionPi(c,ACTION_LATER,taskId,occurrence,notificationId,300000)).build());
  nm.notify(notificationId,b.build());
  try{
   JSONArray saved=new JSONArray(c.getSharedPreferences("recallyou_store",0).getString("tasks","[]"));
   for(int n=0;n<saved.length();n++){JSONObject task=saved.getJSONObject(n);if(task.optLong("id")==taskId){MainActivity.scheduleTask(c,task,occurrence+1000L);break;}}
  }catch(Exception ignored){}
 }
 private PendingIntent actionPi(Context c,String action,long taskId,long occurrence,int notificationId,int salt){
  Intent a=new Intent(c,ReminderReceiver.class);a.setAction(action);a.putExtra("task_id",taskId);a.putExtra("occurrence",occurrence);a.putExtra("id",notificationId);
  return PendingIntent.getBroadcast(c,(int)(taskId%Integer.MAX_VALUE)+salt,a,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }
 private void updateFromAction(Context c,long taskId,long occurrence,boolean done){
  try{
   android.content.SharedPreferences prefs=c.getSharedPreferences("recallyou_store",0);
   JSONArray saved=new JSONArray(prefs.getString("tasks","[]"));
   for(int n=0;n<saved.length();n++){
    JSONObject o=saved.getJSONObject(n);if(o.optLong("id")!=taskId)continue;
    if(done){
     JSONArray days=o.optJSONArray("days");
     if(days!=null&&days.length()>0){JSONObject completed=o.optJSONObject("completedDates");if(completed==null)completed=new JSONObject();completed.put(MainActivity.dateKey(occurrence),true);o.put("completedDates",completed);}
     else o.put("done",true);
    }else{
     JSONObject overrides=o.optJSONObject("overrides");if(overrides==null)overrides=new JSONObject();
     overrides.put(MainActivity.dateKey(occurrence),System.currentTimeMillis()+10*60*1000L);o.put("overrides",overrides);
    }
    prefs.edit().putString("tasks",saved.toString()).apply();
    MainActivity.scheduleTask(c,o,System.currentTimeMillis()-1000L);
    break;
   }
  }catch(Exception ignored){}
 }
}
