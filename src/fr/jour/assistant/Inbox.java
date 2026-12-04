package fr.jour.assistant;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.*;
import android.content.*;
import org.json.*;
import java.util.*;
public class Inbox extends NotificationListenerService{
 static volatile Inbox connected;
 public void onListenerConnected(){super.onListenerConnected();connected=this;}
 public void onListenerDisconnected(){connected=null;super.onListenerDisconnected();}
 static String unique(StatusBarNotification s,String title,String body)throws Exception{return UUID.nameUUIDFromBytes((s.getKey()+"|"+title+"|"+body).getBytes("UTF-8")).toString();}
 static boolean act(String key,boolean trash){Inbox service=connected;if(service==null)return false;
 try{for(StatusBarNotification sb:service.getActiveNotifications()){Notification n=sb.getNotification();String t=String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TITLE,"")),b=String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TEXT,""));
 if(!sources.containsKey(sb.getPackageName())||!unique(sb,t,b).equals(key))continue;
 if(!trash&&n.contentIntent!=null){n.contentIntent.send();return true;}
 if(trash&&n.actions!=null)for(Notification.Action a:n.actions){if(a.actionIntent!=null&&a.title!=null&&a.title.toString().trim().matches("(?i)^(supprimer|delete|move to trash|mettre à la corbeille)$")){a.actionIntent.send();return true;}}
 }}catch(Exception ignored){}return false;}
 static final Map<String,String> sources=new HashMap<>();
 static{sources.put("net.metaquotes.metatrader5","MT5");sources.put("com.sec.android.app.shealth","Samsung Health");sources.put("com.google.android.gm","Gmail");sources.put("com.microsoft.office.outlook","Outlook");sources.put("com.yahoo.mobile.client.android.mail","Yahoo");sources.put("com.whatsapp","WhatsApp");sources.put("com.google.android.apps.messaging","Messages");sources.put("com.samsung.android.messaging","Messages");}
 public void onNotificationPosted(StatusBarNotification s){String from=sources.get(s.getPackageName());Notification n=s.getNotification();
 if(from==null||(n.flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
 Bundle b=n.extras;String title=String.valueOf(b.getCharSequence(Notification.EXTRA_TITLE,"")),body=String.valueOf(b.getCharSequence(Notification.EXTRA_TEXT,""));
 if((title+body).trim().isEmpty()||(title+" "+body).matches("(?is).*(verification code|code de v.rification|one.time password|code de s.curit.).*"))return;
 if(from.equals("MT5")&&!body.contains("YAB1|")&&!title.contains("YAB1|"))return;
 if(from.equals("Samsung Health")&&!(title+" "+body).matches("(?is).*(score|sleep score|energy score).*"))return;
 String account=String.valueOf(b.getCharSequence(Notification.EXTRA_SUB_TEXT,""));
 try{String key=UUID.nameUUIDFromBytes((s.getKey()+"|"+title+"|"+body).getBytes("UTF-8")).toString();
 JSONObject j=new JSONObject().put("key",key).put("title",title).put("body",body).put("source",from).put("account",account).put("time",s.getPostTime());
 getSharedPreferences("incoming",0).edit().putString(key,j.toString()).apply();}catch(Exception ignored){}}
}
