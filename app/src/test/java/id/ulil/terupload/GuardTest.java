package id.ulil.terupload;

import static org.junit.Assert.*;

import id.ulil.terupload.core.Platform;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Penjaga nilai yang ditulis dua kali.
 *
 * Tiap tes di sini membaca sisi lain dari berkas sungguhannya di repo, bukan
 * menulis ulang daftarnya sendiri — tes yang menyalin daftarnya tidak
 * menjaga apa pun. Bila seseorang menambah platform di Platform.java tanpa
 * mendaftarkan paketnya di manifest, aplikasi itu akan selalu tampak belum
 * terpasang di tablet, dan tes inilah yang harus gagal lebih dulu.
 */
public class GuardTest {

    /** Akar proyek, baik tes jalan dari akar maupun dari folder app/. */
    private static File root() {
        File d = new File(System.getProperty("user.dir")).getAbsoluteFile();
        for (int i = 0; i < 6 && d != null; i++, d = d.getParentFile())
            if (new File(d, "app/src/main/AndroidManifest.xml").isFile()) return d;
        fail("Akar proyek TerUpload tidak ditemukan dari " + System.getProperty("user.dir"));
        return null;
    }

    private static String read(String path) throws Exception {
        File f = new File(root(), path);
        assertTrue(path + " tidak ada", f.isFile());
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    private static String find(String text, String regex, String where) {
        Matcher m = Pattern.compile(regex).matcher(text);
        assertTrue("tidak menemukan " + regex + " di " + where, m.find());
        return m.group(1);
    }

    @Test public void paketAplikasiResmiSamaDiPlatformDanManifest() throws Exception {
        Set<String> kode = new LinkedHashSet<>();
        for (Platform p : Platform.values())
            for (String pkg : p.packages) kode.add(pkg);

        String manifest = read("app/src/main/AndroidManifest.xml");
        int a = manifest.indexOf("<queries>"), b = manifest.indexOf("</queries>");
        assertTrue("manifest harus punya <queries>", a >= 0 && b > a);
        Set<String> dideklarasikan = new LinkedHashSet<>();
        Matcher m = Pattern.compile("<package\\s+android:name=\"([^\"]+)\"")
                .matcher(manifest.substring(a, b));
        while (m.find()) dideklarasikan.add(m.group(1));

        assertEquals("paket di Platform.java dan <queries> manifest harus persis sama",
                kode, dideklarasikan);
    }

    @Test public void versiSamaDiGradleSkripBuildDanReadme() throws Exception {
        String gradle = read("app/build.gradle");
        String manual = read("build-manual.sh");
        String code = find(gradle, "versionCode\\s+(\\d+)", "app/build.gradle");
        String name = find(gradle, "versionName\\s+'([^']+)'", "app/build.gradle");

        assertEquals("versionCode Gradle melawan build-manual.sh", code,
                find(manual, "--version-code\\s+(\\d+)", "build-manual.sh"));
        assertEquals("versionName Gradle melawan build-manual.sh", name,
                find(manual, "--version-name\\s+([0-9][0-9A-Za-z.\\-]*)", "build-manual.sh"));
        assertEquals("nama APK keluaran harus menyebut versi yang sama", name,
                find(manual, "TerUpload-v([0-9][0-9A-Za-z.\\-]*)-debug\\.apk", "build-manual.sh"));
        assertEquals("judul README harus menyebut versi yang sama", name,
                find(read("README.md"), "# TerUpload v([0-9][0-9A-Za-z.\\-]*)", "README.md"));
    }

    @Test public void manifestTanpaInternetDanTanpaAksesibilitas() throws Exception {
        String manifest = read("app/src/main/AndroidManifest.xml");
        assertFalse(manifest.contains("android.permission.INTERNET"));
        assertFalse(manifest.contains("BIND_ACCESSIBILITY_SERVICE"));
        assertFalse(manifest.toLowerCase().contains("accessibilityservice"));
        assertFalse(manifest.contains("READ_EXTERNAL_STORAGE"));
        assertFalse(manifest.contains("MANAGE_EXTERNAL_STORAGE"));
        Matcher m = Pattern.compile("<uses-permission\\s+android:name=\"([^\"]+)\"").matcher(manifest);
        Set<String> izin = new LinkedHashSet<>();
        while (m.find()) izin.add(m.group(1));
        assertEquals("satu-satunya izin TerUpload adalah panel melayang pilihan",
                new LinkedHashSet<>(java.util.Collections.singletonList(
                        "android.permission.SYSTEM_ALERT_WINDOW")), izin);
    }

    @Test public void perintahTesManualTersimpanDanMenjalankanSemuaKelas() throws Exception {
        String skrip = read("test-manual.sh");
        assertTrue(skrip.contains("*Test.java"));
        assertTrue(skrip.contains("org.junit.runner.JUnitCore"));
        assertTrue("skrip tes tidak boleh mengunduh apa pun sendiri",
                !skrip.contains("curl ") && !skrip.contains("wget "));
    }

    @Test public void tidakAdaJalurUnggahanOtomatisDiKodeInti() throws Exception {
        // Batas yang disepakati ulil, dijaga mesin supaya tidak kembali
        // pelan-pelan lewat fitur kecil.
        File core = new File(root(), "app/src/main/java/id/ulil/terupload/core");
        File[] files = core.listFiles((d, n) -> n.endsWith(".java"));
        assertNotNull(files);
        assertTrue(files.length >= 5);
        for (File f : files) {
            String s = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            for (String terlarang : new String[]{"HttpURLConnection", "java.net.URL",
                    "AccessibilityService", "oauth", "access_token"})
                assertFalse(f.getName() + " memuat " + terlarang, s.contains(terlarang));
        }
    }
}
