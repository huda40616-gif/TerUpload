package id.ulil.terupload.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Isi satu folder hasil keluarga Ter, dibaca dari daftar nama berkasnya.
 *
 * Kelas ini murni logika nama supaya bisa dites tanpa Android; MainActivity
 * yang mengambil daftar namanya dari pemilih folder resmi Android. Dua hal
 * yang dijaga di sini:
 *
 * Nama metadata di folder hasil adalah "<nama dasar>.metadata.json", bukan
 * "metadata.json" polos — nama polos itu salinan di folder kerja. Keduanya
 * diterima, tapi yang berawalan nama dasar didahulukan.
 *
 * Aplikasi tidak menebak bila pilihannya lebih dari satu. chooseVideo
 * mengembalikan null bila metadata tidak menunjuk berkasnya dan videonya
 * lebih dari satu; layar lalu bertanya, bukan mengambil video pertama yang
 * kebetulan dikembalikan Android. Urutan daftar berkas bisa berubah sesudah
 * folder dipindah, jadi "video pertama" bukan identitas.
 */
public final class ResultFolder {

    private static final String[] VIDEO_EXT = {".mp4", ".mkv", ".webm", ".mov", ".m4v"};
    private static final String[] SUBTITLE_EXT = {".srt", ".ass", ".ssa", ".vtt"};

    private ResultFolder() {}

    private static boolean endsWithAny(String name, String[] exts) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        for (String e : exts) if (n.endsWith(e)) return true;
        return false;
    }

    public static boolean isVideoName(String name) { return endsWithAny(name, VIDEO_EXT); }
    public static boolean isSubtitleName(String name) { return endsWithAny(name, SUBTITLE_EXT); }

    public static boolean isMetadataName(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return n.endsWith(".metadata.json") || n.equals("metadata.json");
    }

    /** Calon metadata, yang bernama dasar lebih dulu, lalu urut nama. */
    public static List<String> metadataCandidates(List<String> names) {
        List<String> named = new ArrayList<>(), plain = new ArrayList<>();
        for (String n : names == null ? new ArrayList<String>() : names) {
            if (!isMetadataName(n)) continue;
            (n.toLowerCase(Locale.ROOT).equals("metadata.json") ? plain : named).add(n);
        }
        named.sort(String::compareToIgnoreCase);
        named.addAll(plain);
        return named;
    }

    /**
     * Video di folder, MP4 lebih dulu. Urutan ini hanya untuk daftar pilihan
     * yang dilihat pengguna — MP4 memang yang paling mungkin diterima
     * platform — dan tidak pernah dipakai memilih sendiri.
     */
    public static List<String> videos(List<String> names) {
        List<String> out = new ArrayList<>();
        for (String n : names == null ? new ArrayList<String>() : names)
            if (isVideoName(n)) out.add(n);
        out.sort((a, b) -> {
            int ra = rank(a), rb = rank(b);
            return ra != rb ? Integer.compare(ra, rb) : a.compareToIgnoreCase(b);
        });
        return out;
    }

    private static int rank(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (int i = 0; i < VIDEO_EXT.length; i++) if (n.endsWith(VIDEO_EXT[i])) return i;
        return VIDEO_EXT.length;
    }

    public static List<String> subtitles(List<String> names) {
        List<String> out = new ArrayList<>();
        for (String n : names == null ? new ArrayList<String>() : names)
            if (isSubtitleName(n)) out.add(n);
        out.sort(String::compareToIgnoreCase);
        return out;
    }

    /**
     * Video yang jelas milik metadata ini, atau null bila pengguna yang harus
     * memilih. video_file yang benar-benar ada di folder menang; folder
     * dengan satu video tidak meragukan; selain itu aplikasi tidak menebak,
     * termasuk bila video_file menunjuk berkas yang sudah tidak ada di sana.
     */
    public static String chooseVideo(Metadata md, List<String> videoNames) {
        List<String> v = videoNames == null ? new ArrayList<>() : videoNames;
        if (md != null && !md.videoFile.isEmpty() && v.contains(md.videoFile)) return md.videoFile;
        if (v.size() == 1) return v.get(0);
        return null;
    }

    /** Subtitle pasangannya bila jelas; nama generik tidak ditebak. */
    public static String chooseSubtitle(Metadata md, List<String> names) {
        List<String> subs = subtitles(names);
        if (md != null && !md.subtitleFile.isEmpty())
            return subs.contains(md.subtitleFile) ? md.subtitleFile : null;
        if (subs.size() == 1) return subs.get(0);
        // Subtitle Indonesia hasil keluarga Ter berakhiran .id.srt; bila itu
        // satu-satunya yang begitu, pilihannya tidak meragukan.
        List<String> id = new ArrayList<>();
        for (String s : subs) if (s.toLowerCase(Locale.ROOT).endsWith(".id.srt")) id.add(s);
        return id.size() == 1 ? id.get(0) : null;
    }
}
