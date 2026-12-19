package id.ulil.terupload.core;

import java.util.List;

/**
 * Angka riwayat yang boleh tampil di layar, dihitung dari riwayat nyata saja.
 *
 * Persennya mengikuti kontrak keluarga Ter: pekerjaan yang selesai dibagi
 * pekerjaan yang berakhir tercatat (selesai + gagal), dikali 100. Untuk
 * TerUpload "selesai" hanya berarti pengguna sendiri menandai "sudah
 * diunggah" — aplikasi ini tidak pernah tahu hasil di aplikasi tujuan.
 * Entri "antar terkirim ke sistem" (DIBUKA) dan "siap" belum berakhir, jadi
 * keduanya tidak masuk penyebut dan tidak pernah disebut berhasil diunggah.
 *
 * Bila penyebutnya nol, jawabannya "belum ada data" ({@code percent() == -1}),
 * bukan 0% dan bukan angka karangan. Pecahannya selalu ikut ditampilkan
 * supaya persennya bisa dipercaya.
 */
public final class HistoryStats {
    public final int siap;
    /** Antar terkirim ke sistem; belum terbukti diterima aplikasi tujuan. */
    public final int terkirim;
    /** Ditandai sudah diunggah oleh pengguna sendiri. */
    public final int sudah;
    public final int gagal;

    private HistoryStats(int siap, int terkirim, int sudah, int gagal) {
        this.siap = siap;
        this.terkirim = terkirim;
        this.sudah = sudah;
        this.gagal = gagal;
    }

    public static HistoryStats of(List<Store.HistoryEntry> history) {
        int siap = 0, terkirim = 0, sudah = 0, gagal = 0;
        if (history != null) {
            for (Store.HistoryEntry h : history) {
                if (h == null || h.status == null) continue;
                switch (h.status) {
                    case SIAP: siap++; break;
                    case DIBUKA: terkirim++; break;
                    case SUDAH: sudah++; break;
                    case GAGAL: gagal++; break;
                }
            }
        }
        return new HistoryStats(siap, terkirim, sudah, gagal);
    }

    /** Pekerjaan yang berakhir tercatat: sudah diunggah (kata pengguna) + gagal. */
    public int berakhir() { return sudah + gagal; }

    public int total() { return siap + terkirim + sudah + gagal; }

    public boolean adaData() { return berakhir() > 0; }

    /**
     * Persen yang selesai dari yang berakhir, dibulatkan ke bilangan bulat
     * terdekat. -1 bila belum ada data.
     */
    public int percent() {
        if (!adaData()) return -1;
        return (int) Math.round(sudah * 100.0 / berakhir());
    }

    /** Pecahan di balik persennya, misalnya "7 dari 8 yang berakhir". */
    public String fraction() {
        return adaData() ? sudah + " dari " + berakhir() + " yang berakhir" : "belum ada data";
    }
}
