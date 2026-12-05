# Deji

Pengubah grafik game minimalis. Satu layar: pilih game, geser detail tekstur, pilih Halus atau Blocky, Terapkan.
Tanpa gambar, tanpa iklan, tanpa fitur lain. Akses lewat Shizuku atau root.

## Cara kerja
Deji menulis tiga pengaturan sistem Android (Settings.Global) lewat shell:

| Kunci | Isi |
|---|---|
| `angle_gl_driver_selection_pkgs` | paket game yang dipaksa memakai ANGLE |
| `angle_gl_driver_selection_values` | `angle` untuk paket itu |
| `angle_egl_features` | fitur ANGLE per paket, dipisah `:` |

Fitur ANGLE (backend Vulkan) yang dipakai:

- Level 1 sampai 4: `force_texture_lod_offset_N` (tekstur makin buram, GPU makin ringan)
- Blocky: `force_nearest_filtering` (tepi tekstur kotak-kotak). Halus = tanpa fitur ini.

Entri aplikasi lain di daftar tidak disentuh. Setelan awal paket disimpan dan dipulihkan saat Reset.
Game harus dibuka ulang (Deji menawarkan tutup paksa).

## Build
Butuh JDK 17 dan Gradle 8.9 (AGP 8.7.3, compileSdk 35, minSdk 31).

- Android Studio: buka folder ini, lalu Build > Generate App Bundles or APKs > APK (varian release).
- GitHub Actions: unggah folder ini ke repo, jalankan workflow "Build Deji", ambil artefak `Deji.apk`.

APK release ditandatangani dengan kunci debug supaya langsung bisa dipasang.

## Periksa di perangkat
    adb shell settings get global angle_egl_features
    adb logcat -d | grep -i angle      # setelah game dibuka; cari "ANGLE developer option for <paket>: angle"

## Batasan
- Perangkat butuh ANGLE sistem (`ro.gfx.angle.supported`). Deji hanya memperingatkan, tidak memblokir.
- Hanya berlaku untuk game OpenGL ES. Game Vulkan murni tidak terpengaruh.
- Fitur ANGLE ini non-conformant; sebagian game bisa glitch. Nama fitur bisa berubah antar versi ANGLE.
