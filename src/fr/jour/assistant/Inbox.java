package fr.jour.assistant;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.*;
import android.content.*;
import org.json.*;
import java.util.*;
public class Inbox extends NotificationListenerService{
 static final Map<String,String> sources=new HashMap<>();
 static{sources.put("com.google.android.gm","Gmail");sources.put("com.microsoft.office.outlook","Outlook");sources.put("com.yahoo.mobile.client.android.mail","Yahoo");sources.put("com.whatsapp","WhatsApp");sources.put("com.google.android.apps.messaging","Messages");sources.put("com.samsung.android.messaging","Messages");}
 public void onNotificationPosted(StatusBarNotification s){String from=sources.get(s.getPackageName());Notification n=s.getNotification();
 if(from==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
 Bundle b=n.extras;String title=String.valueOf(b.getCharSequence(Notification.EXTRA_TITLE,"")),body=String.valueOf(b.getCharSequence(Notification.EXTRA_TEXT,""));
 if((title+body).trim().isEmpty()||(title+" "+body).matches("(?is).*(verification code|code de v.rification|one.time password|code de s.curit.).*"))return;
 String account=String.valueOf(b.getCharSequence(Notification.EXTRA_SUB_TEXT,""));
 try{String key=UUID.nameUUIDFromBytes((s.getKey()+"|"+title+"|"+body).getBytes("UTF-8")).toString();
 JSONObject j=new JSONObject().put("key",key).put("title",title).put("body",body).put("source",from).put("account",account).put("time",s.getPostTime());
 getSharedPreferences("incoming",0).edit().putString(key,j.toString()).apply();}catch(Exception ignored){}}
}
