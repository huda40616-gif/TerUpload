package id.ulil.terupload;

import static org.junit.Assert.*;

import id.ulil.terupload.core.Metadata;
import id.ulil.terupload.core.MiniJson;
import id.ulil.terupload.core.Platform;
import id.ulil.terupload.core.Store;
import id.ulil.terupload.core.TextComposer;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class CoreTest {

    private static String metadataJson(String orientation, String duration, String description) {
        return "{\"version\":1,\"job_id\":\"job_1\",\"video_id\":\"YGTBEXqt3rs\",\"status\":\"ok\","
                + "\"error\":\"\",\"titles\":[\"Kisah Yusuf dan Saudara-saudaranya\",\"Yusuf Dibuang ke Sumur\","
                + "\"Sabar Yusuf Berbuah Istana\"],\"description\":\"" + description + "\","
                + "\"hashtags\":[\"#FilmArab\",\"#SubtitleIndonesia\",\"#shorts\",\"#KisahNabi\"],"
                + "\"source_url\":\"https://www.youtube.com/watch?v=YGTBEXqt3rs\","
                + "\"original_title\":\"فيلم يوسف\",\"duration_sec\":" + duration + ","
                + "\"width\":1080,\"height\":1920,\"orientation\":\"" + orientation + "\","
                + "\"output_kind\":\"softsub\",\"metadata_json_path\":\"/x/metadata.json\","
                + "\"metadata_txt_path\":\"/x/metadata.txt\",\"ts\":1797635787}";
    }

    // --- JSON ---
    @Test public void jsonRoundTripWithEscapesAndUnicode() {
        Map<String, Object> m = MiniJson.parseObject(
                "{\"a\":\"baris\\nsatu \\\"kutip\\\" \\u0641\\u064a\\u0644\\u0645\",\"b\":[1,2.5,null,true],\"c\":{}}");
        assertEquals("baris\nsatu \"kutip\" فيلم", m.get("a"));
        Map<String, Object> again = MiniJson.parseObject(MiniJson.write(m));
        assertEquals(m.get("a"), again.get("a"));
        assertEquals(m.get("b").toString(), again.get("b").toString());
    }

    @Test(expected = IllegalArgumentException.class)
    public void jsonRusakDitolak() { MiniJson.parseObject("{\"a\":"); }

    @Test(expected = IllegalArgumentException.class)
    public void jsonSisaTeksDitolak() { MiniJson.parse("{} sampah"); }

    // --- kontrak metadata ---
    @Test public void bacaKontrakTermuxTubeV1() {
        Metadata md = Metadata.parse(metadataJson("portrait", "95.0", "Ringkasan film."));
        assertEquals(1, md.version);
        assertEquals(3, md.titles.size());
        assertEquals("YGTBEXqt3rs", md.videoId);
        assertEquals(Integer.valueOf(1080), md.width);
        assertTrue(md.qualifiesForShorts());
        assertTrue(md.summaryLine().contains("potret"));
        assertEquals("", md.warning);
    }

    @Test public void shortsHanyaPotretPendekYangDiketahui() {
        assertFalse(Metadata.parse(metadataJson("landscape", "95", "x")).qualifiesForShorts());
        assertFalse(Metadata.parse(metadataJson("portrait", "7200", "x")).qualifiesForShorts());
        assertFalse("durasi tak diketahui bukan durasi pendek",
                Metadata.parse(metadataJson("portrait", "null", "x")).qualifiesForShorts());
    }

    @Test public void metadataGagalDitolakDenganSebabnya() {
        try {
            Metadata.parse("{\"version\":1,\"status\":\"failed\",\"error\":\"kuota habis\"}");
            fail();
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("kuota habis"));
        }
    }

    @Test public void metadataKosongDanBukanJsonDitolak() {
        assertThrows(IllegalArgumentException.class,
                () -> Metadata.parse("{\"version\":1,\"status\":\"ok\",\"titles\":[],\"description\":\"\"}"));
        assertThrows(IllegalArgumentException.class, () -> Metadata.parse("ini bukan json"));
    }

    @Test public void versiLebihBaruDibacaDenganPeringatan() {
        Metadata md = Metadata.parse("{\"version\":2,\"status\":\"ok\",\"titles\":[\"Judul\"],\"description\":\"d\"}");
        assertEquals("Judul", md.titles.get(0));
        assertTrue(md.warning.contains("versi 2"));
    }

    // --- penyesuaian per platform ---
    @Test public void youtubePunyaJudulTerpisahDanShorts() {
        Metadata md = Metadata.parse(metadataJson("portrait", "95",
                "Ringkasan.\\n\\nVideo asli: https://www.youtube.com/watch?v=YGTBEXqt3rs"));
        TextComposer.Draft d = TextComposer.fromMetadata(md, Platform.YOUTUBE, null);
        assertEquals("Kisah Yusuf dan Saudara-saudaranya", d.title);
        assertTrue(d.hashtags.contains("#shorts"));
        assertTrue(d.captionText().contains("Video asli: https://www.youtube.com/watch?v=YGTBEXqt3rs"));
        assertEquals("kredit tidak boleh dobel", 1,
                d.captionText().split("Video asli:").length - 1);
        assertTrue(d.withinLimit());
        assertEquals(3, d.titleCandidates.size());
    }

    @Test public void shortsDibuangDiPlatformLainDanFilmPanjang() {
        Metadata pendek = Metadata.parse(metadataJson("portrait", "95", "Ringkasan."));
        assertFalse(TextComposer.fromMetadata(pendek, Platform.TIKTOK, null).hashtags.contains("#shorts"));
        Metadata film = Metadata.parse(metadataJson("landscape", "7200", "Ringkasan."));
        assertFalse(TextComposer.fromMetadata(film, Platform.YOUTUBE, null).hashtags.contains("#shorts"));
    }

    @Test public void platformSatuKolomMenaruhJudulDiBarisPertama() {
        Metadata md = Metadata.parse(metadataJson("portrait", "95", "Ringkasan ceritanya."));
        TextComposer.Draft d = TextComposer.fromMetadata(md, Platform.TIKTOK, null);
        assertTrue(d.body.startsWith("Kisah Yusuf"));
        assertEquals(d.captionText(), d.allText());
    }

    @Test public void xMuat280DanKreditTetapAda() {
        String panjang = String.join(" ", java.util.Collections.nCopies(200, "cerita"));
        Metadata md = Metadata.parse(metadataJson("landscape", "7200", panjang));
        TextComposer.Draft d = TextComposer.fromMetadata(md, Platform.X, null);
        assertTrue("panjang=" + d.captionLength(), d.captionLength() <= 280);
        assertTrue(d.captionText().contains("https://www.youtube.com/watch?v=YGTBEXqt3rs"));
        assertTrue(d.hashtags.size() <= 3);
        assertTrue(d.withinLimit());
    }

    @Test public void semuaPlatformMuatBatasnyaUntukDeskripsiRaksasa() {
        String panjang = String.join(" ", java.util.Collections.nCopies(3000, "panjang"));
        Metadata md = Metadata.parse(metadataJson("landscape", "7200", panjang));
        for (Platform p : Platform.values()) {
            TextComposer.Draft d = TextComposer.fromMetadata(md, p, null);
            assertTrue(p.label + " " + d.captionLength() + "/" + p.captionLimit, d.withinLimit());
            assertTrue(p.label + " kehilangan kredit", d.captionText().contains("YGTBEXqt3rs"));
        }
    }

    @Test public void templatAkunIkutTanpaDobel() {
        Store st = new Store();
        Store.AccountSlot slot = st.addSlot(Platform.YOUTUBE, "Kanal utama", "@ulil",
                "Terima kasih sudah menonton.", "#FilmArab #KanalUlil", "");
        Metadata md = Metadata.parse(metadataJson("landscape", "7200", "Ringkasan."));
        TextComposer.Draft d = TextComposer.fromMetadata(md, Platform.YOUTUBE, slot);
        assertTrue(d.body.contains("Terima kasih sudah menonton."));
        assertTrue(d.hashtags.contains("#KanalUlil"));
        long filmArab = d.hashtags.stream().filter(h -> h.equalsIgnoreCase("#FilmArab")).count();
        assertEquals(1, filmArab);
    }

    @Test public void hashtagDibersihkanDidedupeDibatasi() {
        List<String> h = TextComposer.cleanHashtags(
                Arrays.asList("film arab", "#FilmArab", "  ", "#kisah-nabi!", "#a", "#b", "#c", "#d"),
                Platform.X, false);
        assertEquals(3, h.size());
        assertEquals("#filmArab", h.get(0));
        assertEquals("#kisahNabi", h.get(1));
    }

    @Test public void pemotonganDiBatasKata() {
        String t = TextComposer.truncateWords("satu dua tiga empat lima enam tujuh", 15);
        assertTrue(t.length() <= 15);
        assertTrue(t.endsWith("…"));
        assertFalse(t.contains("empa…"));
        assertEquals("pendek", TextComposer.truncateWords("pendek", 15));
    }

    // --- jalur manual ---
    @Test public void manualMenghasilkanTigaJudulBerbedaDanKredit() {
        TextComposer.Draft d = TextComposer.fromManual(
                "Film Arab tentang kesabaran seorang ibu",
                "film arab, kesabaran, ibu, film arab",
                "Adegan akhirnya menyentuh.", "Kenapa ibu ini tidak pernah membalas",
                "https://www.youtube.com/watch?v=abc", Platform.YOUTUBE, null);
        assertEquals(3, d.titleCandidates.size());
        assertEquals(3, new java.util.HashSet<>(d.titleCandidates).size());
        for (String t : d.titleCandidates) assertTrue(t, t.length() <= 69);
        assertTrue(d.body.contains("Adegan akhirnya menyentuh."));
        assertTrue(d.body.contains("Video asli: https://www.youtube.com/watch?v=abc"));
        assertTrue(d.hashtags.contains("#filmArab"));
        assertTrue(d.withinLimit());
    }

    @Test public void manualTanpaTopikDitolak() {
        assertThrows(IllegalArgumentException.class,
                () -> TextComposer.fromManual(" ", "a", "", "", "", Platform.YOUTUBE, null));
    }

    @Test public void manualUntukXMuatBatas() {
        TextComposer.Draft d = TextComposer.fromManual(
                String.join(" ", java.util.Collections.nCopies(40, "topik")),
                "film arab, kisah, sabar, ibu, doa", String.join(" ", java.util.Collections.nCopies(100, "catatan")),
                "", "https://www.youtube.com/watch?v=abc", Platform.X, null);
        assertTrue(d.withinLimit());
        assertTrue(d.captionText().contains("watch?v=abc"));
    }

    // --- subtitle ---
    @Test public void subtitleDibersihkanDanKataKuncinya() {
        String srt = "1\n00:00:01,000 --> 00:00:03,000\n<i>Yusuf</i> pergi ke istana\n\n"
                + "2\n00:00:04,000 --> 00:00:06,000\nIstana itu milik Yusuf dan saudaranya\n\n"
                + "3\n00:00:07,000 --> 00:00:09,000\nYusuf memaafkan saudaranya di istana\n";
        String teks = TextComposer.subtitleText(srt);
        assertFalse(teks.contains("-->"));
        assertFalse(teks.contains("<i>"));
        List<String> k = TextComposer.topKeywords(teks, 5);
        assertEquals("istana", k.get(0));
        assertTrue(k.contains("yusuf"));
        assertFalse(k.contains("dan"));
    }

    // --- slot akun, riwayat, catatan ---
    @Test public void limaSlotPerPlatformSlotKeenamDitolak() {
        Store st = new Store();
        for (int i = 1; i <= 5; i++) st.addSlot(Platform.TIKTOK, "Akun " + i, "", "", "", "");
        assertThrows(IllegalArgumentException.class,
                () -> st.addSlot(Platform.TIKTOK, "Akun 6", "", "", "", ""));
        st.addSlot(Platform.YOUTUBE, "Kanal", "", "", "", "");   // platform lain tetap boleh
        assertEquals(5, st.slotsFor(Platform.TIKTOK).size());
        assertThrows(IllegalArgumentException.class,
                () -> st.addSlot(Platform.YOUTUBE, " ", "", "", "", ""));
    }

    @Test public void slotTidakMenyimpanKredensial() {
        Store st = new Store();
        st.addSlot(Platform.YOUTUBE, "Kanal", "@ulil", "penutup", "#a", "catatan");
        String json = st.toJson().toLowerCase();
        for (String terlarang : new String[]{"password", "token", "cookie", "secret", "api_key"})
            assertFalse(terlarang, json.contains(terlarang));
    }

    @Test public void riwayatTidakDigandakanDanStatusJujur() {
        Store st = new Store();
        Store.HistoryEntry h = st.addHistory("film.mkv", "content://v/1", Platform.YOUTUBE,
                "Kanal", "Judul", "https://y/1", Store.Status.SIAP);
        Store.HistoryEntry lagi = st.addHistory("film.mkv", "content://v/1", Platform.YOUTUBE,
                "Kanal", "Judul baru", "https://y/1", Store.Status.DIBUKA);
        assertSame(h, lagi);
        assertEquals(1, st.history.size());
        assertEquals(Store.Status.DIBUKA, h.status);
        assertEquals("Judul baru", h.title);
        st.mark(h.id, Store.Status.GAGAL, "aplikasi menolak format");
        assertEquals("aplikasi menolak format", h.failReason);
        st.mark(h.id, Store.Status.SUDAH, "sisa sebab lama");
        assertEquals("", h.failReason);
        // sesudah ditandai pengguna, persiapan baru adalah entri baru
        st.addHistory("film.mkv", "content://v/1", Platform.YOUTUBE, "Kanal", "Lagi", "", Store.Status.SIAP);
        assertEquals(2, st.history.size());
    }

    @Test public void catatanLokalBolakBalik() {
        Store st = new Store();
        st.addSlot(Platform.INSTAGRAM, "IG utama", "@ulil", "penutup", "#reels #filmarab", "khusus klip");
        st.addHistory("klip.mp4", "content://v/2", Platform.INSTAGRAM, "IG utama", "Judul",
                "https://y/2", Store.Status.DIBUKA);
        Store.ResearchNote n = new Store.ResearchNote();
        n.topic = "film arab sedih"; n.keywords = "sabar, ibu"; n.links = "https://contoh"; n.notes = "judul pendek menang";
        st.notes.add(n);
        Store kembali = Store.fromJson(st.toJson());
        assertEquals(1, kembali.slots.size());
        assertEquals("@ulil", kembali.slots.get(0).handle);
        assertEquals(Arrays.asList("#reels", "#filmarab"), kembali.slots.get(0).defaultHashtags);
        assertEquals(Store.Status.DIBUKA, kembali.history.get(0).status);
        assertEquals("judul pendek menang", kembali.notes.get(0).notes);
        assertEquals(0, Store.fromJson("").slots.size());
    }

    @Test public void alamatPencarianRiset() {
        assertEquals("https://www.youtube.com/results?search_query=film%20arab%20sedih",
                Platform.YOUTUBE.searchUrl("film arab sedih"));
        assertTrue(Platform.TIKTOK.searchUrl("kisah nabi").startsWith("https://www.tiktok.com/search?q="));
        assertEquals("https://t.me/s/kanalku", Platform.TELEGRAM.searchUrl("@kanalku"));
        assertTrue(Platform.googleSearchUrl("a&b").contains("a%26b"));
    }

    @Test public void paketAplikasiResmiTerdaftar() {
        assertEquals("com.google.android.youtube", Platform.YOUTUBE.packages[0]);
        assertTrue(Arrays.asList(Platform.TIKTOK.packages).contains("com.zhiliaoapp.musically"));
        assertEquals(6, Platform.values().length);
        for (Platform p : Platform.values()) assertTrue(p.packages.length >= 1);
    }
}
