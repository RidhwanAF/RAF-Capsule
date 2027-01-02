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
  <img src="https://img.shields.io/badge/Version-v1.10.0-1976D2" alt="Versi v1.10.0" />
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
- **Visualizer Audio Reaktif Ketukan & Shader AGSL Halus (v1.8.0)**: Menggunakan Android `Visualizer` (`audioSessionId = 0`), `MEASUREMENT_MODE_PEAK_RMS` 32-bit, analisis FFT 3-band Kotlin murni, neuron titik yang bergerak mengalir sejak frame 0, pita warna kromatik yang halus, gelombang sutra reaktif ketukan & riak kejut radial di pemutar media, serta dithering IGN.
- **Pengaturan Lebih Sederhana**: Menghapus preset cahaya, sensitivitas beat, kalibrator ketuk-sinkron, profil Bluetooth per perangkat, dan Mode Berkendara agar aplikasi tetap ringkas (tetap mendukung impor cadangan JSON v1.6/v1.7).
- **Utilitas Media & Now Brief**: **Seekbar Media Lebih Besar (`38 dp`)** dengan **Timer Tidur** bulan yang berfungsi penuh (`Mati → 15m → 30m → 60m → Mati` dengan hitung mundur langsung), tombol **Pintasan Aplikasi** tepat di atas slider volume Now Brief, tombol buka **Mixer Volume Penuh**, aturan ekspansi notifikasi per aplikasi, serta **Cadangan & Pemulihan JSON** via Android SAF.
- **Ticker Pasar Multi-Aset (Mati Bawaan, Maks 10 Simbol)**: Tab kategori (`Semua`, `Logam`, `Kripto`, `Saham AS`, `Indeks & Forex`) dengan **Emas (`GC=F`)** dan **Perak (`SI=F`)** default, verifikasi simbol langsung, **pil horizontal seimbang**, chip **edge-to-edge scrollable** di State 3, serta hemat baterai (cek internet `ConnectivityManager`, ping WS `45 dtk`, polling Yahoo `30 dtk`, flush `500 ms`, backoff hingga `120 dtk`, putus instan di QS/kunci/layar penuh, dan putus otomatis `30 dtk` saat tidak terlihat).
- **Transisi Bersama, Rasa Tekan M3 Asli & Bantuan `"?"`**: Animasi `sharedBounds` pada semua layar Fitur Pro, tampilan Material 3 Expressive asli dengan haptik tekan/lepas (`ToggleOn`/`ToggleOff`, `VirtualKey`/`GestureEnd`), serta tombol panduan **`?`** di setiap menu aplikasi.
- **Kartu Pintasan Aplikasi Geser**: Geser di kapsul kamera (atau ketuk tombol di Now Brief) untuk menampilkan pintasan cepat hingga **10 aplikasi dalam maksimal 2 baris**, dapat dikustomisasi di layar khusus.
- **Pembaruan Dalam Aplikasi (GitHub Releases)**: Unduhan berjalan di dalam layanan overlay sebagai **Live Activity** dengan progress bar sehingga tetap lanjut meski aplikasi ditutup. Dilengkapi daftar putih HTTPS, anti-downgrade `versionCode`, verifikasi **SHA-256**, dan **pinning sertifikat penandatanganan APK** melalui `FileProvider` terbatas.
- **Pemutar Media, Lirik LRC & Desain Baru Mixer Volume**: Carousel multi-sesi, lirik sinkron, tombol pindah output audio, serta mixer volume M3 Expressive dengan tombol bisu cepat, persentase langsung, slider haptik super halus, dan bilah Dering/Getar/Hening.
- **Pusat Izin Layar Penuh + Shizuku + Dukungan Xiaomi HyperOS**: Pemberian `WRITE_SECURE_SETTINGS` satu ketukan lewat **Shizuku** (tanpa PC), panduan **ADB** siap salin, serta perlindungan anti-crash & pintasan AutoStart/Baterai/Pop-up latar belakang khusus perangkat **Xiaomi / Redmi / POCO**.

- **Pembaruan v1.10.0 — Gelembung Pembaruan, Ikon Aplikasi Bertema, Sinkronisasi Slider & Perbaikan Pintasan/Tampilan Kustom**: Menampilkan pembaruan tersedia di gelembung status terpisah (dengan kartu **Unduh Pembaruan** / **Nanti**, aktif secara default); menambah opsi **Ikon aplikasi bertema** Material You (default mati) untuk mewarnai semua ikon aplikasi di kapsul tanpa mengubah sampul album musik; menghilangkan glitch *revert-lalu-lompat* pada semua slider sistem (volume, kecerahan, senter, seekbar media, Now Brief) lewat *echo guard* dan *optimistic hold*; memperbaiki kategori pintasan hilang/ter-reset, bayangan kartu saat *drag*, ikon pintasan tanpa kotak latar, perataan baris atas, serta gestur geser 1:1 pada strip chip kategori; menambah tombol hapus (`X`) dan memperbaiki urutan huruf saat mengetik di Tampilan Kustom; menyelaraskan format tanggal kalender dengan bahasa aplikasi; serta memperbaiki *padding* atas lanskap layar Fitur Pro.
- **Pembaruan v1.9.0 — Haptik Tunggal, Pintasan Multi-Kategori, Riwayat Notifikasi, Tampilan Kustom & Kompatibilitas HyperOS/OEM China**: Menghilangkan getaran ganda pada tombol/sakelar dan memperbaiki potongan bentuk tombol putar saat berputar; menambah hingga **8 kategori × 10 aplikasi** dengan *drag-and-drop* dan strip chip cair ala YouTube (`HorizontalPager`) di kapsul; menambah **Riwayat Notifikasi 24 jam** lokal yang dapat dicari dan dikelompokkan per aplikasi; menambah **1 slot Tampilan Kustom** (pil + gambar banner + teks + hingga 3 tombol aksi); mengaktifkan overlay langsung `WindowManager.addView` serta validasi runtime HyperOS/OEM China dan panduan *Setelan Terbatas*; menambah **Jadwal Tampilan Horizontal** Ticker Pasar (`Selalu`, `10d`, `15d`, `30d`, `1m`) yang memutus WebSocket saat tidak tampil; serta indikator loading, pratinjau/simulasi lebih tinggi, tata letak lanskap 2 kolom untuk Fitur Pro, bayangan atas gulir seragam, dan kartu navigasi beranda panah kanan.

**Stack Terbaru (v1.9.0)**: Gradle `9.9.4` • AGP `9.5.3` • Kotlin `2.4.21` • KSP `2.3.16` • Compose BOM `2026.12.00` • Material 3 `1.5.0` • Hilt `2.61` • Navigation 3 `1.2.2` • OkHttp `5.5.1` • `kotlinx-serialization-json:1.13.0`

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
