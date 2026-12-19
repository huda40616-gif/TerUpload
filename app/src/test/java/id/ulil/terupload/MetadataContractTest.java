package id.ulil.terupload;

import static org.junit.Assert.*;

import id.ulil.terupload.core.Metadata;
import org.junit.Test;

/**
 * Kontrak metadata tidak boleh gagal diam-diam. Tiap tes di sini adalah cara
 * nyata berkas keluarga Ter pernah atau bisa berubah bentuk, dan yang dijaga
 * bukan hanya hasilnya melainkan juga bahwa pengguna diberi tahu.
 */
public class MetadataContractTest {

    private static String base(String extra) {
        return "{\"schema_version\":1,\"version\":1,\"job_id\":\"job_1\","
                + "\"video_id\":\"YGTBEXqt3rs\",\"status\":\"ok\",\"error\":\"\","
                + "\"titles\":[\"Kisah Yusuf\"],\"description\":\"Ringkasan.\","
                + "\"hashtags\":[\"#FilmArab\"],"
                + "\"source_url\":\"https://www.youtube.com/watch?v=YGTBEXqt3rs\","
                + "\"original_title\":\"فيلم\",\"duration_sec\":95,\"width\":1080,"
                + "\"height\":1920,\"orientation\":\"portrait\"" + extra + "}";
    }

    @Test public void kolomAditifBaruTerbacaDanBerkasLamaTetapSah() {
        Metadata baru = Metadata.parse(base(
                ",\"producer\":\"TermuxTube\",\"video_file\":\"film.mp4\","
                        + "\"subtitle_file\":\"film.id.srt\","
                        + "\"folder_name\":\"Kisah Yusuf [YGTBEXqt3rs]\""));
        assertEquals("TermuxTube", baru.producer);
        assertEquals("film.mp4", baru.videoFile);
        assertEquals("film.id.srt", baru.subtitleFile);
        assertEquals("Kisah Yusuf [YGTBEXqt3rs]", baru.folderName);
        assertTrue(baru.warnings.isEmpty());

        Metadata lama = Metadata.parse(base(""));   // tanpa kolom baru sama sekali
        assertEquals("", lama.videoFile);
        assertEquals("", lama.producer);
        assertTrue("berkas lama bukan kesalahan", lama.warnings.isEmpty());
        assertTrue(lama.qualifiesForShorts());
    }

    @Test public void pathDiKolomNamaDiambilNamaTerakhirnyaDenganPeringatan() {
        Metadata md = Metadata.parse(base(",\"video_file\":\"/storage/emulated/0/Download/film.mp4\""));
        assertEquals("film.mp4", md.videoFile);
        assertTrue(md.warning.contains("video_file"));
    }

    @Test public void duaNamaVersiDiterimaSalahSatuAtauDuaDuanya() {
        assertEquals(1, Metadata.parse(base("")).version);
        assertEquals(1, Metadata.parse(base("").replace("\"schema_version\":1,", "")).version);
        assertEquals(1, Metadata.parse(base("").replace("\"version\":1,", "")).version);
    }

    @Test public void duaNamaVersiYangBerbedaDitolakDenganKeduaNilainya() {
        try {
            Metadata.parse(base("").replace("\"schema_version\":1", "\"schema_version\":2"));
            fail("versi yang bertentangan tidak boleh ditebak");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("schema_version"));
            assertTrue(e.getMessage(), e.getMessage().contains("2"));
            assertTrue(e.getMessage(), e.getMessage().contains("1"));
        }
    }

    @Test public void versiLebihBaruDibacaDenganPeringatanTerlihat() {
        Metadata md = Metadata.parse(base("")
                .replace("\"schema_version\":1", "\"schema_version\":3")
                .replace("\"version\":1", "\"version\":3"));
        assertEquals("Kisah Yusuf", md.titles.get(0));
        assertTrue(md.warning.contains("versi 3"));
    }

    @Test public void bomUtf8Diterima() {
        Metadata md = Metadata.parse("\uFEFF" + base(""));
        assertEquals("Kisah Yusuf", md.titles.get(0));
        assertTrue(md.warnings.isEmpty());
    }

    @Test public void nanDanInfinityDitolakDenganSebabJelas() {
        for (String jahat : new String[]{"NaN", "Infinity", "-Infinity"}) {
            try {
                Metadata.parse(base("").replace("\"duration_sec\":95", "\"duration_sec\":" + jahat));
                fail(jahat + " bukan JSON yang sah");
            } catch (IllegalArgumentException e) {
                assertTrue(e.getMessage(), e.getMessage().contains("bukan JSON yang sah"));
            }
        }
    }

    @Test public void orientationDinormalkanHurufKecilnya() {
        Metadata md = Metadata.parse(base("").replace("\"portrait\"", "\"Portrait\""));
        assertEquals("portrait", md.orientation);
        assertTrue("#shorts tidak boleh hilang karena huruf besar", md.qualifiesForShorts());
        assertTrue(md.warnings.isEmpty());
    }

    @Test public void orientationTidakDikenalDiturunkanDariUkuranDenganPeringatan() {
        Metadata md = Metadata.parse(base("").replace("\"portrait\"", "\"potret\""));
        assertEquals("portrait", md.orientation);
        assertTrue(md.qualifiesForShorts());
        assertTrue(md.warning, md.warning.contains("potret"));
        assertTrue(md.warning, md.warning.contains("1080×1920"));
    }

    @Test public void orientationHilangDiturunkanJuga() {
        Metadata md = Metadata.parse(base("")
                .replace(",\"orientation\":\"portrait\"", "")
                .replace("\"width\":1080", "\"width\":1920")
                .replace("\"height\":1920", "\"height\":1080"));
        assertEquals("landscape", md.orientation);
        assertTrue(md.warning.contains("orientation"));
    }

    @Test public void statusGagalDitolakTanpaPeduliHurufBesarKecil() {
        for (String s : new String[]{"failed", "Failed", "FAILED", " failed "}) {
            try {
                Metadata.parse(base("")
                        .replace("\"status\":\"ok\"", "\"status\":\"" + s + "\"")
                        .replace("\"error\":\"\"", "\"error\":\"kuota Gemini habis\""));
                fail("status " + s + " harus ditolak");
            } catch (IllegalArgumentException e) {
                assertTrue(e.getMessage(), e.getMessage().contains("kuota Gemini habis"));
            }
        }
    }

    @Test public void durasiSebagaiTeksDipakaiDenganPeringatan() {
        Metadata md = Metadata.parse(base("").replace("\"duration_sec\":95", "\"duration_sec\":\"95\""));
        assertEquals(95.0, md.durationSec, 0.001);
        assertTrue("#shorts tidak boleh hilang diam-diam", md.qualifiesForShorts());
        assertTrue(md.warning.contains("duration_sec"));
    }

    @Test public void durasiRusakJadiTidakDiketahuiDenganPeringatan() {
        Metadata md = Metadata.parse(base("").replace("\"duration_sec\":95", "\"duration_sec\":\"sebentar\""));
        assertNull(md.durationSec);
        assertFalse(md.qualifiesForShorts());
        assertTrue(md.warning.contains("duration_sec"));
    }

    @Test public void judulSatuTeksBukanDaftarTetapDipakaiDenganPeringatan() {
        Metadata md = Metadata.parse(base("").replace("[\"Kisah Yusuf\"]", "\"Kisah Yusuf\""));
        assertEquals(1, md.titles.size());
        assertTrue(md.warning.contains("titles"));
    }

    @Test public void hashtagSalahTipeTidakHilangDiamDiam() {
        Metadata md = Metadata.parse(base("").replace("[\"#FilmArab\"]", "42"));
        assertTrue(md.hashtags.isEmpty());
        assertTrue(md.warning, md.warning.contains("hashtags"));
    }

    @Test public void entriDaftarYangBukanTeksDibuangDenganPeringatan() {
        Metadata md = Metadata.parse(base("")
                .replace("[\"Kisah Yusuf\"]", "[\"Kisah Yusuf\",7,null,\"Judul dua\"]"));
        assertEquals(2, md.titles.size());
        assertTrue(md.warning.contains("titles"));
    }

    @Test public void kreditSumberHilangPeringatannyaMenonjol() {
        Metadata md = Metadata.parse(base("").replace(
                "\"source_url\":\"https://www.youtube.com/watch?v=YGTBEXqt3rs\",", ""));
        assertEquals("", md.sourceUrl);
        assertTrue(md.creditWarning.contains("KREDIT SUMBER HILANG"));
        assertEquals("kredit harus peringatan pertama, bukan catatan kaki",
                md.creditWarning, md.warnings.get(0));
    }

    @Test public void kreditSumberSalahTipeJugaMenonjol() {
        Metadata md = Metadata.parse(base("").replace(
                "\"source_url\":\"https://www.youtube.com/watch?v=YGTBEXqt3rs\"",
                "\"source_url\":12345"));
        assertTrue(md.creditWarning.contains("KREDIT SUMBER HILANG"));
        assertTrue(md.warning.contains("source_url"));
    }

    @Test public void berkasTanpaJudulDanDeskripsiMenyebutSebabnya() {
        try {
            Metadata.parse("{\"version\":1,\"status\":\"ok\",\"titles\":42,\"description\":7}");
            fail();
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage(), e.getMessage().contains("titles"));
            assertTrue(e.getMessage(), e.getMessage().contains("description"));
        }
    }

    @Test public void versiSalahTipeDiabaikanDenganPeringatan() {
        Metadata md = Metadata.parse(base("")
                .replace("\"schema_version\":1,", "")
                .replace("\"version\":1", "\"version\":\"satu\""));
        assertEquals(0, md.version);
        assertTrue(md.warning.contains("version"));
        assertEquals("Kisah Yusuf", md.titles.get(0));
    }
}
