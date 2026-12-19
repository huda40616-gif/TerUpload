package id.ulil.terupload.core;

import java.util.List;
import java.util.Map;

/**
 * Pembaca kontrak metadata.json keluarga Ter.
 *
 * Kontraknya ditulis TermuxTube di make_metadata.py (version 1):
 * {version, job_id, video_id, status, error, titles[], description,
 *  hashtags[], source_url, original_title, duration_sec, width, height,
 *  orientation, output_kind, metadata_json_path, metadata_txt_path, ts}
 *
 * TerUpload membaca berkas itu apa adanya dan tidak menebak-nebak: berkas
 * dengan status "failed" ditolak beserta sebabnya, versi yang lebih baru
 * dari yang dikenal tetap dibaca sejauh kolomnya dikenal tetapi diberi
 * peringatan, dan durasi/orientasi yang hilang tetap dianggap tidak
 * diketahui (bukan dianggap pendek, jadi #shorts tidak akan muncul).
 */
public final class Metadata {
    public static final int KNOWN_VERSION = 1;

    public final int version;
    public final String jobId, videoId, status, error, description, sourceUrl;
    public final String originalTitle, orientation, outputKind;
    public final List<String> titles, hashtags;
    public final Double durationSec;
    public final Integer width, height;
    public final String warning;

    private Metadata(Map<String, Object> m) {
        Double v = MiniJson.num(m, "version");
        version = v == null ? 0 : v.intValue();
        jobId = MiniJson.str(m, "job_id");
        videoId = MiniJson.str(m, "video_id");
        status = MiniJson.str(m, "status");
        error = MiniJson.str(m, "error");
        description = MiniJson.str(m, "description");
        sourceUrl = MiniJson.str(m, "source_url").trim();
        originalTitle = MiniJson.str(m, "original_title");
        orientation = MiniJson.str(m, "orientation");
        outputKind = MiniJson.str(m, "output_kind");
        titles = MiniJson.strings(m, "titles");
        hashtags = MiniJson.strings(m, "hashtags");
        durationSec = MiniJson.num(m, "duration_sec");
        Double w = MiniJson.num(m, "width"), h = MiniJson.num(m, "height");
        width = w == null ? null : w.intValue();
        height = h == null ? null : h.intValue();
        warning = version > KNOWN_VERSION
                ? "metadata.json ini versi " + version + ", TerUpload v1 mengenal versi "
                        + KNOWN_VERSION + ". Kolom yang dikenal tetap dibaca."
                : (version == 0 ? "metadata.json ini tidak menulis nomor versi; dibaca sejauh kolomnya dikenal." : "");
    }

    public static Metadata parse(String jsonText) {
        Map<String, Object> m;
        try {
            m = MiniJson.parseObject(jsonText);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Berkas ini bukan metadata.json yang utuh: " + e.getMessage());
        }
        Metadata md = new Metadata(m);
        if ("failed".equals(md.status)) {
            throw new IllegalArgumentException("Metadata ini ditandai gagal oleh aplikasi pembuatnya"
                    + (md.error.isEmpty() ? "." : ": " + md.error));
        }
        if (md.titles.isEmpty() && md.description.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "metadata.json ini tidak berisi judul maupun deskripsi. Pastikan berkasnya hasil TermuxTube atau TerClipper.");
        }
        return md;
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
                    : "landscape".equals(orientation) ? "landscape" : orientation);
        }
        if (width != null && height != null) b.append(" ").append(width).append("×").append(height);
        return b.toString();
    }
}
