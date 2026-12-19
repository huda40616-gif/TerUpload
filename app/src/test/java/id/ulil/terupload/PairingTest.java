package id.ulil.terupload;

import static org.junit.Assert.*;

import id.ulil.terupload.core.Metadata;
import id.ulil.terupload.core.Pairing;
import id.ulil.terupload.core.ResultFolder;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/**
 * Video dan metadata harus terbukti satu pekerjaan. Kasus yang paling penting
 * di sini sederhana: video B dengan judul dan kredit video A tidak boleh bisa
 * diantar tanpa peringatan.
 */
public class PairingTest {

    private static final String ID = "YGTBEXqt3rs";
    private static final String ID_LAIN = "dQw4w9WgXcQ";
    private static final String FOLDER = "Kisah Yusuf [" + ID + "]";

    private static Metadata baru() {
        return Metadata.parse("{\"schema_version\":1,\"version\":1,\"video_id\":\"" + ID + "\","
                + "\"status\":\"ok\",\"titles\":[\"Kisah Yusuf\"],\"description\":\"Ringkasan.\","
                + "\"source_url\":\"https://www.youtube.com/watch?v=" + ID + "\","
                + "\"producer\":\"TermuxTube\",\"video_file\":\"Kisah Yusuf.mp4\","
                + "\"subtitle_file\":\"Kisah Yusuf.id.srt\",\"folder_name\":\"" + FOLDER + "\"}");
    }

    /** Berkas sebelum kolom aditif ada: hanya video_id yang bisa dicocokkan. */
    private static Metadata lama() {
        return Metadata.parse("{\"version\":1,\"video_id\":\"" + ID + "\",\"status\":\"ok\","
                + "\"titles\":[\"Kisah Yusuf\"],\"description\":\"Ringkasan.\","
                + "\"source_url\":\"https://www.youtube.com/watch?v=" + ID + "\"}");
    }

    // --- jalur utama: satu folder per video ---

    @Test public void folderSamaDanVideoFileCocokBerartiCocok() {
        Pairing.Result r = Pairing.check(baru(),
                new Pairing.Video("Kisah Yusuf.mp4", FOLDER, true, 2));
        assertEquals(r.explanation(), Pairing.Verdict.COCOK, r.verdict);
        assertFalse(r.blocksDelivery(false));
    }

    @Test public void mp4SaudaraMkvDiFolderYangSamaTetapCocok() {
        // Metadata menunjuk MKV-nya, pengguna memilih MP4 dari film yang sama.
        Metadata md = Metadata.parse("{\"schema_version\":1,\"video_id\":\"" + ID + "\","
                + "\"status\":\"ok\",\"titles\":[\"Kisah Yusuf\"],\"description\":\"d\","
                + "\"source_url\":\"https://y/" + ID + "\",\"video_file\":\"Kisah Yusuf.mkv\","
                + "\"folder_name\":\"" + FOLDER + "\"}");
        Pairing.Result r = Pairing.check(md,
                new Pairing.Video("Kisah Yusuf.mp4", FOLDER, true, 2));
        assertEquals(r.explanation(), Pairing.Verdict.COCOK, r.verdict);
        assertTrue(r.explanation().contains("pekerjaannya sama"));
    }

    @Test public void berkasLamaCocokLewatIdDiNamaFolder() {
        Pairing.Result r = Pairing.check(lama(),
                new Pairing.Video("apa saja.mkv", FOLDER, true, 3));
        assertEquals(r.explanation(), Pairing.Verdict.COCOK, r.verdict);
    }

    @Test public void berkasLamaDiFolderBerisiSatuVideoCocok() {
        Pairing.Result r = Pairing.check(lama(),
                new Pairing.Video("film.mp4", "Folder tanpa tanda", true, 1));
        assertEquals(r.explanation(), Pairing.Verdict.COCOK, r.verdict);
    }

    @Test public void berkasLamaDiFolderBerisiBanyakVideoTidakDitebak() {
        Pairing.Result r = Pairing.check(lama(),
                new Pairing.Video("film.mp4", "Folder tanpa tanda", true, 4));
        assertEquals(r.explanation(), Pairing.Verdict.TIDAK_TERBUKTI, r.verdict);
        assertTrue(r.blocksDelivery(false));
        assertFalse("penegasan sadar membuka jalan", r.blocksDelivery(true));
    }

    @Test public void folderBertandaIdLainBerartiTidakCocok() {
        Pairing.Result r = Pairing.check(baru(),
                new Pairing.Video("Kisah Yusuf.mp4", "Film lain [" + ID_LAIN + "]", true, 1));
        assertEquals(r.explanation(), Pairing.Verdict.TIDAK_COCOK, r.verdict);
        assertTrue(r.explanation().contains(ID_LAIN));
        assertTrue(r.explanation().contains(ID));
        assertTrue(r.blocksDelivery(false));
    }

    // --- dipilih terpisah ---

    @Test public void videoBDenganMetadataATidakBisaDiantarDiamDiam() {
        Pairing.Result r = Pairing.check(baru(),
                Pairing.Video.separate("Film B [" + ID_LAIN + "].mp4", "Download"));
        assertEquals(r.explanation(), Pairing.Verdict.TIDAK_COCOK, r.verdict);
        assertTrue(r.blocksDelivery(false));
        assertTrue(r.headline().contains("BUKAN pasangan"));
    }

    @Test public void namaBerkasBerbedaDariVideoFileDiPilihanTerpisahTidakCocok() {
        Pairing.Result r = Pairing.check(baru(),
                Pairing.Video.separate("video-lain.mp4", "Download"));
        assertEquals(r.explanation(), Pairing.Verdict.TIDAK_COCOK, r.verdict);
        assertTrue(r.explanation().contains("Kisah Yusuf.mp4"));
    }

    @Test public void namaSamaTapiFolderTidakTerbuktiSamaMasihRagu() {
        Pairing.Result r = Pairing.check(baru(),
                Pairing.Video.separate("Kisah Yusuf.mp4", ""));
        assertEquals(r.explanation(), Pairing.Verdict.TIDAK_TERBUKTI, r.verdict);
        assertTrue(r.blocksDelivery(false));
    }

    @Test public void terpisahTapiTernyataFolderBerkasnyaSamaBerartiCocok() {
        // Pemilih berkas Android sering memberitahukan folder asalnya; dua
        // berkas dari folder bernama sama adalah bukti, bukan tebakan.
        Metadata tanpaNamaFolder = Metadata.parse("{\"schema_version\":1,"
                + "\"status\":\"ok\",\"titles\":[\"Kisah Yusuf\"],\"description\":\"d\","
                + "\"source_url\":\"https://y/1\",\"video_file\":\"Kisah Yusuf.mp4\"}");
        Pairing.Result r = Pairing.check(tanpaNamaFolder,
                Pairing.Video.separate("Kisah Yusuf.mp4", "Folder hasil"), "Folder hasil");
        assertEquals(r.explanation(), Pairing.Verdict.COCOK, r.verdict);
    }

    @Test public void kurungDiJudulBukanIdentitas() {
        Pairing.Result r = Pairing.check(lama(),
                Pairing.Video.separate("Kisah Yusuf [Official].mp4", "Download"));
        assertEquals("bukan tuduhan salah pasangan, hanya belum terbukti",
                Pairing.Verdict.TIDAK_TERBUKTI, r.verdict);
    }

    @Test public void idTerakhirDiNamaFolderYangDipakai() {
        assertEquals(ID, Pairing.folderId("Film [Official] kisah [" + ID + "]"));
        assertEquals("", Pairing.folderId("Download"));
    }

    @Test public void tanpaVideoAtauMetadataBelumTerbuktiApaApa() {
        assertEquals(Pairing.Verdict.TIDAK_TERBUKTI,
                Pairing.check(baru(), Pairing.Video.separate("", "")).verdict);
        assertEquals(Pairing.Verdict.TIDAK_TERBUKTI,
                Pairing.check(null, Pairing.Video.separate("a.mp4", "")).verdict);
    }

    @Test public void menggantiVideoMengosongkanYangLamaKecualiTerbuktiCocok() {
        Pairing.Result cocok = Pairing.check(baru(),
                new Pairing.Video("Kisah Yusuf.mp4", FOLDER, true, 1));
        Pairing.Result ragu = Pairing.check(baru(),
                Pairing.Video.separate("Kisah Yusuf.mp4", ""));
        Pairing.Result salah = Pairing.check(baru(),
                Pairing.Video.separate("lain.mp4", "Download"));
        assertTrue(Pairing.oldWorkSurvives(true, cocok));
        assertFalse("belum terbukti ikut dikosongkan", Pairing.oldWorkSurvives(true, ragu));
        assertFalse(Pairing.oldWorkSurvives(true, salah));
        assertFalse("draf manual video lama tidak punya bukti apa pun",
                Pairing.oldWorkSurvives(true, null));
        assertTrue("metadata yang menunggu video pertamanya bukan sisa lama",
                Pairing.oldWorkSurvives(false, ragu));
    }

    // --- isi folder hasil ---

    @Test public void metadataBernamaDasarDidahulukanDariNamaPolos() {
        List<String> c = ResultFolder.metadataCandidates(Arrays.asList(
                "metadata.json", "film.mkv", "Kisah Yusuf.metadata.json", "info.json"));
        assertEquals(Arrays.asList("Kisah Yusuf.metadata.json", "metadata.json"), c);
    }

    @Test public void videoFileYangAdaDiFolderMenangAtasUrutan() {
        List<String> v = ResultFolder.videos(Arrays.asList(
                "Kisah Yusuf.mkv", "Kisah Yusuf.mp4", "Kisah Yusuf.id.srt"));
        assertEquals("MP4 didahulukan di daftar pilihan", "Kisah Yusuf.mp4", v.get(0));
        assertEquals("Kisah Yusuf.mp4", ResultFolder.chooseVideo(baru(), v));
    }

    @Test public void pilihanAmbiguDiserahkanKePengguna() {
        assertNull(ResultFolder.chooseVideo(lama(), Arrays.asList("a.mkv", "b.mp4")));
        assertEquals("a.mkv", ResultFolder.chooseVideo(lama(), Arrays.asList("a.mkv")));
        assertNull("video_file yang sudah tidak ada tidak ditebak penggantinya",
                ResultFolder.chooseVideo(baru(), Arrays.asList("lain.mp4", "lain.mkv")));
        assertNull(ResultFolder.chooseVideo(baru(), Arrays.asList()));
    }

    @Test public void subtitlePasanganDipilihHanyaBilaJelas() {
        List<String> isi = Arrays.asList("Kisah Yusuf.mp4", "Kisah Yusuf.id.srt",
                "Kisah Yusuf.id.ass", "Kisah Yusuf.ar.srt");
        assertEquals("Kisah Yusuf.id.srt", ResultFolder.chooseSubtitle(baru(), isi));
        assertEquals("satu-satunya .id.srt tidak meragukan",
                "Kisah Yusuf.id.srt", ResultFolder.chooseSubtitle(lama(), isi));
        assertNull(ResultFolder.chooseSubtitle(lama(),
                Arrays.asList("a.id.srt", "b.id.srt")));
    }
}
