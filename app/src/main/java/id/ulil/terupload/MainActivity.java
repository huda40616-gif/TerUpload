package id.ulil.terupload;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;
import android.os.Handler;
import android.os.Looper;

import id.ulil.terupload.core.Metadata;
import id.ulil.terupload.core.Platform;
import id.ulil.terupload.core.Store;
import id.ulil.terupload.core.TextComposer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * TerUpload v1: menyiapkan teks unggahan lalu mengantar video ke aplikasi
 * resmi. Tombol unggah terakhir selalu ditekan pengguna sendiri di aplikasi
 * resmi itu — di sini tidak ada login, tidak ada unggahan otomatis, dan
 * tidak ada kursor yang bergerak di aplikasi lain.
 */
public class MainActivity extends Activity {
    private static final int PICK_VIDEO = 1, PICK_METADATA = 2, PICK_SUBTITLE = 3;
    private static final int HIJAU = 0xFF0F5C4D, KUNING = 0xFFF2C14E, TEKS = 0xFF1C1B18;
    private static final int LEMBUT = 0xFF5B564C, KARTU = 0xFFFFFFFF, GARIS = 0xFFE3DCD0;

    private Store store = new Store();
    private String screen = "siapkan";

    // keadaan persiapan yang sedang dikerjakan
    private Uri videoUri;
    private String videoName = "";
    private Metadata metadata;
    private String metadataName = "";
    private String subtitleKeywords = "";
    private Platform platform = Platform.YOUTUBE;
    private String slotId = "";
    private TextComposer.Draft draft;
    private String manualTopic = "", manualKeywords = "", manualNotes = "", manualAngle = "", manualSource = "";
    private boolean manualMode = false;
    private String lastStatus = "";
    private boolean lastStatusOk = true;

    // isian yang sedang tampil, supaya suntingan tidak hilang saat pindah layar
    private EditText etTitle, etBody, etTags, etTopic, etKeywords, etNotes, etAngle, etSource;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        load();
        handleIncoming(getIntent());
        render();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        if (handleIncoming(i)) { screen = "siapkan"; render(); }
    }

    /** Video yang dibagikan dari TermuxTube/TerClipper/pengelola berkas. */
    private boolean handleIncoming(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return false;
        Uri u = android.os.Build.VERSION.SDK_INT >= 33
                ? i.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class)
                : i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null) return false;
        videoUri = u;
        videoName = displayName(u);
        toast("Video diterima: " + videoName);
        return true;
    }

    // ------------------------------------------------------------------ //
    // Kerangka layar
    // ------------------------------------------------------------------ //

    private void render() {
        syncEdits();
        etTitle = etBody = etTags = etTopic = etKeywords = etNotes = etAngle = etSource = null;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFAF7F2);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(HIJAU);
        header.setPadding(dp(18), dp(16), dp(18), dp(12));
        TextView t = text("TerUpload", 24, Color.WHITE, true);
        header.addView(t);
        header.addView(text("Siapkan teksnya di sini, unggahnya tetap kamu yang menekan di aplikasi resmi.",
                13, 0xFFCFE6DE, false));
        root.addView(header);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(8), dp(8), dp(8), 0);
        String[][] defs = {{"siapkan", "Siapkan"}, {"akun", "Akun"}, {"riset", "Riset"}, {"riwayat", "Riwayat"}};
        for (String[] d : defs) {
            Button btn = new Button(this);
            btn.setText(d[1]);
            btn.setAllCaps(false);
            boolean aktif = screen.equals(d[0]);
            btn.setBackgroundColor(aktif ? HIJAU : Color.TRANSPARENT);
            btn.setTextColor(aktif ? Color.WHITE : HIJAU);
            btn.setOnClickListener(v -> { screen = d[0]; render(); });
            tabs.addView(btn, new LinearLayout.LayoutParams(0, dp(46), 1));
        }
        root.addView(tabs);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(12), dp(16), dp(40));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        switch (screen) {
            case "akun": screenAkun(body); break;
            case "riset": screenRiset(body); break;
            case "riwayat": screenRiwayat(body); break;
            default: screenSiapkan(body);
        }
        setContentView(root);
    }

    // ------------------------------------------------------------------ //
    // Siapkan
    // ------------------------------------------------------------------ //

    private void screenSiapkan(LinearLayout body) {
        if (!lastStatus.isEmpty()) {
            TextView st = text((lastStatusOk ? "✓ " : "✗ ") + lastStatus, 15,
                    lastStatusOk ? HIJAU : 0xFF9A2B00, true);
            st.setBackgroundColor(lastStatusOk ? 0xFFE2EFE9 : 0xFFF7E4DC);
            st.setPadding(dp(14), dp(10), dp(14), dp(10));
            body.addView(st);
        }
        LinearLayout c1 = card(body, "1. Videonya");
        c1.addView(text(videoUri == null
                ? "Belum ada video dipilih. Video juga bisa dibagikan ke TerUpload dari TermuxTube, TerClipper, atau pengelola berkas."
                : videoName, 16, TEKS, videoUri != null));
        c1.addView(button("Pilih video", v -> pick(new String[]{"video/*"}, PICK_VIDEO), true));

        LinearLayout c2 = card(body, "2. Bahan teksnya");
        c2.addView(text("Otomatis: pakai metadata.json hasil TermuxTube atau TerClipper — teksnya sudah dibuat AI di sana, jadi TerUpload tidak perlu API key sama sekali.",
                14, LEMBUT, false));
        if (metadata != null) {
            c2.addView(text(metadataName, 16, TEKS, true));
            String s = metadata.summaryLine();
            if (!s.isEmpty()) c2.addView(text(s, 14, LEMBUT, false));
            if (!metadata.warning.isEmpty()) c2.addView(text(metadata.warning, 14, 0xFF9A5B00, false));
        }
        c2.addView(button("Impor metadata.json", v -> pick(new String[]{"application/json", "text/*", "*/*"}, PICK_METADATA), true));
        c2.addView(button("Baca subtitle untuk kata kunci", v -> pick(new String[]{"*/*"}, PICK_SUBTITLE), false));
        if (!subtitleKeywords.isEmpty())
            c2.addView(text("Kata yang sering muncul di dialog: " + subtitleKeywords, 14, LEMBUT, false));
        c2.addView(button(manualMode ? "Sembunyikan bahan manual" : "Atau isi manual sendiri",
                v -> { manualMode = !manualMode; render(); }, false));
        if (manualMode) {
            c2.addView(text("Jalur manual disusun lokal dari bahanmu, bukan AI. Hasilnya titik awal — edit sesukamu.",
                    14, LEMBUT, false));
            etTopic = field(c2, "Topik (satu kalimat)", manualTopic, 2);
            etKeywords = field(c2, "Kata kunci, pisahkan koma", manualKeywords, 2);
            etAngle = field(c2, "Sudut yang kamu mau (boleh kosong)", manualAngle, 2);
            etNotes = field(c2, "Catatanmu", manualNotes, 4);
            etSource = field(c2, "URL video asli untuk kredit sumber", manualSource, 1);
        }

        LinearLayout c3 = card(body, "3. Tujuan");
        List<String> labels = new ArrayList<>();
        for (Platform p : Platform.values())
            labels.add(p.label + (installedPackage(p) == null ? "  (aplikasi belum terpasang)" : ""));
        Spinner sp = spinner(c3, labels, platform.ordinal());
        sp.setOnItemSelectedListener(new SimpleSelect(pos -> {
            if (Platform.values()[pos] != platform) {
                platform = Platform.values()[pos];
                slotId = "";
                render();
            }
        }));
        List<Store.AccountSlot> slots = store.slotsFor(platform);
        if (slots.isEmpty()) {
            c3.addView(text("Belum ada slot akun " + platform.label + ". Boleh lanjut tanpa slot, atau buat dulu di tab Akun (sampai 5 per platform).",
                    14, LEMBUT, false));
        } else {
            List<String> sl = new ArrayList<>();
            sl.add("Tanpa slot tertentu");
            int sel = 0;
            for (int i = 0; i < slots.size(); i++) {
                sl.add(slots.get(i).display());
                if (slots.get(i).id.equals(slotId)) sel = i + 1;
            }
            Spinner ss = spinner(c3, sl, sel);
            ss.setOnItemSelectedListener(new SimpleSelect(pos ->
                    slotId = pos == 0 ? "" : slots.get(pos - 1).id));
        }
        c3.addView(button("Buat teks untuk " + platform.label, v -> buildDraft(), true));

        if (draft != null) screenDraft(body);
    }

    private void buildDraft() {
        syncEdits();
        final Store.AccountSlot slot = currentSlot();
        final boolean manual = manualMode && !manualTopic.trim().isEmpty();
        if (!manual && metadata == null) {
            toast(manualMode ? "Isi topiknya dulu, satu kalimat saja cukup."
                    : "Impor metadata.json dulu, atau buka bahan manual.");
            return;
        }
        final Metadata md = metadata;
        final Platform target = platform;
        final String topic = manualTopic, kw = manualKeywords, nt = manualNotes,
                ang = manualAngle, src = manualSource;
        runWithLoading("Menyusun judul, deskripsi, dan hashtag untuk " + target.label,
                progress -> manual
                        ? TextComposer.fromManual(topic, kw, nt, ang, src, target, slot)
                        : TextComposer.fromMetadata(md, target, slot),
                result -> {
                    draft = (TextComposer.Draft) result;
                    lastStatusOk = true;
                    lastStatus = "Teks untuk " + target.label + " sudah jadi. Periksa dan edit di langkah 4.";
                    render();
                },
                error -> { lastStatusOk = false; lastStatus = error; render(); });
    }
    private void screenDraft(LinearLayout body) {
        LinearLayout c = card(body, "4. Teks untuk " + draft.platform.label + " — semua bisa diedit");
        if (draft.titleCandidates.size() > 1) {
            c.addView(text("Calon judul, ketuk untuk memakai:", 14, LEMBUT, false));
            for (String t : draft.titleCandidates) {
                Button b = button(t, v -> {
                    syncEdits();
                    draft.title = draft.platform.hasSeparateTitle
                            ? TextComposer.truncateWords(t, draft.platform.titleLimit) : t;
                    if (!draft.platform.hasSeparateTitle) replaceFirstLine(t);
                    render();
                }, false);
                b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                c.addView(b);
            }
        }
        if (draft.platform.hasSeparateTitle)
            etTitle = field(c, "Judul (batas aman " + draft.platform.titleLimit + " karakter)", draft.title, 2);
        etBody = field(c, draft.platform.hasSeparateTitle ? "Deskripsi (kredit sumber sudah ikut)"
                : "Keterangan (kredit sumber sudah ikut)", draft.body, 8);
        etTags = field(c, "Hashtag (maksimal " + draft.platform.hashtagMax + ")", draft.hashtagLine(), 2);
        c.addView(text("Panjang keterangan " + draft.captionLength() + " dari "
                + draft.platform.captionLimit + " karakter"
                + (draft.withinLimit() ? "." : " — masih kepanjangan, pendekkan sebelum mengunggah."),
                14, draft.withinLimit() ? LEMBUT : 0xFF9A2B00, !draft.withinLimit()));

        LinearLayout c2 = card(body, "5. Salin, lalu antar videonya");
        c2.addView(text(draft.platform.stepNote, 14, LEMBUT, false));
        c2.addView(text("Banyak aplikasi mengabaikan teks yang dikirim bersama video, jadi tombol salin ini memang jalur utamanya, bukan cadangan.",
                14, LEMBUT, false));
        if (draft.platform.hasSeparateTitle)
            c2.addView(button("Salin judul", v -> { syncEdits(); copy("Judul", draft.title); }, false));
        c2.addView(button("Salin " + (draft.platform.hasSeparateTitle ? "deskripsi + hashtag" : "semua teks"),
                v -> { syncEdits(); copy("Teks unggahan", draft.captionText()); }, false));
        c2.addView(button("Salin hashtag saja", v -> { syncEdits(); copy("Hashtag", draft.hashtagLine()); }, false));
        if (draft.platform.hasSeparateTitle)
            c2.addView(button("Salin semuanya sekaligus", v -> { syncEdits(); copy("Semua", draft.allText()); }, false));
        c2.addView(button(Settings.canDrawOverlays(this)
                        ? "Tampilkan panel salin melayang"
                        : "Izinkan panel salin melayang (pilihan)",
                v -> overlay(), false));
        c2.addView(button("Simpan sebagai siap", v -> {
            recordHistory(Store.Status.SIAP);
            toast("Tersimpan di Riwayat sebagai siap.");
        }, false));
        String pkg = installedPackage(draft.platform);
        c2.addView(button(pkg == null
                        ? "Bagikan video (aplikasi " + draft.platform.label + " belum terpasang)"
                        : "Antar video ke " + draft.platform.label,
                v -> share(), true));
        c2.addView(text("TerUpload berhenti di sini. Yang menempel isian, memilih akun, dan menekan unggah tetap kamu, di aplikasi resminya.",
                14, LEMBUT, false));
    }

    private void replaceFirstLine(String title) {
        String b = draft.body;
        int nl = b.indexOf("\n\n");
        draft.body = nl < 0 ? title : title + b.substring(nl);
    }

    private void share() {
        syncEdits();
        if (videoUri == null) { toast("Pilih videonya dulu di langkah 1."); return; }
        final Uri uri = videoUri;
        runWithLoading("Memeriksa berkas video sebelum diantar",
                progress -> {
                    try (android.os.ParcelFileDescriptor fd =
                                 getContentResolver().openFileDescriptor(uri, "r")) {
                        if (fd == null) throw new IllegalArgumentException(
                                "Berkas videonya tidak bisa dibuka lagi. Pilih ulang di langkah 1.");
                        long size = fd.getStatSize();
                        if (size == 0) throw new IllegalArgumentException(
                                "Berkas videonya kosong (0 byte). Pilih berkas lain.");
                        return size;
                    } catch (java.io.IOException e) {
                        throw new IllegalArgumentException(
                                "Berkas videonya tidak bisa dibuka lagi (" + e.getMessage()
                                        + "). Pilih ulang di langkah 1.");
                    }
                },
                result -> launchShare(),
                error -> { lastStatusOk = false; lastStatus = error; render(); });
    }

    private void launchShare() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("video/*");
        i.putExtra(Intent.EXTRA_STREAM, videoUri);
        i.putExtra(Intent.EXTRA_TEXT, draft.captionText());
        if (!draft.title.isEmpty()) i.putExtra(Intent.EXTRA_SUBJECT, draft.title);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        String pkg = installedPackage(draft.platform);
        try {
            if (pkg != null) {
                i.setPackage(pkg);
                startActivity(i);
            } else {
                startActivity(Intent.createChooser(i, "Bagikan video ke…"));
            }
            recordHistory(Store.Status.DIBUKA);
            lastStatusOk = true;
            lastStatus = "Video sudah diantar ke " + draft.platform.label
                    + ". Tempel isianmu di sana, lalu tandai hasilnya di Riwayat.";
        } catch (Exception e) {
            lastStatusOk = false;
            lastStatus = "Aplikasi tujuan menolak kirimannya: " + e.getMessage()
                    + ". Coba tombol bagikan dari pengelola berkas; teksnya tetap bisa disalin dari sini.";
            render();
        }
    }
    private void overlay() {
        syncEdits();
        if (!Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Panel salin melayang")
                    .setMessage("Panel kecil berisi tombol salin judul, teks, dan hashtag, yang tetap "
                            + "terlihat selagi kamu di aplikasi tujuan. Ia hanya menyalin ke papan "
                            + "klip — tidak mengetik, tidak menekan, dan tidak membaca layar aplikasi lain.\n\n"
                            + "Android akan meminta izin \"tampil di atas aplikasi lain\" untuk TerUpload.")
                    .setPositiveButton("Buka pengaturan", (d, w) -> startActivity(new Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName()))))
                    .setNegativeButton("Nanti saja", null)
                    .show();
            return;
        }
        Intent i = new Intent(this, OverlayService.class);
        i.putExtra("title", draft.platform.hasSeparateTitle ? draft.title : "");
        i.putExtra("caption", draft.captionText());
        i.putExtra("tags", draft.hashtagLine());
        i.putExtra("note", draft.platform.stepNote);
        i.putExtra("label", draft.platform.label);
        startService(i);
        toast("Panel salin tampil. Geser kepalanya kalau menghalangi, tutup dengan tombol ×.");
    }

    private void recordHistory(Store.Status status) {
        syncEdits();
        if (draft == null) return;
        Store.AccountSlot slot = currentSlot();
        store.addHistory(videoName.isEmpty() ? "(video belum dipilih)" : videoName,
                videoUri == null ? "" : videoUri.toString(), draft.platform,
                slot == null ? "" : slot.display(),
                draft.title, draft.sourceUrl, status);
        save();
    }

    private Store.AccountSlot currentSlot() {
        for (Store.AccountSlot s : store.slots) if (s.id.equals(slotId)) return s;
        return null;
    }

    // ------------------------------------------------------------------ //
    // Akun
    // ------------------------------------------------------------------ //

    private void screenAkun(LinearLayout body) {
        body.addView(text("Slot akun hanya label supaya kamu tidak tertukar akun, lengkap dengan penutup "
                + "deskripsi dan hashtag bawaannya. Tidak ada kata sandi, token, atau cookie di sini — "
                + "TerUpload memang tidak pernah masuk ke akun mana pun.", 14, LEMBUT, false));
        for (Platform p : Platform.values()) {
            List<Store.AccountSlot> slots = store.slotsFor(p);
            LinearLayout c = card(body, p.label + "  (" + slots.size() + "/"
                    + Store.MAX_SLOTS_PER_PLATFORM + ")");
            for (Store.AccountSlot s : slots) {
                c.addView(text(s.display(), 16, TEKS, true));
                if (!s.footer.isEmpty()) c.addView(text("Penutup: " + s.footer, 14, LEMBUT, false));
                if (!s.defaultHashtags.isEmpty())
                    c.addView(text(String.join(" ", s.defaultHashtags), 14, LEMBUT, false));
                if (!s.notes.isEmpty()) c.addView(text(s.notes, 14, LEMBUT, false));
                c.addView(button("Hapus slot " + s.label, v -> confirm(
                        "Hapus slot \"" + s.label + "\"? Riwayat lama tetap ada.",
                        () -> { store.slots.remove(s); save(); render(); }), false));
            }
            if (slots.size() < Store.MAX_SLOTS_PER_PLATFORM) {
                EditText label = field(c, "Nama slot baru, misalnya Kanal utama", "", 1);
                EditText handle = field(c, "Nama akun untuk diingat (boleh kosong)", "", 1);
                EditText footer = field(c, "Penutup deskripsi akun ini (boleh kosong)", "", 2);
                EditText tags = field(c, "Hashtag bawaan (boleh kosong)", "", 1);
                c.addView(button("Tambah slot " + p.label, v -> {
                    try {
                        store.addSlot(p, label.getText().toString(), handle.getText().toString(),
                                footer.getText().toString(), tags.getText().toString(), "");
                        save(); render();
                    } catch (IllegalArgumentException e) { toast(e.getMessage()); }
                }, true));
            } else {
                c.addView(text("Sudah lima slot, itu batasnya.", 14, LEMBUT, false));
            }
        }
    }

    // ------------------------------------------------------------------ //
    // Riset
    // ------------------------------------------------------------------ //

    private void screenRiset(LinearLayout body) {
        LinearLayout c = card(body, "Cari bahan di tempat resminya");
        c.addView(text("Tombol ini membuka halaman pencarian resmi platformnya di browser atau aplikasinya. "
                + "Yang membaca hasilnya tetap kamu; catat temuannya di bawah.", 14, LEMBUT, false));
        EditText q = field(c, "Kata kunci pencarian", manualKeywords, 1);
        for (Platform p : Platform.values()) {
            c.addView(button("Cari di " + p.label, v -> openUrl(p.searchUrl(q.getText().toString())), false));
        }
        c.addView(button("Cari di Google", v -> openUrl(Platform.googleSearchUrl(q.getText().toString())), false));

        LinearLayout c2 = card(body, "Catatan riset");
        EditText topic = field(c2, "Topik", "", 1);
        EditText kw = field(c2, "Kata kunci", "", 2);
        EditText links = field(c2, "Tautan yang kamu kumpulkan", "", 2);
        EditText notes = field(c2, "Catatanmu", "", 4);
        c2.addView(button("Simpan catatan", v -> {
            if (topic.getText().toString().trim().isEmpty()
                    && notes.getText().toString().trim().isEmpty()) {
                toast("Isi topik atau catatannya dulu.");
                return;
            }
            Store.ResearchNote n = new Store.ResearchNote();
            n.topic = topic.getText().toString().trim();
            n.keywords = kw.getText().toString().trim();
            n.links = links.getText().toString().trim();
            n.notes = notes.getText().toString().trim();
            store.notes.add(0, n);
            save(); render();
        }, true));

        for (Store.ResearchNote n : new ArrayList<>(store.notes)) {
            LinearLayout nc = card(body, n.topic.isEmpty() ? "Catatan" : n.topic);
            nc.addView(text(when(n.ts), 13, LEMBUT, false));
            if (!n.keywords.isEmpty()) nc.addView(text("Kata kunci: " + n.keywords, 14, TEKS, false));
            if (!n.notes.isEmpty()) nc.addView(text(n.notes, 14, TEKS, false));
            if (!n.links.isEmpty()) nc.addView(text(n.links, 14, LEMBUT, false));
            nc.addView(button("Pakai sebagai bahan manual", v -> {
                manualTopic = n.topic; manualKeywords = n.keywords; manualNotes = n.notes;
                manualMode = true; screen = "siapkan"; render();
            }, false));
            nc.addView(button("Hapus catatan ini", v -> confirm("Hapus catatan riset ini?",
                    () -> { store.notes.remove(n); save(); render(); }), false));
        }
    }

    // ------------------------------------------------------------------ //
    // Riwayat
    // ------------------------------------------------------------------ //

    private void screenRiwayat(LinearLayout body) {
        body.addView(text("\"Dibuka di aplikasi tujuan\" adalah sejauh yang TerUpload tahu sendiri. "
                + "\"Sudah diunggah\" hanya muncul kalau kamu yang menandainya.", 14, LEMBUT, false));
        if (store.history.isEmpty()) {
            body.addView(text("Belum ada persiapan tersimpan.", 16, TEKS, false));
            return;
        }
        for (Store.HistoryEntry h : new ArrayList<>(store.history)) {
            Platform p = Platform.byId(h.platformId);
            LinearLayout c = card(body, p.label + (h.slotLabel.isEmpty() ? "" : " • " + h.slotLabel));
            c.addView(text(h.title.isEmpty() ? h.videoName : h.title, 16, TEKS, true));
            c.addView(text(h.videoName + "\n" + when(h.ts), 14, LEMBUT, false));
            c.addView(text("Status: " + h.status.label
                    + (h.failReason.isEmpty() ? "" : " — " + h.failReason), 15,
                    h.status == Store.Status.GAGAL ? 0xFF9A2B00 : TEKS, true));
            if (!h.sourceUrl.isEmpty()) c.addView(text("Video asli: " + h.sourceUrl, 13, LEMBUT, false));
            c.addView(button("Tandai sudah diunggah", v -> {
                store.mark(h.id, Store.Status.SUDAH, ""); save(); render();
            }, false));
            c.addView(button("Tandai gagal", v -> {
                EditText reason = new EditText(this);
                reason.setHint("Sebabnya, misalnya aplikasi menolak format");
                new AlertDialog.Builder(this).setTitle("Gagal diunggah")
                        .setView(reason)
                        .setPositiveButton("Simpan", (d, w) -> {
                            store.mark(h.id, Store.Status.GAGAL, reason.getText().toString());
                            save(); render();
                        })
                        .setNegativeButton("Batal", null).show();
            }, false));
            c.addView(button("Hapus dari riwayat", v -> confirm("Hapus entri riwayat ini?",
                    () -> { store.history.remove(h); save(); render(); }), false));
        }
    }

    // ------------------------------------------------------------------ //
    // Berkas dan intent
    // ------------------------------------------------------------------ //

    private void pick(String[] types, int code) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(types[0]);
        if (types.length > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, types);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, code);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { /* berkas sementara tetap bisa dipakai sesi ini */ }
        if (code == PICK_VIDEO) {
            videoUri = u; videoName = displayName(u);
            lastStatusOk = true; lastStatus = "Video dipilih: " + videoName;
            render();
        } else if (code == PICK_METADATA) {
            syncEdits();
            runWithLoading("Membaca metadata.json",
                    progress -> Metadata.parse(readText(u, 2_000_000, progress)),
                    hasil -> {
                        metadata = (Metadata) hasil;
                        metadataName = displayName(u);
                        draft = null;
                        lastStatusOk = true;
                        lastStatus = "Metadata terbaca: " + metadata.titles.size()
                                + " calon judul. Lanjut ke langkah 3.";
                        render();
                    },
                    error -> { lastStatusOk = false; lastStatus = error; render(); });
        } else if (code == PICK_SUBTITLE) {
            syncEdits();
            runWithLoading("Membaca subtitle dan mencari kata yang sering muncul",
                    progress -> String.join(", ", TextComposer.topKeywords(
                            TextComposer.subtitleText(readText(u, 4_000_000, progress)), 10)),
                    hasil -> {
                        subtitleKeywords = (String) hasil;
                        if (subtitleKeywords.isEmpty()) {
                            lastStatusOk = false;
                            lastStatus = "Tidak ada dialog yang terbaca dari berkas itu.";
                        } else {
                            if (manualKeywords.isEmpty()) manualKeywords = subtitleKeywords;
                            lastStatusOk = true;
                            lastStatus = "Subtitle terbaca. Kata kuncinya sudah kusiapkan di langkah 2.";
                        }
                        render();
                    },
                    error -> { lastStatusOk = false; lastStatus = error; render(); });
        }
    }
    /** Kemajuan nyata: persen hanya dikirim kalau ukuran berkasnya memang diketahui. */
    interface Progress { void bytes(long done, long total); }
    interface Work { Object run(Progress progress) throws Exception; }
    interface Done { void ok(Object result); }
    interface Failed { void fail(String message); }

    private String readText(Uri u, int max, Progress progress) throws Exception {
        long total = -1;
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.SIZE);
                if (i >= 0 && !c.isNull(i)) total = c.getLong(i);
            }
        } catch (Exception ignored) {}
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) throw new IllegalArgumentException("Berkasnya tidak bisa dibuka.");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (out.size() + n > max) throw new IllegalArgumentException(
                        "Berkasnya terlalu besar untuk metadata atau subtitle.");
                out.write(buf, 0, n);
                if (progress != null) progress.bytes(out.size(), total);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Jalankan pekerjaan di latar dengan loading yang terlihat.
     *
     * Nama tahapnya selalu disebut dalam bahasa sederhana, dan waktu yang
     * sudah berjalan terus diperbarui supaya aplikasi tidak pernah tampak
     * macet. Persen hanya muncul kalau ada data nyata (ukuran berkas yang
     * diketahui); selain itu indikatornya berputar, bukan persen karangan.
     * Isian pengguna tidak disentuh: suntingan disinkronkan sebelum mulai dan
     * layar hanya digambar ulang sesudah hasilnya jelas, selesai atau gagal.
     */
    private void runWithLoading(String stage, Work work, Done done, Failed failed) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(18), dp(22), dp(18));
        ProgressBar spin = new ProgressBar(this);
        spin.setIndeterminate(true);
        box.addView(spin);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.GONE);
        box.addView(bar);
        TextView label = text(stage + "…", 16, TEKS, true);
        box.addView(label);
        TextView detail = text("Baru mulai. Isianmu aman, tidak diubah selama ini berjalan.",
                14, LEMBUT, false);
        box.addView(detail);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(box).setCancelable(false).create();
        dialog.show();

        Handler handler = new Handler(Looper.getMainLooper());
        long started = System.currentTimeMillis();
        final String[] progressText = {""};
        Runnable tick = new Runnable() {
            @Override public void run() {
                long sec = (System.currentTimeMillis() - started) / 1000;
                detail.setText((progressText[0].isEmpty()
                        ? "Sedang menunggu proses ini selesai" : progressText[0])
                        + " • sudah " + sec + " detik. Isianmu aman.");
                handler.postDelayed(this, 500);
            }
        };
        handler.postDelayed(tick, 500);

        new Thread(() -> {
            Object result = null;
            String error = null;
            try {
                result = work.run((doneBytes, total) -> handler.post(() -> {
                    if (total > 0) {
                        int pct = (int) Math.min(100, doneBytes * 100 / total);
                        spin.setVisibility(View.GONE);
                        bar.setVisibility(View.VISIBLE);
                        bar.setProgress(pct);
                        progressText[0] = pct + "% terbaca (" + (doneBytes / 1024)
                                + " dari " + (total / 1024) + " KB)";
                    } else {
                        progressText[0] = (doneBytes / 1024) + " KB terbaca";
                    }
                }));
            } catch (Exception e) {
                error = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            final Object r = result;
            final String err = error;
            handler.post(() -> {
                handler.removeCallbacks(tick);
                try { dialog.dismiss(); } catch (Exception ignored) {}
                if (err != null) failed.fail(err); else done.ok(r);
            });
        }, "terupload-work").start();
    }
    private String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0 && c.getString(i) != null) return c.getString(i);
            }
        } catch (Exception ignored) {}
        String s = u.getLastPathSegment();
        return s == null ? "video" : s;
    }

    private String installedPackage(Platform p) {
        PackageManager pm = getPackageManager();
        for (String pkg : p.packages) {
            try { pm.getPackageInfo(pkg, 0); return pkg; }
            catch (PackageManager.NameNotFoundException ignored) {}
        }
        return null;
    }

    private void openUrl(String url) {
        if (url.endsWith("=") || url.endsWith("/s/")) { toast("Isi kata kuncinya dulu."); return; }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast("Tidak ada aplikasi yang bisa membuka " + url); }
    }

    private void copy(String label, String text) {
        if (text == null || text.isEmpty()) { toast(label + " masih kosong."); return; }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(label, text));
        toast(label + " tersalin (" + text.length() + " karakter). Tempel di aplikasi tujuan.");
    }

    // ------------------------------------------------------------------ //
    // Penyimpanan lokal
    // ------------------------------------------------------------------ //

    private File storeFile() { return new File(getFilesDir(), "terupload.json"); }

    private void load() {
        try {
            File f = storeFile();
            if (!f.exists()) return;
            try (FileInputStream in = new FileInputStream(f)) {
                store = Store.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            // Catatan rusak tidak boleh membuat aplikasi tidak bisa dibuka,
            // tetapi sebabnya tetap dikatakan, bukan disembunyikan.
            store = new Store();
            toast("Catatan lokal lama tidak terbaca (" + e.getMessage() + "). TerUpload mulai dari kosong.");
        }
    }

    private void save() {
        try {
            File tmp = new File(getFilesDir(), "terupload.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(store.toJson().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(storeFile())) throw new IllegalStateException("gagal mengganti berkas");
        } catch (Exception e) {
            toast("Catatan tidak tersimpan: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ //
    // Bantuan tampilan
    // ------------------------------------------------------------------ //

    private void syncEdits() {
        if (etTopic != null) manualTopic = etTopic.getText().toString();
        if (etKeywords != null) manualKeywords = etKeywords.getText().toString();
        if (etNotes != null) manualNotes = etNotes.getText().toString();
        if (etAngle != null) manualAngle = etAngle.getText().toString();
        if (etSource != null) manualSource = etSource.getText().toString();
        if (draft != null) {
            if (etTitle != null) draft.title = etTitle.getText().toString().trim();
            if (etBody != null) draft.body = etBody.getText().toString().trim();
            if (etTags != null) {
                List<String> tags = new ArrayList<>();
                for (String t : etTags.getText().toString().split("\\s+")) {
                    String h = TextComposer.hashtagFrom(t);
                    if (h.length() > 1 && !tags.contains(h)) tags.add(h);
                }
                draft.hashtags = tags;   // suntingan pengguna menang; batas hanya diperingatkan
            }
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setLineSpacing(dp(3), 1.05f);
        t.setPadding(0, dp(4), 0, dp(4));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextIsSelectable(true);
        return t;
    }

    private LinearLayout card(LinearLayout parent, String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundColor(KARTU);
        c.setPadding(dp(16), dp(12), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        c.setLayoutParams(lp);
        TextView h = text(title, 18, HIJAU, true);
        c.addView(h);
        View line = new View(this);
        line.setBackgroundColor(KUNING);
        c.addView(line, new LinearLayout.LayoutParams(dp(56), dp(3)));
        parent.addView(c);
        return c;
    }

    private Button button(String label, View.OnClickListener on, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setMinHeight(dp(52));
        b.setBackgroundColor(primary ? HIJAU : 0xFFEFE9DC);
        b.setTextColor(primary ? Color.WHITE : TEKS);
        b.setOnClickListener(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(5), 0, dp(5));
        b.setLayoutParams(lp);
        return b;
    }

    private EditText field(LinearLayout parent, String hint, String value, int lines) {
        TextView label = text(hint, 13, LEMBUT, true);
        parent.addView(label);
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextSize(16);
        e.setTextColor(TEKS);
        e.setMinLines(lines);
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setBackgroundColor(0xFFFAF7F2);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        e.setLayoutParams(lp);
        parent.addView(e);
        return e;
    }

    private Spinner spinner(LinearLayout parent, List<String> items, int selected) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        s.setSelection(Math.max(0, Math.min(selected, items.size() - 1)));
        s.setMinimumHeight(dp(52));
        parent.addView(s);
        return s;
    }

    private void confirm(String message, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(message)
                .setPositiveButton("Ya", (d, w) -> yes.run())
                .setNegativeButton("Batal", null).show();
    }

    private String when(long ts) {
        return new SimpleDateFormat("d MMMM yyyy, HH.mm", new Locale("id", "ID")).format(new Date(ts));
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private static final class SimpleSelect implements android.widget.AdapterView.OnItemSelectedListener {
        interface OnPos { void pos(int p); }
        private final OnPos on;
        SimpleSelect(OnPos on) { this.on = on; }
        @Override public void onItemSelected(android.widget.AdapterView<?> a, View v, int p, long id) { on.pos(p); }
        @Override public void onNothingSelected(android.widget.AdapterView<?> a) {}
    }
}
