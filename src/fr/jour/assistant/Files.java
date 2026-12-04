package fr.jour.assistant;
import android.content.*;import android.database.*;import android.net.Uri;import android.os.ParcelFileDescriptor;import android.provider.OpenableColumns;import java.io.*;
public class Files extends ContentProvider{
 public boolean onCreate(){return true;}
 File file(Uri u){String id=u.getLastPathSegment();if(id==null||!id.matches("[a-f0-9-]{36}"))throw new IllegalArgumentException();return new File(getContext().getFilesDir(),id);}
 public String getType(Uri u){return getContext().getSharedPreferences("docTypes",0).getString(file(u).getName(),"application/octet-stream");}
 public Cursor query(Uri u,String[] p,String s,String[] a,String sort){if(p==null)p=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};MatrixCursor c=new MatrixCursor(p);MatrixCursor.RowBuilder r=c.newRow();for(String col:p)r.add(col.equals(OpenableColumns.SIZE)?file(u).length():getContext().getSharedPreferences("docNames",0).getString(file(u).getName(),"Document"));return c;}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new SecurityException();return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);}
 public Uri insert(Uri u,ContentValues c){throw new UnsupportedOperationException();}public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}public int update(Uri u,ContentValues c,String s,String[] a){throw new UnsupportedOperationException();}
}
