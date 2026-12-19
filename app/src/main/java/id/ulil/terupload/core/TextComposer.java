package id.ulil.terupload.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Penyusun judul, deskripsi, dan hashtag per platform.
 *
 * Dua sumber bahan, persis seperti rencananya:
 *
 * 1. Otomatis — metadata.json dari TermuxTube/TerClipper. Teksnya sudah
 *    dibuat AI di sana, jadi TerUpload tidak memanggil AI lagi dan tidak
 *    memegang API key apa pun; tugasnya menyesuaikan teks itu per platform.
 * 2. Manual — topik, kata kunci, catatan, dan sudut dari pengguna sendiri,
 *    disusun lokal dengan templat bahasa Indonesia. Ini bukan AI dan layar
 *    mengatakannya terus terang; hasilnya titik awal yang wajib bisa diedit.
 *
 * Aturan yang tidak ditawar di kedua jalur: kredit sumber tetap ikut walau
 * teks harus dipendekkan, #shorts hanya untuk YouTube potret pendek, dan
 * pemotongan terjadi di batas kata.
 */
public final class TextComposer {

    public static final class Draft {
        public String title = "";
        public List<String> titleCandidates = new ArrayList<>();
        public String body = "";        // deskripsi/keterangan tanpa hashtag
        public List<String> hashtags = new ArrayList<>();
        public String sourceUrl = "";
        public Platform platform = Platform.YOUTUBE;

        public String hashtagLine() { return String.join(" ", hashtags); }

        /** Teks yang ditempel ke kolom deskripsi/keterangan, hashtag di akhir. */
        public String captionText() {
            String b = body.trim(), h = hashtagLine();
            if (b.isEmpty()) return h;
            return h.isEmpty() ? b : b + "\n\n" + h;
        }

        /** Semua isian sekaligus, untuk platform satu kolom atau untuk catatan. */
        public String allText() {
            if (!platform.hasSeparateTitle) return captionText();
            String c = captionText();
            return title.isEmpty() ? c : title + "\n\n" + c;
        }

        public int captionLength() { return captionText().length(); }
        public boolean withinLimit() {
            return captionLength() <= platform.captionLimit
                    && (platform.titleLimit == 0 || title.length() <= platform.titleLimit)
                    && hashtags.size() <= platform.hashtagMax;
        }
    }

    // ------------------------------------------------------------------ //
    // Jalur 1: otomatis dari metadata.json
    // ------------------------------------------------------------------ //

    public static Draft fromMetadata(Metadata md, Platform p, Store.AccountSlot slot) {
        Draft d = new Draft();
        d.platform = p;
        d.sourceUrl = md.sourceUrl;
        d.titleCandidates = new ArrayList<>(md.titles);
        String firstTitle = md.titles.isEmpty() ? md.originalTitle : md.titles.get(0);

        List<String> tags = new ArrayList<>(md.hashtags);
        if (slot != null) tags.addAll(slot.defaultHashtags);
        d.hashtags = cleanHashtags(tags, p, md.qualifiesForShorts());

        String body = md.description.trim();
        if (slot != null && !slot.footer.trim().isEmpty()
                && !body.contains(slot.footer.trim())) {
            body = (body + "\n\n" + slot.footer.trim()).trim();
        }
        if (p.hasSeparateTitle) {
            d.title = truncateWords(firstTitle, p.titleLimit);
            d.body = fitCaption(body, d.hashtags, md.sourceUrl, p.captionLimit);
        } else {
            // Satu kolom: judul jadi baris pertama, karena itulah yang dibaca orang.
            String combined = firstTitle.isEmpty() ? body
                    : (body.isEmpty() || body.startsWith(firstTitle) ? body : firstTitle + "\n\n" + body);
            d.title = firstTitle;
            d.body = fitCaption(combined, d.hashtags, md.sourceUrl, p.captionLimit);
        }
        return d;
    }

    // ------------------------------------------------------------------ //
    // Jalur 2: manual dari bahan pengguna (lokal, bukan AI)
    // ------------------------------------------------------------------ //

    public static Draft fromManual(String topic, String keywordsCsv, String notes, String angle,
                                   String sourceUrl, Platform p, Store.AccountSlot slot) {
        String topik = clean(topic), sudut = clean(angle), catatan = (notes == null ? "" : notes.trim());
        if (topik.isEmpty()) throw new IllegalArgumentException("Isi topiknya dulu, satu kalimat saja cukup.");
        List<String> keywords = splitKeywords(keywordsCsv);

        Draft d = new Draft();
        d.platform = p;
        d.sourceUrl = sourceUrl == null ? "" : sourceUrl.trim();
        d.titleCandidates = manualTitles(topik, sudut, keywords);

        List<String> tags = new ArrayList<>();
        for (String k : keywords) tags.add(hashtagFrom(k));
        if (slot != null) tags.addAll(slot.defaultHashtags);
        d.hashtags = cleanHashtags(tags, p, false);

        StringBuilder body = new StringBuilder();
        body.append(topik.endsWith(".") ? topik : topik + ".");
        if (!sudut.isEmpty()) body.append("\n\n").append(sudut.endsWith(".") ? sudut : sudut + ".");
        if (!catatan.isEmpty()) body.append("\n\n").append(catatan);
        if (!keywords.isEmpty()) body.append("\n\nKata kunci: ").append(String.join(", ", keywords));
        if (slot != null && !slot.footer.trim().isEmpty()) body.append("\n\n").append(slot.footer.trim());

        String firstTitle = d.titleCandidates.isEmpty() ? topik : d.titleCandidates.get(0);
        if (p.hasSeparateTitle) {
            d.title = truncateWords(firstTitle, p.titleLimit);
            d.body = fitCaption(body.toString(), d.hashtags, d.sourceUrl, p.captionLimit);
        } else {
            d.title = firstTitle;
            d.body = fitCaption(firstTitle + "\n\n" + body, d.hashtags, d.sourceUrl, p.captionLimit);
        }
        return d;
    }

    /** Tiga calon judul dari templat; berbeda satu sama lain, di bawah 70 karakter bila bisa. */
    static List<String> manualTitles(String topik, String sudut, List<String> keywords) {
        String inti = truncateWords(topik.replaceAll("\\.$", ""), 69);
        List<String> raw = new ArrayList<>();
        raw.add(inti);
        if (!sudut.isEmpty()) raw.add(truncateWords(sudut.replaceAll("\\.$", ""), 69));
        if (!keywords.isEmpty()) {
            String k = titleCase(keywords.get(0));
            if (!inti.toLowerCase(Locale.ROOT).contains(keywords.get(0).toLowerCase(Locale.ROOT)))
                raw.add(truncateWords(inti + " | " + k, 69));
            raw.add(truncateWords("Kisah " + k + ": " + inti, 69));
        }
        raw.add(truncateWords(inti + " (Subtitle Indonesia)", 69));
        raw.add(truncateWords("Nonton " + inti, 69));
        List<String> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String t : raw) {
            String c = clean(t);
            if (!c.isEmpty() && seen.add(c.toLowerCase(Locale.ROOT))) out.add(c);
            if (out.size() == 3) break;
        }
        return out;
    }

    // ------------------------------------------------------------------ //
    // Bantuan riset dari subtitle (lokal)
    // ------------------------------------------------------------------ //

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "yang","dan","di","ke","dari","ini","itu","tidak","ada","akan","untuk","dengan","pada",
            "aku","kamu","dia","mereka","kami","kita","saya","kau","nya","lah","pun","juga","sudah",
            "belum","bukan","jangan","harus","bisa","ingin","mau","tahu","lihat","kata","satu","dua",
            "dalam","atas","oleh","karena","tapi","tetapi","kalau","jika","saat","ketika","seperti",
            "sangat","lebih","paling","sekali","saja","hanya","semua","setiap","apa","siapa","mengapa",
            "bagaimana","kapan","mana","begitu","beginilah","oh","ya","yah","hei","ayo","mari","tolong"));

    /**
     * Teks dialog dari subtitle, tanpa nomor urut, timestamp, atau kepala gaya.
     *
     * SRT, VTT, dan ASS/SSA ditangani masing-masing, karena ketiganya memang
     * berbeda bentuk. ASS dulu lewat jalur SRT, dan akibatnya kepala gayanya
     * ("Script Info", nama font, "V4+ Styles") serta kata "Dialogue" di
     * setiap baris ikut terhitung sebagai kata dialog — kata kunci yang
     * paling sering muncul pun jadi "dialogue", bukan isi filmnya.
     */
    public static String subtitleText(String raw) {
        if (raw == null) return "";
        String text = raw.startsWith("\uFEFF") ? raw.substring(1) : raw;
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        if (looksLikeAss(text)) return assText(text);
        StringBuilder b = new StringBuilder();
        boolean inNote = false;
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (t.isEmpty()) { inNote = false; continue; }
            if (inNote) continue;                       // blok NOTE VTT bukan dialog
            if (t.equals("NOTE") || t.startsWith("NOTE ") || t.startsWith("NOTE\t")) {
                inNote = true; continue;
            }
            if (t.matches("\\d+") || t.contains("-->") || t.startsWith("WEBVTT")
                    || t.startsWith("STYLE") || t.startsWith("REGION")) continue;
            t = t.replaceAll("<[^>]+>", "").replaceAll("\\{\\\\[^}]+}", "").trim();
            if (!t.isEmpty()) { if (b.length() > 0) b.append(' '); b.append(t); }
        }
        return b.toString();
    }

    private static boolean looksLikeAss(String text) {
        for (String line : text.split("\n", 60)) {
            String t = line.trim();
            if (t.equalsIgnoreCase("[Script Info]") || t.equalsIgnoreCase("[Events]")
                    || t.equalsIgnoreCase("[V4+ Styles]") || t.equalsIgnoreCase("[V4 Styles]"))
                return true;
            if (t.startsWith("Dialogue:") || t.startsWith("Dialogue :")) return true;
        }
        return false;
    }

    /**
     * Dialog dari ASS/SSA: hanya baris Dialogue di bagian [Events].
     *
     * Kolom teksnya dicari dari baris Format: berkasnya sendiri, bukan
     * diasumsikan, karena urutan kolom boleh berbeda dan SSA lama punya
     * jumlah kolom lain. Teksnya sendiri boleh memuat koma, jadi pemisahannya
     * berhenti di kolom teks. Tag gaya {\\...}, pemecah baris \\N, dan
     * spasi keras \\h dibuang; baris Comment bukan dialog.
     */
    private static String assText(String text) {
        StringBuilder b = new StringBuilder();
        // Berkas yang tidak menulis kepala [Events] sama sekali tetap dibaca
        // baris Dialogue-nya; yang menuliskannya dihormati batas bagiannya.
        boolean inEvents = !text.toLowerCase(Locale.ROOT).contains("[events]");
        int textIndex = 9;   // bawaan ASS, dipakai hanya bila Format: tidak ada
        for (String line : text.split("\n")) {
            String t = line.trim();
            if (t.startsWith("[") && t.endsWith("]")) {
                inEvents = t.equalsIgnoreCase("[Events]");
                continue;
            }
            if (!inEvents) continue;
            if (t.regionMatches(true, 0, "Format:", 0, 7)) {
                String[] cols = t.substring(7).split(",");
                for (int i = 0; i < cols.length; i++)
                    if (cols[i].trim().equalsIgnoreCase("Text")) textIndex = i;
                continue;
            }
            if (!t.regionMatches(true, 0, "Dialogue:", 0, 9)) continue;
            String[] parts = t.substring(9).split(",", textIndex + 1);
            if (parts.length <= textIndex) continue;    // baris rusak, bukan dialog
            String said = parts[textIndex]
                    .replaceAll("\\{[^}]*\\}", " ")
                    .replace("\\N", " ").replace("\\n", " ").replace("\\h", " ")
                    .replaceAll("\\s+", " ").trim();
            if (!said.isEmpty()) { if (b.length() > 0) b.append(' '); b.append(said); }
        }
        return b.toString();
    }

    /** Kata yang paling sering muncul di dialog, untuk bahan kata kunci. */
    public static List<String> topKeywords(String dialogue, int max) {
        Map<String, Integer> freq = new HashMap<>();
        for (String w : dialogue.toLowerCase(Locale.ROOT).split("[^\\p{L}]+")) {
            if (w.length() < 4 || STOP.contains(w)) continue;
            freq.merge(w, 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(freq.entrySet());
        list.sort((a, b2) -> {
            int c = Integer.compare(b2.getValue(), a.getValue());
            return c != 0 ? c : a.getKey().compareTo(b2.getKey());
        });
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : list) {
            if (e.getValue() < 2) break;
            out.add(e.getKey());
            if (out.size() >= max) break;
        }
        return out;
    }

    // ------------------------------------------------------------------ //
    // Aturan bersama
    // ------------------------------------------------------------------ //

    public static List<String> cleanHashtags(List<String> in, Platform p, boolean shorts) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        Set<String> seen = new HashSet<>();
        for (String raw : in == null ? new ArrayList<String>() : in) {
            String h = hashtagFrom(raw);
            if (h.length() < 2) continue;
            String key = h.toLowerCase(Locale.ROOT);
            if (key.equals("#shorts") && !(p == Platform.YOUTUBE && shorts)) continue;
            if (seen.add(key)) out.add(h);
            if (out.size() >= p.hashtagMax) break;
        }
        if (p == Platform.YOUTUBE && shorts && !seen.contains("#shorts")) {
            List<String> l = new ArrayList<>(out);
            if (l.size() >= p.hashtagMax) l.remove(l.size() - 1);
            l.add("#shorts");
            return l;
        }
        return new ArrayList<>(out);
    }

    public static String hashtagFrom(String raw) {
        if (raw == null) return "";
        String s = raw.trim().replaceFirst("^#+", "");
        StringBuilder b = new StringBuilder();
        boolean cap = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                b.append(cap ? Character.toUpperCase(c) : c);
                cap = false;
            } else if (b.length() > 0) cap = true;
        }
        return b.length() == 0 ? "" : "#" + b;
    }

    public static List<String> splitKeywords(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null) return out;
        Set<String> seen = new HashSet<>();
        for (String k : csv.split("[,;\\n]")) {
            String c = clean(k);
            if (!c.isEmpty() && seen.add(c.toLowerCase(Locale.ROOT))) out.add(c);
        }
        return out;
    }

    /**
     * Pendekkan isi supaya isi + hashtag muat di batas platform, dengan kredit
     * sumber yang selalu dipertahankan di akhir. Kredit yang hilang karena
     * pemotongan bukan pilihan di aplikasi ini.
     */
    static String fitCaption(String body, List<String> hashtags, String sourceUrl, int limit) {
        String tags = String.join(" ", hashtags);
        int reserved = tags.isEmpty() ? 0 : tags.length() + 2;
        String credit = (sourceUrl == null || sourceUrl.trim().isEmpty())
                ? "" : "Video asli: " + sourceUrl.trim();
        String text = body == null ? "" : body.trim();
        if (!credit.isEmpty()) {
            // Kredit dari metadata biasanya sudah ada di deskripsi; angkat dulu
            // supaya posisinya pasti di akhir dan tidak ikut terpotong.
            text = text.replace(credit, "").replace(sourceUrl.trim(), "")
                    .replaceAll("Video asli:\\s*$", "").trim();
            text = text.replaceAll("\n{3,}", "\n\n");
        }
        int room = limit - reserved - (credit.isEmpty() ? 0 : credit.length() + 2);
        if (room < 0) room = 0;
        if (text.length() > room) text = truncateWords(text, room);
        if (credit.isEmpty()) return text;
        return text.isEmpty() ? credit : text + "\n\n" + credit;
    }

    /** Potong di batas kata, tambah elipsis hanya bila memang terpotong. */
    public static String truncateWords(String s, int limit) {
        String t = s == null ? "" : s.trim();
        if (limit <= 0) return "";
        if (t.length() <= limit) return t;
        if (limit <= 1) return t.substring(0, limit);
        String cut = t.substring(0, limit - 1);
        int sp = Math.max(cut.lastIndexOf(' '), cut.lastIndexOf('\n'));
        if (sp > limit / 3) cut = cut.substring(0, sp);
        return cut.replaceAll("[\\s,;:|\\-]+$", "") + "…";
    }

    static String clean(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    static String titleCase(String s) {
        String[] w = clean(s).split(" ");
        StringBuilder b = new StringBuilder();
        for (String x : w) {
            if (x.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(x.charAt(0)));
            if (x.length() > 1) b.append(x.substring(1));
        }
        return b.toString();
    }
}
