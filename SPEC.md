# TerUpload — spesifikasi awal

Aplikasi ketiga dari ulil, 19 Desember 2026, antre sesudah TerClipper. Perannya hanya satu: menyiapkan dan mengunggah video ke media sosial, lengkap dengan judul, hashtag, dan deskripsi. Terintegrasi dengan TermuxTube dan TerClipper lewat kontrak folder hasil yang sama; tiap aplikasi tetap bisa diperbarui sendiri-sendiri.

## Dua cara riset judul, hashtag, deskripsi

1. Riset otomatis dari hasil TermuxTube/TerClipper: subtitle Indonesia, metadata.json, durasi, orientasi, dan momen klip yang dipilih. Hasilnya disesuaikan per platform, bukan satu teks ditempel ke mana-mana.
2. Riset manual dari pengguna: pengguna mengisi topik, kata kunci, catatan, dan sudut yang ia mau, lalu aplikasi menyusun judul, hashtag, dan deskripsi dari bahan itu. Semua hasil bisa diedit sebelum dipakai.

## Akun dan unggahan

- Tiap platform punya sampai lima slot akun milik pengguna, dengan nama, foto/label, dan templat deskripsi serta hashtag bawaannya sendiri.
- Antrean unggahan per video per akun, dengan status yang jujur: siap, antar terkirim ke sistem (belum terbukti diterima aplikasi tujuan), sudah diunggah menurut pengguna, gagal beserta sebabnya.
- Jalur resmi saja. Banyak platform tidak membuka unggahan langsung untuk aplikasi pribadi tanpa persetujuan pengembang (TikTok, Instagram, Facebook), X berbayar untuk API-nya, YouTube butuh OAuth dan kuota, Telegram paling terbuka lewat bot milik pengguna. Karena itu versi pertama mengantar video dan teksnya ke aplikasi resmi lewat share intent bila platform mendukungnya, dan pengguna menekan tombol unggah terakhir. Unggahan API langsung hanya ditambah per platform bila kredensial pengembang pengguna sendiri memang disetujui platform itu.

## Batas yang sudah disampaikan

Tidak ada login otomatis memakai kata sandi atau cookie sesi, tidak ada penghindaran deteksi hak cipta atau batas platform, tidak ada interaksi palsu. Kredit sumber tetap ikut di deskripsi. Tiap unggahan dikonfirmasi pengguna; aplikasi ini alat kerja untuk akunnya sendiri, bukan mesin unggah massal diam-diam.

Ulil meminta TerUpload punya aksesibilitas seperti Agen HP Ulil, bisa mengetik, mencari, dan berkursor di aplikasi lain (19 Desember 2026). Itu tidak dibangun untuk mengotomatiskan unggahan di aplikasi media sosial, karena jalur itu dipakai untuk melewati batas API dan aturan platform dan bisa membuat akunnya dibatasi atau ditutup. Penggantinya yang tetap menghemat kerja: TerUpload membuka aplikasi tujuan dan pencarian riset lewat intent resmi, menyiapkan judul/deskripsi/hashtag, dan menampilkan panel melayang berisi langkah serta tombol salin per isian supaya pengguna tinggal menempel dan menekan unggah sendiri. Riset manual menyimpan catatan, kata kunci, dan tautan yang pengguna kumpulkan.

## Catatan v1.1.0

Spesifikasi di atas adalah catatan awalnya. Sejak v1.1.0 jalur utamanya satu folder per video, dan video serta metadata harus terbukti satu pekerjaan sebelum ada yang diantar; pasangan yang tidak terbukti berhenti di layar sampai diperbaiki atau ditegaskan sendiri oleh pengguna. Parser metadata tidak lagi gagal diam-diam, dan status riwayat hanya menyebut sejauh yang benar-benar diketahui. Batasnya tidak berubah: tidak ada skrip Termux, tidak ada izin internet, dan unggahan terakhir selalu pengguna sendiri.

## Catatan v1.2.0

Rupa dan kerapian saja. Sistem desain bersama keluarga Ter (hijau sangat gelap, kartu kaca, gradasi limau ke toska, pil tersegmentasi, cincin persen dari data nyata) dan tata letak tablet Tab A9+: rel kiri plus kolom-kolom di landscape, navigasi bawah mengambang di portrait, kartu pasangan terpasang tetap, lima langkah yang kepala dan ringkas keadaannya selalu terlihat. Persen riwayat hanya dari entri yang berakhir — ditandai sudah diunggah oleh pengguna, atau gagal; "antar terkirim" tidak masuk penyebut dan tidak pernah disebut berhasil, dan tanpa data cincinnya mengaku belum ada data. Kontrak metadata, pencocokan pasangan, dan batas amannya tidak berubah.
