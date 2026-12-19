# APK TerUpload

Folder ini tempat APK-nya, tapi berkas APK itu sendiri tidak ikut terdorong
lewat jalur integrasi yang dipakai untuk mengunggah kode repo ini, karena
jalur itu hanya menerima berkas teks. Binernya juga tidak disisipkan ke berkas
teks sebagai base64 atau potongan — itu cuma membuat repo kotor tanpa memberi
siapa pun APK yang bisa diketuk.

Yang tinggal dilakukan pemilik repo, satu berkas saja:

- `TerUpload-v1.3.0-debug.apk` — 86.611 byte, SHA-256
  `3210ba49ee1da3f0d7316dd564b9a0d4731f81306c0e7a691d47071153225103`

Di GitHub: buka folder `releases/` ini, lalu **Add file → Upload files**,
pilih APK itu, dan commit. Tanda tangannya sama dengan v1.2.0, v1.1.0, dan
v1.0.0 (sertifikat SHA-256
`ef8870b28a6c6769157a738c5ca57d3f32352db59d779f6c2dba61b325c39df5`), jadi ia
bisa menimpa versi lama tanpa uninstall dulu.

Kalau folder ini masih hanya berisi README ini saat kamu membacanya, APK-nya
memang belum diunggah. Kodenya lengkap di repo, dan `./build-manual.sh`
membangunnya sendiri dengan alat resmi Android SDK; keystore penandatangan
tidak ikut di repo, jadi build pertamamu membuat tanda tangan debug sendiri.

Catatan jujur: v1.3.0 belum terverifikasi di tablet mana pun. Yang terbukti
baru 100 tes JUnit, build-nya, dan kabar keluarganya yang diterima pengurai
TerIntegrasi sungguhan di mesin pembangun.
