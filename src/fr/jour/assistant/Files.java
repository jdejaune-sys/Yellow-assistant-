package fr.jour.assistant;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Ouvre en lecture seule, dans une autre application, un document importé. */
public class Files extends ContentProvider {

    @Override
    public boolean onCreate() {
        return true;
    }

    File file(Uri uri) {
        String id = uri.getLastPathSegment();
        if (id == null || !id.matches("[a-f0-9-]{36}")) throw new IllegalArgumentException();
        return new File(getContext().getFilesDir(), id);
    }

    @Override
    public String getType(Uri uri) {
        return getContext()
                .getSharedPreferences("docTypes", 0)
                .getString(file(uri).getName(), "application/octet-stream");
    }

    @Override
    public Cursor query(Uri uri, String[] columns, String selection, String[] args, String sort) {
        if (columns == null)
            columns = new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(columns);
        MatrixCursor.RowBuilder row = cursor.newRow();
        File file = file(uri);
        String name =
                getContext().getSharedPreferences("docNames", 0).getString(file.getName(), "Document");
        for (String column : columns)
            row.add(OpenableColumns.SIZE.equals(column) ? (Object) file.length() : name);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new SecurityException();
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
