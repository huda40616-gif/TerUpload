package id.ulil.terupload.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pencocok video dan metadata: keduanya harus terbukti satu pekerjaan.
 *
 * Ini penjaga paling penting di TerUpload. Judul yang kurang bagus itu
 * kekurangan kecil; kredit sumber video A yang menempel di video B adalah
 * kesalahan serius, dan sebelum kelas ini ada tidak ada satu pun peringatan
 * yang menghalanginya.
 *
 * Aturannya persis kontrak bersama keluarga Ter (19 Desember 2026):
 *
 * 1. Jalur utama satu folder per video. Metadata dan video berada di folder
 *    yang sama, dan video_file cocok bila kolomnya ada.
 * 2. Berkas lama tanpa video_file: video_id metadata cocok dengan [id] di
 *    nama folder, atau foldernya hanya berisi satu video. Kalau ragu,
 *    peringatan — aplikasi tidak menebak.
 * 3. Pilihan terpisah: [id] di nama berkas atau folder video yang berbeda
 *    dari video_id metadata berarti tidak cocok.
 *
 * Ada tiga putusan, dan bedanya penting. COCOK berarti identitasnya
 * terbukti. TIDAK_COCOK berarti ada bukti keduanya pekerjaan berbeda.
 * TIDAK_TERBUKTI berarti tidak ada bukti ke arah mana pun — berkas lama yang
 * dipilih terpisah sering berakhir di sini, dan itu bukan tuduhan, hanya
 * pengakuan bahwa aplikasi tidak tahu. Dua putusan terakhir sama-sama
 * menghalangi pengantaran sampai pengguna memperbaiki pasangannya atau
 * menegaskan secara sadar bahwa ia sudah memeriksa sendiri.
 *
 * Satu kelonggaran yang disengaja: bila [id] folder atau nama folder hasil
 * membuktikan pekerjaannya sama, berkas video yang berbeda dari video_file
 * tetap dianggap cocok. Folder TermuxTube memang bisa berisi MKV softsub
 * sekaligus MP4 hardsub dari film yang sama, dan menyuruh pengguna mengantar
 * MKV hanya karena metadata menunjuk berkas itu akan berlawanan dengan
 * peringatan format aplikasi ini sendiri. Kredit sumbernya tetap benar,
 * karena yang terbukti sama adalah pekerjaannya.
 */
public final class Pairing {

    public enum Verdict { COCOK, TIDAK_TERBUKTI, TIDAK_COCOK }

    /** Apa yang diketahui aplikasi tentang video yang sedang dipilih. */
    public static final class Video {
        public final String name;
        /** Nama folder video bila pemilih berkas Android memberitahukannya. */
        public final String folderName;
        /** Benar hanya bila video dan metadata diambil dari satu folder hasil. */
        public final boolean sameFolder;
        /** Jumlah video di folder itu, atau -1 bila tidak diketahui. */
        public final int videosInFolder;

        public Video(String name, String folderName, boolean sameFolder, int videosInFolder) {
            this.name = name == null ? "" : name;
            this.folderName = folderName == null ? "" : folderName;
            this.sameFolder = sameFolder;
            this.videosInFolder = videosInFolder;
        }

        /** Video yang dipilih sendiri lewat pemilih berkas atau share intent. */
        public static Video separate(String name, String folderName) {
            return new Video(name, folderName, false, -1);
        }
    }

    public static final class Result {
        public final Verdict verdict;
        /** Sebab putusannya dalam bahasa yang bisa dibaca pengguna. */
        public final List<String> reasons;

        Result(Verdict verdict, List<String> reasons) {
            this.verdict = verdict;
            this.reasons = reasons;
        }

        public boolean cocok() { return verdict == Verdict.COCOK; }

        /** Pengantaran berhenti sampai cocok, atau pengguna menegaskan sadar. */
        public boolean blocksDelivery(boolean userConfirmed) {
            return !cocok() && !userConfirmed;
        }

        public String headline() {
            switch (verdict) {
                case COCOK:
                    return "Video dan metadata terbukti satu pekerjaan.";
                case TIDAK_COCOK:
                    return "Video dan metadata ini kelihatannya BUKAN pasangan. "
                            + "Kredit sumbernya bisa salah, jadi TerUpload tidak akan "
                            + "mengantarnya sebelum kamu memperbaikinya atau menegaskan "
                            + "sendiri bahwa pasangannya memang benar.";
                default:
                    return "TerUpload tidak bisa membuktikan video dan metadata ini satu "
                            + "pekerjaan. Periksa sendiri dulu; pengantaran menunggu "
                            + "penegasanmu.";
            }
        }

        public String explanation() {
            return reasons.isEmpty() ? headline()
                    : headline() + "\n• " + String.join("\n• ", reasons);
        }
    }

    /**
     * Bolehkah metadata dan draf yang sudah ada bertahan sesudah video diganti?
     *
     * Hanya dua keadaan yang boleh: pasangan barunya terbukti cocok, atau
     * belum pernah ada video sama sekali sehingga metadata itu memang sedang
     * menunggu video pertamanya. "Belum terbukti" sesudah ada video lama
     * ikut dikosongkan, karena teks video sebelumnya yang diam-diam bertahan
     * persis cara kredit sumber yang salah sampai terunggah. Yang menjaga
     * keadaan kedua adalah putusan pasangannya, yang tetap menghalangi
     * pengantaran sampai cocok atau ditegaskan sendiri.
     */
    public static boolean oldWorkSurvives(boolean hadPreviousVideo, Result result) {
        return !hadPreviousVideo || (result != null && result.cocok());
    }

    private static final Pattern BRACKET = Pattern.compile("\\[([A-Za-z0-9_\\-]{4,})\\]");

    /** Semua token [seperti-ini] di sebuah nama, urut kemunculannya. */
    public static List<String> bracketIds(String name) {
        List<String> out = new ArrayList<>();
        if (name == null) return out;
        Matcher m = BRACKET.matcher(name);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    /**
     * [id] terakhir di nama folder. Folder hasil TermuxTube berbentuk
     * "judul bersih [id video]", jadi kurung terakhirlah identitasnya, bukan
     * kurung yang kebetulan ada di judul filmnya.
     */
    public static String folderId(String folderName) {
        List<String> ids = bracketIds(folderName);
        return ids.isEmpty() ? "" : ids.get(ids.size() - 1);
    }

    public static Result check(Metadata md, Video video) {
        return check(md, video, "");
    }

    /**
     * @param metadataFolderName nama folder tempat metadata diambil bila
     *        pemilih berkas memberitahukannya; kosong bila tidak diketahui.
     *        Dua berkas terpisah yang ternyata berasal dari folder bernama
     *        sama adalah bukti nyata, jadi bukti itu dipakai.
     */
    public static Result check(Metadata md, Video video, String metadataFolderName) {
        List<String> r = new ArrayList<>();
        if (md == null) {
            r.add("Belum ada metadata, jadi belum ada pasangan yang perlu dibuktikan.");
            return new Result(Verdict.TIDAK_TERBUKTI, r);
        }
        String videoName = video == null ? "" : video.name;
        String folder = video == null ? "" : video.folderName;
        if (videoName.isEmpty()) {
            r.add("Belum ada video dipilih.");
            return new Result(Verdict.TIDAK_TERBUKTI, r);
        }
        String mdFolder = metadataFolderName == null ? "" : metadataFolderName;
        boolean sameFolder = video.sameFolder
                || (!folder.isEmpty() && folder.equals(mdFolder));

        // --- identitas dari [id] ---
        String fid = folderId(folder);
        boolean idMatch = false;
        if (!md.videoId.isEmpty()) {
            // Kurung yang panjangnya beda dari id aslinya tidak diperlakukan
            // sebagai id ([Official] di judul bukan identitas); pasangan
            // seperti itu jatuh ke "tidak terbukti", yang tetap menghalangi
            // pengantaran tanpa menuduh yang belum tentu salah.
            if (!fid.isEmpty() && !fid.equals(md.videoId)
                    && fid.length() == md.videoId.length()) {
                r.add("Folder video bertanda [" + fid + "], sedangkan metadata milik video "
                        + md.videoId + ". Itu dua video berbeda.");
                return new Result(Verdict.TIDAK_COCOK, r);
            }
            if (fid.equals(md.videoId)) idMatch = true;
            for (String token : bracketIds(videoName)) {
                if (token.equals(md.videoId)) {
                    idMatch = true;
                } else if (token.length() == md.videoId.length() && !idMatch) {
                    // Hanya token sepanjang id aslinya yang diperlakukan sebagai
                    // id; [Official] atau [1080p] di judul bukan identitas.
                    r.add("Nama berkas video bertanda [" + token + "], sedangkan metadata "
                            + "milik video " + md.videoId + ". Itu dua video berbeda.");
                    return new Result(Verdict.TIDAK_COCOK, r);
                }
            }
        }

        boolean folderNameMatch = !md.folderName.isEmpty() && md.folderName.equals(folder);
        boolean videoFileKnown = !md.videoFile.isEmpty();
        boolean videoFileMatch = videoFileKnown && md.videoFile.equals(videoName);
        boolean jobProven = idMatch || folderNameMatch;

        // --- pekerjaan terbukti sama lewat identitas folder ---
        if (jobProven) {
            if (idMatch) r.add("Tanda [" + md.videoId + "] cocok dengan video_id metadata.");
            if (folderNameMatch) r.add("Nama folder cocok dengan folder_name metadata (\""
                    + md.folderName + "\").");
            if (videoFileMatch) {
                r.add("Nama berkas video persis seperti video_file metadata.");
            } else if (videoFileKnown) {
                r.add("Berkas yang kamu pilih (\"" + videoName + "\") berbeda dari video_file "
                        + "metadata (\"" + md.videoFile + "\"), tapi foldernya membuktikan "
                        + "pekerjaannya sama — misalnya MP4 dan MKV dari film yang sama. "
                        + "Kredit sumbernya tetap benar.");
            }
            return new Result(Verdict.COCOK, r);
        }

        // --- satu folder per video ---
        if (sameFolder) {
            r.add("Video dan metadata diambil dari folder yang sama"
                    + (folder.isEmpty() ? "." : " (\"" + folder + "\")."));
            if (videoFileMatch) {
                r.add("Nama berkas video persis seperti video_file metadata.");
                return new Result(Verdict.COCOK, r);
            }
            if (!videoFileKnown && video.videosInFolder == 1) {
                r.add("Metadata lama ini tidak menulis video_file, tapi foldernya hanya "
                        + "berisi satu video, jadi pasangannya tidak meragukan.");
                return new Result(Verdict.COCOK, r);
            }
            if (videoFileKnown) {
                r.add("Metadata menunjuk \"" + md.videoFile + "\", sedangkan yang dipilih \""
                        + videoName + "\". Folder yang sama belum cukup membuktikan keduanya "
                        + "satu pekerjaan, karena folder ini tidak membawa [id] yang cocok.");
            } else {
                r.add("Metadata lama ini tidak menulis video_file dan foldernya berisi "
                        + (video.videosInFolder > 1 ? video.videosInFolder + " video"
                                                   : "lebih dari satu kemungkinan")
                        + ", jadi TerUpload tidak menebak mana pasangannya.");
            }
            return new Result(Verdict.TIDAK_TERBUKTI, r);
        }

        // --- dipilih terpisah ---
        if (videoFileKnown && !videoFileMatch) {
            r.add("Metadata menunjuk berkas \"" + md.videoFile + "\", sedangkan video yang "
                    + "dipilih \"" + videoName + "\", dan keduanya tidak diambil dari folder "
                    + "yang sama. Bisa saja berkasnya kamu ganti nama, tapi bisa juga ini "
                    + "memang video lain.");
            return new Result(Verdict.TIDAK_COCOK, r);
        }
        if (videoFileMatch) {
            r.add("Nama berkasnya persis seperti video_file metadata (\"" + md.videoFile
                    + "\"), tapi berkasnya dipilih terpisah dan foldernya tidak terbukti sama. "
                    + "Nama yang sama bisa ada di dua folder berbeda.");
            return new Result(Verdict.TIDAK_TERBUKTI, r);
        }
        if (!md.folderName.isEmpty() && !folder.isEmpty()) {
            r.add("Metadata berasal dari folder \"" + md.folderName + "\", sedangkan video "
                    + "dipilih dari folder \"" + folder + "\".");
        } else if (md.videoId.isEmpty()) {
            r.add("Metadata ini tidak membawa video_id, video_file, maupun nama folder, "
                    + "jadi tidak ada identitas yang bisa dicocokkan.");
        } else {
            r.add("Tidak ada tanda [" + md.videoId + "] di nama berkas maupun folder video, "
                    + "dan metadata lama ini tidak menulis video_file. Cara paling aman: "
                    + "pilih folder hasil videonya, jangan berkasnya satu-satu.");
        }
        return new Result(Verdict.TIDAK_TERBUKTI, r);
    }
}
