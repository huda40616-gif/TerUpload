package id.ulil.terupload;

import static org.junit.Assert.*;

import id.ulil.terupload.core.FamilyEvent;
import id.ulil.terupload.core.MiniJson;
import id.ulil.terupload.core.Platform;
import id.ulil.terupload.core.Store;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Kabar keluarga TerUpload: bentuk payload v1, kejujuran statusnya, dan
 * janji bahwa kabar yang hilang tidak mengganggu apa pun.
 *
 * Bentuk yang diuji di sini adalah kontrak kabar keluarga Ter
 * (KONTRAK-KABAR-DAN-AI.md): kolom wajib, batas panjang, JSON maksimal 6.000
 * byte, persen hanya bila nyata, dan aturan event_id. Aturan yang paling
 * penting bukan bentuknya melainkan isinya — pengantaran tidak pernah
 * dikabarkan sebagai pekerjaan yang selesai, karena TerIntegrasi menghitung
 * persen dari pekerjaan yang berakhir.
 */
public class FamilyEventTest {

    private static Store.HistoryEntry entry() {
        Store st = new Store();
        Store.HistoryEntry h = st.addHistory("film [YGTBEXqt3rs].mp4",
                "content://com.android.externalstorage.documents/document/primary%3ADownloads%2Ffilm.mp4",
                Platform.YOUTUBE, "Kanal utama (@ulil)", "Judul film Arab",
                "https://www.youtube.com/watch?v=YGTBEXqt3rs", Store.Status.SIAP);
        h.familyJobId = "YGTBEXqt3rs";
        return h;
    }

    private static Map<String, Object> payload(Store.Status s) {
        return FamilyEvent.payload(entry(), s, 1766145600000L, "evt-1");
    }

    // ---- bentuk payload v1 -------------------------------------------- //

    @Test public void payloadMemuatKolomWajibKontrakPersis() {
        for (Store.Status s : Store.Status.values()) {
            Map<String, Object> p = payload(s);
            assertEquals(1L, ((Number) p.get("v")).longValue());
            assertEquals("terupload", p.get("app"));
            assertEquals("upload", p.get("job_kind"));
            assertEquals("YGTBEXqt3rs", p.get("job_id"));
            assertEquals("evt-1", p.get("event_id"));
            assertEquals(1766145600000L, ((Number) p.get("ts")).longValue());
            assertTrue("state di luar daftar kontrak: " + p.get("state"),
                    Arrays.asList("running", "done", "failed", "info").contains(p.get("state")));
            for (String wajib : new String[]{"v", "event_id", "app", "job_id", "state",
                    "stage", "percent", "message", "ts", "job_kind"})
                assertTrue("kolom wajib " + wajib + " hilang", p.containsKey(wajib));
            assertFalse(((String) p.get("stage")).isEmpty());
            assertTrue(((String) p.get("stage")).length() <= 120);
            assertTrue(((String) p.get("message")).length() <= 400);
            assertTrue(((String) p.get("job_id")).length() <= 200);
            assertTrue(((String) p.get("event_id")).length() <= 200);
            assertTrue(((String) p.get("title")).length() <= 160);
            // Kolom di luar kontrak tidak dikarang: penerima memang mengabaikannya,
            // tapi payload yang bersih juga tidak membawa data yang tidak perlu.
            assertTrue(new LinkedHashSet<>(Arrays.asList("v", "event_id", "app", "job_id",
                    "state", "stage", "percent", "message", "ts", "job_kind", "title",
                    "result_path", "outputs", "parent_job_id")).containsAll(p.keySet()));
        }
    }

    @Test public void base64BisaDibacaBalikSebagaiJsonYangSama() {
        Map<String, Object> p = payload(Store.Status.DIBUKA);
        String decoded = new String(Base64.getDecoder().decode(FamilyEvent.base64(p)),
                StandardCharsets.UTF_8);
        Map<String, Object> back = MiniJson.parseObject(decoded);
        assertEquals(p.get("job_id"), back.get("job_id"));
        assertEquals(p.get("state"), back.get("state"));
        assertTrue("percent harus null di JSON-nya, bukan hilang",
                back.containsKey("percent") && back.get("percent") == null);
        assertTrue(decoded.getBytes(StandardCharsets.UTF_8).length <= FamilyEvent.MAX_BYTES);
    }

    @Test public void judulDanPesanRaksasaTetapDiBawahBatasKontrak() {
        Store.HistoryEntry h = entry();
        StringBuilder panjang = new StringBuilder();
        // Aksara Arab dan emoji: byte UTF-8-nya jauh lebih banyak daripada
        // jumlah hurufnya, dan pemotongannya tidak boleh membelah surrogate.
        for (int i = 0; i < 900; i++) panjang.append("فيلم عربي 🎬 ");
        h.title = panjang.toString();
        h.note = panjang.toString();
        h.slotLabel = panjang.toString();
        h.failReason = panjang.toString();
        h.familyJobId = panjang.toString();
        for (Store.Status s : Store.Status.values()) {
            Map<String, Object> p = FamilyEvent.payload(h, s, 1L, null);
            String json = FamilyEvent.json(p);
            assertTrue(s + ": " + json.getBytes(StandardCharsets.UTF_8).length + " byte",
                    json.getBytes(StandardCharsets.UTF_8).length <= 6000);
            assertTrue(((String) p.get("message")).length() <= 400);
            assertTrue(((String) p.get("job_id")).length() <= 200);
            MiniJson.parseObject(json);   // tidak melempar
            for (Object v : p.values())
                if (v instanceof String)
                    for (int i = 0; i < ((String) v).length(); i++)
                        assertFalse("surrogate yatim di " + s,
                                Character.isHighSurrogate(((String) v).charAt(i))
                                        && (i + 1 >= ((String) v).length()
                                        || !Character.isLowSurrogate(((String) v).charAt(i + 1))));
        }
    }

    @Test public void payloadTidakMembawaDataAkunAtauUriVideo() {
        Store.HistoryEntry h = entry();
        h.note = "Intent antar dikirim ke YouTube dan sistem Android menerimanya.";
        for (Store.Status s : Store.Status.values()) {
            String json = FamilyEvent.json(FamilyEvent.payload(h, s, 1L, null));
            assertFalse("URI video tidak berguna di aplikasi lain", json.contains("content://"));
            assertFalse(json.contains("watch?v="));
            for (String rahasia : new String[]{"password", "token", "cookie", "api_key",
                    "kata_sandi", "authorization"})
                assertFalse(rahasia, json.toLowerCase().contains(rahasia));
            assertFalse(json.contains("result_path"));
            assertFalse(json.contains("outputs"));
        }
    }

    // ---- kejujuran status --------------------------------------------- //

    @Test public void pengantaranBukanUnggahanBerhasil() {
        // Inti pekerjaan ini. job_kind upload memang ikut persen menurut
        // kontrak, tapi persen itu hanya menghitung pekerjaan yang berakhir,
        // jadi "running" inilah yang menjaga pengantaran tetap di luar
        // penyebutnya.
        Map<String, Object> dibuka = payload(Store.Status.DIBUKA);
        assertEquals("running", dibuka.get("state"));
        assertEquals("Antar ke aplikasi resmi", dibuka.get("stage"));
        assertEquals("running", payload(Store.Status.SIAP).get("state"));
        for (Store.Status s : new Store.Status[]{Store.Status.SIAP, Store.Status.DIBUKA}) {
            String pesan = (String) payload(s).get("message");
            assertFalse(s + " mengaku selesai: " + pesan,
                    pesan.toLowerCase().contains("sudah diunggah ke"));
        }
    }

    @Test public void hanyaTandaUlilYangMengakhiriPekerjaan() {
        assertEquals("done", payload(Store.Status.SUDAH).get("state"));
        assertEquals("failed", payload(Store.Status.GAGAL).get("state"));
        assertTrue(((String) payload(Store.Status.SUDAH).get("message"))
                .contains("Ulil menandai"));
        assertTrue(((String) payload(Store.Status.SUDAH).get("message"))
                .contains("tidak melihat unggahannya sendiri"));
        Store.HistoryEntry h = entry();
        h.failReason = "saya batalkan, formatnya ditolak";
        String pesan = (String) FamilyEvent.payload(h, Store.Status.GAGAL, 1L, null)
                .get("message");
        assertTrue("sebab dari ulil harus ikut, termasuk pembatalan",
                pesan.contains("saya batalkan, formatnya ditolak"));
    }

    @Test public void catatanPemilihBagikanTidakDiratakan() {
        Store.HistoryEntry h = entry();
        h.note = "Pemilih bagikan Android ditampilkan karena aplikasi YouTube belum "
                + "terpasang. TerUpload tidak tahu aplikasi mana yang kamu pilih, atau "
                + "apakah kamu membatalkannya.";
        String pesan = (String) FamilyEvent.payload(h, Store.Status.DIBUKA, 1L, null)
                .get("message");
        assertTrue(pesan, pesan.contains("tidak tahu aplikasi mana"));
        assertTrue(pesan, pesan.contains("membatalkannya"));
        assertTrue("platform dan slot tetap disebut", pesan.contains("Kanal utama"));
    }

    @Test public void persenSelaluNullKarenaTidakTerukur() {
        for (Store.Status s : Store.Status.values())
            assertNull(s + " mengarang persen", payload(s).get("percent"));
    }

    @Test public void simpanSiapSesudahDiantarTidakMengulangPengantaranLama() {
        Store.HistoryEntry h = entry();
        h.status = Store.Status.DIBUKA;
        h.note = "Intent antar dikirim ke YouTube.";
        Map<String, Object> p = FamilyEvent.payload(h, Store.Status.SIAP, 9L, null);
        assertEquals("Persiapan unggah", p.get("stage"));
        assertEquals("running", p.get("state"));
    }

    // ---- identitas pekerjaan dan deduplikasi --------------------------- //

    @Test public void satuPekerjaanDariSiapSampaiTandaUlil() {
        Store.HistoryEntry h = entry();
        for (Store.Status s : Store.Status.values())
            assertEquals("YGTBEXqt3rs",
                    FamilyEvent.payload(h, s, 1L, null).get("job_id"));
    }

    @Test public void tiapKabarPunyaEventIdSendiri() {
        Store.HistoryEntry h = entry();
        String a = (String) FamilyEvent.payload(h, Store.Status.DIBUKA, 1L, null).get("event_id");
        String b = (String) FamilyEvent.payload(h, Store.Status.DIBUKA, 2L, null).get("event_id");
        assertFalse("percobaan lagi adalah kabar baru yang berhak tercatat", a.equals(b));
        assertFalse(a.isEmpty());
        // Pengiriman ulang memakai payload yang sama, jadi event_id-nya sama
        // dan penerima membuang salinannya.
        Map<String, Object> p = FamilyEvent.payload(h, Store.Status.SUDAH, 3L, null);
        assertEquals(FamilyEvent.base64(p), FamilyEvent.base64(p));
    }

    @Test public void idVideoHanyaDariPasanganYangBisaDipercaya() {
        assertEquals("abc", FamilyEvent.videoJobId("abc", "Folder [abc]", true, false));
        assertEquals("abc", FamilyEvent.videoJobId("abc", "Folder lain", false, true));
        assertEquals("", FamilyEvent.videoJobId("abc", "Folder [abc]", false, false));
        // Metadata lama tanpa video_id: nama folder, sama seperti pemindai
        // TerIntegrasi, tapi hanya bila pasangannya terbukti.
        assertEquals("Folder lama", FamilyEvent.videoJobId("", "Folder lama", true, false));
        assertEquals("", FamilyEvent.videoJobId("", "Folder lama", false, true));
        assertEquals("", FamilyEvent.videoJobId(null, null, true, true));
    }

    @Test public void persiapanManualDanEntriLamaMemakaiIdEntrinya() {
        Store st = new Store();
        Store.HistoryEntry h = st.addHistory("klip.mp4", "content://x/1", Platform.TIKTOK,
                "", "Klip", "", Store.Status.SIAP);
        assertEquals(h.id, FamilyEvent.jobId(h));
        // Entri lama tanpa family_job_id tetap terbaca, dan id-nya tetap sama
        // sesudah disimpan dan dibaca lagi, jadi tandanya tidak jadi pekerjaan
        // kedua.
        Store lama = Store.fromJson("{\"version\":1,\"history\":[{\"id\":\"entri-lama\","
                + "\"video_name\":\"a.mp4\",\"platform\":\"youtube\",\"status\":\"dibuka\"}]}");
        assertEquals("entri-lama", FamilyEvent.jobId(lama.history.get(0)));
        assertEquals("entri-lama",
                FamilyEvent.jobId(Store.fromJson(lama.toJson()).history.get(0)));
    }

    @Test public void idVideoTersimpanSupayaTandaBelakanganTetapBertemu() {
        Store st = new Store();
        Store.HistoryEntry h = st.addHistory("film.mp4", "content://x/2", Platform.YOUTUBE,
                "Kanal utama", "Judul", "", Store.Status.DIBUKA, "Intent antar dikirim.");
        h.familyJobId = "YGTBEXqt3rs";
        Store back = Store.fromJson(st.toJson());
        assertEquals("YGTBEXqt3rs", back.history.get(0).familyJobId);
        back.mark(h.id, Store.Status.SUDAH, "");
        assertEquals("YGTBEXqt3rs", FamilyEvent.payload(back.history.get(0),
                Store.Status.SUDAH, 1L, null).get("job_id"));
    }

    // ---- kabar yang hilang tidak mengganggu ---------------------------- //

    @Test public void terintegrasiTidakAdaTidakMenggangguApaPun() {
        Store st = new Store();
        Store.HistoryEntry h = st.addHistory("film.mp4", "content://x/3", Platform.YOUTUBE,
                "Kanal utama", "Judul", "", Store.Status.DIBUKA, "Intent antar dikirim.");
        String sebelum = st.toJson();
        // Broadcast ke paket yang belum terpasang tidak sampai ke mana pun di
        // Android, dan sistem yang menolaknya melempar. Keduanya harus
        // berakhir sama di sini: tidak ada yang berubah, tidak ada yang lepas.
        assertFalse(FamilyEvent.sendQuietly(h, Store.Status.DIBUKA,
                (a, p, b) -> { throw new SecurityException("paket tidak ada"); }));
        assertFalse(FamilyEvent.sendQuietly(h, Store.Status.DIBUKA,
                (a, p, b) -> { throw new Error("sistem menolak"); }));
        assertFalse(FamilyEvent.sendQuietly(null, Store.Status.DIBUKA, (a, p, b) -> {}));
        assertFalse(FamilyEvent.sendQuietly(h, null, (a, p, b) -> {}));
        assertFalse(FamilyEvent.sendQuietly(h, Store.Status.DIBUKA, null));
        assertEquals("riwayat ulil tidak boleh tersentuh kabar yang gagal",
                sebelum, st.toJson());
        // Dan pekerjaan berikutnya tetap jalan seperti biasa.
        st.mark(h.id, Store.Status.SUDAH, "");
        assertEquals(Store.Status.SUDAH, st.history.get(0).status);
    }

    @Test public void broadcastMengarahKePaketTerintegrasiDenganSatuExtra() {
        List<String[]> terkirim = new ArrayList<>();
        assertTrue(FamilyEvent.sendQuietly(entry(), Store.Status.SIAP,
                (a, p, b) -> terkirim.add(new String[]{a, p, b})));
        assertEquals(1, terkirim.size());
        assertEquals("id.ulil.terintegrasi.FAMILY_EVENT", terkirim.get(0)[0]);
        assertEquals("id.ulil.terintegrasi", terkirim.get(0)[1]);
        assertEquals("payload_b64", FamilyEvent.EXTRA);
        assertTrue("payload kepanjangan untuk penerima",
                terkirim.get(0)[2].length() <= 24000);
        Map<String, Object> back = MiniJson.parseObject(new String(
                Base64.getDecoder().decode(terkirim.get(0)[2]), StandardCharsets.UTF_8));
        assertEquals("running", back.get("state"));
    }

    @Test public void kabarTidakMenambahIzinInternetAtauTermux() throws Exception {
        File root = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (root != null && !new File(root, "app/src/main/AndroidManifest.xml").isFile())
            root = root.getParentFile();
        assertNotNull(root);
        String manifest = new String(Files.readAllBytes(
                new File(root, "app/src/main/AndroidManifest.xml").toPath()),
                StandardCharsets.UTF_8);
        assertFalse(manifest.contains("INTERNET"));
        assertFalse(manifest.toLowerCase().contains("accessibility"));
        assertEquals("tetap satu izin, panel melayang pilihan", 1,
                manifest.split("<uses-permission").length - 1);
        // Broadcast tidak butuh <queries> dan tidak butuh penerima sendiri:
        // TerUpload cuma mengabari, ia tidak menerima perintah dari mana pun.
        assertFalse(manifest.contains("<receiver"));
        String main = new String(Files.readAllBytes(new File(root,
                "app/src/main/java/id/ulil/terupload/MainActivity.java").toPath()),
                StandardCharsets.UTF_8);
        assertTrue(main.contains("sendBroadcast"));
        assertTrue("sakelar AI harus menunjuk TerIntegrasi",
                main.contains("sakelarnya ada di TerIntegrasi"));
        for (String terlarang : new String[]{"com.termux", "HttpURLConnection",
                "GEMINI_API_KEY", "OPENROUTER_API_KEY", "ter_ai"})
            assertFalse("TerUpload tidak boleh mendapat " + terlarang,
                    main.contains(terlarang));
        assertFalse(new File(root, "app/src/main/assets").exists());
    }
}
