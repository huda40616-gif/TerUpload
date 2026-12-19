# TerUpload v1.0.0

Aplikasi ketiga keluarga Ter. Tugasnya satu: menyiapkan judul, deskripsi, dan
hashtag, lalu mengantar videonya ke aplikasi resmi. Tombol unggah terakhir
tetap kamu yang menekan, di aplikasi resminya.

Berkasnya: `TerUpload-v1.0.0-debug.apk`, 53.843 byte, aplikasi terpisah dengan
nama paket `id.ulil.terupload`. Ia tidak menimpa TermuxTube dan tidak butuh
Termux.

## Unduh APK

APK v1.0.0 berukuran 53.843 byte, SHA-256
`877bdc4433461fd384acd86123639687ee5e1b80ac93457709e7861e08b199c8`.
Tempatnya di folder `releases/`, tapi berkas APK itu sendiri tidak bisa
didorong lewat jalur integrasi yang dipakai untuk mengunggah kode ini, karena
jalur itu hanya menerima berkas teks. Pemilik repo mengunggahnya sendiri lewat
situs GitHub: **Add file → Upload files**, lalu taruh di `releases/`. Kalau
folder itu masih kosong saat kamu membaca ini, APK-nya memang belum diunggah;
kamu bisa membangunnya sendiri dari source seperti dijelaskan di bawah.
Catatan jujur sejak awal: APK ini belum terverifikasi di tablet mana pun;
yang terbukti baru tes logikanya dan build-nya, seperti dijelaskan di bagian
"Yang belum terverifikasi" di bawah.

Keystore penandatangan tidak ikut di repo ini. Kalau kamu membangun ulang
dari source, build pertamamu membuat tanda tangan debug sendiri, jadi APK
hasil build ulang itu mungkin tidak bisa menimpa APK v1.0.0 ini tanpa
uninstall dulu.

## Cara pasang

1. Ketuk APK-nya, lalu izinkan pemasangan dari sumber itu kalau Android bertanya.
2. Buka TerUpload. Tidak ada izin yang wajib diberikan — satu-satunya izinnya,
   panel melayang, bersifat pilihan dan baru diminta kalau kamu menekan tombolnya.

## Cara pakai

Di tab **Siapkan**, ikuti nomornya:

1. **Pilih video.** Video juga bisa dibagikan ke TerUpload dari TermuxTube,
   TerClipper, atau pengelola berkas.
2. **Bahan teksnya**, dua cara:
   - Otomatis: impor `metadata.json` hasil TermuxTube atau TerClipper. Teksnya
     sudah dibuat AI di sana, jadi TerUpload tidak perlu API key sama sekali.
   - Manual: isi topik, kata kunci, sudut, dan catatanmu. Jalur ini disusun
     lokal dari bahanmu, bukan AI, dan layarnya mengatakannya terus terang.
     Tombol "Baca subtitle" bisa mengisikan kata yang sering muncul di dialog.
3. **Tujuan**: YouTube, TikTok, Instagram, Facebook, X, atau Telegram, plus slot
   akunnya kalau sudah kamu buat.
4. **Teksnya jadi, semua bisa diedit.** Tiga calon judul bisa diketuk untuk
   dipakai. Teks sudah disesuaikan per platform — X dipendekkan ke 280 karakter,
   `#shorts` hanya untuk YouTube potret pendek — dan kredit sumber tetap ikut
   walau teks harus dipendekkan.
5. **Salin, lalu antar.** Ada tombol salin per isian, panel salin melayang kalau
   kamu izinkan, dan tombol yang mengantar video ke aplikasi resminya. Banyak
   aplikasi mengabaikan teks yang dikirim bersama video, jadi tombol salin itu
   jalur utamanya.

Tab **Akun** menyimpan sampai lima slot per platform: label, nama akun untuk
diingat, penutup deskripsi, dan hashtag bawaannya. Tidak ada kata sandi, token,
atau cookie di sana, karena TerUpload memang tidak pernah masuk ke akun mana pun.

Tab **Riset** membuka halaman pencarian resmi tiap platform dan menyimpan catatan
risetmu; catatan bisa langsung dipakai sebagai bahan manual.

Tab **Riwayat** mencatat persiapanmu. "Dibuka di aplikasi tujuan" adalah sejauh
yang TerUpload tahu sendiri; "sudah diunggah" hanya muncul kalau kamu yang
menandainya, dan kegagalan bisa dicatat beserta sebabnya.

Proses yang agak lama — membaca metadata, membaca subtitle, menyusun teks,
memeriksa video sebelum diantar — menampilkan loading dengan nama tahapnya dan
berapa lama sudah berjalan. Persen hanya muncul kalau ukuran berkasnya memang
diketahui Android; selain itu indikatornya berputar, bukan persen karangan.
Selesai atau gagal selalu tampil jelas di atas layar Siapkan, dan isian yang
sudah kamu edit tidak dikosongkan selama proses berjalan.

## Uji pertama yang kusarankan

Satu video pendek saja, satu platform yang paling kamu kenal:

1. Pilih videonya, impor `metadata.json`-nya (atau isi manual kalau metadata
   belum ada).
2. Buat teks untuk YouTube, ganti judulnya dengan calon kedua, ubah satu kalimat.
3. Tampilkan panel melayang, lalu tekan "Antar video ke YouTube".
4. Di YouTube, tempel judul dan deskripsi dari panel, periksa kredit sumbernya,
   lalu putuskan sendiri mau diunggah atau dibatalkan.
5. Kembali ke TerUpload dan tandai hasilnya di Riwayat.

Yang perlu kamu kabari: apakah aplikasi tujuan menerima videonya, apakah panel
melayangnya enak dipakai di tablet, dan apakah teksnya kepanjangan atau pas.

## Yang belum terverifikasi

Belum ada satu pun yang teruji di tabletmu. Di VM ini yang terbukti adalah logika
intinya (26 tes JUnit lolos) dan APK-nya berhasil dibangun serta terverifikasi
tanda tangannya. Yang menunggu tablet: perilaku share intent tiap aplikasi
resmi (tiap platform beda-beda dan sering berubah), panel melayang di atas
aplikasi lain, pemilih berkas untuk folder hasil Termux, dan apakah aplikasi
tujuan menerima format video hasil TermuxTube, terutama MKV softsub yang
kemungkinan besar perlu versi MP4 untuk diunggah.

Satu catatan build yang jujur: proyek Gradle-nya lengkap di folder ini, tetapi
`gradle assembleDebug` tidak bisa jalan di VM pada 19 Desember 2026 karena daemon
Gradle menolak pesan dari kliennya sendiri, termasuk dengan rumah Gradle terpisah
dan tanpa proksi. APK ini dibangun dengan alat resmi Android SDK langsung lewat
`build-manual.sh` (aapt2, javac, d8, zipalign, apksigner), dan tesnya dijalankan
dengan JUnit langsung.

## Batas yang dipegang

Tidak ada unggahan otomatis, OAuth unggahan, token bot, cookie sesi, kata sandi
akun, layanan aksesibilitas, kursor otomatis, pengetikan otomatis di aplikasi
lain, penghindaran deteksi hak cipta, atau interaksi palsu. TerUpload bahkan
tidak punya izin internet — ia tidak menghubungi server mana pun. Bagian AI
keluarga Ter tetap di TermuxTube dan lapisan penyedia bersama yang direncanakan
sebagai pekerjaan tersendiri, dengan satu key Gemini dan OpenRouter sebagai
pilihan sadarmu.
