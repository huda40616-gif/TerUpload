package id.ulil.terupload;

import static org.junit.Assert.*;

import id.ulil.terupload.core.HistoryStats;
import id.ulil.terupload.core.Store;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * Persen riwayat hanya dari data nyata.
 *
 * Yang dijaga tes ini: "antar terkirim" tidak pernah dihitung berhasil,
 * pekerjaan yang belum berakhir tidak masuk penyebut, dan riwayat kosong
 * menjawab "belum ada data", bukan 0%.
 */
public class HistoryStatsTest {

    private static List<Store.HistoryEntry> riwayat(Store.Status... status) {
        List<Store.HistoryEntry> out = new ArrayList<>();
        for (Store.Status s : status) {
            Store.HistoryEntry h = new Store.HistoryEntry();
            h.status = s;
            out.add(h);
        }
        return out;
    }

    @Test public void riwayatKosongBelumAdaDataBukanNolPersen() {
        HistoryStats s = HistoryStats.of(riwayat());
        assertEquals(-1, s.percent());
        assertFalse(s.adaData());
        assertEquals("belum ada data", s.fraction());
        assertEquals(-1, HistoryStats.of(null).percent());
    }

    @Test public void terkirimDanSiapTidakMasukPenyebut() {
        HistoryStats s = HistoryStats.of(riwayat(
                Store.Status.DIBUKA, Store.Status.DIBUKA, Store.Status.SIAP));
        assertEquals("antar terkirim bukan berhasil diunggah", -1, s.percent());
        assertEquals(2, s.terkirim);
        assertEquals(1, s.siap);
        assertEquals(0, s.berakhir());
    }

    @Test public void persenDariYangBerakhirSajaBesertaPecahannya() {
        List<Store.HistoryEntry> h = riwayat(Store.Status.DIBUKA, Store.Status.SIAP,
                Store.Status.GAGAL);
        for (int i = 0; i < 7; i++) h.addAll(riwayat(Store.Status.SUDAH));
        HistoryStats s = HistoryStats.of(h);
        assertEquals(8, s.berakhir());
        assertEquals(88, s.percent());   // 7/8 = 87,5, dibulatkan
        assertEquals("7 dari 8 yang berakhir", s.fraction());
        assertEquals(10, s.total());
    }

    @Test public void semuaGagalMemangNolPersen() {
        HistoryStats s = HistoryStats.of(riwayat(Store.Status.GAGAL, Store.Status.GAGAL));
        assertTrue(s.adaData());
        assertEquals(0, s.percent());
        assertEquals("0 dari 2 yang berakhir", s.fraction());
    }

    @Test public void menandaiUlangEntriMengubahAngkanya() {
        Store st = new Store();
        Store.HistoryEntry h = st.addHistory("v.mp4", "u", id.ulil.terupload.core.Platform.YOUTUBE,
                "", "t", "", Store.Status.DIBUKA, "");
        assertEquals(-1, HistoryStats.of(st.history).percent());
        st.mark(h.id, Store.Status.SUDAH, "");
        assertEquals(100, HistoryStats.of(st.history).percent());
    }
}
