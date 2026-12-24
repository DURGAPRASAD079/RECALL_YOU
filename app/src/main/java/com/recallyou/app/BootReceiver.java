package com.recallyou.app;
import android.content.*;
import org.json.*;
public class BootReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()))return;
  try{
   JSONArray a=new JSONArray(c.getSharedPreferences("recallyou_store",0).getString("tasks","[]"));
   for(int n=0;n<a.length();n++)MainActivity.scheduleTask(c,a.getJSONObject(n));
  }catch(Exception ignored){}
 }
}
