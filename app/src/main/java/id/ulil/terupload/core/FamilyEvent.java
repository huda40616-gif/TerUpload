package id.ulil.terupload.core;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Kabar langsung TerUpload untuk TerIntegrasi, payload v1 kontrak kabar
 * keluarga Ter (KONTRAK-KABAR-DAN-AI.md, dikunci 19 Desember 2026).
 *
 * TerUpload tidak punya Termux, jadi jalurnya bukan modul {@code ter_ai.py}
 * yang dipakai saudaranya, melainkan broadcast Android biasa dari aplikasinya
 * sendiri: satu aksi, paket tujuan disebut eksplisit, satu extra
 * {@code payload_b64}. Kelas ini hanya menyusun payload-nya dan menjamin
 * pengirimannya tidak pernah melempar; broadcast-nya sendiri dilakukan
 * MainActivity, supaya logika di sini tetap murni Java dan bisa dites.
 *
 * Kejujuran status adalah inti aplikasi ini, dan kabarnya tidak boleh lebih
 * berani daripada riwayatnya:
 *
 * <ul>
 *   <li>Persiapan yang tersimpan dan antar yang diterima sistem sama-sama
 *       {@code running}. Keduanya memang belum berakhir, dan kontraknya
 *       sendiri yang bilang pekerjaan yang masih berjalan tidak masuk
 *       penyebut persen keberhasilan. Pengantaran karena itu tidak pernah
 *       terhitung unggahan berhasil, tanpa perlu jenis pekerjaan terpisah.
 *   <li>{@code done} dan {@code failed} hanya lahir dari tanda ulil di
 *       Riwayat. TerUpload tidak melihat tombol unggah ditekan, jadi ia
 *       tidak punya jalan lain yang jujur untuk mengabarkan keduanya.
 *   <li>{@code percent} selalu {@code null}. Kemajuan unggahan di aplikasi
 *       resmi tidak terukur dari sini, dan kontraknya melarang mengarangnya
 *       jadi 0, -1, atau 100.
 * </ul>
 *
 * {@code job_id}-nya id video bila pasangan video dan metadata memang
 * terbukti (atau ulil menegaskan sendiri), persis seperti yang diminta
 * kontrak, supaya kabar ini bertemu dengan perjalanan video dan tanda ulil
 * di TerIntegrasi pada pekerjaan yang sama. Persiapan manual atau pasangan
 * yang belum terbukti memakai id entri riwayatnya sendiri: menempelkan kabar
 * ke video yang mungkin bukan videonya lebih buruk daripada kabar yang
 * berdiri sendiri. Konsekuensi id video juga perlu diingat — TerIntegrasi
 * menghitung satu pekerjaan per video dengan keadaan terakhirnya, jadi video
 * yang sama ke dua platform berbagi satu pekerjaan di sana, dan pesannya
 * yang menyebut platform serta slotnya. Itu keputusan kontrak, bukan yang
 * diputuskan ulang di sini.
 *
 * Payload-nya kecil dan hanya membawa yang perlu dibaca log ulil sendiri:
 * tahap, pesan, judul, dan label slot di dalam pesan. URI video tidak ikut
 * (tidak berguna di aplikasi lain), URL sumber tidak ikut, dan kata sandi,
 * token, serta cookie memang tidak pernah ada di aplikasi ini.
 */
public final class FamilyEvent {
    public static final String ACTION = "id.ulil.terintegrasi.FAMILY_EVENT";
    public static final String PACKAGE = "id.ulil.terintegrasi";
    public static final String EXTRA = "payload_b64";
    public static final int VERSION = 1;
    public static final int MAX_BYTES = 6000;

    private FamilyEvent() {}

    /** Pengantar broadcast-nya; di Android satu baris sendBroadcast. */
    public interface Transport {
        void send(String action, String pkg, String payloadB64) throws Exception;
    }

    /**
     * Id pekerjaan keluarga untuk persiapan yang sedang dikerjakan, atau ""
     * bila tidak ada identitas video yang bisa dipercaya.
     *
     * {@code video_id} metadata yang dipakai lebih dulu, karena itulah id
     * yang dipakai pemindai TerIntegrasi untuk video yang sama. Metadata lama
     * tanpa {@code video_id} jatuh ke nama foldernya, juga sama seperti
     * pemindai itu, tapi hanya bila pasangannya terbukti cocok: nama folder
     * dari pasangan yang cuma ditegaskan ulil belum tentu folder video ini.
     * Pasangan yang tidak terbukti dan tidak ditegaskan menghasilkan "".
     */
    public static String videoJobId(String videoId, String folderName,
                                    boolean proven, boolean confirmedByUser) {
        if (!proven && !confirmedByUser) return "";
        String id = clean(videoId);
        if (!id.isEmpty()) return clip(id, 200);
        return proven ? clip(clean(folderName), 200) : "";
    }

    /** Id pekerjaan satu entri: id videonya bila dikenal, selain itu id entrinya. */
    public static String jobId(Store.HistoryEntry h) {
        String known = clean(h.familyJobId);
        return clip(known.isEmpty() ? clean(h.id) : known, 200);
    }

    /**
     * Payload v1 untuk satu peristiwa riwayat.
     *
     * Statusnya disebut pemanggil, bukan dibaca dari entri, karena entri yang
     * sama bisa menyimpan keadaan yang lebih jauh daripada peristiwa ini —
     * "Simpan sebagai siap" sesudah video diantar tidak membatalkan
     * pengantarannya, dan kabarnya harus menceritakan yang baru saja terjadi,
     * bukan mengulang pengantaran lama seolah-olah baru.
     *
     * {@code event_id} baru untuk tiap kabar. Pengiriman ulang memakai payload
     * yang sama persis, jadi event_id-nya ikut sama dan penerima membuang
     * salinannya; peristiwa berikutnya untuk pekerjaan yang sama adalah kabar
     * baru yang berhak tercatat.
     */
    public static Map<String, Object> payload(Store.HistoryEntry h,
                                              Store.Status status,
                                              long now, String eventId) {
        String platform = Platform.byId(h.platformId).label;
        String tujuan = platform + (clean(h.slotLabel).isEmpty()
                ? "" : " (" + clean(h.slotLabel) + ")");
        String state, stage, message;
        switch (status) {
            case DIBUKA:
                state = "running";
                stage = "Antar ke aplikasi resmi";
                // Catatan riwayatnya yang paling jujur di sini: ia membedakan
                // intent yang diterima sistem dari pemilih bagikan yang bahkan
                // tidak memberi tahu aplikasi mana yang dipilih, atau apakah
                // ulil membatalkannya. Kabarnya tidak boleh meratakan keduanya.
                message = clean(h.note).isEmpty()
                        ? "Intent antar untuk " + tujuan + " diterima sistem Android. "
                                + "TerUpload tidak tahu apakah aplikasi tujuan membuka "
                                + "atau menerima berkasnya; hasilnya menunggu tanda ulil."
                        : clean(h.note) + " Tujuan: " + tujuan + ".";
                break;
            case SUDAH:
                state = "done";
                stage = "Unggahan";
                message = "Ulil menandai video ini sudah diunggah ke " + tujuan
                        + ". TerUpload tidak melihat unggahannya sendiri; tanda ini "
                        + "datang dari ulil sesudah ia menekan tombol unggah di "
                        + "aplikasi resminya.";
                break;
            case GAGAL:
                state = "failed";
                stage = "Unggahan";
                message = "Ulil menandai unggahan ke " + tujuan + " gagal"
                        + (clean(h.failReason).isEmpty()
                                ? ", tanpa sebab yang ditulis."
                                : ": " + clean(h.failReason));
                break;
            case SIAP:
            default:
                state = "running";
                stage = "Persiapan unggah";
                message = "Teks unggahan untuk " + tujuan + " tersimpan sebagai siap "
                        + "di TerUpload. TerUpload tidak mengunggah apa pun; hasil "
                        + "unggahannya hanya datang dari tanda ulil.";
                break;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("v", (long) VERSION);
        m.put("event_id", clip(clean(eventId).isEmpty()
                ? UUID.randomUUID().toString().replace("-", "") : clean(eventId), 200));
        m.put("app", "terupload");
        m.put("job_id", jobId(h));
        m.put("state", state);
        m.put("stage", clip(stage, 120));
        // Tidak terukur berarti null, bukan 0 dan bukan -1.
        m.put("percent", null);
        m.put("message", clip(message, 400));
        m.put("ts", now);
        // Jenis pekerjaan yang ikut persen menurut kontrak. Yang menjaganya
        // tetap jujur bukan jenisnya, melainkan state-nya: hanya tanda ulil
        // yang bisa mengakhirinya.
        m.put("job_kind", "upload");
        String title = clip(clean(h.title).isEmpty() ? clean(h.videoName) : clean(h.title), 160);
        if (!title.isEmpty()) m.put("title", title);
        // result_path dan outputs sengaja tidak ada. TerUpload hanya memegang
        // URI dari pemilih berkas Android, bukan path sungguhan, dan path
        // karangan di log lebih menyesatkan daripada path yang kosong.
        return shrink(m);
    }

    public static String json(Map<String, Object> payload) {
        return MiniJson.write(payload);
    }

    public static String base64(Map<String, Object> payload) {
        return Base64.getEncoder().encodeToString(
                json(payload).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Kirim satu kabar, dan telan semua kegagalannya.
     *
     * TerIntegrasi yang belum terpasang, belum pernah dibuka, atau broadcast
     * yang ditolak sistem semuanya berakhir sama: kabarnya hilang, sedangkan
     * persiapan, pengantaran, dan tanda ulil tetap tersimpan seperti sebelum
     * kabar ini ada. Pemanggil menyimpan riwayatnya lebih dulu, jadi tidak ada
     * urutan di sini yang bisa mengorbankan catatan ulil demi kabar.
     */
    public static boolean sendQuietly(Store.HistoryEntry h, Store.Status status,
                                      Transport transport) {
        try {
            if (h == null || status == null || transport == null) return false;
            Map<String, Object> p = payload(h, status, System.currentTimeMillis(), null);
            if (clean(String.valueOf(p.get("job_id"))).isEmpty()) return false;
            transport.send(ACTION, PACKAGE, base64(p));
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Pagar terakhir kontrak: seluruh JSON maksimal 6.000 byte UTF-8. */
    private static Map<String, Object> shrink(Map<String, Object> m) {
        while (json(m).getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            String message = String.valueOf(m.get("message"));
            if (message.length() > 80) m.put("message", clip(message, 80));
            else if (m.remove("title") == null) break;
        }
        return m;
    }

    /** Satu baris bersih: spasi diringkas, aksara kendali dibuang. */
    static String clean(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        boolean space = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                space = true;
                continue;
            }
            if (space && b.length() > 0) b.append(' ');
            space = false;
            b.append(c);
        }
        return b.toString();
    }

    static String clip(String s, int limit) {
        String v = s == null ? "" : s;
        if (v.length() <= limit) return v;
        int end = limit - 1;
        // Jangan memotong di tengah pasangan surrogate: JSON-nya akan membawa
        // setengah aksara yang tidak bisa dibaca penerima dengan benar.
        if (end > 0 && Character.isHighSurrogate(v.charAt(end - 1))) end--;
        return v.substring(0, end).trim() + "…";
    }
}
