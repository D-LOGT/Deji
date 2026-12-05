# Cara membuat APK Deji

Proyek ini sudah disiapkan agar APK release dapat dibuat melalui GitHub Actions.

1. Ekstrak ZIP ini.
2. Buat repository baru di GitHub.
3. Unggah **isi folder `deji`** ke root repository (pastikan folder `.github/workflows` ikut terunggah).
4. Buka tab **Actions** pada repository.
5. Pilih workflow **Build Deji**, lalu tekan **Run workflow**.
6. Setelah proses selesai dengan status sukses, buka hasil run tersebut dan unduh artifact **Deji-APK**.
7. Ekstrak artifact untuk mendapatkan `Deji.apk`, lalu pindahkan ke HP dan pasang.

APK release pada konfigurasi proyek ini ditandatangani menggunakan debug key. Instalasi memerlukan Android 12 (API 31) atau lebih baru. Aplikasi memakai Shizuku atau akses root sesuai implementasi proyek.

Catatan: APK belum dikompilasi di lingkungan penyusunan ZIP ini karena Android SDK dan Gradle tidak tersedia dan unduhan toolchain tidak dapat diakses.
