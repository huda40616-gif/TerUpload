package id.ulil.terupload.core;

import java.util.Locale;

/**
 * Format berkas video dan apa yang jujur bisa dikatakan soal penerimaannya.
 *
 * Share intent Android hanya membuktikan sistem menerima kirimannya. Ia
 * tidak membuktikan aplikasi tujuan menerima wadah atau codec-nya, dan
 * penolakan itu biasanya baru terlihat sesudah pengguna jauh masuk ke layar
 * unggahan. Karena itu formatnya disebut sebelum video diantar, dan tipe
 * MIME-nya disebut apa adanya alih-alih selalu "video/*" — aplikasi tujuan
 * berhak tahu ia sedang ditawari MKV.
 */
public final class VideoFormat {

    private VideoFormat() {}

    public static String extension(String name) {
        String n = name == null ? "" : name.trim();
        int dot = n.lastIndexOf('.');
        if (dot < 0 || dot == n.length() - 1) return "";
        return n.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Tipe MIME dari akhirannya; "video/*" hanya bila memang tidak dikenal. */
    public static String mimeType(String name) {
        switch (extension(name)) {
            case "mp4": case "m4v": return "video/mp4";
            case "mkv": return "video/x-matroska";
            case "webm": return "video/webm";
            case "mov": return "video/quicktime";
            case "avi": return "video/x-msvideo";
            default: return "video/*";
        }
    }

    /**
     * Peringatan sebelum mengantar, atau teks kosong untuk MP4. Isinya
     * kemungkinan, bukan janji: aturan tiap platform berubah sendiri, dan
     * TerUpload tidak punya internet untuk menanyakannya.
     */
    public static String deliveryWarning(String name) {
        switch (extension(name)) {
            case "mp4":
            case "m4v":
                return "";
            case "mkv":
                return "Video ini MKV. Aplikasi media sosial kemungkinan besar menolak MKV, "
                        + "atau menerimanya lalu gagal di tengah unggahan — apalagi MKV "
                        + "softsub, yang subtitle-nya juga tidak akan ikut terbaca. MP4 "
                        + "jauh lebih aman untuk diunggah. Kalau di folder hasil yang sama "
                        + "ada versi MP4-nya, pakai yang itu.";
            case "webm":
                return "Video ini WebM. Sebagian aplikasi media sosial menolak WebM atau "
                        + "mengubahnya lama sekali; MP4 jauh lebih aman untuk diunggah.";
            case "mov":
                return "Video ini MOV. Kebanyakan aplikasi menerimanya, tapi MP4 tetap "
                        + "yang paling aman bila ada pilihannya.";
            case "":
                return "Nama berkas ini tidak membawa akhiran format, jadi TerUpload tidak "
                        + "tahu wadahnya apa. Aplikasi tujuan bisa menolaknya tanpa sebab "
                        + "yang jelas; MP4 adalah pilihan paling aman.";
            default:
                return "Video ini berformat ." + extension(name) + ", yang belum tentu "
                        + "diterima aplikasi media sosial. MP4 jauh lebih aman untuk diunggah.";
        }
    }

    /** Selain MP4, pengantaran minta penegasan sekali supaya tidak kaget. */
    public static boolean needsDeliveryConfirmation(String name) {
        return !deliveryWarning(name).isEmpty();
    }
}
