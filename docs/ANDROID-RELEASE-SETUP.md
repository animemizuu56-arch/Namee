# Menyiapkan rilis Android Harianku

## GitHub Actions secrets

Sebelum menerbitkan APK rilis, buka repository **animemizuu56-arch/Namee**:

1. Buka **Settings → Secrets and variables → Actions**.
2. Pilih **New repository secret**.
3. Tambahkan empat secret berikut:
   - `ANDROID_KEYSTORE_BASE64`: isi seluruh teks dari file `ANDROID_KEYSTORE_BASE64.txt` di paket kunci.
   - `ANDROID_KEYSTORE_PASSWORD`: password dari file `credentials.txt`.
   - `ANDROID_KEY_ALIAS`: alias dari file `credentials.txt`.
   - `ANDROID_KEY_PASSWORD`: password key dari file `credentials.txt`.

Jangan mengunggah file keystore, file credentials, atau nilai secret ke repository. Simpan paket kunci secara offline dan buat cadangan aman. Kehilangan kunci rilis akan memutus kemampuan memasang pembaruan di atas instalasi yang sudah memakai kunci tersebut.

## Menerbitkan versi 2.1.0

Setelah keempat secrets tersedia, buat tag `native-v2.1.0` pada commit rilis yang sudah lolos build. Workflow `.github/workflows/android-release.yml` akan membangun APK bertanda tangan permanen dan menerbitkannya sebagai GitHub Release.

## Migrasi satu kali dari APK artifact lama

APK artifact lama dibuat dengan debug key yang tidak konsisten antar-build. Karena itu, APK pertama yang ditandatangani dengan kunci permanen ini kemungkinan tidak dapat dipasang di atas APK lama.

Sebelum migrasi:
1. Buka Harianku lama.
2. Masuk ke Pengaturan dan ekspor cadangan JSON.
3. Pastikan file cadangan tersimpan dan bisa ditemukan.
4. Setelah APK rilis permanen tersedia, hapus instalasi lama, pasang APK rilis, lalu impor cadangan JSON.

Jangan menghapus aplikasi lama sebelum cadangan berhasil diekspor dan APK rilis permanen sudah tersedia. Pembaruan setelah migrasi akan memakai tanda tangan yang sama dan dapat dipasang sebagai update Android biasa; Android tetap menampilkan konfirmasi pemasangan.
