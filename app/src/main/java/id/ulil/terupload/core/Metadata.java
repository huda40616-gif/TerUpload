package id.ulil.terupload.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pembaca kontrak metadata.json keluarga Ter.
 *
 * Kontraknya skema 1: {schema_version/version, job_id, video_id, status,
 * error, titles[], description, hashtags[], source_url, original_title,
 * duration_sec, width, height, orientation, output_kind, ..., ts} ditambah
 * kolom aditif {producer, video_file, subtitle_file, folder_name} yang hanya
 * ada di berkas baru. Berkas lama tanpa kolom baru tetap sah dan tetap bisa
 * dipakai; kolom lama tidak diganti nama, tipe, atau artinya.
 *
 * Aturan pembaca ini, sesuai kontrak bersama 19 Desember 2026: jangan pernah
 * gagal diam-diam. Tipe kolom yang salah menjadi peringatan yang terlihat
 * pengguna (bukan teks kosong yang menyamar sebagai data yang memang tidak
 * ada), source_url yang hilang peringatannya menonjol karena itu kredit
 * sumber yang hilang, dan yang benar-benar tidak bisa dipercaya ditolak
 * dengan sebabnya. Versi yang lebih baru dari yang dikenal tetap dibaca
 * sejauh kolomnya dikenal, juga dengan peringatan.
 */
public final class Metadata {
    public static final int KNOWN_VERSION = 1;

    public final int version;
    public final String jobId, videoId, status, error, description, sourceUrl;
    public final String originalTitle, orientation, outputKind;
    /** Kolom aditif baru; kosong di berkas lama, dan itu bukan kesalahan. */
    public final String producer, videoFile, subtitleFile, folderName;
    public final List<String> titles, hashtags;
    public final Double durationSec;
    public final Integer width, height;
    /** Semua peringatan yang harus terlihat pengguna, satu kalimat per entri. */
    public final List<String> warnings;
    /** Peringatan kredit sumber, terpisah supaya layar bisa menonjolkannya. */
    public final String creditWarning;
    /** Seluruh peringatan sebagai satu teks, untuk tempat yang ringkas. */
    public final String warning;

    private Metadata(Map<String, Object> m) {
        List<String> w = new ArrayList<>();
        version = readVersion(m, w);
        jobId = str(m, "job_id", w);
        videoId = str(m, "video_id", w).trim();
        status = str(m, "status", w).trim();
        error = str(m, "error", w);
        description = str(m, "description", w);
        sourceUrl = str(m, "source_url", w).trim();
        originalTitle = str(m, "original_title", w);
        outputKind = str(m, "output_kind", w);
        producer = str(m, "producer", w).trim();
        videoFile = bareName(str(m, "video_file", w), "video_file", w);
        subtitleFile = bareName(str(m, "subtitle_file", w), "subtitle_file", w);
        folderName = bareName(str(m, "folder_name", w), "folder_name", w);
        titles = strings(m, "titles", w);
        hashtags = strings(m, "hashtags", w);
        durationSec = num(m, "duration_sec", w);
        Double wd = num(m, "width", w), hd = num(m, "height", w);
        width = wd == null ? null : (int) Math.round(wd);
        height = hd == null ? null : (int) Math.round(hd);
        orientation = normalizeOrientation(str(m, "orientation", w), width, height, w);

        if (version > KNOWN_VERSION) {
            w.add("metadata.json ini versi " + version + ", TerUpload mengenal versi "
                    + KNOWN_VERSION + ". Kolom yang dikenal tetap dibaca; kolom baru yang "
                    + "belum dikenal mungkin terlewat.");
        } else if (version == 0) {
            w.add("metadata.json ini tidak menulis nomor versi yang bisa dibaca; "
                    + "dibaca sejauh kolomnya dikenal.");
        }
        creditWarning = sourceUrl.isEmpty()
                ? "KREDIT SUMBER HILANG: metadata ini tidak membawa source_url, jadi "
                        + "deskripsi yang disusun tidak akan menyebut video aslinya. "
                        + "Isi sendiri URL video aslinya sebelum mengunggah, atau impor "
                        + "ulang metadata yang lengkap."
                : "";
        if (!creditWarning.isEmpty()) w.add(0, creditWarning);
        warnings = w;
        warning = String.join("\n", w);
    }

    public static Metadata parse(String jsonText) {
        Map<String, Object> m;
        try {
            m = MiniJson.parseObject(jsonText);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Berkas ini bukan metadata.json yang utuh: " + e.getMessage());
        }
        Metadata md = new Metadata(m);
        // status dibandingkan tanpa peduli huruf besar-kecil: "Failed" dan
        // "FAILED" sama gagalnya dengan "failed".
        if ("failed".equalsIgnoreCase(md.status)) {
            throw new IllegalArgumentException("Metadata ini ditandai gagal oleh aplikasi pembuatnya"
                    + (md.error.trim().isEmpty() ? ", tanpa sebab yang ditulis." : ": " + md.error.trim()));
        }
        if (md.titles.isEmpty() && md.description.trim().isEmpty()) {
            String sebab = md.warnings.isEmpty() ? ""
                    : " Yang ditemukan pembaca: " + String.join(" ", md.warnings);
            throw new IllegalArgumentException(
                    "metadata.json ini tidak berisi judul maupun deskripsi yang bisa dibaca. "
                            + "Pastikan berkasnya hasil TermuxTube atau TerClipper." + sebab);
        }
        return md;
    }

    // ------------------------------------------------------------------ //
    // Pemeriksaan tipe: salah tipe selalu bersuara
    // ------------------------------------------------------------------ //

    private static String typeName(Object v) {
        if (v == null) return "null";
        if (v instanceof String) return "teks";
        if (v instanceof Number) return "angka";
        if (v instanceof Boolean) return "boolean";
        if (v instanceof List) return "daftar";
        if (v instanceof Map) return "objek";
        return v.getClass().getSimpleName();
    }

    private static String str(Map<String, Object> m, String k, List<String> w) {
        Object v = m.get(k);
        if (v == null) return "";
        if (v instanceof String) return (String) v;
        w.add("Kolom \"" + k + "\" berisi " + typeName(v) + ", bukan teks, jadi kolom itu "
                + "tidak dipakai. Aplikasi pembuatnya perlu memperbaiki tipenya.");
        return "";
    }

    private static Double num(Map<String, Object> m, String k, List<String> w) {
        Object v = m.get(k);
        if (v == null) return null;
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try {
                double d = Double.parseDouble(((String) v).trim());
                if (Double.isNaN(d) || Double.isInfinite(d)) throw new NumberFormatException();
                w.add("Kolom \"" + k + "\" ditulis sebagai teks (\"" + v + "\"), bukan angka. "
                        + "Angkanya tetap dipakai, tapi penulisnya sebaiknya diperbaiki.");
                return d;
            } catch (NumberFormatException ignored) { /* jatuh ke peringatan di bawah */ }
        }
        w.add("Kolom \"" + k + "\" berisi " + typeName(v) + " yang bukan angka, jadi nilainya "
                + "dianggap tidak diketahui.");
        return null;
    }

    private static List<String> strings(Map<String, Object> m, String k, List<String> w) {
        Object v = m.get(k);
        List<String> out = new ArrayList<>();
        if (v == null) return out;
        if (v instanceof String) {
            if (!((String) v).trim().isEmpty()) out.add((String) v);
            w.add("Kolom \"" + k + "\" berisi satu teks, bukan daftar teks. Teks itu tetap "
                    + "dipakai sebagai satu entri, tapi penulisnya sebaiknya diperbaiki.");
            return out;
        }
        if (!(v instanceof List)) {
            w.add("Kolom \"" + k + "\" berisi " + typeName(v) + ", bukan daftar teks, jadi "
                    + "kolom itu tidak dipakai sama sekali.");
            return out;
        }
        int dropped = 0;
        for (Object o : (List<?>) v) {
            if (o instanceof String) { if (!((String) o).trim().isEmpty()) out.add((String) o); }
            else dropped++;
        }
        if (dropped > 0) w.add("Kolom \"" + k + "\" punya " + dropped + " entri yang bukan teks; "
                + "entri itu dibuang dan sisanya tetap dipakai.");
        return out;
    }

    /** video_file dan kawan-kawannya nama berkas saja; path bukan identitas. */
    private static String bareName(String v, String k, List<String> w) {
        String t = v == null ? "" : v.trim();
        if (t.isEmpty()) return "";
        String flat = t.replace('\\', '/');
        if (flat.contains("/")) {
            String last = flat.substring(flat.lastIndexOf('/') + 1);
            w.add("Kolom \"" + k + "\" berisi path, bukan nama saja; yang dipakai nama "
                    + "terakhirnya (\"" + last + "\"), karena folder bisa pindah tempat.");
            return last;
        }
        return t;
    }

    /**
     * schema_version adalah nama resmi ke depan, version nama lama. Pembaca
     * menerima salah satu atau dua-duanya; dua-duanya ada tapi berbeda berarti
     * berkasnya tidak konsisten, dan menebak mana yang benar bukan pekerjaan
     * pembaca — berkas seperti itu ditolak dengan kedua nilainya disebut.
     */
    private static int readVersion(Map<String, Object> m, List<String> w) {
        Integer schema = versionValue(m, "schema_version", w);
        Integer legacy = versionValue(m, "version", w);
        if (schema != null && legacy != null && !schema.equals(legacy)) {
            throw new IllegalArgumentException("metadata.json ini tidak konsisten: "
                    + "schema_version bilang " + schema + " sedangkan version bilang " + legacy
                    + ". TerUpload tidak menebak mana yang benar; buat ulang metadatanya di "
                    + "aplikasi pembuatnya.");
        }
        Integer v = schema != null ? schema : legacy;
        return v == null ? 0 : v;
    }

    private static Integer versionValue(Map<String, Object> m, String k, List<String> w) {
        Object v = m.get(k);
        if (v == null) return null;
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d) && d > 0) return (int) d;
            w.add("Kolom \"" + k + "\" berisi " + v + ", bukan nomor versi bulat yang masuk "
                    + "akal, jadi kolom itu diabaikan.");
            return null;
        }
        w.add("Kolom \"" + k + "\" berisi " + typeName(v) + ", bukan angka versi, jadi kolom "
                + "itu diabaikan.");
        return null;
    }

    /**
     * "Portrait" dan "PORTRAIT" adalah potret yang sama. Nilai yang tidak
     * dikenal (atau tidak ada) diturunkan dari lebar dan tinggi bila keduanya
     * diketahui, dan penurunan itu dicatat — #shorts tidak boleh hilang atau
     * muncul tanpa ada yang tahu sebabnya.
     */
    private static String normalizeOrientation(String raw, Integer width, Integer height,
                                               List<String> w) {
        String o = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (o.equals("portrait") || o.equals("landscape") || o.equals("square")) return o;
        String derived = "";
        if (width != null && height != null && width > 0 && height > 0) {
            derived = height > width ? "portrait" : width > height ? "landscape" : "square";
        }
        if (!derived.isEmpty()) {
            w.add((o.isEmpty() ? "Metadata ini tidak menulis orientation"
                    : "Orientation \"" + raw.trim() + "\" tidak dikenal")
                    + ", jadi orientasinya diturunkan dari ukuran " + width + "×" + height
                    + ": " + derived + ".");
        } else if (!o.isEmpty()) {
            w.add("Orientation \"" + raw.trim() + "\" tidak dikenal dan ukuran videonya tidak "
                    + "ada, jadi orientasi dianggap tidak diketahui (#shorts tidak akan muncul).");
        }
        return derived;
    }

    /** #shorts hanya untuk potret yang durasinya memang diketahui pendek. */
    public boolean qualifiesForShorts() {
        return "portrait".equals(orientation) && durationSec != null
                && durationSec > 0 && durationSec <= 180;
    }

    public String summaryLine() {
        StringBuilder b = new StringBuilder();
        if (!originalTitle.isEmpty()) b.append(originalTitle);
        if (durationSec != null) {
            long s = Math.round(durationSec);
            if (b.length() > 0) b.append(" • ");
            b.append(s >= 60 ? (s / 60) + " menit " + (s % 60) + " detik" : s + " detik");
        }
        if (!orientation.isEmpty()) {
            if (b.length() > 0) b.append(" • ");
            b.append("portrait".equals(orientation) ? "potret"
                    : "landscape".equals(orientation) ? "landscape"
                    : "square".equals(orientation) ? "persegi" : orientation);
        }
        if (width != null && height != null) b.append(" ").append(width).append("×").append(height);
        if (!producer.isEmpty()) {
            if (b.length() > 0) b.append(" • ");
            b.append("dari ").append(producer);
        }
        return b.toString();
    }
}
