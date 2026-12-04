package fr.jour.assistant;
import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.security.keystore.*;
import android.util.Base64;
import android.view.WindowManager;
import android.widget.*;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;
public class Vault extends Activity{
 JSONArray data; LinearLayout list; boolean unlocked;
 void info(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
 KeyguardManager km=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
 Intent i=km.createConfirmDeviceCredentialIntent("Coffre personnel","Confirme ton identité pour ouvrir le coffre local.");
 if(i==null){info("Configure un verrouillage sur le téléphone pour ouvrir le coffre.");finish();}else startActivityForResult(i,1);}
 SecretKey key()throws Exception{
 KeyStore k=KeyStore.getInstance("AndroidKeyStore");k.load(null);
 if(!k.containsAlias("vault1")){KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
 g.init(new KeyGenParameterSpec.Builder("vault1",3).setBlockModes("GCM").setEncryptionPaddings("NoPadding").setUserAuthenticationRequired(true).setUserAuthenticationValidityDurationSeconds(120).build());g.generateKey();}
 return (SecretKey)k.getKey("vault1",null);}
 protected void onActivityResult(int r,int c,Intent i){super.onActivityResult(r,c,i);if(r!=1||c!=RESULT_OK){finish();return;}try{
 SharedPreferences p=getSharedPreferences("vault",0);String v=p.getString("cipher",null);data=new JSONArray();
 if(v!=null){JSONArray a=new JSONArray(v);Cipher cp=Cipher.getInstance("AES/GCM/NoPadding");cp.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(a.getString(0),0)));data=new JSONArray(new String(cp.doFinal(Base64.decode(a.getString(1),0)),"UTF-8"));}else key();
 unlocked=true;draw();}catch(Exception e){info("Ouverture impossible. Vérifie le verrouillage de l’appareil.");finish();}}
 void save(JSONArray next)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());
 String raw=new JSONArray().put(Base64.encodeToString(c.getIV(),2)).put(Base64.encodeToString(c.doFinal(next.toString().getBytes("UTF-8")),2)).toString();
 if(!getSharedPreferences("vault",0).edit().putString("cipher",raw).commit())throw new Exception();data=next;}
 void draw(){ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(1);list.setPadding(32,32,32,32);scroll.addView(list);setContentView(scroll);
 TextView t=new TextView(this);t.setText("Coffre personnel");t.setTextSize(28);list.addView(t);
 TextView hint=new TextView(this);hint.setText("Coffre local lié à ce téléphone. La désinstallation efface les entrées.");list.addView(hint);
 Button add=new Button(this);add.setText("Ajouter un identifiant");list.addView(add);add.setOnClickListener(v->edit(-1));
 for(int i=0;i<data.length();i++){final int id=i;Button b=new Button(this);b.setText(data.optJSONArray(i).optString(0));list.addView(b);b.setOnClickListener(v->edit(id));}}
 void edit(int id){LinearLayout fields=new LinearLayout(this);fields.setOrientation(1);EditText[] inputs=new EditText[3];String[] hints={"Service","Identifiant","Mot de passe"};for(int n=0;n<3;n++){EditText e=new EditText(this);inputs[n]=e;e.setSingleLine();e.setHint(hints[n]);e.setSaveEnabled(false);e.setImportantForAutofill(2);if(n==2)e.setInputType(129);if(id>=0)e.setText(data.optJSONArray(id).optString(n));fields.addView(e);}
 CheckBox show=new CheckBox(this);show.setText("Afficher le mot de passe");fields.addView(show);show.setOnCheckedChangeListener((b,on)->inputs[2].setInputType(on?145:129));
 AlertDialog d=new AlertDialog.Builder(this).setView(fields).setNegativeButton("Fermer",null).setPositiveButton("Enregistrer",(x,y)->{try{JSONArray a=new JSONArray();for(EditText e:inputs)a.put(e.getText().toString());if(a.getString(0).trim().isEmpty()){info("Nom du service requis");return;}JSONArray next=new JSONArray(data.toString());next.put(id<0?next.length():id,a);save(next);draw();}catch(Exception e){info("Enregistrement impossible. Rouvre le coffre pour t’authentifier.");}}).create();
 d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();}
 protected void onStop(){super.onStop();if(unlocked){data=null;finish();}}
}
