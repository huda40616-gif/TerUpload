package id.ulil.terupload;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;
import android.os.Handler;
import android.os.Looper;

import id.ulil.terupload.core.FamilyEvent;
import id.ulil.terupload.core.HistoryStats;
import id.ulil.terupload.core.Metadata;
import id.ulil.terupload.core.Pairing;
import id.ulil.terupload.core.Platform;
import id.ulil.terupload.core.ResultFolder;
import id.ulil.terupload.core.Store;
import id.ulil.terupload.core.TextComposer;
import id.ulil.terupload.core.VideoFormat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * TerUpload: menyiapkan teks unggahan lalu mengantar video ke aplikasi
 * resmi. Tombol unggah terakhir selalu ditekan pengguna sendiri di aplikasi
 * resmi itu — di sini tidak ada login, tidak ada unggahan otomatis, dan
 * tidak ada kursor yang bergerak di aplikasi lain.
 *
 * Sejak v1.1 jalur utamanya satu folder per video, dan video serta metadata
 * harus terbukti satu pekerjaan sebelum ada yang diantar. Kredit sumber
 * video lain yang menempel di video ini adalah kesalahan serius, jadi
 * pasangan yang tidak terbukti berhenti di layar, bukan di aplikasi tujuan.
 *
 * v1.2.0 hanya merapikan rupanya mengikuti sistem desain bersama keluarga
 * Ter dan tata letak tablet Tab A9+. Kontrak metadata, pencocokan pasangan,
 * dan sifat amannya tidak berubah sedikit pun.
 *
 * v1.3.0 menyambungkannya ke kabar langsung keluarga Ter: persiapan yang
 * tersimpan, antar yang diterima sistem, dan tanda ulil dikabarkan ke
 * TerIntegrasi lewat satu broadcast Android biasa. Itu kabar, bukan izin
 * baru dan bukan jaringan — aplikasi ini tetap tanpa Termux, tanpa internet,
 * dan tanpa penyedia AI, karena ia memang tidak pernah memanggil AI. Yang
 * dihitung berhasil di sana tetap hanya tanda ulil.
 */
public class MainActivity extends Activity {
    private static final int PICK_VIDEO = 1, PICK_METADATA = 2, PICK_SUBTITLE = 3, PICK_FOLDER = 4;
    // Warna keluarga Ter; nilai aslinya satu tempat di DesainTer.
    private static final int TEKS = DesainTer.TEKS, LEMBUT = DesainTer.TEKS2;
    private static final int REDUP = DesainTer.REDUP, TEPI = DesainTer.TEPI;

    private Store store = new Store();
    private String screen = "siapkan";
    /** Landscape tablet (lebar >= 900dp): rel kiri dan kolom-kolom. */
    private boolean lebar = false;
    /** Ketukan pengguna untuk membuka/menutup langkah dan rincian. */
    private final Map<String, Boolean> bukaManual = new HashMap<>();
    private String tandaKeadaan = "";
    private Platform akunPlatform = Platform.YOUTUBE;
    private String filterRiwayat = "semua";

    // keadaan persiapan yang sedang dikerjakan
    private Uri videoUri;
    private String videoName = "";
    /** Folder asal video bila pemilih berkas Android memberitahukannya. */
    private String videoFolderName = "";
    /** Benar hanya bila video dan metadata diambil dari satu folder hasil. */
    private boolean videoFromFolder = false;
    private int videosInFolder = -1;
    private Metadata metadata;
    private String metadataName = "";
    private String metadataFolderName = "";
    /** Penegasan sadar pengguna untuk pasangan yang tidak terbukti cocok. */
    private boolean pairConfirmed = false;
    private boolean draftFromMetadata = false;
    private Uri folderSubtitleUri;
    private String folderSubtitleName = "";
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

    /**
     * Tablet diputar: tata letaknya digambar ulang untuk arah barunya, tapi
     * video, metadata, draf, dan suntingan tidak hilang. Tanpa ini Android
     * membuat ulang Activity-nya dan persiapan yang sedang jalan ikut lenyap.
     */
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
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
        String note = adoptVideo(u, displayName(u), parentFolderName(u));
        lastStatusOk = true;
        lastStatus = "Video diterima: " + videoName + note;
        toast(lastStatus);
        return true;
    }

    /**
     * Pasang video yang baru dipilih sendiri, dan kosongkan yang lama.
     *
     * Metadata dan draf lama hanya bertahan bila pasangan barunya terbukti
     * cocok. "Belum terbukti" ikut dikosongkan, bukan cuma yang terbukti
     * salah: teks video sebelumnya yang diam-diam bertahan persis cara kredit
     * sumber yang salah sampai terunggah.
     *
     * @return kalimat untuk ditambahkan ke pesan status, boleh kosong.
     */
    private String adoptVideo(Uri u, String name, String folderName) {
        boolean sama = u.equals(videoUri);
        boolean adaVideoLama = videoUri != null;
        videoUri = u;
        videoName = name;
        videoFolderName = folderName == null ? "" : folderName;
        videoFromFolder = false;
        videosInFolder = -1;
        if (sama) return "";
        pairConfirmed = false;
        folderSubtitleUri = null;
        folderSubtitleName = "";
        Pairing.Result r = pair();
        if (Pairing.oldWorkSurvives(adaVideoLama, r)) {
            if (metadata != null && adaVideoLama)
                return " Metadata dan draf lama dipertahankan, karena pasangan barunya "
                        + "terbukti cocok.";
            return r == null ? "" : " " + r.headline();
        }
        boolean adaMetadata = metadata != null;
        boolean adaDraf = draft != null;
        metadata = null;
        metadataName = "";
        metadataFolderName = "";
        draft = null;
        draftFromMetadata = false;
        subtitleKeywords = "";
        if (adaMetadata)
            return " Metadata dan draf lama kukosongkan, karena pasangannya dengan video "
                    + "ini tidak terbukti cocok. Pilih folder hasil video ini, atau impor "
                    + "metadata videonya sendiri.";
        return adaDraf ? " Draf lama kukosongkan supaya teks video sebelumnya tidak "
                + "menempel ke video ini." : "";
    }

    /** Putusan pasangan yang sedang dipilih, atau null bila belum lengkap. */
    private Pairing.Result pair() {
        if (metadata == null || videoUri == null) return null;
        return Pairing.check(metadata,
                new Pairing.Video(videoName, videoFolderName, videoFromFolder, videosInFolder),
                metadataFolderName);
    }

    // ------------------------------------------------------------------ //
    // Kerangka layar
    // ------------------------------------------------------------------ //

    private static final String[][] NAV = {
            {"siapkan", "Siapkan"}, {"akun", "Akun"}, {"riset", "Riset"}, {"riwayat", "Riwayat"}};
    private static final String[] NAV_JUDUL = {
            "Siapkan unggahan", "Slot akun", "Riset", "Riwayat"};
    private static final String[] NAV_KETERANGAN = {
            "Siapkan teksnya di sini. Yang menekan unggah tetap kamu, di aplikasi resminya.",
            "Label saja supaya tidak tertukar akun. Tidak ada kata sandi di sini.",
            "Cari bahan di tempat resminya, lalu catat temuannya.",
            "Sejauh yang benar-benar diketahui, bukan tebakan."};

    private void render() {
        syncEdits();
        etTitle = etBody = etTags = etTopic = etKeywords = etNotes = etAngle = etSource = null;
        // Keadaan persiapan berubah (folder baru, draf jadi) berarti langkah
        // yang terbuka mengikuti keadaan barunya lagi, bukan ketukan lama.
        String tanda = videoName + "|" + metadataName + "|" + (videoUri == null ? 0 : 1)
                + "|" + (draft == null ? "" : draft.platform.id) + "|" + pairConfirmed;
        if (!tanda.equals(tandaKeadaan)) { tandaKeadaan = tanda; bukaManual.clear(); }
        // Tab A9+ landscape sekitar 1280dp, portrait sekitar 800dp.
        lebar = getResources().getConfiguration().screenWidthDp >= 900;

        FrameLayout root = new FrameLayout(this);
        root.addView(new DesainTer.Latar(this), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        if (lebar) {
            LinearLayout baris = new LinearLayout(this);
            baris.setOrientation(LinearLayout.HORIZONTAL);
            baris.addView(relKiri());
            baris.addView(isi, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1));
            root.addView(baris, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            LinearLayout tegak = new LinearLayout(this);
            tegak.setOrientation(LinearLayout.VERTICAL);
            tegak.addView(kepalaPotret());
            tegak.addView(isi, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            tegak.addView(navigasiBawah());
            root.addView(tegak, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        if (lebar) {
            LinearLayout kepala = new LinearLayout(this);
            kepala.setOrientation(LinearLayout.VERTICAL);
            kepala.setPadding(dp(24), dp(22), dp(24), dp(4));
            kepala.addView(text(NAV_JUDUL[navAktif()], 30, TEKS, true));
            kepala.addView(text(NAV_KETERANGAN[navAktif()], 16, LEMBUT, false));
            isi.addView(kepala);
        }
        switch (screen) {
            case "akun": screenAkun(isi); break;
            case "riset": screenRiset(isi); break;
            case "riwayat": screenRiwayat(isi); break;
            default: screenSiapkan(isi);
        }
        setContentView(root);
    }

    private int navAktif() {
        for (int i = 0; i < NAV.length; i++) if (NAV[i][0].equals(screen)) return i;
        return 0;
    }

    /** Landscape: rel navigasi kiri ramping, isinya yang memakai lebar tablet. */
    private View relKiri() {
        LinearLayout rel = new LinearLayout(this);
        rel.setOrientation(LinearLayout.VERTICAL);
        rel.setBackground(DesainTer.kartu(this));
        rel.setPadding(dp(16), dp(20), dp(16), dp(20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(244),
                ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(dp(16), dp(16), dp(4), dp(16));
        rel.setLayoutParams(lp);

        LinearLayout merek = new LinearLayout(this);
        merek.setOrientation(LinearLayout.HORIZONTAL);
        merek.setGravity(Gravity.CENTER_VERTICAL);
        merek.addView(new DesainTer.Logo(this), new LinearLayout.LayoutParams(dp(58), dp(58)));
        LinearLayout nama = new LinearLayout(this);
        nama.setOrientation(LinearLayout.VERTICAL);
        nama.setPadding(dp(12), 0, 0, 0);
        nama.addView(text("TerUpload", 22, TEKS, true));
        nama.addView(text("Keluarga Ter", 14, REDUP, false));
        merek.addView(nama);
        rel.addView(merek);
        rel.addView(jarak(20));

        for (int i = 0; i < NAV.length; i++) rel.addView(tombolNav(i, true));

        View lentur = new View(this);
        rel.addView(lentur, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Cincin riwayat nyata. Belum ada yang berakhir berarti cincinnya
        // redup dan mengaku belum ada data, di rel ini juga.
        HistoryStats s = HistoryStats.of(store.history);
        rel.addView(text("Sudah diunggah, katamu", 14, REDUP, true));
        DesainTer.Cincin c = new DesainTer.Cincin(this, s.percent(),
                s.adaData() ? s.fraction() : "belum ada data");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(168), dp(168));
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        rel.addView(c, cp);
        rel.addView(text("Hanya dari riwayat yang berakhir. Antar terkirim belum "
                + "dihitung berhasil.", 14, REDUP, false));
        return rel;
    }

    private View kepalaPotret() {
        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        kepala.setPadding(dp(20), dp(18), dp(20), dp(8));
        kepala.addView(new DesainTer.Logo(this), new LinearLayout.LayoutParams(dp(60), dp(60)));
        LinearLayout nama = new LinearLayout(this);
        nama.setOrientation(LinearLayout.VERTICAL);
        nama.setPadding(dp(14), 0, 0, 0);
        nama.addView(text(NAV_JUDUL[navAktif()], 27, TEKS, true));
        nama.addView(text(NAV_KETERANGAN[navAktif()], 15, LEMBUT, false));
        kepala.addView(nama, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return kepala;
    }

    /** Portrait: navigasi bawah mengambang seperti gambar acuan. */
    private View navigasiBawah() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(DesainTer.bentuk(this, 0xE616241D, TEPI, 30));
        bar.setPadding(dp(10), dp(8), dp(10), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(20), dp(6), dp(20), dp(18));
        bar.setLayoutParams(lp);
        for (int i = 0; i < NAV.length; i++) {
            View t = tombolNav(i, false);
            bar.addView(t, new LinearLayout.LayoutParams(0, dp(72), 1));
        }
        return bar;
    }

    private View tombolNav(int i, boolean diRel) {
        boolean aktif = navAktif() == i;
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(diRel ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setFocusable(true);
        t.setContentDescription(NAV[i][1]);
        if (aktif) t.setBackground(DesainTer.gradasi(this, diRel ? 18 : 22));
        int warna = aktif ? DesainTer.LATAR : LEMBUT;
        DesainTer.IkonNav ikon = new DesainTer.IkonNav(this, i, warna);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(28), dp(28));
        if (diRel) ip.setMargins(dp(6), 0, dp(12), 0);
        t.addView(ikon, ip);
        TextView label = text(NAV[i][1], diRel ? 18 : 15, warna, aktif);
        label.setPadding(0, diRel ? 0 : dp(3), 0, 0);
        label.setTextIsSelectable(false);
        t.addView(label);
        final String tujuan = NAV[i][0];
        t.setOnClickListener(v -> { screen = tujuan; render(); });
        if (diRel) {
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(dp(12), 0, dp(12), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
            lp.setMargins(0, dp(4), 0, dp(4));
            t.setLayoutParams(lp);
        }
        return t;
    }

    // ------------------------------------------------------------------ //
    // Siapkan
    // ------------------------------------------------------------------ //

    private void screenSiapkan(LinearLayout isi) {
        if (lebar) {
            LinearLayout baris = barisIsi(isi);
            LinearLayout kiri = kolomGulir(baris, 1f, dp(20), dp(8));
            LinearLayout kananLuar = new LinearLayout(this);
            kananLuar.setOrientation(LinearLayout.VERTICAL);
            baris.addView(kananLuar, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1.12f));
            // Kartu pasangan terpasang di atas kolom kanan: tidak ikut
            // tergulir, jadi putusannya selalu terlihat selagi mengedit.
            LinearLayout pasak = new LinearLayout(this);
            pasak.setOrientation(LinearLayout.VERTICAL);
            pasak.setPadding(dp(8), dp(10), dp(20), 0);
            pasak.addView(kartuPasangan());
            kananLuar.addView(pasak);
            LinearLayout kanan = kolomGulir(kananLuar, 1f, dp(8), dp(20));

            statusTerakhir(kiri);
            langkahVideo(kiri);
            langkahBahan(kiri);
            langkahTujuan(kiri);
            if (draft != null) { langkahTeks(kanan); langkahAntar(kanan); }
            else pratinjauKosong(kanan);
        } else {
            LinearLayout pasak = new LinearLayout(this);
            pasak.setOrientation(LinearLayout.VERTICAL);
            pasak.setPadding(dp(20), dp(6), dp(20), 0);
            pasak.addView(kartuPasangan());
            isi.addView(pasak);
            LinearLayout kolom = kolomGulir(isi, 1f, dp(20), dp(20));
            statusTerakhir(kolom);
            langkahVideo(kolom);
            langkahBahan(kolom);
            langkahTujuan(kolom);
            if (draft != null) { langkahTeks(kolom); langkahAntar(kolom); }
        }
    }

    private void statusTerakhir(LinearLayout parent) {
        if (lastStatus.isEmpty()) return;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(DesainTer.bentuk(this,
                lastStatusOk ? DesainTer.CHIP_HIJAU : DesainTer.CHIP_MERAH, TEPI, 20));
        c.setPadding(dp(18), dp(12), dp(18), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        c.setLayoutParams(lp);
        c.addView(text((lastStatusOk ? "✓ Beres. " : "✗ Belum beres. ") + lastStatus, 16,
                lastStatusOk ? DesainTer.BERHASIL : DesainTer.GAGAL, true));
        parent.addView(c);
    }

    private void langkahVideo(LinearLayout parent) {
        LinearLayout c = langkah(parent, "l1", 1, "Videonya",
                videoUri == null ? "Belum ada video dipilih." : videoName,
                videoUri != null, draft == null && videoUri == null);
        if (c == null) return;
        if (videoUri == null)
            c.addView(text("Video juga bisa dibagikan ke TerUpload dari TermuxTube, "
                    + "TerClipper, atau pengelola berkas.", 16, LEMBUT, false));
        if (videoUri != null && !videoFolderName.isEmpty())
            c.addView(text("Folder: " + videoFolderName, 16, LEMBUT, false));
        if (videoUri != null) {
            String format = VideoFormat.deliveryWarning(videoName);
            if (!format.isEmpty()) c.addView(warningBox(format, false));
        }
        c.addView(button("Pilih folder hasil (disarankan)", v -> pickFolder(), true));
        c.addView(button("Pilih video saja", v -> pick(new String[]{"video/*"}, PICK_VIDEO), false));
        rincian(c, "l1-kenapa", "Kenapa foldernya yang disarankan?",
                "TerUpload mengambil video, metadata, dan subtitle-nya dari folder yang "
                        + "sama, lalu membuktikan semuanya satu pekerjaan. Berkas satu-satu "
                        + "tetap bisa, tapi pasangannya lebih sering tidak bisa dibuktikan — "
                        + "dan kredit sumber video lain yang menempel di video ini adalah "
                        + "kesalahan serius.");
    }

    private void langkahBahan(LinearLayout parent) {
        String ringkas = metadata != null ? metadataName
                : manualMode && !manualTopic.trim().isEmpty() ? "Bahan manual: " + manualTopic.trim()
                : "Metadata hasil TermuxTube/TerClipper, atau bahan manual.";
        LinearLayout c = langkah(parent, "l2", 2, "Bahan teksnya", ringkas,
                metadata != null || (manualMode && !manualTopic.trim().isEmpty()),
                draft == null && (metadata == null || manualMode) && videoUri != null);
        if (c == null) return;
        if (metadata != null) {
            String s = metadata.summaryLine();
            if (!s.isEmpty()) c.addView(text(s, 16, LEMBUT, false));
            if (!metadataFolderName.isEmpty())
                c.addView(text("Folder: " + metadataFolderName, 16, LEMBUT, false));
            // Kredit yang hilang menonjol sendiri; sisanya tetap terlihat,
            // karena tipe kolom yang salah tidak boleh hilang diam-diam.
            if (!metadata.creditWarning.isEmpty())
                c.addView(warningBox(metadata.creditWarning, true));
            for (String w : metadata.warnings)
                if (!w.equals(metadata.creditWarning)) c.addView(warningBox(w, false));
        }
        c.addView(button("Impor metadata.json saja", v -> pick(new String[]{"application/json", "text/*", "*/*"}, PICK_METADATA), metadata == null));
        if (folderSubtitleUri != null)
            c.addView(button("Baca kata kunci dari subtitle folder ini (" + folderSubtitleName + ")",
                    v -> readSubtitle(folderSubtitleUri), false));
        c.addView(button("Baca subtitle lain untuk kata kunci", v -> pick(new String[]{"*/*"}, PICK_SUBTITLE), false));
        if (!subtitleKeywords.isEmpty())
            c.addView(text("Kata yang sering muncul di dialog: " + subtitleKeywords, 16, LEMBUT, false));
        rincian(c, "l2-otomatis", "Dari mana teks otomatisnya?",
                "Teksnya sudah dibuat AI di TermuxTube atau TerClipper dan tersimpan di "
                        + "metadata.json, jadi TerUpload tidak perlu API key sama sekali — "
                        + "aplikasi ini memang tidak punya internet dan tidak memanggil AI. "
                        + "Kalau kamu mau mengganti penyedia atau model AI keluarga Ter, "
                        + "sakelarnya ada di TerIntegrasi, bukan di sini.");
        c.addView(button(manualMode ? "Sembunyikan bahan manual" : "Atau isi manual sendiri",
                v -> { manualMode = !manualMode; render(); }, false));
        if (manualMode) {
            c.addView(text("Jalur manual disusun lokal dari bahanmu, bukan AI. Hasilnya titik awal — edit sesukamu.",
                    16, LEMBUT, false));
            etTopic = field(c, "Topik (satu kalimat)", manualTopic, 2);
            etKeywords = field(c, "Kata kunci, pisahkan koma", manualKeywords, 2);
            etAngle = field(c, "Sudut yang kamu mau (boleh kosong)", manualAngle, 2);
            etNotes = field(c, "Catatanmu", manualNotes, 4);
            etSource = field(c, "URL video asli untuk kredit sumber", manualSource, 1);
        }
    }

    private void langkahTujuan(LinearLayout parent) {
        Store.AccountSlot slot = currentSlot();
        LinearLayout c = langkah(parent, "l3", 3, "Tujuan",
                platform.label + (slot == null ? "" : " • " + slot.display()),
                draft != null,
                draft == null && (metadata != null || manualMode));
        if (c == null) return;
        List<String> labels = new ArrayList<>();
        for (Platform p : Platform.values()) labels.add(p.label);
        pilTersegmentasi(c, labels, platform.ordinal(), 3, pos -> {
            if (Platform.values()[pos] != platform) {
                platform = Platform.values()[pos];
                slotId = "";
                render();
            }
        });
        if (installedPackage(platform) == null)
            c.addView(text("Aplikasi " + platform.label + " belum terpasang di tablet ini. "
                    + "Teksnya tetap bisa disiapkan; saat mengantar nanti pemilih bagikan "
                    + "Android yang tampil.", 16, DesainTer.PERINGATAN, false));
        List<Store.AccountSlot> slots = store.slotsFor(platform);
        if (slots.isEmpty()) {
            c.addView(text("Belum ada slot akun " + platform.label + ". Boleh lanjut tanpa slot, atau buat dulu di layar Akun (sampai 5 per platform).",
                    16, LEMBUT, false));
        } else {
            c.addView(text("Slot akun", 14, REDUP, true));
            List<String> sl = new ArrayList<>();
            sl.add("Tanpa slot tertentu");
            int sel = 0;
            for (int i = 0; i < slots.size(); i++) {
                sl.add(slots.get(i).display());
                if (slots.get(i).id.equals(slotId)) sel = i + 1;
            }
            pilTersegmentasi(c, sl, sel, 2, pos -> {
                slotId = pos == 0 ? "" : slots.get(pos - 1).id;
                render();
            });
        }
        c.addView(button("Buat teks untuk " + platform.label, v -> buildDraft(), true));
    }

    /** Kolom kanan sebelum draf jadi: keadaan persiapan, bukan ruang kosong. */
    private void pratinjauKosong(LinearLayout parent) {
        LinearLayout c = card(parent, "Teksnya akan muncul di sini");
        c.addView(text("Langkah 4 dan 5 — teks yang bisa diedit, tombol salin, dan "
                + "pengantaran — tinggal di kolom ini, jadi langkah di kiri tidak "
                + "mendorong isianmu ke bawah.", 16, LEMBUT, false));
        c.addView(jarak(8));
        c.addView(barisKeadaan(videoUri != null, "Video",
                videoUri == null ? "belum dipilih" : videoName));
        c.addView(barisKeadaan(metadata != null || (manualMode && !manualTopic.trim().isEmpty()),
                "Bahan teks",
                metadata != null ? metadataName
                        : manualMode ? "manual" : "belum ada"));
        Pairing.Result r = pair();
        c.addView(barisKeadaan(r != null && (r.cocok() || pairConfirmed), "Pasangan",
                r == null ? "belum bisa diperiksa"
                        : r.cocok() ? "terbukti satu pekerjaan"
                        : pairConfirmed ? "kamu tegaskan sendiri" : "belum beres — lihat kartu di atas"));
        c.addView(barisKeadaan(false, "Teks untuk " + platform.label, "belum dibuat"));
    }

    private View barisKeadaan(boolean beres, String nama, String keterangan) {
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        baris.setGravity(Gravity.CENTER_VERTICAL);
        baris.setPadding(0, dp(7), 0, dp(7));
        TextView titik = text(beres ? "✓" : "•", 16, beres ? DesainTer.LATAR : REDUP, true);
        titik.setGravity(Gravity.CENTER);
        titik.setPadding(0, 0, 0, 0);
        titik.setBackground(beres ? DesainTer.gradasi(this, 999)
                : DesainTer.bentuk(this, DesainTer.CEKUNG, TEPI, 999));
        baris.addView(titik, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout teks = new LinearLayout(this);
        teks.setOrientation(LinearLayout.VERTICAL);
        teks.setPadding(dp(14), 0, 0, 0);
        TextView n = text(nama, 17, TEKS, true);
        n.setPadding(0, 0, 0, 0);
        teks.addView(n);
        TextView k = text(keterangan, 15, LEMBUT, false);
        k.setPadding(0, 0, 0, 0);
        teks.addView(k);
        baris.addView(teks, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return baris;
    }

    /** Kotak peringatan; yang serius berchip merah gelap dan ditebalkan. */
    private View warningBox(String message, boolean serious) {
        TextView t = text((serious ? "⚠ Perhatian. " : "• ") + message, 16,
                serious ? DesainTer.GAGAL : DesainTer.PERINGATAN, serious);
        t.setBackground(DesainTer.bentuk(this,
                serious ? DesainTer.CHIP_MERAH : DesainTer.CHIP_KUNING, 0, 16));
        t.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(5), 0, dp(5));
        t.setLayoutParams(lp);
        return t;
    }

    /**
     * Putusan pasangan video dan metadata, terpasang tetap di layar Siapkan.
     *
     * Pengguna boleh tetap lanjut dengan pasangan yang tidak terbukti, karena
     * berkas lama memang sering tidak membawa identitas apa pun dan ia yang
     * tahu isi tabletnya. Tapi jalannya lewat penegasan yang menyebut berkas
     * dan kreditnya, bukan lewat tombol antar yang kebetulan tertekan.
     * Sebab pasangan yang menghalangi selalu tampil; bukti pasangan yang
     * cocok boleh tinggal di balik ketukan.
     */
    private View kartuPasangan() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(DesainTer.kartu(this));
        c.setPadding(dp(20), dp(16), dp(20), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));
        c.setLayoutParams(lp);

        Pairing.Result r = pair();
        boolean beres = r != null && (r.cocok() || pairConfirmed);
        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        TextView judul = text("Pasangan video dan metadata", 14, REDUP, true);
        kepala.addView(judul, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        kepala.addView(chip(r == null ? "BELUM LENGKAP"
                        : r.cocok() ? "✓ TERBUKTI"
                        : pairConfirmed ? "KAMU TEGASKAN" : "⚠ BELUM BERES",
                r == null ? LEMBUT : beres ? DesainTer.BERHASIL : DesainTer.GAGAL,
                r == null ? DesainTer.CEKUNG
                        : beres ? DesainTer.CHIP_HIJAU : DesainTer.CHIP_MERAH));
        c.addView(kepala);

        if (r == null) {
            c.addView(text(metadata == null && videoUri == null
                            ? "Belum ada video dan metadata. Pilih folder hasil di langkah 1 "
                                    + "supaya pasangannya sekalian terbukti."
                            : metadata == null
                                    ? "Videonya sudah ada, metadatanya belum. Tanpa metadata "
                                            + "tidak ada pasangan yang bisa diperiksa — bahan "
                                            + "manual tetap bisa."
                                    : "Metadata sudah ada, videonya belum. Pilih folder hasilnya "
                                            + "di langkah 1 supaya pasangannya sekalian terbukti.",
                    16, LEMBUT, false));
            return c;
        }

        c.addView(text((r.cocok() ? "✓ " : "⚠ ") + r.headline(), 18,
                r.cocok() ? DesainTer.BERHASIL : DesainTer.GAGAL, true));
        c.addView(text(metadata.sourceUrl.isEmpty()
                        ? "Kredit sumber: tidak ada di metadata"
                        : "Kredit sumber: " + metadata.sourceUrl,
                15, metadata.sourceUrl.isEmpty() ? DesainTer.PERINGATAN : LEMBUT,
                metadata.sourceUrl.isEmpty()));

        if (r.cocok() || pairConfirmed) {
            if (pairConfirmed && !r.cocok())
                c.addView(text("Kamu sudah menegaskan sendiri bahwa ini pasangannya, jadi "
                        + "pengantaran dibuka. Penegasan ini gugur sendiri kalau video atau "
                        + "metadatanya kamu ganti.", 16, TEKS, false));
            rincian(c, "pasangan-bukti", "Lihat buktinya",
                    buktiPasangan(r));
            if (pairConfirmed && !r.cocok())
                c.addView(button("Batalkan penegasan itu",
                        v -> { pairConfirmed = false; render(); }, false));
            return c;
        }
        // Menghalangi: sebabnya tidak disembunyikan di balik ketukan.
        for (String reason : r.reasons) c.addView(text("• " + reason, 16, TEKS, false));
        c.addView(text("Video: " + videoName
                + (videoFolderName.isEmpty() ? "" : "\nFolder video: " + videoFolderName)
                + "\nMetadata: " + metadataName, 15, LEMBUT, false));
        c.addView(button("Pilih folder hasil supaya pasangannya terbukti", v -> pickFolder(), true));
        c.addView(button("Saya sudah periksa sendiri — ini memang pasangannya",
                v -> confirmPairing(r), false));
        return c;
    }

    private String buktiPasangan(Pairing.Result r) {
        StringBuilder b = new StringBuilder();
        for (String reason : r.reasons) b.append("• ").append(reason).append('\n');
        b.append("Video: ").append(videoName);
        if (!videoFolderName.isEmpty()) b.append("\nFolder video: ").append(videoFolderName);
        b.append("\nMetadata: ").append(metadataName);
        return b.toString();
    }

    private void confirmPairing(Pairing.Result r) {
        new AlertDialog.Builder(this)
                .setTitle("Tegaskan sendiri?")
                .setMessage(r.explanation()
                        + "\n\nKalau ternyata salah pasangan, yang terunggah adalah video ini "
                        + "dengan judul, deskripsi, dan kredit sumber video lain."
                        + "\n\nVideo: " + videoName
                        + "\nMetadata: " + metadataName
                        + (metadata.sourceUrl.isEmpty() ? ""
                                : "\nKredit sumber: " + metadata.sourceUrl)
                        + "\n\nLanjutkan hanya kalau kamu memang sudah memeriksa keduanya.")
                .setPositiveButton("Ya, saya tegaskan", (d, w) -> {
                    pairConfirmed = true;
                    lastStatusOk = true;
                    lastStatus = "Pasangannya kamu tegaskan sendiri. TerUpload tetap "
                            + "mencatat bahwa pasangannya tidak terbukti dari berkasnya.";
                    render();
                })
                .setNegativeButton("Belum, saya perbaiki dulu", null)
                .show();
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
                    draftFromMetadata = !manual;
                    Pairing.Result r = manual ? null : pair();
                    boolean terhalang = r != null && r.blocksDelivery(pairConfirmed);
                    lastStatusOk = !terhalang;
                    lastStatus = "Teks untuk " + target.label + " sudah jadi. Periksa dan edit di langkah 4."
                            + (terhalang ? " Pasangan video dan metadatanya belum beres, jadi "
                                    + "videonya belum bisa diantar — lihat kartu pasangan di atas." : "");
                    render();
                },
                error -> { lastStatusOk = false; lastStatus = error; render(); });
    }
    private void langkahTeks(LinearLayout parent) {
        LinearLayout c = langkah(parent, "l4", 4,
                "Teks untuk " + draft.platform.label,
                draft.title.isEmpty() ? "Semua bisa diedit." : draft.title,
                false, true);
        if (c == null) return;
        if (draft.titleCandidates.size() > 1) {
            c.addView(text("Calon judul, ketuk untuk memakai", 14, REDUP, true));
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
        // Panjangnya angka nyata dari draf yang tersimpan, jadi garisnya boleh
        // ada. Ia dihitung ulang tiap layar digambar, bukan saat mengetik.
        int panjang = draft.captionLength(), batas = draft.platform.captionLimit;
        c.addView(garisPersen(batas <= 0 ? 0 : panjang * 100 / batas, draft.withinLimit()));
        c.addView(text("Panjang keterangan " + panjang + " dari " + batas + " karakter"
                + (draft.withinLimit() ? "." : " — masih kepanjangan, pendekkan sebelum mengunggah.")
                + " Angka ini dihitung dari teks yang tersimpan; pindah langkah untuk menghitung ulang suntinganmu.",
                16, draft.withinLimit() ? LEMBUT : DesainTer.GAGAL, !draft.withinLimit()));
    }

    /** Garis tipis bergradasi untuk angka yang memang nyata. */
    private View garisPersen(int persen, boolean aman) {
        LinearLayout jalur = new LinearLayout(this);
        jalur.setOrientation(LinearLayout.HORIZONTAL);
        jalur.setBackground(DesainTer.bentuk(this, DesainTer.CEKUNG, 0, 999));
        View isiGaris = new View(this);
        isiGaris.setBackground(aman ? DesainTer.gradasi(this, 999)
                : DesainTer.bentuk(this, DesainTer.GAGAL, 0, 999));
        int p = Math.max(2, Math.min(100, persen));
        jalur.addView(isiGaris, new LinearLayout.LayoutParams(0, dp(10), p));
        jalur.addView(new View(this), new LinearLayout.LayoutParams(0, dp(10), 100 - p));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
        lp.setMargins(0, dp(8), 0, dp(4));
        jalur.setLayoutParams(lp);
        return jalur;
    }

    private void langkahAntar(LinearLayout parent) {
        LinearLayout c = langkah(parent, "l5", 5, "Salin, lalu antar videonya",
                "Unggahnya tetap kamu yang menekan di " + draft.platform.label + ".",
                false, true);
        if (c == null) return;
        c.addView(text(draft.platform.stepNote, 16, LEMBUT, false));
        if (draft.platform.hasSeparateTitle)
            c.addView(button("Salin judul", v -> { syncEdits(); copy("Judul", draft.title); }, false));
        c.addView(button("Salin " + (draft.platform.hasSeparateTitle ? "deskripsi + hashtag" : "semua teks"),
                v -> { syncEdits(); copy("Teks unggahan", draft.captionText()); }, false));
        c.addView(button("Salin hashtag saja", v -> { syncEdits(); copy("Hashtag", draft.hashtagLine()); }, false));
        if (draft.platform.hasSeparateTitle)
            c.addView(button("Salin semuanya sekaligus", v -> { syncEdits(); copy("Semua", draft.allText()); }, false));
        rincian(c, "l5-kenapa", "Kenapa harus disalin, bukan terkirim sendiri?",
                "Banyak aplikasi mengabaikan teks yang dikirim bersama video, jadi tombol "
                        + "salin ini memang jalur utamanya, bukan cadangan. TerUpload juga "
                        + "tidak mengetik dan tidak menekan apa pun di aplikasi lain — yang "
                        + "menempel isian, memilih akun, dan menekan unggah tetap kamu, di "
                        + "aplikasi resminya.");
        c.addView(button(Settings.canDrawOverlays(this)
                        ? "Tampilkan panel salin melayang"
                        : "Izinkan panel salin melayang (pilihan)",
                v -> overlay(), false));
        c.addView(button("Simpan sebagai siap", v -> {
            recordHistory(Store.Status.SIAP);
            toast("Tersimpan di Riwayat sebagai siap.");
        }, false));
        String pkg = installedPackage(draft.platform);
        c.addView(button(pkg == null
                        ? "Bagikan video (aplikasi " + draft.platform.label + " belum terpasang)"
                        : "Antar video ke " + draft.platform.label,
                v -> share(), true));
        c.addView(text("TerUpload berhenti di sini. Ia tidak tahu apakah "
                + draft.platform.label + " menerima berkasnya; tandai hasilnya di Riwayat "
                + "sesudah kamu melihatnya sendiri.", 16, LEMBUT, false));
        rincian(c, "l5-kabar", "Apa yang dikabarkan ke TerIntegrasi?",
                "Tiga hal saja, sejauh yang TerUpload memang tahu: persiapan yang kamu "
                        + "simpan, antar yang diterima sistem Android, dan tanda yang kamu "
                        + "buat sendiri di Riwayat. Dua yang pertama dikabarkan sebagai "
                        + "pekerjaan yang masih berjalan, jadi pengantaran tidak pernah "
                        + "terhitung unggahan berhasil di sana. Kabarnya cuma broadcast "
                        + "kecil antaraplikasi di tablet ini — tanpa internet, tanpa izin "
                        + "baru, tanpa data akun. Kalau TerIntegrasi belum terpasang, "
                        + "kabarnya hilang begitu saja dan persiapanmu tidak terganggu.");
    }

    private void replaceFirstLine(String title) {
        String b = draft.body;
        int nl = b.indexOf("\n\n");
        draft.body = nl < 0 ? title : title + b.substring(nl);
    }

    private void share() {
        syncEdits();
        if (videoUri == null) { toast("Pilih videonya dulu di langkah 1."); return; }
        if (draftFromMetadata) {
            Pairing.Result r = pair();
            if (r != null && r.blocksDelivery(pairConfirmed)) {
                new AlertDialog.Builder(this)
                        .setTitle("Pasangannya belum beres")
                        .setMessage(r.explanation()
                                + "\n\nTerUpload tidak mengantar video ini sebelum pasangannya "
                                + "kamu perbaiki, atau kamu tegaskan sendiri di kartu "
                                + "\"Pasangan video dan metadata\". Teksnya tetap bisa disalin.")
                        .setPositiveButton("Saya periksa dulu", null)
                        .show();
                return;
            }
        }
        if (VideoFormat.needsDeliveryConfirmation(videoName)) {
            new AlertDialog.Builder(this)
                    .setTitle("Format videonya perlu kamu tahu")
                    .setMessage(VideoFormat.deliveryWarning(videoName)
                            + "\n\nBerkas: " + videoName)
                    .setPositiveButton("Tetap antar berkas ini", (d, w) -> checkThenShare())
                    .setNegativeButton("Batalkan, saya cari MP4-nya", null)
                    .show();
            return;
        }
        checkThenShare();
    }

    private void checkThenShare() {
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

    /**
     * Kirim share intent, dan catat hanya sejauh yang benar-benar diketahui.
     *
     * startActivity yang tidak melempar kesalahan membuktikan sistem Android
     * menerima kirimannya. Ia tidak membuktikan aplikasi tujuan membuka,
     * menerima wadah atau codec-nya, apalagi mengunggahnya — dan pemilih
     * bagikan bahkan tidak memberi tahu aplikasi mana yang dipilih, atau
     * apakah pengguna membatalkannya.
     */
    private void launchShare() {
        Intent i = new Intent(Intent.ACTION_SEND);
        String type = null;
        try { type = getContentResolver().getType(videoUri); } catch (Exception ignored) {}
        if (type == null || !type.startsWith("video/") || type.equals("video/*"))
            type = VideoFormat.mimeType(videoName);
        i.setType(type);
        i.putExtra(Intent.EXTRA_STREAM, videoUri);
        i.putExtra(Intent.EXTRA_TEXT, draft.captionText());
        if (!draft.title.isEmpty()) i.putExtra(Intent.EXTRA_SUBJECT, draft.title);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        String pkg = installedPackage(draft.platform);
        try {
            String note;
            if (pkg != null) {
                i.setPackage(pkg);
                startActivity(i);
                note = "Intent antar dikirim ke " + draft.platform.label + " (" + pkg
                        + ") dan sistem Android menerimanya tanpa kesalahan. TerUpload "
                        + "tidak tahu apakah " + draft.platform.label + " membuka atau "
                        + "menerima berkasnya.";
            } else {
                startActivity(Intent.createChooser(i, "Bagikan video ke…"));
                note = "Pemilih bagikan Android ditampilkan karena aplikasi "
                        + draft.platform.label + " belum terpasang. TerUpload tidak tahu "
                        + "aplikasi mana yang kamu pilih, atau apakah kamu membatalkannya.";
            }
            Pairing.Result r = draftFromMetadata ? pair() : null;
            if (r != null && !r.cocok())
                note += " Pasangan video dan metadatanya tidak terbukti dari berkasnya; "
                        + "kamu yang menegaskan sendiri.";
            recordHistory(Store.Status.DIBUKA, note);
            lastStatusOk = true;
            lastStatus = note + " Tempel isianmu di sana, lalu tandai hasilnya di Riwayat.";
            render();
        } catch (Exception e) {
            lastStatusOk = false;
            lastStatus = "Sistem Android menolak kiriman antarnya: " + e.getMessage()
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

    private void recordHistory(Store.Status status) { recordHistory(status, ""); }

    private void recordHistory(Store.Status status, String note) {
        syncEdits();
        if (draft == null) return;
        Store.AccountSlot slot = currentSlot();
        Store.HistoryEntry h = store.addHistory(
                videoName.isEmpty() ? "(video belum dipilih)" : videoName,
                videoUri == null ? "" : videoUri.toString(), draft.platform,
                slot == null ? "" : slot.display(),
                draft.title, draft.sourceUrl, status, note);
        String known = knownVideoJobId();
        if (!known.isEmpty()) h.familyJobId = known;
        // Riwayat ulil disimpan lebih dulu, baru kabarnya. Urutan sebaliknya
        // berarti broadcast yang bermasalah bisa mengorbankan catatannya.
        save();
        kirimKabarKeluarga(h, status);
    }

    /**
     * Id video keluarga untuk persiapan ini, atau "" bila tidak bisa dipercaya.
     *
     * Hanya draf dari metadata yang pasangannya terbukti cocok, atau yang ulil
     * tegaskan sendiri, yang boleh menyebut id video. Pasangan yang belum
     * terbukti tidak boleh menempelkan persiapan ini ke perjalanan video lain
     * di TerIntegrasi; persiapan manual juga tidak punya id video sama sekali.
     */
    private String knownVideoJobId() {
        if (!draftFromMetadata || metadata == null) return "";
        Pairing.Result r = pair();
        boolean proven = r != null && r.cocok();
        String folder = !metadata.folderName.isEmpty() ? metadata.folderName
                : !videoFolderName.isEmpty() ? videoFolderName : metadataFolderName;
        return FamilyEvent.videoJobId(metadata.videoId, folder, proven, pairConfirmed);
    }

    /**
     * Satu broadcast kecil ke TerIntegrasi, dan tidak ada yang bergantung padanya.
     *
     * Paket tujuannya disebut eksplisit, karena broadcast implisit tidak
     * membangunkan penerima manifest di Android 8 ke atas. TerIntegrasi yang
     * belum terpasang membuat broadcast ini tidak sampai ke mana pun, dan itu
     * bukan kesalahan yang perlu dilihat ulil: persiapan, pengantaran, dan
     * tandanya sudah tersimpan sebelum baris ini jalan. Tidak ada izin baru
     * yang dibutuhkan untuk mengirim broadcast, dan tidak ada data akun
     * sensitif yang ikut — label slot di pesannya memang label yang ulil tulis
     * sendiri untuk log-nya sendiri.
     */
    private void kirimKabarKeluarga(Store.HistoryEntry h, Store.Status status) {
        FamilyEvent.sendQuietly(h, status, (action, pkg, payloadB64) -> {
            Intent i = new Intent(action);
            i.setPackage(pkg);
            i.putExtra(FamilyEvent.EXTRA, payloadB64);
            sendBroadcast(i);
        });
    }

    private Store.AccountSlot currentSlot() {
        for (Store.AccountSlot s : store.slots) if (s.id.equals(slotId)) return s;
        return null;
    }

    // ------------------------------------------------------------------ //
    // Akun
    // ------------------------------------------------------------------ //

    private void screenAkun(LinearLayout isi) {
        LinearLayout atas = new LinearLayout(this);
        atas.setOrientation(LinearLayout.VERTICAL);
        atas.setPadding(dp(20), dp(10), dp(20), 0);
        List<String> labels = new ArrayList<>();
        for (Platform p : Platform.values())
            labels.add(p.label + "  " + store.slotsFor(p).size() + "/"
                    + Store.MAX_SLOTS_PER_PLATFORM);
        pilTersegmentasi(atas, labels, akunPlatform.ordinal(), lebar ? 6 : 3,
                pos -> { akunPlatform = Platform.values()[pos]; render(); });
        isi.addView(atas);

        LinearLayout kiri, kanan;
        if (lebar) {
            LinearLayout baris = barisIsi(isi);
            kiri = kolomGulir(baris, 1.15f, dp(20), dp(8));
            kanan = kolomGulir(baris, 1f, dp(8), dp(20));
        } else {
            kiri = kanan = kolomGulir(isi, 1f, dp(20), dp(20));
        }
        Platform p = akunPlatform;
        List<Store.AccountSlot> slots = store.slotsFor(p);
        if (slots.isEmpty()) {
            LinearLayout c = card(kiri, "Belum ada slot " + p.label);
            c.addView(text("Slot hanya label supaya kamu tidak tertukar akun, lengkap "
                    + "dengan penutup deskripsi dan hashtag bawaannya. Tidak ada kata "
                    + "sandi, token, atau cookie di sini — TerUpload memang tidak pernah "
                    + "masuk ke akun mana pun.", 16, LEMBUT, false));
        }
        for (Store.AccountSlot s : slots) {
            LinearLayout c = card(kiri, s.display());
            if (!s.footer.isEmpty()) c.addView(text("Penutup: " + s.footer, 16, LEMBUT, false));
            if (!s.defaultHashtags.isEmpty())
                c.addView(text(String.join(" ", s.defaultHashtags), 16, DesainTer.TOSKA, false));
            if (!s.notes.isEmpty()) c.addView(text(s.notes, 16, LEMBUT, false));
            c.addView(tombolBahaya("Hapus slot " + s.label, v -> confirm(
                    "Hapus slot \"" + s.label + "\"? Riwayat lama tetap ada.",
                    () -> { store.slots.remove(s); save(); render(); })));
        }

        LinearLayout c = card(kanan, "Slot baru " + p.label
                + "  (" + slots.size() + "/" + Store.MAX_SLOTS_PER_PLATFORM + ")");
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
            c.addView(text("Sudah lima slot, itu batasnya. Hapus satu dulu kalau mau ganti.",
                    16, LEMBUT, false));
        }
        if (!slots.isEmpty())
            c.addView(text("Tidak ada kata sandi, token, atau cookie di slot mana pun — "
                    + "TerUpload tidak pernah masuk ke akun mana pun.", 15, REDUP, false));
    }

    // ------------------------------------------------------------------ //
    // Riset
    // ------------------------------------------------------------------ //

    private void screenRiset(LinearLayout isi) {
        LinearLayout kiri, kanan;
        if (lebar) {
            LinearLayout baris = barisIsi(isi);
            kiri = kolomGulir(baris, 1f, dp(20), dp(8));
            kanan = kolomGulir(baris, 1.15f, dp(8), dp(20));
        } else {
            kiri = kanan = kolomGulir(isi, 1f, dp(20), dp(20));
        }
        LinearLayout c = card(kiri, "Cari bahan di tempat resminya");
        c.addView(text("Tombol ini membuka halaman pencarian resmi platformnya di browser atau aplikasinya. "
                + "Yang membaca hasilnya tetap kamu; catat temuannya di sebelahnya.", 16, LEMBUT, false));
        EditText q = field(c, "Kata kunci pencarian", manualKeywords, 1);
        for (Platform p : Platform.values())
            c.addView(button("Cari di " + p.label, v -> openUrl(p.searchUrl(q.getText().toString())), false));
        c.addView(button("Cari di Google", v -> openUrl(Platform.googleSearchUrl(q.getText().toString())), false));

        if (!store.notes.isEmpty() && lebar)
            kiri.addView(text("Catatan tersimpan ada di bawah isian catatan baru.", 15, REDUP, false));

        LinearLayout c2 = card(kanan, "Catatan riset baru");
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
            LinearLayout nc = card(kanan, n.topic.isEmpty() ? "Catatan" : n.topic);
            nc.addView(text(when(n.ts), 15, REDUP, false));
            if (!n.keywords.isEmpty()) nc.addView(text("Kata kunci: " + n.keywords, 16, TEKS, false));
            if (!n.notes.isEmpty()) nc.addView(text(n.notes, 16, TEKS, false));
            if (!n.links.isEmpty()) nc.addView(text(n.links, 15, DesainTer.TOSKA, false));
            nc.addView(button("Pakai sebagai bahan manual", v -> {
                manualTopic = n.topic; manualKeywords = n.keywords; manualNotes = n.notes;
                manualMode = true; screen = "siapkan"; render();
            }, true));
            nc.addView(tombolBahaya("Hapus catatan ini", v -> confirm("Hapus catatan riset ini?",
                    () -> { store.notes.remove(n); save(); render(); })));
        }
    }

    // ------------------------------------------------------------------ //
    // Riwayat
    // ------------------------------------------------------------------ //

    private static final String[][] FILTER_RIWAYAT = {
            {"semua", "Semua"}, {"siap", "Siap"}, {"dibuka", "Terkirim"},
            {"sudah", "Sudah"}, {"gagal", "Gagal"}};

    private void screenRiwayat(LinearLayout isi) {
        LinearLayout atas = new LinearLayout(this);
        atas.setOrientation(LinearLayout.VERTICAL);
        atas.setPadding(dp(20), dp(10), dp(20), 0);
        atas.addView(kartuAngkaRiwayat());
        List<String> labels = new ArrayList<>();
        int aktif = 0;
        for (int i = 0; i < FILTER_RIWAYAT.length; i++) {
            labels.add(FILTER_RIWAYAT[i][1]);
            if (FILTER_RIWAYAT[i][0].equals(filterRiwayat)) aktif = i;
        }
        pilTersegmentasi(atas, labels, aktif, lebar ? 5 : 5,
                pos -> { filterRiwayat = FILTER_RIWAYAT[pos][0]; render(); });
        isi.addView(atas);

        List<Store.HistoryEntry> tampil = new ArrayList<>();
        for (Store.HistoryEntry h : store.history)
            if (filterRiwayat.equals("semua") || h.status.id.equals(filterRiwayat)) tampil.add(h);

        if (tampil.isEmpty()) {
            LinearLayout kolom = kolomGulir(isi, 1f, dp(20), dp(20));
            LinearLayout c = card(kolom, store.history.isEmpty()
                    ? "Belum ada persiapan tersimpan" : "Tidak ada yang berstatus itu");
            c.addView(text(store.history.isEmpty()
                            ? "Siapkan satu video di layar Siapkan; catatannya akan tinggal di sini."
                            : "Coba pilihan Semua di atas.", 16, LEMBUT, false));
            return;
        }
        LinearLayout[] kolom;
        if (lebar) {
            LinearLayout baris = barisIsi(isi);
            kolom = new LinearLayout[]{kolomGulir(baris, 1f, dp(20), dp(8)),
                    kolomGulir(baris, 1f, dp(8), dp(20))};
        } else {
            kolom = new LinearLayout[]{kolomGulir(isi, 1f, dp(20), dp(20))};
        }
        for (int i = 0; i < tampil.size(); i++)
            kartuRiwayat(kolom[i % kolom.length], tampil.get(i));
    }

    /**
     * Cincin dan angka besar riwayat nyata.
     *
     * Persennya hanya dari entri yang berakhir — kamu tandai sudah diunggah,
     * atau gagal. "Antar terkirim ke sistem" tidak masuk penyebut dan tidak
     * pernah disebut berhasil, karena aplikasi tujuan tidak pernah melapor
     * balik.
     */
    private View kartuAngkaRiwayat() {
        HistoryStats s = HistoryStats.of(store.history);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(lebar ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        c.setBackground(DesainTer.kartu(this));
        c.setPadding(dp(22), dp(18), dp(22), dp(18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(14));
        c.setLayoutParams(lp);

        LinearLayout cincinBox = new LinearLayout(this);
        cincinBox.setOrientation(LinearLayout.VERTICAL);
        cincinBox.setGravity(Gravity.CENTER_HORIZONTAL);
        cincinBox.addView(text("Sudah diunggah, katamu", 14, REDUP, true));
        DesainTer.Cincin cincin = new DesainTer.Cincin(this, s.percent(),
                s.adaData() ? s.fraction() : "belum ada data");
        int ukuran = lebar ? dp(196) : dp(176);
        cincinBox.addView(cincin, new LinearLayout.LayoutParams(ukuran, ukuran));
        c.addView(cincinBox);

        LinearLayout angka = new LinearLayout(this);
        angka.setOrientation(LinearLayout.VERTICAL);
        angka.setPadding(lebar ? dp(28) : 0, lebar ? 0 : dp(10), 0, 0);
        LinearLayout baris1 = new LinearLayout(this);
        baris1.setOrientation(LinearLayout.HORIZONTAL);
        baris1.addView(angkaBesar(s.sudah, "Sudah diunggah (kata kamu)", DesainTer.BERHASIL),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        baris1.addView(angkaBesar(s.gagal, "Gagal", DesainTer.GAGAL),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        angka.addView(baris1);
        LinearLayout baris2 = new LinearLayout(this);
        baris2.setOrientation(LinearLayout.HORIZONTAL);
        baris2.addView(angkaBesar(s.terkirim, "Antar terkirim, belum kamu tandai", DesainTer.PERINGATAN),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        baris2.addView(angkaBesar(s.siap, "Siap, belum diantar", LEMBUT),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        angka.addView(baris2);
        angka.addView(text(s.adaData()
                        ? "Persennya " + s.fraction() + ". Yang belum kamu tandai tidak "
                                + "masuk hitungan, karena aplikasi tujuan tidak pernah "
                                + "melapor balik apakah ia menerima videonya."
                        : "Belum ada entri yang berakhir, jadi belum ada persen yang jujur. "
                                + "\"Antar terkirim\" saja tidak dihitung berhasil — tandai "
                                + "hasilnya di bawah sesudah kamu melihatnya sendiri.",
                15, REDUP, false));
        c.addView(angka, new LinearLayout.LayoutParams(
                lebar ? 0 : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return c;
    }

    private View angkaBesar(int nilai, String nama, int warna) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(0, dp(6), dp(14), dp(6));
        TextView n = text(String.valueOf(nilai), 38, TEKS, true);
        n.setPadding(0, 0, 0, 0);
        b.addView(n);
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        baris.setGravity(Gravity.CENTER_VERTICAL);
        View titik = new View(this);
        titik.setBackground(DesainTer.bentuk(this, warna, 0, 999));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(12), dp(12));
        tp.setMargins(0, 0, dp(8), 0);
        baris.addView(titik, tp);
        baris.addView(text(nama, 15, LEMBUT, false), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        b.addView(baris);
        return b;
    }

    private void kartuRiwayat(LinearLayout parent, Store.HistoryEntry h) {
        Platform p = Platform.byId(h.platformId);
        LinearLayout c = card(parent, p.label + (h.slotLabel.isEmpty() ? "" : " • " + h.slotLabel));
        c.addView(text(h.title.isEmpty() ? h.videoName : h.title, 18, TEKS, true));
        c.addView(text(h.videoName + "\n" + when(h.ts), 15, LEMBUT, false));
        int warna = h.status == Store.Status.GAGAL ? DesainTer.GAGAL
                : h.status == Store.Status.SUDAH ? DesainTer.BERHASIL
                : h.status == Store.Status.DIBUKA ? DesainTer.PERINGATAN : LEMBUT;
        int latar = h.status == Store.Status.GAGAL ? DesainTer.CHIP_MERAH
                : h.status == Store.Status.SUDAH ? DesainTer.CHIP_HIJAU
                : h.status == Store.Status.DIBUKA ? DesainTer.CHIP_KUNING : DesainTer.CEKUNG;
        // Warna tidak menggantikan kata: statusnya tertulis penuh.
        TextView st = text("Status: " + h.status.label
                + (h.failReason.isEmpty() ? "" : " — " + h.failReason), 16, warna, true);
        st.setBackground(DesainTer.bentuk(this, latar, 0, 16));
        st.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.setMargins(0, dp(6), 0, dp(6));
        st.setLayoutParams(sp);
        c.addView(st);
        if (!h.note.isEmpty() || !h.sourceUrl.isEmpty())
            rincian(c, "riwayat-" + h.id, "Rincian catatan ini",
                    (h.note.isEmpty() ? "" : h.note)
                            + (h.sourceUrl.isEmpty() ? ""
                                    : (h.note.isEmpty() ? "" : "\n\n") + "Video asli: " + h.sourceUrl));
        c.addView(button("Tandai sudah diunggah", v -> {
            store.mark(h.id, Store.Status.SUDAH, ""); save();
            kirimKabarKeluarga(h, Store.Status.SUDAH); render();
        }, h.status != Store.Status.SUDAH));
        c.addView(button("Tandai gagal", v -> {
            EditText reason = new EditText(this);
            reason.setHint("Sebabnya, misalnya aplikasi menolak format");
            reason.setTextColor(TEKS);
            reason.setHintTextColor(REDUP);
            reason.setTextSize(17);
            reason.setBackground(DesainTer.bentuk(this, DesainTer.CEKUNG, TEPI, 16));
            reason.setPadding(dp(16), dp(14), dp(16), dp(14));
            reason.setMinHeight(dp(56));
            new AlertDialog.Builder(this).setTitle("Gagal diunggah")
                    .setView(reason)
                    .setPositiveButton("Simpan", (d, w) -> {
                        store.mark(h.id, Store.Status.GAGAL, reason.getText().toString());
                        save(); kirimKabarKeluarga(h, Store.Status.GAGAL); render();
                    })
                    .setNegativeButton("Batal", null).show();
        }, false));
        c.addView(tombolBahaya("Hapus dari riwayat", v -> confirm("Hapus entri riwayat ini?",
                () -> { store.history.remove(h); save(); render(); })));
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

    /**
     * Pemilih folder resmi Android. TerUpload hanya mendapat izin baca untuk
     * folder yang dipilih pengguna sendiri — tidak ada izin penyimpanan luas,
     * dan tidak ada penebakan lokasi berkas.
     */
    private void pickFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, PICK_FOLDER);
    }

    /** Isi satu folder hasil: namanya, dan berkas-berkasnya menurut nama. */
    private static final class FolderListing {
        String folderName = "";
        final Map<String, Uri> files = new LinkedHashMap<>();
        List<String> names() { return new ArrayList<>(files.keySet()); }
    }

    private FolderListing listFolder(Uri tree) throws Exception {
        FolderListing out = new FolderListing();
        String treeId = DocumentsContract.getTreeDocumentId(tree);
        out.folderName = documentName(DocumentsContract.buildDocumentUriUsingTree(tree, treeId));
        if (out.folderName.isEmpty()) out.folderName = lastSegment(treeId);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId);
        String[] cols = {DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE};
        try (Cursor c = getContentResolver().query(children, cols, null, null, null)) {
            if (c == null) throw new IllegalArgumentException(
                    "Foldernya tidak bisa dibaca. Pilih ulang folder hasilnya.");
            while (c.moveToNext()) {
                String id = c.getString(0), name = c.getString(1), mime = c.getString(2);
                if (id == null || name == null) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) continue;
                out.files.put(name, DocumentsContract.buildDocumentUriUsingTree(tree, id));
            }
        }
        return out;
    }

    private String documentName(Uri u) {
        try (Cursor c = getContentResolver().query(u,
                new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        } catch (Exception ignored) {}
        return "";
    }

    private static String lastSegment(String documentId) {
        if (documentId == null) return "";
        String path = documentId.contains(":")
                ? documentId.substring(documentId.indexOf(':') + 1) : documentId;
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    /**
     * Folder asal sebuah berkas pilihan terpisah, bila Android memberitahukannya.
     *
     * Penyedia berkas bawaan menulis jalurnya di id dokumen
     * ("primary:Download/Kisah Yusuf [id]/film.mp4"), dan nama folder itu
     * bukti nyata untuk mencocokkan pasangan. Penyedia lain sering hanya
     * memberi nomor; kalau begitu jawabannya kosong, bukan tebakan.
     */
    private String parentFolderName(Uri u) {
        try {
            if (u == null || !DocumentsContract.isDocumentUri(this, u)) return "";
            String id = DocumentsContract.getDocumentId(u);
            if (id == null || !id.contains(":")) return "";
            String path = id.substring(id.indexOf(':') + 1);
            String[] parts = path.split("/");
            return parts.length >= 2 ? parts[parts.length - 2] : "";
        } catch (Exception e) {
            return "";
        }
    }

    private void onFolderPicked(Uri tree) {
        syncEdits();
        runWithLoading("Membaca isi folder hasil",
                progress -> listFolder(tree),
                hasil -> {
                    FolderListing listing = (FolderListing) hasil;
                    List<String> candidates = ResultFolder.metadataCandidates(listing.names());
                    List<String> videos = ResultFolder.videos(listing.names());
                    if (candidates.isEmpty() || videos.isEmpty()) {
                        lastStatusOk = false;
                        lastStatus = "Folder \"" + listing.folderName + "\" "
                                + (candidates.isEmpty()
                                        ? "tidak berisi metadata (*.metadata.json)"
                                        : "tidak berisi video")
                                + ". Isinya " + listing.files.size() + " berkas"
                                + (videos.isEmpty() ? "" : ", videonya " + String.join(", ", videos))
                                + ". Pilihan lamamu tidak diubah; pilih folder hasil "
                                + "TermuxTube atau TerClipper, atau pakai berkas satu-satu.";
                        render();
                        return;
                    }
                    if (candidates.size() == 1) {
                        loadFolderMetadata(listing, candidates.get(0));
                        return;
                    }
                    new AlertDialog.Builder(this)
                            .setTitle("Metadata mana di folder ini?")
                            .setItems(candidates.toArray(new String[0]),
                                    (d, w) -> loadFolderMetadata(listing, candidates.get(w)))
                            .setNegativeButton("Batal", null)
                            .show();
                },
                error -> { lastStatusOk = false; lastStatus = error; render(); });
    }

    private void loadFolderMetadata(FolderListing listing, String metadataFile) {
        runWithLoading("Membaca " + metadataFile,
                progress -> Metadata.parse(readText(listing.files.get(metadataFile), 2_000_000, progress)),
                hasil -> {
                    Metadata md = (Metadata) hasil;
                    List<String> videos = ResultFolder.videos(listing.names());
                    String chosen = ResultFolder.chooseVideo(md, videos);
                    if (chosen != null) {
                        finishFolder(listing, metadataFile, md, chosen);
                        return;
                    }
                    // Lebih dari satu kemungkinan dan metadata tidak menunjuk
                    // berkasnya: pengguna yang memilih, bukan urutan Android.
                    String[] labels = new String[videos.size()];
                    for (int i = 0; i < videos.size(); i++) {
                        String n = videos.get(i);
                        labels[i] = n + (VideoFormat.needsDeliveryConfirmation(n)
                                ? "  — kemungkinan ditolak platform"
                                : "  — MP4, paling aman");
                    }
                    new AlertDialog.Builder(this)
                            // AlertDialog tidak menampilkan pesan bersama daftar,
                            // jadi sebabnya ikut di judulnya.
                            .setTitle("Video mana? Metadata tidak menunjuk berkasnya, "
                                    + "foldernya berisi " + videos.size() + " video")
                            .setItems(labels, (d, w) ->
                                    finishFolder(listing, metadataFile, md, videos.get(w)))
                            .setNegativeButton("Batal", null)
                            .show();
                },
                error -> { lastStatusOk = false; lastStatus = error; render(); });
    }

    private void finishFolder(FolderListing listing, String metadataFile, Metadata md, String video) {
        videoUri = listing.files.get(video);
        videoName = video;
        videoFolderName = listing.folderName;
        videoFromFolder = true;
        videosInFolder = ResultFolder.videos(listing.names()).size();
        metadata = md;
        metadataName = metadataFile;
        metadataFolderName = listing.folderName;
        pairConfirmed = false;
        draft = null;
        draftFromMetadata = false;
        subtitleKeywords = "";
        folderSubtitleName = "";
        folderSubtitleUri = null;
        String sub = ResultFolder.chooseSubtitle(md, listing.names());
        if (sub != null) {
            folderSubtitleName = sub;
            folderSubtitleUri = listing.files.get(sub);
        }
        Pairing.Result r = pair();
        lastStatusOk = r != null && r.cocok();
        lastStatus = "Folder hasil terbaca: " + video + " dan " + metadataFile + ", "
                + md.titles.size() + " calon judul"
                + (sub == null ? "" : ", subtitle " + sub) + ". "
                + (r == null ? "" : r.headline())
                + (md.creditWarning.isEmpty() ? "" : " Kredit sumbernya hilang — lihat langkah 2.");
        render();
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { /* berkas sementara tetap bisa dipakai sesi ini */ }
        if (code == PICK_FOLDER) {
            onFolderPicked(u);
        } else if (code == PICK_VIDEO) {
            syncEdits();
            String note = adoptVideo(u, displayName(u), parentFolderName(u));
            lastStatusOk = true;
            lastStatus = "Video dipilih: " + videoName + "." + note;
            render();
        } else if (code == PICK_METADATA) {
            syncEdits();
            runWithLoading("Membaca metadata.json",
                    progress -> Metadata.parse(readText(u, 2_000_000, progress)),
                    hasil -> {
                        metadata = (Metadata) hasil;
                        metadataName = displayName(u);
                        metadataFolderName = parentFolderName(u);
                        // Metadata ini datang sendiri, jadi video yang sudah
                        // dipilih tidak lagi "dari folder yang sama" hanya
                        // karena dulu pernah begitu dengan metadata lain.
                        videoFromFolder = false;
                        videosInFolder = -1;
                        folderSubtitleUri = null;
                        folderSubtitleName = "";
                        pairConfirmed = false;
                        draft = null;
                        draftFromMetadata = false;
                        Pairing.Result r = pair();
                        lastStatusOk = r == null || r.cocok();
                        lastStatus = "Metadata terbaca: " + metadata.titles.size()
                                + " calon judul. "
                                + (r == null ? "Pilih videonya di langkah 1."
                                             : r.headline())
                                + (metadata.creditWarning.isEmpty() ? ""
                                        : " Kredit sumbernya hilang — lihat langkah 2.");
                        render();
                    },
                    error -> { lastStatusOk = false; lastStatus = error; render(); });
        } else if (code == PICK_SUBTITLE) {
            readSubtitle(u);
        }
    }

    private void readSubtitle(Uri u) {
        syncEdits();
        runWithLoading("Membaca subtitle dan mencari kata yang sering muncul",
                progress -> String.join(", ", TextComposer.topKeywords(
                        TextComposer.subtitleText(readText(u, 4_000_000, progress)), 10)),
                hasil -> {
                    subtitleKeywords = (String) hasil;
                    if (subtitleKeywords.isEmpty()) {
                        lastStatusOk = false;
                        lastStatus = "Tidak ada dialog yang terbaca dari berkas itu. "
                                + "TerUpload membaca SRT, VTT, dan ASS/SSA; kalau berkasnya "
                                + "salah satu dari itu, mungkin dialognya memang kosong.";
                    } else {
                        if (manualKeywords.isEmpty()) manualKeywords = subtitleKeywords;
                        lastStatusOk = true;
                        lastStatus = "Subtitle terbaca. Kata kuncinya sudah kusiapkan di langkah 2.";
                    }
                    render();
                },
                error -> { lastStatusOk = false; lastStatus = error; render(); });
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
        box.setBackground(DesainTer.bentuk(this, 0xFF16241D, TEPI, 24));
        box.setPadding(dp(26), dp(22), dp(26), dp(22));
        ProgressBar spin = new ProgressBar(this);
        spin.setIndeterminate(true);
        spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(DesainTer.TOSKA));
        box.addView(spin);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(DesainTer.LIMAU));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(DesainTer.CEKUNG));
        bar.setVisibility(View.GONE);
        box.addView(bar);
        TextView label = text(stage + "…", 18, TEKS, true);
        box.addView(label);
        TextView detail = text("Baru mulai. Isianmu aman, tidak diubah selama ini berjalan.",
                16, LEMBUT, false);
        box.addView(detail);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(box).setCancelable(false).create();
        if (dialog.getWindow() != null)
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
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

    private int dp(int v) { return DesainTer.dp(this, v); }

    private View jarak(int tinggi) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(tinggi)));
        return v;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setLineSpacing(dp(3), 1.08f);
        t.setPadding(0, dp(4), 0, dp(4));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextIsSelectable(true);
        return t;
    }

    /** Baris kolom yang mengisi sisa layar. */
    private LinearLayout barisIsi(LinearLayout isi) {
        LinearLayout baris = new LinearLayout(this);
        baris.setOrientation(LinearLayout.HORIZONTAL);
        isi.addView(baris, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return baris;
    }

    /**
     * Kolom yang tergulir sendiri. Tiap kolom punya gulirannya supaya langkah
     * di kiri tidak mendorong isian di kanan, dan sebaliknya.
     */
    private LinearLayout kolomGulir(LinearLayout induk, float berat, int padKiri, int padKanan) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout kolom = new LinearLayout(this);
        kolom.setOrientation(LinearLayout.VERTICAL);
        kolom.setPadding(padKiri, dp(10), padKanan, dp(36));
        sv.addView(kolom, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        boolean tegak = induk.getOrientation() == LinearLayout.VERTICAL;
        induk.addView(sv, new LinearLayout.LayoutParams(
                tegak ? ViewGroup.LayoutParams.MATCH_PARENT : 0,
                tegak ? 0 : ViewGroup.LayoutParams.MATCH_PARENT, berat));
        return kolom;
    }

    private LinearLayout card(LinearLayout parent, String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(DesainTer.kartu(this));
        c.setPadding(dp(20), dp(16), dp(20), dp(18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        c.setLayoutParams(lp);
        c.addView(text(title, 20, TEKS, true));
        if (parent != null) parent.addView(c);
        return c;
    }

    private TextView chip(String label, int warna, int latar) {
        TextView t = text(label, 13, warna, true);
        t.setBackground(DesainTer.bentuk(this, latar, 0, 999));
        t.setPadding(dp(14), dp(7), dp(14), dp(7));
        t.setTextIsSelectable(false);
        return t;
    }

    /**
     * Satu langkah Siapkan: kepala yang selalu terlihat (nomor, nama, ringkas
     * keadaannya, chip selesai/belum) dan isi di balik ketukan.
     *
     * Bawaan terbukanya mengikuti keadaan persiapan, jadi satu layar cukup
     * untuk melihat lima langkah sekaligus. Ketukan pengguna menang sampai
     * keadaan persiapannya berubah.
     *
     * @return wadah isinya, atau null bila langkahnya sedang tertutup.
     */
    private LinearLayout langkah(LinearLayout parent, String id, int nomor, String judul,
                                 String ringkas, boolean selesai, boolean bawaannyaBuka) {
        boolean buka = bukaManual.containsKey(id) ? bukaManual.get(id) : bawaannyaBuka;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(DesainTer.kartu(this));
        c.setPadding(dp(20), dp(10), dp(20), buka ? dp(18) : dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        c.setLayoutParams(lp);
        parent.addView(c);

        LinearLayout kepala = new LinearLayout(this);
        kepala.setOrientation(LinearLayout.HORIZONTAL);
        kepala.setGravity(Gravity.CENTER_VERTICAL);
        kepala.setMinimumHeight(dp(68));
        kepala.setClickable(true);
        kepala.setFocusable(true);
        kepala.setContentDescription("Langkah " + nomor + ", " + judul + ", "
                + (selesai ? "selesai" : "belum selesai") + ". Ketuk untuk "
                + (buka ? "menutup" : "membuka") + ".");
        kepala.setOnClickListener(v -> { bukaManual.put(id, !buka); render(); });

        TextView lingkaran = text(selesai ? "✓" : String.valueOf(nomor), 19,
                selesai ? DesainTer.LATAR : TEKS, true);
        lingkaran.setGravity(Gravity.CENTER);
        lingkaran.setPadding(0, 0, 0, 0);
        lingkaran.setTextIsSelectable(false);
        lingkaran.setBackground(selesai ? DesainTer.gradasi(this, 999)
                : DesainTer.bentuk(this, DesainTer.CEKUNG, TEPI, 999));
        kepala.addView(lingkaran, new LinearLayout.LayoutParams(dp(48), dp(48)));

        LinearLayout teks = new LinearLayout(this);
        teks.setOrientation(LinearLayout.VERTICAL);
        teks.setPadding(dp(16), dp(6), dp(10), dp(6));
        TextView j = text(nomor + ". " + judul, 20, TEKS, true);
        j.setPadding(0, 0, 0, 0);
        j.setTextIsSelectable(false);
        teks.addView(j);
        TextView r = text(ringkas, 15, LEMBUT, false);
        r.setPadding(0, dp(2), 0, 0);
        r.setMaxLines(2);
        r.setTextIsSelectable(false);
        teks.addView(r);
        kepala.addView(teks, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        kepala.addView(chip(selesai ? "SELESAI" : buka ? "TUTUP" : "BUKA",
                selesai ? DesainTer.BERHASIL : DesainTer.TOSKA,
                selesai ? DesainTer.CHIP_HIJAU : DesainTer.CEKUNG));
        c.addView(kepala);
        if (!buka) return null;
        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.setPadding(0, dp(6), 0, 0);
        c.addView(isi);
        return isi;
    }

    /** Penjelasan panjang di balik ketukan, bukan menghalangi langkahnya. */
    private void rincian(LinearLayout parent, String id, String label, String isi) {
        boolean buka = bukaManual.containsKey(id) && bukaManual.get(id);
        TextView t = text((buka ? "− " : "+ ") + label, 16, DesainTer.TOSKA, true);
        t.setTextIsSelectable(false);
        t.setClickable(true);
        t.setFocusable(true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(56));
        t.setOnClickListener(v -> { bukaManual.put(id, !buka); render(); });
        parent.addView(t);
        if (buka) {
            TextView badan = text(isi, 16, LEMBUT, false);
            badan.setBackground(DesainTer.bentuk(this, DesainTer.CEKUNG, 0, 16));
            badan.setPadding(dp(16), dp(12), dp(16), dp(12));
            parent.addView(badan);
        }
    }

    /**
     * Pil tersegmentasi untuk pilihan pendek, seperti gambar acuan: satu jalur
     * cekung, pilihan aktifnya bergradasi limau ke toska. Menggantikan
     * dropdown, yang di tablet hanya menyembunyikan pilihan yang muat.
     */
    private void pilTersegmentasi(LinearLayout parent, List<String> labels, int aktif,
                                  int perBaris, SimpleSelect.OnPos on) {
        for (int awal = 0; awal < labels.size(); awal += perBaris) {
            LinearLayout jalur = new LinearLayout(this);
            jalur.setOrientation(LinearLayout.HORIZONTAL);
            jalur.setBackground(DesainTer.bentuk(this, DesainTer.CEKUNG, TEPI, 999));
            jalur.setPadding(dp(5), dp(5), dp(5), dp(5));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(5), 0, dp(5));
            jalur.setLayoutParams(lp);
            int akhir = Math.min(labels.size(), awal + perBaris);
            for (int i = awal; i < akhir; i++) {
                final int pos = i;
                boolean ini = i == aktif;
                TextView pil = text(labels.get(i), 16, ini ? DesainTer.LATAR : LEMBUT, ini);
                pil.setGravity(Gravity.CENTER);
                pil.setTextIsSelectable(false);
                pil.setClickable(true);
                pil.setFocusable(true);
                pil.setPadding(dp(10), dp(8), dp(10), dp(8));
                if (ini) pil.setBackground(DesainTer.gradasi(this, 999));
                pil.setOnClickListener(v -> on.pos(pos));
                jalur.addView(pil, new LinearLayout.LayoutParams(0, dp(56), 1));
            }
            // Baris terakhir yang tidak penuh tidak meregangkan pilnya.
            for (int i = akhir - awal; i < perBaris; i++)
                jalur.addView(new View(this), new LinearLayout.LayoutParams(0, dp(56), 1));
            parent.addView(jalur);
        }
    }

    private Button button(String label, View.OnClickListener on, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setMinHeight(dp(58));
        b.setPadding(dp(20), dp(10), dp(20), dp(10));
        b.setBackground(primary ? DesainTer.gradasi(this, 18)
                : DesainTer.bentuk(this, DesainTer.CEKUNG, TEPI, 18));
        b.setTextColor(primary ? DesainTer.LATAR : TEKS);
        if (primary) b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setOnClickListener(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(5), 0, dp(5));
        b.setLayoutParams(lp);
        return b;
    }

    private Button tombolBahaya(String label, View.OnClickListener on) {
        Button b = button(label, on, false);
        b.setBackground(DesainTer.bentuk(this, DesainTer.CHIP_MERAH, 0, 18));
        b.setTextColor(DesainTer.GAGAL);
        return b;
    }

    private EditText field(LinearLayout parent, String hint, String value, int lines) {
        TextView label = text(hint, 14, REDUP, true);
        label.setPadding(0, dp(12), 0, dp(4));
        parent.addView(label);
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextSize(17);
        e.setTextColor(TEKS);
        e.setHintTextColor(REDUP);
        e.setMinLines(lines);
        e.setMinHeight(dp(58));
        e.setGravity(Gravity.TOP | Gravity.START);
        e.setBackground(DesainTer.bentuk(this, DesainTer.CEKUNG, TEPI, 16));
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(6));
        e.setLayoutParams(lp);
        parent.addView(e);
        return e;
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

    /** Panggilan balik posisi untuk pil tersegmentasi. */
    private static final class SimpleSelect {
        interface OnPos { void pos(int p); }
    }
}
