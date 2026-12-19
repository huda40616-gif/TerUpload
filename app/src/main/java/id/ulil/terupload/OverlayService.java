package id.ulil.terupload;

import android.app.Service;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Panel salin melayang.
 *
 * Tugasnya sempit dengan sengaja: memegang teks yang sudah disiapkan
 * pengguna dan menyalinnya ke papan klip saat tombolnya ditekan. Panel ini
 * tidak membaca layar aplikasi lain, tidak mengetik, tidak menekan apa pun,
 * dan tidak tahu aplikasi apa yang sedang terbuka di bawahnya. Yang menempel
 * dan menekan unggah tetap pengguna.
 */
public class OverlayService extends Service {
    private WindowManager wm;
    private View panel;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        remove();
        String title = str(intent, "title"), caption = str(intent, "caption");
        String tags = str(intent, "tags"), note = str(intent, "note"), label = str(intent, "label");
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        // Kartu kaca keluarga Ter, sedikit lebih pekat karena melayang di
        // atas aplikasi lain dan teksnya harus tetap terbaca.
        root.setBackground(DesainTer.bentuk(this, 0xF216241D, DesainTer.TEPI, 24));
        root.setPadding(dp(18), dp(12), dp(18), dp(18));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView h = new TextView(this);
        h.setText("TerUpload • " + label + "   (geser di sini)");
        h.setTextColor(DesainTer.TEKS);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextSize(17);
        head.addView(h, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button close = new Button(this);
        close.setText("×");
        close.setTextSize(22);
        close.setTextColor(DesainTer.TEKS2);
        close.setMinHeight(dp(56));
        close.setMinWidth(dp(56));
        close.setBackground(DesainTer.bentuk(this, DesainTer.CEKUNG, DesainTer.TEPI, 999));
        close.setOnClickListener(v -> stopSelf());
        head.addView(close);
        root.addView(head);

        if (!note.isEmpty()) {
            TextView n = new TextView(this);
            n.setText(note);
            n.setTextColor(DesainTer.TEKS2);
            n.setTextSize(15);
            n.setLineSpacing(dp(3), 1.08f);
            root.addView(n);
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (!title.isEmpty()) row.addView(copyButton("1. Judul", title));
        row.addView(copyButton(title.isEmpty() ? "Semua teks" : "2. Deskripsi", caption));
        if (!tags.isEmpty()) row.addView(copyButton("Hashtag", tags));
        root.addView(row);

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                dp(400), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = dp(16);
        lp.y = dp(120);

        head.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = lp.x; startY = lp.y;
                        touchX = e.getRawX(); touchY = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = startX + (int) (e.getRawX() - touchX);
                        lp.y = startY + (int) (e.getRawY() - touchY);
                        try { wm.updateViewLayout(root, lp); } catch (Exception ignored) {}
                        return true;
                    default:
                        return false;
                }
            }
        });

        try {
            wm.addView(root, lp);
            panel = root;
        } catch (Exception e) {
            Toast.makeText(this, "Panel melayang tidak bisa tampil: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private Button copyButton(String label, String text) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(DesainTer.gradasi(this, 16));
        b.setTextColor(DesainTer.LATAR);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(58), 1);
        lp.setMargins(dp(3), dp(8), dp(3), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("TerUpload", text));
            Toast.makeText(this, label + " tersalin. Tempel sekarang.", Toast.LENGTH_SHORT).show();
        });
        return b;
    }

    private String str(Intent i, String k) {
        String s = i == null ? null : i.getStringExtra(k);
        return s == null ? "" : s;
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private void remove() {
        if (wm != null && panel != null) {
            try { wm.removeView(panel); } catch (Exception ignored) {}
        }
        panel = null;
    }

    @Override public void onDestroy() {
        remove();
        super.onDestroy();
    }
}
