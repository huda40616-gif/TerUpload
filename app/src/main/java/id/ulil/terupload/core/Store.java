package id.ulil.terupload.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Catatan lokal TerUpload: slot akun, riwayat persiapan, dan catatan riset.
 *
 * Slot akun hanya label. Di sini tidak ada kolom kata sandi, token, atau
 * cookie, dan itu disengaja: TerUpload tidak pernah masuk ke akun mana pun,
 * jadi tidak ada alasan menyimpan rahasianya. Status riwayat juga jujur —
 * "dibuka di aplikasi tujuan" adalah sejauh yang aplikasi ini tahu sendiri;
 * "sudah diunggah" hanya muncul kalau pengguna yang menandainya.
 */
public final class Store {
    public static final int MAX_SLOTS_PER_PLATFORM = 5;

    public static final class AccountSlot {
        public String id = UUID.randomUUID().toString();
        public String platformId = Platform.YOUTUBE.id;
        public String label = "";
        public String handle = "";        // nama akun untuk diingat, bukan kredensial
        public String footer = "";        // templat penutup deskripsi akun ini
        public List<String> defaultHashtags = new ArrayList<>();
        public String notes = "";

        public String display() {
            return handle.trim().isEmpty() ? label : label + " (" + handle.trim() + ")";
        }
        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id); m.put("platform", platformId); m.put("label", label);
            m.put("handle", handle); m.put("footer", footer);
            m.put("default_hashtags", new ArrayList<>(defaultHashtags)); m.put("notes", notes);
            return m;
        }
        static AccountSlot fromJson(Map<String, Object> m) {
            AccountSlot a = new AccountSlot();
            a.id = or(MiniJson.str(m, "id"), a.id);
            a.platformId = Platform.byId(MiniJson.str(m, "platform")).id;
            a.label = MiniJson.str(m, "label"); a.handle = MiniJson.str(m, "handle");
            a.footer = MiniJson.str(m, "footer"); a.notes = MiniJson.str(m, "notes");
            a.defaultHashtags = MiniJson.strings(m, "default_hashtags");
            return a;
        }
    }

    public enum Status {
        SIAP("siap", "Siap"),
        // Id tersimpannya tetap "dibuka" supaya riwayat lama tetap terbaca;
        // labelnya yang diperbaiki, karena entri lama pun sebenarnya hanya
        // pernah membuktikan intent-nya terkirim.
        DIBUKA("dibuka", "Antar terkirim ke sistem — belum terbukti diterima aplikasi tujuan"),
        SUDAH("sudah", "Sudah diunggah (kata kamu)"),
        GAGAL("gagal", "Gagal");
        public final String id, label;
        Status(String id, String label) { this.id = id; this.label = label; }
        public static Status byId(String id) {
            for (Status s : values()) if (s.id.equals(id)) return s;
            return SIAP;
        }
    }

    public static final class HistoryEntry {
        public String id = UUID.randomUUID().toString();
        public long ts = System.currentTimeMillis();
        public String videoName = "", videoUri = "", platformId = "", slotLabel = "";
        public String title = "", sourceUrl = "", failReason = "";
        /** Sejauh yang benar-benar diketahui, misalnya tujuan intent-nya. */
        public String note = "";
        /**
         * Id video keluarga Ter bila pasangan video dan metadata terbukti
         * (atau ulil menegaskan sendiri); kosong untuk persiapan manual dan
         * entri lama. Disimpan di sini supaya tanda ulil beberapa hari
         * kemudian tetap mengabari pekerjaan yang sama, walau metadatanya
         * sudah tidak terbuka di layar.
         */
        public String familyJobId = "";
        public Status status = Status.SIAP;

        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id); m.put("ts", ts); m.put("video_name", videoName);
            m.put("video_uri", videoUri); m.put("platform", platformId);
            m.put("slot_label", slotLabel); m.put("title", title);
            m.put("source_url", sourceUrl); m.put("status", status.id);
            m.put("fail_reason", failReason); m.put("note", note);
            m.put("family_job_id", familyJobId);
            return m;
        }
        static HistoryEntry fromJson(Map<String, Object> m) {
            HistoryEntry h = new HistoryEntry();
            h.id = or(MiniJson.str(m, "id"), h.id);
            Double t = MiniJson.num(m, "ts"); if (t != null) h.ts = t.longValue();
            h.videoName = MiniJson.str(m, "video_name"); h.videoUri = MiniJson.str(m, "video_uri");
            h.platformId = MiniJson.str(m, "platform"); h.slotLabel = MiniJson.str(m, "slot_label");
            h.title = MiniJson.str(m, "title"); h.sourceUrl = MiniJson.str(m, "source_url");
            h.failReason = MiniJson.str(m, "fail_reason");
            h.note = MiniJson.str(m, "note");
            h.familyJobId = MiniJson.str(m, "family_job_id");
            h.status = Status.byId(MiniJson.str(m, "status"));
            return h;
        }
    }

    public static final class ResearchNote {
        public String id = UUID.randomUUID().toString();
        public long ts = System.currentTimeMillis();
        public String topic = "", keywords = "", links = "", notes = "";

        Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id); m.put("ts", ts); m.put("topic", topic);
            m.put("keywords", keywords); m.put("links", links); m.put("notes", notes);
            return m;
        }
        static ResearchNote fromJson(Map<String, Object> m) {
            ResearchNote n = new ResearchNote();
            n.id = or(MiniJson.str(m, "id"), n.id);
            Double t = MiniJson.num(m, "ts"); if (t != null) n.ts = t.longValue();
            n.topic = MiniJson.str(m, "topic"); n.keywords = MiniJson.str(m, "keywords");
            n.links = MiniJson.str(m, "links"); n.notes = MiniJson.str(m, "notes");
            return n;
        }
    }

    public final List<AccountSlot> slots = new ArrayList<>();
    public final List<HistoryEntry> history = new ArrayList<>();
    public final List<ResearchNote> notes = new ArrayList<>();

    public List<AccountSlot> slotsFor(Platform p) {
        List<AccountSlot> out = new ArrayList<>();
        for (AccountSlot a : slots) if (a.platformId.equals(p.id)) out.add(a);
        return out;
    }

    /** Tambah slot; menolak slot keenam dan label kosong dengan pesan yang bisa dibaca. */
    public AccountSlot addSlot(Platform p, String label, String handle, String footer,
                               String hashtagsCsv, String notesText) {
        if (label == null || label.trim().isEmpty())
            throw new IllegalArgumentException("Beri nama slotnya dulu, misalnya \"Kanal utama\".");
        if (slotsFor(p).size() >= MAX_SLOTS_PER_PLATFORM)
            throw new IllegalArgumentException(p.label + " sudah punya "
                    + MAX_SLOTS_PER_PLATFORM + " slot, itu batasnya. Hapus satu dulu kalau mau ganti.");
        AccountSlot a = new AccountSlot();
        a.platformId = p.id; a.label = label.trim();
        a.handle = handle == null ? "" : handle.trim();
        a.footer = footer == null ? "" : footer.trim();
        a.notes = notesText == null ? "" : notesText.trim();
        for (String k : TextComposer.splitKeywords(hashtagsCsv == null ? "" : hashtagsCsv.replace(' ', ','))) {
            String h = TextComposer.hashtagFrom(k);
            if (h.length() > 1 && !a.defaultHashtags.contains(h)) a.defaultHashtags.add(h);
        }
        slots.add(a);
        return a;
    }

    public HistoryEntry addHistory(String videoName, String videoUri, Platform p, String slotLabel,
                                   String title, String sourceUrl, Status status) {
        return addHistory(videoName, videoUri, p, slotLabel, title, sourceUrl, status, "");
    }

    public HistoryEntry addHistory(String videoName, String videoUri, Platform p, String slotLabel,
                                   String title, String sourceUrl, Status status, String note) {
        // Persiapan yang sama tidak digandakan: video + platform + slot yang
        // masih "siap"/"dibuka" diperbarui, bukan ditumpuk.
        for (HistoryEntry h : history) {
            if (h.videoUri.equals(videoUri) && h.platformId.equals(p.id)
                    && h.slotLabel.equals(slotLabel)
                    && (h.status == Status.SIAP || h.status == Status.DIBUKA)) {
                h.ts = System.currentTimeMillis(); h.title = title;
                h.videoName = videoName; h.sourceUrl = sourceUrl;
                if (note != null && !note.isEmpty()) h.note = note;
                if (status == Status.DIBUKA) h.status = Status.DIBUKA;
                return h;
            }
        }
        HistoryEntry h = new HistoryEntry();
        h.videoName = videoName; h.videoUri = videoUri; h.platformId = p.id;
        h.slotLabel = slotLabel; h.title = title; h.sourceUrl = sourceUrl; h.status = status;
        h.note = note == null ? "" : note;
        history.add(0, h);
        return h;
    }

    public void mark(String id, Status status, String reason) {
        for (HistoryEntry h : history) if (h.id.equals(id)) {
            h.status = status;
            h.failReason = status == Status.GAGAL && reason != null ? reason.trim() : "";
            return;
        }
    }

    public String toJson() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("version", 1L);
        List<Object> a = new ArrayList<>(); for (AccountSlot s : slots) a.add(s.toJson());
        List<Object> h = new ArrayList<>(); for (HistoryEntry e : history) h.add(e.toJson());
        List<Object> n = new ArrayList<>(); for (ResearchNote r : notes) n.add(r.toJson());
        m.put("slots", a); m.put("history", h); m.put("notes", n);
        return MiniJson.write(m);
    }

    /** Berkas rusak tidak menjatuhkan aplikasi: mulai kosong, sebabnya dilaporkan pemanggil. */
    public static Store fromJson(String text) {
        Store st = new Store();
        if (text == null || text.trim().isEmpty()) return st;
        Map<String, Object> m = MiniJson.parseObject(text);
        for (Map<String, Object> o : MiniJson.objects(m, "slots")) st.slots.add(AccountSlot.fromJson(o));
        for (Map<String, Object> o : MiniJson.objects(m, "history")) st.history.add(HistoryEntry.fromJson(o));
        for (Map<String, Object> o : MiniJson.objects(m, "notes")) st.notes.add(ResearchNote.fromJson(o));
        // Batas lima slot tetap berlaku walau berkasnya diedit tangan.
        for (Platform p : Platform.values()) {
            List<AccountSlot> l = st.slotsFor(p);
            for (int i = MAX_SLOTS_PER_PLATFORM; i < l.size(); i++) st.slots.remove(l.get(i));
        }
        return st;
    }

    private static String or(String a, String b) { return a == null || a.isEmpty() ? b : a; }
}
