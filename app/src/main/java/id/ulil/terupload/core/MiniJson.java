package id.ulil.terupload.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pembaca dan penulis JSON kecil, murni Java.
 *
 * TerUpload sengaja tidak memakai pustaka luar: berkas yang dibaca hanya
 * metadata.json dari keluarga Ter dan catatan lokalnya sendiri, dan logika
 * ini harus bisa dites di komputer tanpa Android. Mendukung objek, array,
 * teks (termasuk escape unicode dan pasangan surrogate), angka, boolean,
 * dan null. JSON yang rusak melempar IllegalArgumentException dengan posisi
 * kesalahannya, bukan diam-diam menghasilkan data setengah.
 */
public final class MiniJson {
    private final String s;
    private int i;

    private MiniJson(String s) { this.s = s == null ? "" : s; }

    public static Object parse(String text) {
        // BOM UTF-8 (\uFEFF) diterima dengan dibuang: sebagian penulis berkas
        // di Windows/Android menambahkan tanda itu di depan JSON yang sah,
        // dan menolak seluruh metadata karenanya tidak menolong siapa pun.
        if (text != null && text.startsWith("\uFEFF")) text = text.substring(1);
        MiniJson p = new MiniJson(text);
        p.ws();
        Object v = p.value();
        p.ws();
        if (p.i != p.s.length()) throw p.err("sisa teks sesudah JSON");
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String text) {
        Object v = parse(text);
        if (!(v instanceof Map)) throw new IllegalArgumentException("JSON bukan objek");
        return (Map<String, Object>) v;
    }

    private IllegalArgumentException err(String m) {
        return new IllegalArgumentException(m + " (posisi " + i + ")");
    }
    private void ws() { while (i < s.length() && " \t\r\n".indexOf(s.charAt(i)) >= 0) i++; }
    private char next() { if (i >= s.length()) throw err("JSON terpotong"); return s.charAt(i++); }
    private void expect(char c) { ws(); if (next() != c) throw err("diharapkan '" + c + "'"); }

    private Object value() {
        ws();
        if (i >= s.length()) throw err("nilai hilang");
        char c = s.charAt(i);
        if (c == '{') return object();
        if (c == '[') return array();
        if (c == '"') return string();
        if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
        if (s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
        if (s.startsWith("null", i)) { i += 4; return null; }
        // json.dump Python bisa menulis NaN/Infinity walau keduanya bukan
        // JSON yang sah. Tolak dengan sebab yang jelas supaya penulisnya
        // diperbaiki (allow_nan=False), bukan dibaca sebagai angka karangan.
        if (s.startsWith("NaN", i) || s.startsWith("Infinity", i) || s.startsWith("-Infinity", i))
            throw err("NaN/Infinity bukan JSON yang sah; berkas ini perlu ditulis ulang aplikasi pembuatnya");
        return number();
    }

    private Map<String, Object> object() {
        expect('{');
        Map<String, Object> m = new LinkedHashMap<>();
        ws();
        if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
        while (true) {
            ws();
            String k = string();
            expect(':');
            m.put(k, value());
            ws();
            char c = next();
            if (c == '}') return m;
            if (c != ',') throw err("diharapkan ',' atau '}'");
        }
    }

    private List<Object> array() {
        expect('[');
        List<Object> l = new ArrayList<>();
        ws();
        if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
        while (true) {
            l.add(value());
            ws();
            char c = next();
            if (c == ']') return l;
            if (c != ',') throw err("diharapkan ',' atau ']'");
        }
    }

    private String string() {
        if (next() != '"') throw err("diharapkan teks");
        StringBuilder b = new StringBuilder();
        while (true) {
            if (i >= s.length()) throw err("teks tidak ditutup");
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c != '\\') { b.append(c); continue; }
            char e = next();
            switch (e) {
                case '"': b.append('"'); break;
                case '\\': b.append('\\'); break;
                case '/': b.append('/'); break;
                case 'b': b.append('\b'); break;
                case 'f': b.append('\f'); break;
                case 'n': b.append('\n'); break;
                case 'r': b.append('\r'); break;
                case 't': b.append('\t'); break;
                case 'u': b.append((char) hex4()); break;
                default: throw err("escape tidak dikenal: \\" + e);
            }
        }
    }

    private int hex4() {
        if (i + 4 > s.length()) throw err("\\u terpotong");
        try { int v = Integer.parseInt(s.substring(i, i + 4), 16); i += 4; return v; }
        catch (NumberFormatException ex) { throw err("\\u bukan heksadesimal"); }
    }

    private Object number() {
        int start = i;
        while (i < s.length() && "-+0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (start == i) throw err("nilai tidak dikenal");
        String n = s.substring(start, i);
        try {
            if (n.indexOf('.') < 0 && n.indexOf('e') < 0 && n.indexOf('E') < 0) return Long.parseLong(n);
            return Double.parseDouble(n);
        } catch (NumberFormatException ex) { throw err("angka rusak: " + n); }
    }

    // ---- penulis ----

    public static String write(Object v) {
        StringBuilder b = new StringBuilder();
        write(v, b, 0);
        return b.toString();
    }

    private static void indent(StringBuilder b, int d) { for (int k = 0; k < d; k++) b.append("  "); }

    private static void write(Object v, StringBuilder b, int d) {
        if (v == null) { b.append("null"); return; }
        if (v instanceof String) { quote((String) v, b); return; }
        if (v instanceof Boolean || v instanceof Long || v instanceof Integer) { b.append(v); return; }
        if (v instanceof Number) {
            double x = ((Number) v).doubleValue();
            if (Double.isNaN(x) || Double.isInfinite(x))
                throw new IllegalArgumentException("NaN/Infinity tidak bisa ditulis sebagai JSON yang sah");
            if (x == Math.rint(x) && Math.abs(x) < 1e15) b.append((long) x); else b.append(x);
            return;
        }
        if (v instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) v;
            if (m.isEmpty()) { b.append("{}"); return; }
            b.append("{\n");
            boolean first = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) b.append(",\n");
                first = false;
                indent(b, d + 1); quote(String.valueOf(e.getKey()), b); b.append(": ");
                write(e.getValue(), b, d + 1);
            }
            b.append("\n"); indent(b, d); b.append("}");
            return;
        }
        if (v instanceof List) {
            List<?> l = (List<?>) v;
            if (l.isEmpty()) { b.append("[]"); return; }
            b.append("[\n");
            for (int k = 0; k < l.size(); k++) {
                if (k > 0) b.append(",\n");
                indent(b, d + 1); write(l.get(k), b, d + 1);
            }
            b.append("\n"); indent(b, d); b.append("]");
            return;
        }
        throw new IllegalArgumentException("tidak bisa menulis " + v.getClass());
    }

    private static void quote(String s, StringBuilder b) {
        b.append('"');
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c);
            }
        }
        b.append('"');
    }

    // ---- pembaca aman ----
    // Hanya untuk catatan lokal TerUpload sendiri (Store), yang bentuknya
    // ditulis aplikasi ini juga. Berkas dari aplikasi lain, seperti
    // metadata.json, tidak boleh lewat sini: tipe yang salah di sana harus
    // jadi peringatan yang terlihat, dan Metadata memeriksanya sendiri.

    public static String str(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        return v instanceof String ? (String) v : "";
    }
    public static Double num(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        return v instanceof Number ? ((Number) v).doubleValue() : null;
    }
    public static List<String> strings(Map<String, Object> m, String k) {
        List<String> out = new ArrayList<>();
        Object v = m == null ? null : m.get(k);
        if (v instanceof List) for (Object o : (List<?>) v) if (o instanceof String) out.add((String) o);
        return out;
    }
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> objects(Map<String, Object> m, String k) {
        List<Map<String, Object>> out = new ArrayList<>();
        Object v = m == null ? null : m.get(k);
        if (v instanceof List) for (Object o : (List<?>) v) if (o instanceof Map) out.add((Map<String, Object>) o);
        return out;
    }
}
