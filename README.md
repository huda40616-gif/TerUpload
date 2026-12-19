# TerUpload v1.3.0

Aplikasi ketiga keluarga Ter. Tugasnya satu: menyiapkan judul, deskripsi, dan
hashtag, lalu mengantar videonya ke aplikasi resmi. Tombol unggah terakhir
tetap kamu yang menekan, di aplikasi resminya.

Berkasnya: `TerUpload-v1.3.0-debug.apk`, 86.611 byte, aplikasi terpisah dengan
nama paket `id.ulil.terupload`. Ia tidak menimpa TermuxTube dan tidak butuh
Termux.

Versi 1.3.0 menyambungkannya ke kabar langsung keluarga Ter. TerUpload
mengabarkan tiga hal ke TerIntegrasi lewat satu broadcast Android biasa
(`id.ulil.terintegrasi.FAMILY_EVENT`, payload v1 kontrak kabar keluarga,
`job_kind` `upload`): persiapan yang kamu simpan sebagai siap, antar yang
diterima sistem Android, dan tanda yang kamu buat sendiri di Riwayat. Itu
kabar, bukan izin baru dan bukan jaringan — mengirim broadcast antaraplikasi
tidak butuh izin apa pun, jadi aplikasi ini tetap tanpa Termux, tanpa
internet, tanpa aksesibilitas, dan tanpa kredensial. Ia juga tetap tidak
memakai penyedia AI bersama, karena ia memang tidak pernah memanggil AI;
sakelar penyedia dan model AI keluarga Ter ada di TerIntegrasi.

Yang dijaga paling ketat di kabar itu adalah kejujuran statusnya, karena
jenis pekerjaan `upload` memang ikut persen keberhasilan di TerIntegrasi.
Persiapan dan pengantaran sama-sama dikabarkan sebagai pekerjaan yang masih
berjalan, dan kontraknya sendiri yang bilang pekerjaan yang masih berjalan
tidak masuk penyebut persen — jadi mengantar video tidak pernah terhitung
unggahan berhasil. Satu-satunya yang bisa mengakhiri pekerjaan itu adalah
tanda kamu: "sudah diunggah" jadi selesai, "gagal" beserta sebabnya (termasuk
kalau kamu membatalkannya sendiri; riwayat memang tidak punya status
pembatalan terpisah) jadi gagal. Persen kemajuannya selalu `null`, karena
unggahan di aplikasi resmi tidak terukur dari sini. Catatan pemilih bagikan
juga ikut apa adanya, termasuk pengakuan bahwa TerUpload tidak tahu aplikasi
mana yang kamu pilih atau apakah kamu membatalkannya.

Id pekerjaannya id video bila pasangan video dan metadata terbukti cocok atau
kamu tegaskan sendiri, supaya kabarnya bertemu dengan perjalanan video dan
tandamu di TerIntegrasi pada pekerjaan yang sama. Persiapan manual, pasangan
yang belum terbukti, dan entri lama memakai id entri riwayatnya sendiri —
menempelkan kabar ke video yang mungkin bukan videonya lebih buruk daripada
kabar yang berdiri sendiri. Satu konsekuensi yang perlu kamu tahu: karena
id-nya per video, video yang sama ke dua platform berbagi satu pekerjaan di
TerIntegrasi dengan keadaan terakhirnya, dan pesannya yang menyebut platform
serta slotnya. Itu keputusan kontrak keluarga, bukan yang diputuskan ulang di
sini. Kalau TerIntegrasi belum terpasang atau broadcast-nya ditolak sistem,
kabarnya hilang begitu saja: riwayatmu selalu disimpan lebih dulu, jadi
persiapan dan pengantaran tidak pernah terganggu.

Versi 1.2.0 sebelumnya adalah perubahan rupa dan kerapian, bukan fitur baru besar.
TerUpload sekarang memakai sistem desain bersama keluarga Ter — hijau sangat
gelap, kartu kaca, satu gradasi limau ke toska — dan tata letak yang memang
untuk tablet Tab A9+, bukan tata letak HP yang ditarik lebar. Landscape
memakai rel navigasi kiri plus kolom-kolom; portrait memakai navigasi bawah
mengambang. Kontrak metadata, pencocokan pasangan, dan sifat amannya tidak
berubah sedikit pun: tetap tanpa internet, tanpa Termux, tanpa aksesibilitas,
tanpa kredensial.

Yang paling penting dari v1.1.0 tetap berlaku: TerUpload mengenal satu folder
per video, dan video serta metadata harus terbukti satu pekerjaan sebelum ada
yang diantar. Sebelumnya video B bisa terantar dengan judul dan kredit sumber
video A tanpa satu pun peringatan.

## Unduh APK

APK v1.3.0 berukuran 86.611 byte, SHA-256
`3210ba49ee1da3f0d7316dd564b9a0d4731f81306c0e7a691d47071153225103`.
Tanda tangannya sama persis dengan v1.2.0, v1.1.0, dan v1.0.0 (sertifikat SHA-256
`ef8870b28a6c6769157a738c5ca57d3f32352db59d779f6c2dba61b325c39df5`), jadi
APK ini bisa menimpa versi lama tanpa uninstall dulu.

Tempatnya di folder `releases/`, tapi berkas APK itu sendiri tidak bisa
didorong lewat jalur integrasi yang dipakai untuk mengunggah kode ini, karena
jalur itu hanya menerima berkas teks. Pemilik repo mengunggahnya sendiri lewat
situs GitHub: buka folder `releases/`, lalu **Add file → Upload files** dan
pilih `TerUpload-v1.3.0-debug.apk`. Satu berkas itu saja yang tinggal; kodenya
sudah lengkap di repo, dan binernya tidak disisipkan ke berkas teks sebagai
base64 atau potongan. Kalau folder itu masih hanya berisi README-nya saat kamu
membaca ini, APK-nya memang belum diunggah;
kamu bisa membangunnya sendiri dari source seperti dijelaskan di bawah.
Catatan jujur sejak awal: APK ini belum terverifikasi di tablet mana pun;
yang terbukti baru tes logikanya dan build-nya, seperti dijelaskan di bagian
"Yang belum terverifikasi" di bawah.

Keystore penandatangan tidak ikut di repo ini. Kalau kamu membangun ulang
dari source, build pertamamu membuat tanda tangan debug sendiri, jadi APK
hasil build ulang itu mungkin tidak bisa menimpa APK ini tanpa uninstall dulu.

## Cara pasang

1. Ketuk APK-nya, lalu izinkan pemasangan dari sumber itu kalau Android bertanya.
2. Buka TerUpload. Tidak ada izin yang wajib diberikan — satu-satunya izinnya,
   panel melayang, bersifat pilihan dan baru diminta kalau kamu menekan tombolnya.

## Cara pakai

Di layar **Siapkan**, ikuti nomornya. Di landscape langkah 1–3 tinggal di
kolom kiri, sedangkan isian teks dan pengantaran di kolom kanan; tiap kolom
tergulir sendiri. Kepala kelima langkahnya selalu terlihat beserta ringkas
keadaannya, dan langkah yang sedang kamu kerjakan terbuka sendiri —
penjelasan panjangnya di balik ketukan, bukan menghalangi langkahnya. Kartu
pasangan video dan metadata terpasang tetap di atas dan tidak ikut tergulir,
jadi putusannya selalu terlihat selagi kamu mengedit. Memutar tablet tidak
lagi menghapus persiapan yang sedang jalan.

1. **Pilih folder hasil videonya.** Ini jalur yang disarankan. TerUpload
   mengambil video, metadata, dan subtitle-nya dari folder yang sama lewat
   pemilih folder resmi Android, lalu mencocokkan `video_file`, `video_id`, dan
   tanda `[id]` di nama folder. Kalau foldernya berisi beberapa video dan
   metadata tidak menunjuk berkasnya, kamu yang ditanya — aplikasi tidak
   menebak video pertama. Berkas satu-satu tetap bisa dipilih, dan video juga
   bisa dibagikan ke TerUpload dari TermuxTube, TerClipper, atau pengelola
   berkas, tapi pasangan pilihan terpisah lebih sering tidak bisa dibuktikan.
2. **Bahan teksnya**, dua cara:
   - Otomatis: metadata hasil TermuxTube atau TerClipper, dari foldernya atau
     diimpor sendiri. Teksnya sudah dibuat AI di sana, jadi TerUpload tidak
     perlu API key sama sekali. Berkas lama tanpa kolom baru tetap bisa dipakai.
     Kalau ada kolom yang tipenya salah, peringatannya tampil di layar; kredit
     sumber yang hilang peringatannya menonjol sendiri, karena itu bukan
     kekurangan kecil.
   - Manual: isi topik, kata kunci, sudut, dan catatanmu. Jalur ini disusun
     lokal dari bahanmu, bukan AI, dan layarnya mengatakannya terus terang.
     Tombol kata kunci membaca SRT, VTT, dan ASS/SSA dengan benar — kepala gaya
     ASS tidak lagi ikut terhitung sebagai dialog.

   Kartu **Pasangan video dan metadata** terpasang tetap di atas layar. Putusannya salah satu
   dari tiga: terbukti satu pekerjaan, kelihatannya bukan pasangan, atau tidak
   bisa dibuktikan. Dua putusan terakhir menghalangi pengantaran sampai kamu
   memperbaikinya atau menegaskan sendiri bahwa kamu sudah memeriksa keduanya.
   Mengganti video juga mengosongkan metadata dan draf lama, kecuali pasangan
   barunya terbukti cocok.
3. **Tujuan**: YouTube, TikTok, Instagram, Facebook, X, atau Telegram, plus slot
   akunnya kalau sudah kamu buat.
4. **Teksnya jadi, semua bisa diedit.** Tiga calon judul bisa diketuk untuk
   dipakai. Teks sudah disesuaikan per platform — X dipendekkan ke 280 karakter,
   `#shorts` hanya untuk YouTube potret pendek — dan kredit sumber tetap ikut
   walau teks harus dipendekkan.
5. **Salin, lalu antar.** Ada tombol salin per isian, panel salin melayang kalau
   kamu izinkan, dan tombol yang mengantar video ke aplikasi resminya. Banyak
   aplikasi mengabaikan teks yang dikirim bersama video, jadi tombol salin itu
   jalur utamanya. Kalau videonya MKV, TerUpload memperingatkan dulu sebelum
   mengantar: aplikasi media sosial kemungkinan besar menolak MKV, apalagi MKV
   softsub, sedangkan MP4 jauh lebih aman.

Layar **Akun** menyimpan sampai lima slot per platform: label, nama akun untuk
diingat, penutup deskripsi, dan hashtag bawaannya. Tidak ada kata sandi, token,
atau cookie di sana, karena TerUpload memang tidak pernah masuk ke akun mana pun.

Layar **Riset** membuka halaman pencarian resmi tiap platform dan menyimpan catatan
risetmu; catatan bisa langsung dipakai sebagai bahan manual.

Layar **Riwayat** mencatat persiapanmu, sejauh yang benar-benar diketahui.
"Antar terkirim ke sistem — belum terbukti diterima aplikasi tujuan" artinya
Android menerima kirimannya; aplikasi tujuan tidak pernah melapor balik apakah
ia membuka atau menerima berkasnya. "Sudah diunggah" hanya muncul kalau kamu
yang menandainya, dan kegagalan bisa dicatat beserta sebabnya. Cincin persen
di atas riwayat dihitung hanya dari entri yang berakhir — kamu tandai sudah
diunggah, atau gagal — dan pecahannya selalu ikut tampil, misalnya "7 dari 8
yang berakhir". "Antar terkirim" tidak masuk hitungan dan tidak pernah disebut
berhasil; kalau belum ada yang berakhir, cincinnya mengaku "belum ada data",
bukan 0%.

Proses yang agak lama — membaca folder, membaca metadata, membaca subtitle,
menyusun teks, memeriksa video sebelum diantar — menampilkan loading dengan
nama tahapnya dan berapa lama sudah berjalan. Persen hanya muncul kalau ukuran
berkasnya memang diketahui Android; selain itu indikatornya berputar, bukan
persen karangan. Selesai atau gagal selalu tampil jelas di atas layar Siapkan,
dan isian yang sudah kamu edit tidak dikosongkan selama proses berjalan.

## Uji pertama yang kusarankan

Satu video pendek saja, satu platform yang paling kamu kenal:

1. Pilih folder hasilnya, lalu periksa kartu pasangannya: harus bilang video dan
   metadata terbukti satu pekerjaan. Kalau tidak, baca sebabnya di kartu itu.
2. Buat teks untuk YouTube, ganti judulnya dengan calon kedua, ubah satu kalimat.
3. Tampilkan panel melayang, lalu tekan "Antar video ke YouTube".
4. Di YouTube, tempel judul dan deskripsi dari panel, periksa kredit sumbernya,
   lalu putuskan sendiri mau diunggah atau dibatalkan.
5. Kembali ke TerUpload dan tandai hasilnya di Riwayat.
6. Buka TerIntegrasi. Lognya harus memuat persiapan, pengantaran, dan tandamu
   sebagai satu pekerjaan untuk video itu, dan persennya baru bergerak sesudah
   tandamu — bukan sesudah pengantarannya.

Yang perlu kamu kabari: apakah pemilih foldernya bisa mencapai folder hasil
Termux, apakah pasangannya terbukti cocok tanpa kamu paksa, apakah aplikasi
tujuan menerima videonya, dan apakah panel melayangnya enak dipakai di tablet.

## Tes dan build

```
./test-manual.sh
```

Perintah itu mengompilasi logika inti dan menjalankan seluruh tes JUnit tanpa
Gradle dan tanpa jaringan. Ia butuh JDK 17+ serta jar JUnit 4 dan Hamcrest yang
sudah ada di mesin; kalau jar-nya tidak ada, skrip berhenti dan bilang terus
terang, bukan mengunduh sendiri. Sebagian tesnya membaca sisi lain dari nilai
yang ditulis dua kali — paket aplikasi resmi di `Platform.java` melawan
`<queries>` manifest, dan versi Gradle melawan `build-manual.sh` serta README
ini — jadi keduanya tidak bisa lagi bergeser diam-diam.

Repo ini tidak membawa Gradle wrapper, dan itu bukan kelalaian yang tertutup:
jar wrapper itu biner, sedangkan jalur dorong kode ke GitHub hanya menerima
teks. Proyek Gradle-nya lengkap untuk dibuka di Android Studio, dan
`build-manual.sh` membangun APK dengan alat resmi Android SDK langsung
(aapt2, javac, d8, zipalign, apksigner). Satu catatan build yang jujur:
`gradle assembleDebug` tidak bisa jalan di VM pada 19 Desember 2026 karena
daemon Gradle menolak pesan dari kliennya sendiri, termasuk dengan rumah
Gradle terpisah dan tanpa proksi.

## Yang belum terverifikasi

Belum ada satu pun yang teruji di tabletmu. Di VM yang terbukti adalah logika
intinya (100 tes JUnit lolos, termasuk 83 tes v1.2.0 yang tidak berubah),
APK-nya berhasil dibangun, tanda tangannya sama dengan v1.2.0, dan manifest APK
final hanya punya satu izin, panel melayang. Kabar keluarganya juga diuji
melawan pengurai TerIntegrasi sungguhan di mesin pembangun: kabar siap dan
antar diterima sebagai pekerjaan berjalan yang belum masuk persen, kabar yang
sama dikirim ulang tidak menggandakan log, dan tanda sudah diunggah barulah
menghitungnya serta menyalakan tahap terakhir perjalanan videonya. Yang tetap
belum terbukti adalah broadcast-nya sendiri di Android sungguhan, termasuk
saat proses TerIntegrasi sudah dimatikan sistem. Tata letak tabletnya juga belum
terlihat di layar sungguhan — gambar pratinjau yang menyertai rilis ini adalah
gambar rancangan, bukan tangkapan layar. Yang menunggu tablet: pemilih folder
resmi Android untuk folder hasil Termux, perilaku share intent tiap aplikasi
resmi (tiap platform beda-beda dan sering berubah), panel melayang di atas
aplikasi lain, apakah aplikasi tujuan menerima format video hasil TermuxTube,
dan apakah kolom-kolom landscape serta navigasi bawah portrait enak dipakai
di Tab A9+.

## Batas yang dipegang

Tidak ada unggahan otomatis, OAuth unggahan, token bot, cookie sesi, kata sandi
akun, layanan aksesibilitas, kursor otomatis, pengetikan otomatis di aplikasi
lain, penghindaran deteksi hak cipta, atau interaksi palsu. TerUpload bahkan
tidak punya izin internet dan tidak punya skrip Termux — ia tidak menghubungi
server mana pun, dan kabar keluarga ini tidak menambahkan keduanya. Bagian AI
keluarga Ter tetap di TermuxTube dan TerClipper, dengan sakelar penyedia dan
modelnya di TerIntegrasi.
