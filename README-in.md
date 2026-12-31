# RAF Capsule OS

<p align="center">
  <strong>🌐 Bahasa:</strong>
  <a href="README.md">English</a> •
  <a href="README-in.md"><strong>Bahasa Indonesia</strong></a> •
  <a href="README-ja.md">日本語</a> •
  <a href="README-ko.md">한국어</a> •
  <a href="README-zh.md">简体中文</a> •
  <a href="README-es.md">Español</a>
</p>

<p align="center">
  <strong>Kapsul Kamera Depan Dinamis &amp; Overlay Status Interaktif untuk Android 13–17</strong><br/>
  Dibangun dengan Kotlin 2.x • Jetpack Compose • Material 3 Expressive • Navigation 3 • Shader AGSL • Shizuku • Clean Architecture
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.7.0-1976D2" alt="Versi v1.7.0" />
  <img src="https://img.shields.io/badge/Min%20SDK-33%20(Android%2013)-3DDC84?logo=android&logoColor=white" alt="Min SDK 33" />
  <img src="https://img.shields.io/badge/Target%20SDK-37%20(Android%2017)-0078D7?logo=android&logoColor=white" alt="Target SDK 37" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20M3%20Expressive-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Languages-14%20Bahasa-9C27B0" alt="14 Bahasa" />
</p>

**RAF Capsule OS** mengubah lubang kamera depan ponsel Anda menjadi kapsul interaktif 1:1 yang menyatu dengan perangkat keras baik dalam mode **Potret maupun Lanskap**, ditenagai fisika pegas VSYNC, shader kilau neuron AGSL real-time, getaran haptik super halus, serta koordinator state Kotlin murni.

---

## Tampilan Visual

### Interaksi Kapsul Langsung (Direkam di Pixel 9 Pro)

<table>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/media-player.gif" alt="Pemutar Media & Jam Langsung" width="100%" /><br/>
      <strong>Pemutar Media, Jam Langsung &amp; Output Audio</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/media-lyrics.gif" alt="Lirik Tersinkronisasi" width="100%" /><br/>
      <strong>Lirik Tersinkronisasi Langsung (LRC)</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/separated-bubble.gif" alt="Gelembung Status Terpisah" width="100%" /><br/>
      <strong>Gelembung Status Terpisah &amp; Liquid Morph</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/now-brief.gif" alt="Ringkasan Now Brief" width="100%" /><br/>
      <strong>Hub Cepat Now Brief</strong>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%">
      <img src="docs/media/notification-swipe.gif" alt="Notifikasi & Geser Hapus" width="100%" /><br/>
      <strong>Notifikasi Bulat &amp; Geser untuk Menghapus</strong>
    </td>
    <td align="center" width="50%">
      <img src="docs/media/incoming-call.gif" alt="Panggilan Masuk" width="100%" /><br/>
      <strong>Panggilan Masuk &amp; Border Neuron</strong>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="2">
      <img src="docs/media/volume-mixer.gif" alt="Mixer Volume M3 Expressive" width="50%" /><br/>
      <strong>Desain Baru Mixer Volume M3 Expressive</strong>
    </td>
  </tr>
</table>

### Fitur Mode Lanskap

| Fitur | Perilaku di Mode Lanskap |
|---|---|
| **Pil Ringkas Sisi Kamera** | Menempel secara vertikal di sisi lubang kamera dengan ikon &amp; lencana ringkas |
| **Gelembung Status Vertikal** | Mengikuti posisi kamera dengan indikator titik vertikal &amp; geser vertikal untuk ganti status |
| **Kartu Penuh (Full-Height)** | Melebar penuh secara vertikal dengan padding simetris, gradien blur horizontal &amp; pengecualian kotak Senter |
| **Gestur Lanskap Alami** | Geser horizontal untuk buka/tutup dan geser vertikal untuk berpindah kartu atau sesi media |
| **Bilah Samping Kamera** | Menampilkan ikon/nama aplikasi dan jam aktif dengan detik + tanggal lengkap yang membuka Kalender |

### Layar Aplikasi & Pengaturan

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/media/home-dashboard.png" alt="Beranda" width="100%" /><br/>
      <strong>Dasbor Utama</strong>
    </td>
    <td align="center" width="25%">
      <img src="docs/media/permissions-hub.png" alt="Pusat Izin & Shizuku" width="100%" /><br/>
      <strong>Pusat Izin &amp; Shizuku</strong>
    </td>
    <td align="center" width="25%">
      <img src="docs/media/customization-preview.png" alt="Pratinjau Kustomisasi" width="100%" /><br/>
      <strong>Pratinjau Kamera Langsung</strong>
    </td>
    <td align="center" width="25%">
      <img src="docs/media/app-settings-languages.png" alt="Tema & 14 Bahasa" width="100%" /><br/>
      <strong>Tema &amp; 14 Bahasa</strong>
    </td>
  </tr>
</table>

---

## Fitur Utama

- **Kapsul 3-Tahap (Potret & Lanskap)**: Cincin baterai 1:1 di sekitar kamera, pil ringkas (horizontal di Potret, vertikal di Lanskap), dan kartu buram yang diperluas dengan sudut melengkung konsentris yang dapat diatur (`0–56 dp` atau Deteksi Otomatis).
- **Mode Lanskap Penuh**: Mengikuti posisi kamera saat layar diputar dengan pil vertikal, gelembung status terpisah vertikal dengan indikator titik vertikal, kartu tinggi penuh (kecuali Senter), geser horizontal untuk buka/tutup, dan geser vertikal untuk ganti kartu.
- **Bilah Samping Kamera**: Menampilkan ikon + nama aplikasi di satu sisi kamera dan jam aktif (dengan detik) + tanggal lengkap yang dapat diketuk untuk membuka aplikasi Kalender di sisi lainnya.
- **Gelembung Status Terpisah**: Mendukung hingga 9 indikator sistem (Senter, Hotspot, Aktivitas Langsung, Mode Pesawat, Jangan Ganggu, Penghemat Baterai, VPN, Hening/Getar, Penghemat Data) dengan posisi yang dapat dikustomisasi.
- **Visualizer Audio Reaktif Ketukan & Shader AGSL Halus (v1.6.0)**: Menggunakan Android `Visualizer` (`audioSessionId = 0`), `MEASUREMENT_MODE_PEAK_RMS` 32-bit, analisis FFT 3-band Kotlin murni, noise simplex 2D, neuron titik analitis ruang-`dp`, blending warna linear, dan dithering IGN — lengkap dengan **4 Preset Cahaya** (*Gemini Stardust*, *Aurora Mist*, *Minimal Rim*, *Classic Dots*) serta slider sensitivitas beat (`0.5x–1.5x`).
- **Profil Sinkronisasi Audio per Bluetooth & Mode Berkendara Cerdas**: Atur offset audio per perangkat Bluetooth, ukur latensi dengan **Kalibrator Ketuk-Sinkron 120 BPM**, dan aktifkan **Mode Berkendara** (tombol media lebih besar, cahaya ambien persisten, opsional bisukan notifikasi non-VIP) saat tersambung ke Bluetooth mobil.
- **Utilitas Media & Now Brief (v1.7.0)**: **Seekbar Media Lebih Besar (`38 dp`)** dengan **Timer Tidur** bulan yang berfungsi penuh (`Mati → 15m → 30m → 60m → Mati` dengan hitung mundur langsung), tombol **Pintasan Aplikasi** tepat di atas slider volume Now Brief, tombol buka **Mixer Volume Penuh**, aturan ekspansi notifikasi per aplikasi, serta **Cadangan & Pemulihan JSON** via Android SAF.
- **Ticker Pasar Multi-Aset (Mati Bawaan, Emas & Perak Default)**: Tab kategori (`Semua`, `Logam`, `Kripto`, `Saham AS`, `Indeks & Forex`) dengan **Emas (`GC=F`)** dan **Perak (`SI=F`)** default, verifikasi simbol langsung sebelum ditambah (mencegah baris kosong), WebSocket publik Binance + polling Yahoo Finance 15 detik, rotasi pil 4,5 detik, grafik Bézier animasi (**tahan 1 jari** & **2 jari penggaris Δ**). Tidak pernah terhubung kecuali diaktifkan.
- **Transisi Bersama, Haptik 3D & Bantuan `"?"` (v1.7.0)**: Animasi `sharedBounds` pada semua 4 layar Fitur Pro, efek tekan 3D + `LocalHapticFeedback` (`ToggleOn`/`ToggleOff`, `VirtualKey`/`GestureEnd`) di seluruh tombol & sakelar, serta tombol panduan **`?`** di setiap menu aplikasi (12 menu).
- **Kartu Pintasan Aplikasi Geser**: Geser di kapsul kamera (atau ketuk tombol di Now Brief) untuk menampilkan pintasan cepat hingga **10 aplikasi dalam maksimal 2 baris**, dapat dikustomisasi di layar khusus.
- **Pembaruan Dalam Aplikasi (GitHub Releases)**: Unduhan berjalan di dalam layanan overlay sebagai **Live Activity** dengan progress bar sehingga tetap lanjut meski aplikasi ditutup. Dilengkapi daftar putih HTTPS, anti-downgrade `versionCode`, verifikasi **SHA-256**, dan **pinning sertifikat penandatanganan APK** melalui `FileProvider` terbatas.
- **Pemutar Media, Lirik LRC & Desain Baru Mixer Volume**: Carousel multi-sesi, lirik sinkron, tombol pindah output audio, serta mixer volume M3 Expressive dengan tombol bisu cepat, persentase langsung, slider haptik super halus, dan bilah Dering/Getar/Hening.
- **Pusat Izin Layar Penuh + Shizuku + Dukungan Xiaomi HyperOS**: Pemberian `WRITE_SECURE_SETTINGS` satu ketukan lewat **Shizuku** (tanpa PC), panduan **ADB** siap salin, serta perlindungan anti-crash & pintasan AutoStart/Baterai/Pop-up latar belakang khusus perangkat **Xiaomi / Redmi / POCO**.

**Stack Terbaru (v1.7.0)**: Gradle `9.9.4` • AGP `9.5.3` • Kotlin `2.4.21` • KSP `2.3.16` • Compose BOM `2026.12.00` • Material 3 `1.5.0` • Hilt `2.61` • Navigation 3 `1.2.2` • OkHttp `5.5.1` • `kotlinx-serialization-json:1.13.0`

---

## Instalasi & Izin

1. Unduh `app-release.apk` terbaru dari [GitHub Releases](https://github.com/RidhwanAF/RAF-Capsule/releases/latest) dan pasang via ADB (`adb install -r app-release.apk`) atau pengelola berkas.
2. Buka **RAF Capsule OS → Buka Pengaturan Izin**.
3. Aktifkan **Aksesibilitas** dan **Akses Notifikasi**.
4. Izin opsional tambahan: **`REQUEST_INSTALL_PACKAGES`** (hanya diminta saat menggunakan Pembaruan Dalam Aplikasi melalui installer sistem + `FileProvider` terbatas).
5. Untuk menyembunyikan pop-up notifikasi sistem ganda (`WRITE_SECURE_SETTINGS`) dan mengaktifkan visualizer ketukan audio (`RECORD_AUDIO`):
   - **Tanpa PC (Shizuku)**: Mulai [Shizuku](https://shizuku.rikka.app/) lewat Debugging Nirkabel, lalu ketuk **Berikan via Shizuku**.
   - **Dengan ADB**:
     ```bash
     adb shell pm grant com.raf.capsuleos android.permission.WRITE_SECURE_SETTINGS
     adb shell pm grant com.raf.capsuleos android.permission.RECORD_AUDIO
     adb shell appops set com.raf.capsuleos RECORD_AUDIO allow
     adb shell appops set com.raf.capsuleos SYSTEM_ALERT_WINDOW allow
     ```
5. *(Khusus Xiaomi / HyperOS)*: Aktifkan **AutoStart**, **Baterai: Tanpa Pembatasan**, dan **Jendela Pop-up Latar Belakang** melalui pintasan satu ketuk di layar Izin.

---

### Reset Pengaturan Android ke Default (Sebelum Menghapus Aplikasi)

RAF Capsule OS dapat menyembunyikan pop-up notifikasi mengambang bawaan Android (`heads_up_notifications_enabled = 0`) saat aktif agar notifikasi tampil rapi di dalam kapsul. Sebelum menghapus aplikasi (atau jika pop-up notifikasi sistem tidak muncul kembali setelah aplikasi dihapus), kembalikan pengaturan default Android melalui ADB:

```bash
# Mengaktifkan kembali pop-up notifikasi heads-up bawaan sistem
adb shell settings put global heads_up_notifications_enabled 1

# (Opsional) Mengembalikan ikon bilah status default jika pernah diubah
adb shell settings delete secure icon_blacklist
```

*(Tips: Mematikan opsi **Sembunyikan Heads-Up Sistem** atau menjeda/mematikan Layanan Aksesibilitas di dalam aplikasi sebelum mencopot pemasangan juga akan memulihkan pengaturan ini secara otomatis.)*
