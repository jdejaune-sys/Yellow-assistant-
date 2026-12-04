package fr.jour.assistant;
import android.app.*;
import android.content.*;
import org.json.*;
public class Reminder extends BroadcastReceiver {
 static void set(Context c,int id,long when,String title){
   SharedPreferences p=c.getSharedPreferences("alerts",0);
   AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
   Intent i=new Intent(c,Reminder.class).putExtra("id",id);
   PendingIntent pi=PendingIntent.getBroadcast(c,id,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   a.cancel(pi);
   if(when<=0){p.edit().remove(""+id).apply();return;}
   p.edit().putString(""+id,new JSONArray().put(when).put(title).toString()).apply();
   a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(System.currentTimeMillis()+1000,when),pi);
 }
 public void onReceive(Context c,Intent i){
   SharedPreferences p=c.getSharedPreferences("alerts",0);
   try{
    if(Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())){
      for(String k:p.getAll().keySet()){JSONArray v=new JSONArray(p.getString(k,"[]"));set(c,Integer.parseInt(k),v.getLong(0),v.getString(1));}return;}
    int id=i.getIntExtra("id",0);String raw=p.getString(""+id,null);if(raw==null)return;
    NotificationManager n=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    n.createNotificationChannel(new NotificationChannel("tasks","Rappels",NotificationManager.IMPORTANCE_DEFAULT));
    PendingIntent open=PendingIntent.getActivity(c,id,new Intent(c,Main.class).putExtra("task",id),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    n.notify(id,new Notification.Builder(c,"tasks").setContentTitle("Jour · Rappel").setContentText(new JSONArray(raw).getString(1)).setSmallIcon(android.R.drawable.ic_popup_reminder).setContentIntent(open).setAutoCancel(true).build());p.edit().remove(""+id).apply();
   }catch(Exception ignored){}
 }
}
