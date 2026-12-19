package id.ulil.terupload.core;

/**
 * Platform tujuan dan batas aman teksnya.
 *
 * Batas di sini sengaja konservatif ("batas aman"), bukan janji soal aturan
 * platform hari ini: platform mengubah batasnya sendiri tanpa memberi tahu
 * aplikasi ini, jadi teks disusun cukup pendek supaya tidak ditolak, dan
 * pengguna tetap bisa mengeditnya. Yang TIDAK ada di sini, dan memang tidak
 * akan ada: alamat API unggahan, OAuth, token, atau cookie. TerUpload hanya
 * mengantar video ke aplikasi resmi lewat share intent Android, lalu
 * pengguna sendiri yang menempel isian dan menekan unggah.
 */
public enum Platform {
    YOUTUBE("youtube", "YouTube", new String[]{"com.google.android.youtube"},
            100, 5000, 15, true,
            "https://www.youtube.com/results?search_query=",
            "Di YouTube: tempel judul, lalu deskripsi (kredit sumber sudah ikut). "
                    + "Periksa pilihan penonton dan visibilitas sebelum unggah."),
    TIKTOK("tiktok", "TikTok",
            new String[]{"com.ss.android.ugc.trill", "com.zhiliaoapp.musically"},
            0, 2200, 10, false,
            "https://www.tiktok.com/search?q=",
            "Di TikTok: satu kolom keterangan. Salin \"Semua teks\" lalu tempel sekali."),
    INSTAGRAM("instagram", "Instagram", new String[]{"com.instagram.android"},
            0, 2200, 30, false,
            "https://www.instagram.com/explore/search/keyword/?q=",
            "Di Instagram: pilih Reels, lalu tempel \"Semua teks\" ke keterangan."),
    FACEBOOK("facebook", "Facebook", new String[]{"com.facebook.katana"},
            0, 5000, 10, false,
            "https://www.facebook.com/search/videos/?q=",
            "Di Facebook: tempel \"Semua teks\". Periksa siapa yang bisa melihatnya."),
    X("x", "X (Twitter)", new String[]{"com.twitter.android"},
            0, 280, 3, false,
            "https://x.com/search?q=",
            "Di X teksnya hanya 280 karakter, jadi TerUpload sudah memendekkannya. "
                    + "Kredit sumber tetap dipertahankan."),
    TELEGRAM("telegram", "Telegram", new String[]{"org.telegram.messenger", "org.telegram.messenger.web"},
            0, 1024, 10, false,
            "https://t.me/s/",
            "Di Telegram: pilih kanal atau chat milikmu, lalu tempel \"Semua teks\" "
                    + "sebagai keterangan video.");

    public final String id;
    public final String label;
    /** Nama paket aplikasi resminya, urut dari yang paling mungkin ada. */
    public final String[] packages;
    /** Batas judul terpisah; 0 berarti platform ini hanya punya satu keterangan. */
    public final int titleLimit;
    /** Batas aman deskripsi/keterangan, termasuk kredit dan hashtag. */
    public final int captionLimit;
    public final int hashtagMax;
    public final boolean hasSeparateTitle;
    public final String searchPrefix;
    public final String stepNote;

    Platform(String id, String label, String[] packages, int titleLimit, int captionLimit,
             int hashtagMax, boolean hasSeparateTitle, String searchPrefix, String stepNote) {
        this.id = id; this.label = label; this.packages = packages;
        this.titleLimit = titleLimit; this.captionLimit = captionLimit;
        this.hashtagMax = hashtagMax; this.hasSeparateTitle = hasSeparateTitle;
        this.searchPrefix = searchPrefix; this.stepNote = stepNote;
    }

    public static Platform byId(String id) {
        for (Platform p : values()) if (p.id.equals(id)) return p;
        return YOUTUBE;
    }

    /** Alamat pencarian riset resmi untuk kata kunci ini. */
    public String searchUrl(String keywords) {
        String q = keywords == null ? "" : keywords.trim();
        if (this == TELEGRAM) {
            // Telegram tidak punya halaman pencarian web umum; yang ada hanya
            // halaman kanal publik, jadi kata kunci dibersihkan jadi nama kanal.
            q = q.replaceAll("^@", "").replaceAll("[^A-Za-z0-9_]", "");
            return searchPrefix + q;
        }
        return searchPrefix + urlEncode(q);
    }

    public static String googleSearchUrl(String keywords) {
        return "https://www.google.com/search?q=" + urlEncode(keywords == null ? "" : keywords.trim());
    }

    static String urlEncode(String s) {
        StringBuilder b = new StringBuilder();
        for (byte by : s.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            int c = by & 0xff;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '_' || c == '.' || c == '~') b.append((char) c);
            else b.append(String.format("%%%02X", c));
        }
        return b.toString();
    }
}
