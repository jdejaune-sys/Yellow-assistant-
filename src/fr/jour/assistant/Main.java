package fr.jour.assistant;
import android.Manifest;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.json.*;
public class Main extends Activity {
 WebView w; ValueCallback<Uri[]> chooser; boolean ready;
 void js(String s){runOnUiThread(()->w.evaluateJavascript(s,null));}
 public void onCreate(Bundle b){super.onCreate(b);if(b!=null)docSpace=b.getString("space","Perso");
   getWindow().setStatusBarColor(Color.rgb(250,248,241));getWindow().setNavigationBarColor(Color.WHITE);
   getWindow().getDecorView().setSystemUiVisibility(8192|16);
   w=new WebView(this);setContentView(w);w.getSettings().setJavaScriptEnabled(true);w.getSettings().setDomStorageEnabled(true);
   w.getSettings().setAllowFileAccess(false);w.getSettings().setAllowContentAccess(false);
   w.setWebViewClient(new WebViewClient(){
     public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
     public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
       String path=r.getUrl().getPath();try{if("https://jour.invalid".equals(r.getUrl().getScheme()+"://"+r.getUrl().getAuthority()) && Arrays.asList("/index.html","/app.js","/style.css").contains(path))
         return new WebResourceResponse(path.endsWith("html")?"text/html":path.endsWith("js")?"application/javascript":"text/css","utf-8",getAssets().open(path.substring(1)));
       }catch(IOException ignored){}
       return new WebResourceResponse("text/plain","utf-8",new ByteArrayInputStream(new byte[0]));}
     public void onPageFinished(WebView v,String url){ready=true;deliver();}
   });
   w.setWebChromeClient(new WebChromeClient(){public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){
     if(chooser!=null)chooser.onReceiveValue(null);chooser=cb;
     Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
     String[] types=params.getAcceptTypes();i.setType(types.length>0&&!types[0].isEmpty()?types[0]:"*/*");
     try{startActivityForResult(i,11);}catch(Exception e){chooser.onReceiveValue(null);chooser=null;}return true;}});
   w.addJavascriptInterface(new Bridge(),"Device");w.loadUrl("https://jour.invalid/index.html");
 }
 protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(ready)deliver();}
 void deliver(){Intent i=getIntent();if(i==null)return;
   if(Intent.ACTION_SEND.equals(i.getAction())){String t=i.getStringExtra(Intent.EXTRA_TEXT);if(t!=null)js("receive("+JSONObject.quote(t)+","+JSONObject.quote(i.getStringExtra(Intent.EXTRA_SUBJECT)==null?"":i.getStringExtra(Intent.EXTRA_SUBJECT))+")");}
   else if(i.hasExtra("task"))js("openTask("+i.getIntExtra("task",0)+")");setIntent(new Intent());}
 String docSpace="Perso";
 protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("space",docSpace);}
 void importDoc(Uri u){String space=docSpace;new Thread(()->{
 String id=UUID.randomUUID().toString();File f=new File(getFilesDir(),id);
 try{String name="Document";try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}
 try(InputStream in=getContentResolver().openInputStream(u);OutputStream out=new FileOutputStream(f)){byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}
 getSharedPreferences("docTypes",0).edit().putString(id,getContentResolver().getType(u)).apply();getSharedPreferences("docNames",0).edit().putString(id,name).apply();
 js("documentAdded("+JSONObject.quote(id)+","+JSONObject.quote(name)+","+JSONObject.quote(space)+")");}catch(Exception e){f.delete();js("toast('Import impossible')");}}).start();}
 protected void onActivityResult(int req,int code,Intent i){super.onActivityResult(req,code,i);if(req==12&&code==RESULT_OK&&i!=null&&i.getData()!=null)importDoc(i.getData());if(req==11&&chooser!=null){chooser.onReceiveValue(code==RESULT_OK&&i!=null&&i.getData()!=null?new Uri[]{i.getData()}:null);chooser=null;}}
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);js("render()");}
 public void onBackPressed(){w.evaluateJavascript("back()",r->{if("false".equals(r))super.onBackPressed();});}
 protected void onResume(){super.onResume();if(ready)js("syncInbox()");}
 public class Bridge{
 @JavascriptInterface public boolean notificationAction(String key,boolean trash){return Inbox.act(key,trash);}

 @JavascriptInterface public void pickDoc(String space){docSpace=space;runOnUiThread(()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),12));}
 @JavascriptInterface public void openDoc(String id){if(!id.matches("[a-f0-9-]{36}"))return;runOnUiThread(()->{try{Uri u=Uri.parse("content://fr.jour.assistant.files/"+id);startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u,getContentResolver().getType(u)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(Exception e){Toast.makeText(Main.this,"Aucun lecteur disponible",0).show();}});}
 @JavascriptInterface public void model(String address,String model,String request,String token){new Thread(()->{
 java.net.HttpURLConnection conn=null;try{java.net.URL url=new java.net.URL(address);if(!"https".equals(url.getProtocol())||url.getUserInfo()!=null)throw new IOException();
 conn=(java.net.HttpURLConnection)url.openConnection();conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(10000);conn.setReadTimeout(60000);conn.setRequestMethod("POST");conn.setDoOutput(true);conn.setRequestProperty("Content-Type","application/json");
 JSONObject payload=new JSONObject().put("model",model).put("stream",false).put("format","json").put("system","Analyse une demande en français. Renvoie un objet JSON avec action parmi task,note,buy et title, space (Pro/Perso), urgent et important (booléens), reminder (date ISO locale YYYY-MM-DDTHH:mm ou chaîne vide). Prends en compte la date locale fournie.").put("prompt",request);
 try(OutputStream o=conn.getOutputStream()){o.write(payload.toString().getBytes("UTF-8"));}
 StringBuilder data=new StringBuilder();try(BufferedReader br=new BufferedReader(new InputStreamReader(conn.getInputStream(),"UTF-8"))){String line;while((line=br.readLine())!=null&&data.length()<64000)data.append(line);}
 js("modelResult("+JSONObject.quote(token)+","+JSONObject.quote(new JSONObject(data.toString()).getString("response"))+")");
 }catch(Exception e){js("modelResult("+JSONObject.quote(token)+",null)");}finally{if(conn!=null)conn.disconnect();}}).start();}

   @JavascriptInterface public String inbox(){JSONArray a=new JSONArray();for(Object value:getSharedPreferences("incoming",0).getAll().values()){try{a.put(new JSONObject(value.toString()));}catch(Exception ignored){}}return a.toString();}
   @JavascriptInterface public void consumed(String id){getSharedPreferences("incoming",0).edit().remove(id).apply();}
   @JavascriptInterface public void vault(){runOnUiThread(()->startActivity(new Intent(Main.this,Vault.class)));}
   @JavascriptInterface public void mailAccess(){runOnUiThread(()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));}

   @JavascriptInterface public void alarm(int id,long when,String title){Reminder.set(Main.this,id,when,title);if(when>0&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=0)runOnUiThread(()->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2));}
   @JavascriptInterface public void access(String type){runOnUiThread(()->{try{if(type.equals("usage"))startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));else if(type.equals("calendar"))requestPermissions(new String[]{Manifest.permission.READ_CALENDAR},3);else if(type.equals("event"))startActivity(new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI));}catch(Exception e){Toast.makeText(Main.this,"Application indisponible",0).show();}});}
   @JavascriptInterface public String agenda(){
    if(checkSelfPermission(Manifest.permission.READ_CALENDAR)!=0)return "null";
    JSONArray out=new JSONArray();long now=System.currentTimeMillis();Uri.Builder u=CalendarContract.Instances.CONTENT_URI.buildUpon();ContentUris.appendId(u,now);ContentUris.appendId(u,now+86400000L);
    try(Cursor c=getContentResolver().query(u.build(),new String[]{"title","begin","calendar_displayName"},null,null,"begin ASC")){
    while(c!=null&&c.moveToNext()&&out.length()<20)out.put(new JSONArray().put(c.getString(0)).put(c.getLong(1)).put(c.getString(2)));}catch(Exception e){return "null";}return out.toString();}
   @JavascriptInterface public String usage(int days){
    AppOpsManager a=(AppOpsManager)getSystemService(APP_OPS_SERVICE);if(a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName())!=AppOpsManager.MODE_ALLOWED)return "null";
    Calendar cal=Calendar.getInstance();cal.set(Calendar.HOUR_OF_DAY,0);cal.set(Calendar.MINUTE,0);cal.set(Calendar.SECOND,0);cal.set(Calendar.MILLISECOND,0);cal.add(Calendar.DATE,days==7?-6:0);
    long start=cal.getTimeInMillis(),now=System.currentTimeMillis();UsageStatsManager m=(UsageStatsManager)getSystemService(USAGE_STATS_SERVICE);
    UsageEvents ev=m.queryEvents(start-86400000L,now);Map<String,Long> totals=new HashMap<>();String active=null;long since=start;
    UsageEvents.Event e=new UsageEvents.Event();while(ev!=null&&ev.hasNextEvent()){ev.getNextEvent(e);int t=e.getEventType();
    if(t==1||(t==2&&e.getPackageName().equals(active))||t==15||t==26){long at=Math.max(start,e.getTimeStamp());
    if(active!=null)totals.put(active,totals.getOrDefault(active,0L)+Math.max(0,at-since));active=t==1?e.getPackageName():null;since=at;}}
    if(active!=null)totals.put(active,totals.getOrDefault(active,0L)+now-since);
    JSONArray out=new JSONArray();for(String p:totals.keySet())if(totals.get(p)>0){String name=p;try{name=getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(p,0)).toString();}catch(Exception ignored){}out.put(new JSONArray().put(name).put(totals.get(p)));}return out.toString();}
 }
}
