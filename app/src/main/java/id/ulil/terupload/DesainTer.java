package id.ulil.terupload;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

/**
 * Sistem desain bersama keluarga Ter, satu keputusan untuk semua aplikasi
 * (19 Desember 2026, dari gambar acuan ulil). Warna di sini sama persis
 * dengan DESIGN-DAN-KONTRAK-LOG.md; jangan ditafsir ulang per aplikasi.
 *
 * Hijau sangat gelap dengan cahaya lembut, kartu kaca, satu gradasi aksen
 * limau ke toska. Gradasi hanya untuk pilihan aktif, tombol utama, cincin
 * persen, dan penanda navigasi — tidak pernah untuk teks panjang. Warna
 * status tidak menggantikan kata; status selalu juga tertulis.
 */
final class DesainTer {
    private DesainTer() {}

    static final int LATAR = 0xFF07130E;
    static final int KARTU = 0xD116241D;        // #16241D, alpha sekitar 82%
    static final int TEPI = 0xFF2E4A3C;
    static final int LIMAU = 0xFFC6F432;
    static final int TOSKA = 0xFF2DD4C4;
    static final int TEKS = 0xFFF2F7F3;
    static final int TEKS2 = 0xFFA8BDB0;
    static final int REDUP = 0xFF72887B;
    static final int BERHASIL = 0xFF7EE787;
    static final int PERINGATAN = 0xFFF2C94C;
    static final int GAGAL = 0xFFFF7A6B;
    static final int CHIP_MERAH = 0xFF3D1D18;   // latar chip merah gelap seperti gambar
    static final int CHIP_KUNING = 0xFF38300F;
    static final int CHIP_HIJAU = 0xFF16301F;
    static final int IKON_LATAR = 0xFF0B1F16;
    /** Isian dan jalur pil: sedikit lebih gelap dari kartu supaya terbaca cekung. */
    static final int CEKUNG = 0xCC0B1B13;

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    /** Campuran limau ke toska pada posisi 0..1, untuk ruas cincin dan titik. */
    static int gradasiPada(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return Color.rgb(
                (int) (Color.red(LIMAU) + (Color.red(TOSKA) - Color.red(LIMAU)) * t),
                (int) (Color.green(LIMAU) + (Color.green(TOSKA) - Color.green(LIMAU)) * t),
                (int) (Color.blue(LIMAU) + (Color.blue(TOSKA) - Color.blue(LIMAU)) * t));
    }

    static GradientDrawable bentuk(Context c, int isi, int tepi, float sudutDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(isi);
        g.setCornerRadius(dp(c, sudutDp));
        if (tepi != 0) g.setStroke(Math.max(1, dp(c, 1)), tepi);
        return g;
    }

    /** Kartu kaca: sudut 24dp, kartu kecil 20dp. */
    static GradientDrawable kartu(Context c) { return bentuk(c, KARTU, TEPI, 24); }
    static GradientDrawable kartuKecil(Context c) { return bentuk(c, KARTU, TEPI, 20); }

    /** Gradasi aksen kiri ke kanan. Teks di atasnya selalu {@link #LATAR}. */
    static GradientDrawable gradasi(Context c, float sudutDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{LIMAU, TOSKA});
        g.setCornerRadius(dp(c, sudutDp));
        return g;
    }

    /**
     * Latar dasar dengan cahaya hijau lembut di kanan atas dan kiri bawah.
     * Halus dan diam — tidak ada animasi yang menghabiskan baterai tablet.
     */
    static final class Latar extends View {
        private final Paint cat = new Paint(Paint.ANTI_ALIAS_FLAG);
        Latar(Context c) { super(c); }

        @Override protected void onDraw(Canvas k) {
            k.drawColor(LATAR);
            float w = getWidth(), h = getHeight();
            cahaya(k, w * 0.92f, h * 0.02f, Math.max(w, h) * 0.62f, 0x4D2E6B45);
            cahaya(k, w * 0.04f, h * 0.98f, Math.max(w, h) * 0.55f, 0x3D1E5C50);
        }

        private void cahaya(Canvas k, float x, float y, float r, int warna) {
            cat.setShader(new RadialGradient(x, y, r, warna, 0x0007130E, Shader.TileMode.CLAMP));
            k.drawCircle(x, y, r, cat);
            cat.setShader(null);
        }
    }

    /**
     * Cincin persen mengikuti gambar acuan: cincin tebal bergradasi dengan
     * celah antar ruas, angka besar di tengah.
     *
     * Persen -1 berarti belum ada data. Cincinnya lalu redup seluruhnya dan
     * tengahnya menulis "—" plus "belum ada data" — bukan 0%, dan bukan
     * angka karangan.
     */
    static final class Cincin extends View {
        private final int persen;          // 0..100, atau -1 = belum ada data
        private final String bawah;
        private final Paint cat = new Paint(Paint.ANTI_ALIAS_FLAG);

        Cincin(Context c, int persen, String bawah) {
            super(c);
            this.persen = persen;
            this.bawah = bawah;
            setContentDescription(persen < 0 ? "Belum ada data" : persen + " persen, " + bawah);
        }

        @Override protected void onDraw(Canvas k) {
            float w = getWidth(), h = getHeight();
            float tebal = Math.min(w, h) * 0.115f;
            float r = (Math.min(w, h) - tebal) / 2f - dp(getContext(), 2);
            RectF kotak = new RectF(w / 2f - r, h / 2f - r, w / 2f + r, h / 2f + r);
            cat.setStyle(Paint.Style.STROKE);
            cat.setStrokeWidth(tebal);
            cat.setStrokeCap(Paint.Cap.ROUND);

            // 12 ruas dengan celah, mulai dari atas. Ruas yang sudah
            // terlewati bergradasi limau ke toska; sisanya toska redup.
            int ruas = 12;
            float langkah = 360f / ruas, celah = 7f;
            for (int i = 0; i < ruas; i++) {
                float mulai = -90f + i * langkah + celah / 2f;
                float sapu = langkah - celah;
                float awalRuas = i * 100f / ruas, akhirRuas = (i + 1) * 100f / ruas;
                cat.setColor(0xFF1D3833);
                k.drawArc(kotak, mulai, sapu, false, cat);
                if (persen > awalRuas) {
                    float bagian = Math.min(1f, (persen - awalRuas) / (akhirRuas - awalRuas));
                    cat.setColor(gradasiPada((i + bagian / 2f) / ruas));
                    k.drawArc(kotak, mulai, sapu * bagian, false, cat);
                }
            }

            cat.setStyle(Paint.Style.FILL);
            cat.setTextAlign(Paint.Align.CENTER);
            cat.setTypeface(Typeface.DEFAULT_BOLD);
            cat.setColor(persen < 0 ? REDUP : TEKS);
            cat.setTextSize(Math.min(w, h) * 0.27f);
            String besar = persen < 0 ? "—" : persen + "%";
            Paint.FontMetrics fm = cat.getFontMetrics();
            k.drawText(besar, w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f - dp(getContext(), 8), cat);
            cat.setTypeface(Typeface.DEFAULT);
            cat.setColor(TEKS2);
            cat.setTextSize(dp(getContext(), 14));
            k.drawText(bawah, w / 2f, h / 2f + Math.min(w, h) * 0.20f, cat);
        }
    }

    /**
     * Ikon keluarga Ter: kotak membulat hijau gelap, "T" bergradasi di
     * tengah, cincin tipis toska mengelilinginya. Pembeda TerUpload hanya
     * panah naik kecil di sudut kanan bawah — warna dan bentuk dasar sama
     * di semua aplikasi.
     */
    static final class Logo extends View {
        private final Paint cat = new Paint(Paint.ANTI_ALIAS_FLAG);
        Logo(Context c) { super(c); setContentDescription("TerUpload"); }

        @Override protected void onDraw(Canvas k) {
            float s = Math.min(getWidth(), getHeight());
            float x = (getWidth() - s) / 2f, y = (getHeight() - s) / 2f;
            cat.setStyle(Paint.Style.FILL);
            cat.setColor(IKON_LATAR);
            k.drawRoundRect(new RectF(x, y, x + s, y + s), s * 0.26f, s * 0.26f, cat);
            cat.setStyle(Paint.Style.STROKE);
            cat.setStrokeWidth(Math.max(1.5f, s * 0.02f));
            cat.setColor(TEPI);
            k.drawRoundRect(new RectF(x + 1, y + 1, x + s - 1, y + s - 1), s * 0.26f, s * 0.26f, cat);

            cat.setColor(TOSKA);
            cat.setStrokeWidth(Math.max(1.5f, s * 0.025f));
            k.drawCircle(x + s / 2f, y + s / 2f, s * 0.35f, cat);

            // "T": palang atas dan tiang tengah, diisi gradasi kiri ke kanan.
            cat.setStyle(Paint.Style.FILL);
            cat.setShader(new LinearGradient(x + s * 0.31f, 0, x + s * 0.69f, 0,
                    LIMAU, TOSKA, Shader.TileMode.CLAMP));
            float r = s * 0.035f;
            k.drawRoundRect(new RectF(x + s * 0.31f, y + s * 0.30f, x + s * 0.69f, y + s * 0.40f), r, r, cat);
            k.drawRoundRect(new RectF(x + s * 0.45f, y + s * 0.30f, x + s * 0.55f, y + s * 0.71f), r, r, cat);
            cat.setShader(null);

            // Panah naik, pembeda TerUpload.
            float cx = x + s * 0.80f, cy = y + s * 0.80f, br = s * 0.165f;
            cat.setColor(LIMAU);
            k.drawCircle(cx, cy, br, cat);
            cat.setColor(LATAR);
            Path p = new Path();
            p.moveTo(cx, cy - br * 0.58f);
            p.lineTo(cx + br * 0.52f, cy - br * 0.02f);
            p.lineTo(cx + br * 0.20f, cy - br * 0.02f);
            p.lineTo(cx + br * 0.20f, cy + br * 0.58f);
            p.lineTo(cx - br * 0.20f, cy + br * 0.58f);
            p.lineTo(cx - br * 0.20f, cy - br * 0.02f);
            p.lineTo(cx - br * 0.52f, cy - br * 0.02f);
            p.close();
            k.drawPath(p, cat);
        }
    }

    /**
     * Ikon navigasi garis, digambar sendiri supaya tidak bergantung huruf
     * yang mungkin tidak ada di tablet. 0 siapkan (panah naik dari baki),
     * 1 akun, 2 riset, 3 riwayat.
     */
    static final class IkonNav extends View {
        private final int jenis, warna;
        private final Paint cat = new Paint(Paint.ANTI_ALIAS_FLAG);
        IkonNav(Context c, int jenis, int warna) {
            super(c);
            this.jenis = jenis;
            this.warna = warna;
        }

        @Override protected void onDraw(Canvas k) {
            float s = Math.min(getWidth(), getHeight());
            float x = (getWidth() - s) / 2f, y = (getHeight() - s) / 2f;
            cat.setStyle(Paint.Style.STROKE);
            cat.setColor(warna);
            cat.setStrokeWidth(Math.max(2f, s * 0.075f));
            cat.setStrokeCap(Paint.Cap.ROUND);
            cat.setStrokeJoin(Paint.Join.ROUND);
            Path p = new Path();
            switch (jenis) {
                case 1: // akun: kepala dan bahu
                    k.drawCircle(x + s * .5f, y + s * .34f, s * .18f, cat);
                    p.moveTo(x + s * .16f, y + s * .86f);
                    p.quadTo(x + s * .5f, y + s * .52f, x + s * .84f, y + s * .86f);
                    k.drawPath(p, cat);
                    break;
                case 2: // riset: kaca pembesar
                    k.drawCircle(x + s * .42f, y + s * .42f, s * .28f, cat);
                    k.drawLine(x + s * .63f, y + s * .63f, x + s * .88f, y + s * .88f, cat);
                    break;
                case 3: // riwayat: jam
                    k.drawCircle(x + s * .5f, y + s * .5f, s * .38f, cat);
                    p.moveTo(x + s * .5f, y + s * .28f);
                    p.lineTo(x + s * .5f, y + s * .5f);
                    p.lineTo(x + s * .68f, y + s * .60f);
                    k.drawPath(p, cat);
                    break;
                default: // siapkan: panah naik dari baki
                    p.moveTo(x + s * .5f, y + s * .66f);
                    p.lineTo(x + s * .5f, y + s * .14f);
                    p.moveTo(x + s * .28f, y + s * .34f);
                    p.lineTo(x + s * .5f, y + s * .12f);
                    p.lineTo(x + s * .72f, y + s * .34f);
                    k.drawPath(p, cat);
                    Path b = new Path();
                    b.moveTo(x + s * .12f, y + s * .66f);
                    b.lineTo(x + s * .12f, y + s * .86f);
                    b.lineTo(x + s * .88f, y + s * .86f);
                    b.lineTo(x + s * .88f, y + s * .66f);
                    k.drawPath(b, cat);
            }
        }
    }
}
