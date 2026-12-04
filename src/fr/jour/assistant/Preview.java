package fr.jour.assistant;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.widget.*;
import java.io.File;
import java.io.IOException;

public class Preview extends Activity {
    private ParcelFileDescriptor descriptor;
    private PdfRenderer pdf;
    private int index;
    private Bitmap bitmap;
    private ImageView image;
    private Button previous, next;
    private TextView counter;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String id = getIntent().getStringExtra("id");
        if (id == null || !id.matches("[0-9a-fA-F-]{36}")) { finish(); return; }
        File file = new File(getFilesDir(), id);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(16, 16, 16, 16);
        setContentView(layout);
        Button close = new Button(this); close.setText("Fermer l’aperçu");
        layout.addView(close); close.setOnClickListener(v -> finish());
        TextView title = new TextView(this); title.setText(getIntent().getStringExtra("name"));
        layout.addView(title);
        image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        layout.addView(image, new LinearLayout.LayoutParams(-1, 0, 1));
        try {
            if (getIntent().getBooleanExtra("pdf", false)) {
                descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                pdf = new PdfRenderer(descriptor);
                LinearLayout bar = new LinearLayout(this); layout.addView(bar);
                previous = new Button(this); previous.setText("Précédente"); bar.addView(previous);
                counter = new TextView(this); bar.addView(counter);
                next = new Button(this); next.setText("Suivante"); bar.addView(next);
                previous.setOnClickListener(v -> show(index - 1)); next.setOnClickListener(v -> show(index + 1));
                show(state == null ? 0 : state.getInt("page"));
            } else {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(file.getPath(), o);
                o.inSampleSize = 1;
                while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 3072) o.inSampleSize *= 2;
                o.inJustDecodeBounds = false;
                bitmap = BitmapFactory.decodeFile(file.getPath(), o);
                if (bitmap == null) throw new IOException();
                image.setImageBitmap(bitmap);
            }
        } catch (Exception e) { unavailable(); }
    }

    private void show(int number) {
        if (number < 0 || number >= pdf.getPageCount()) { unavailable(); return; }
        try (PdfRenderer.Page page = pdf.openPage(number)) {
            float scale = 2000f / Math.max(page.getWidth(), page.getHeight());
            Bitmap fresh = Bitmap.createBitmap(Math.max(1, Math.round(page.getWidth()*scale)),
                    Math.max(1, Math.round(page.getHeight()*scale)), Bitmap.Config.ARGB_8888);
            fresh.eraseColor(Color.WHITE);
            page.render(fresh, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            image.setImageBitmap(fresh);
            if (bitmap != null) bitmap.recycle();
            bitmap = fresh; index = number;
            previous.setEnabled(index > 0); next.setEnabled(index + 1 < pdf.getPageCount());
            counter.setText((index + 1) + " / " + pdf.getPageCount());
        } catch (Exception e) { unavailable(); }
    }
    private void unavailable() { Toast.makeText(this, "Aperçu indisponible pour ce fichier", Toast.LENGTH_LONG).show(); finish(); }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); state.putInt("page", index); }
    @Override protected void onDestroy() {
        if (pdf != null) pdf.close();
        if (descriptor != null) try { descriptor.close(); } catch (IOException ignored) {}
        super.onDestroy();
    }
}
