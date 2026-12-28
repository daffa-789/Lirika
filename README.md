<div align="center">
  <img src="Logo.png" alt="Lirika logo" width="104" />

  # Lirika

  **Pemutar musik desktop YouTube Music dengan lirik tersinkronisasi mulus dan Dynamic Island.**<br />
  Dibangun dengan Kotlin & Jetpack Compose Multiplatform · Windows & Linux

  [Unduh Rilis Terbaru](https://github.com/daffa-789/Lirika/releases/latest) · [Masalah & Solusi](#masalah-yang-diselesaikan) · [Fitur Utama](#fitur-utama) · [Desain UI](#desain-ui) · [Build dari Source](#build-dari-source)
</div>

## Masalah yang Diselesaikan

Mendengarkan musik di komputer sering kali terasa tidak praktis: untuk membaca lirik pengguna harus membuka browser atau berpindah aplikasi, lirik yang tersedia sering tidak sinkron dengan vokal, dan halaman pemutar musik web penuh dengan elemen yang mengganggu fokus kerja.

**Lirika** menghadirkan pengalaman mendengar musik di desktop yang fokus: pemutar khusus YouTube Music dengan lirik tersinkronisasi otomatis, overlay **Dynamic Island** yang menampilkan lirik di atas aplikasi apa pun, serta integrasi penuh dengan tombol media sistem — sehingga musik dan lirik selalu dekat tanpa mengganggu pekerjaan.

## Fitur Utama

### 1. Lirik Multi-Sumber yang Presisi
- Agregasi paralel dari banyak penyedia lirik (lrc.red, BiniLyrics, BetterLyrics, LyricsPlus, LRCLIB, Musixmatch, KuGou, Genius, YouTube Music) dengan pencocokan berdasarkan **ISRC rekaman**, bukan hanya judul — sehingga remix, live version, dan edit tidak tertukar.
- **Sinkronisasi per kata/suku kata** dengan animasi sapuan (*sweep*) dan efek cahaya, plus terjemahan dan romanisasi lirik.

### 2. Fallback Lirik Video Cepat & Stabil
- Untuk video di luar katalog lirik (termasuk video tempo cepat), Lirika mengambil **YouTube captions** dari endpoint *Music* dan *Web* secara paralel, menggabungkan cue tanpa duplikasi, serta membagi cue padat menjadi sub-baris agar lirik tidak muncul sekaligus dalam blok besar.
- Batas waktu (*timeout*) per sumber memastikan layanan lirik yang lambat tidak menahan tampilan.

### 3. Dynamic Island & Integrasi Sistem Desktop
- Overlay **Dynamic Island** kapsul kaca dengan lirik berjalan, kontrol putar, dan mode *tuck* ke tepi layar.
- **Windows:** bingkai jendela Fluent (Mica/Acrylic) dan tombol media SMTC melalui modul native C++.
- **Linux:** dukungan MPRIS, system tray, dan StatusNotifier.

### 4. Pemutar Lengkap untuk Keseharian
- Login Google untuk mengakses Home, Search, Explore, Library, dan riwayat YouTube Music.
- Membuka tautan video YouTube langsung tanpa perlu login.
- Equalizer bawaan, kecepatan putar (0,25×–3×), crossfade, sleep timer, offset lirik, unduhan offline, dan perpustakaan musik lokal.

## Desain UI

Lirika menggunakan bahasa visual **"Velvet Indigo"**:

- **Palet warna:** kanvas biru tengah malam (`#0A0F1E`), permukaan kaca indigo (`#121A2E`), aksen aksi ungu elektrik (`#6E5BFF`), dan penanda *live* cyan (`#22D3EE`).
- **Bentuk & komposisi:** kartu dan cover album dengan sudut melengkung halus (radius 16–24 dp), banner judul hero bergradien ungu–cyan, serta tipografi Material 3 berkontras tinggi.
- **Teknologi UI:** Jetpack Compose Multiplatform, Haze (efek *frosted glass*), dan Coil (pemuatan gambar).

## Downloads

Lihat halaman [**Releases**](https://github.com/daffa-789/Lirika/releases/latest). Paket yang disediakan:

| Platform | Format Paket |
| --- | --- |
| Windows x64 | Installer **EXE** (`Lirika-*.exe`) |
| Linux x64 | **DEB**, **RPM**, **AppImage** |

## Build dari Source

Prasyarat: **JDK 25** (Eclipse Temurin direkomendasikan). Untuk integrasi native Windows diperlukan CMake, Ninja, dan compiler C++ (MinGW).

```bash
# Menjalankan aplikasi langsung dari source
./gradlew :desktopApp:run

# Menjalankan unit test
./gradlew :shared:jvmTest :desktopApp:test
```

Di Windows PowerShell (membuat installer `.exe` versi 1.0.0):

```powershell
.\gradlew.bat :desktopApp:packageExe '-Pbitchord.version=1.0.0' '-Pbitchord.build=0'
```

Hasil build akan berada di `desktopApp/build/compose/binaries/main/exe/Lirika-1.0.0.exe`.

Untuk paket Linux (`.deb`, `.rpm`, AppImage), jalankan pada mesin Linux:

```bash
./gradlew :desktopApp:packageDeb :desktopApp:packageRpm -Pbitchord.version=1.0.0 -Pbitchord.build=0
```

## Arsitektur Proyek

| Modul | Tanggung jawab |
|---|---|
| `:shared` | Model data, klien Innertube/InnerTubeX & NewPipe, agregator lirik multi-sumber, mesin pemutar audio (DSP, equalizer, crossfade), dan logika antrean. JVM target Java 25. |
| `:desktopUi` | UI Compose Multiplatform: tema "Velvet Indigo", layar Home/Explore/Library/Search, Now Playing, dan mesin animasi lirik. |
| `:desktopApp` | Entry point desktop, jendela Dynamic Island & tray, integrasi native Windows/Linux, dan packaging installer. |

## Cara Mencoba untuk Penilaian (Tanpa Akun Demo)

Aplikasi desktop ini dapat langsung dicoba **tanpa login** melalui menu *Open YouTube link* (cukup tempel tautan video YouTube) atau dengan memutar file musik lokal. Fitur personalisasi akun YouTube Music memakai alur login resmi ke akun Google milik pengguna sendiri — tidak ada akun demo yang disertakan demi keamanan, dan tidak ada file `.env` maupun API key pribadi di dalam repositori ini.

## Lisensi & Disclaimer

Lirika dirilis di bawah lisensi **GNU General Public License v3.0** (lihat berkas [LICENSE](LICENSE)). Lirika adalah proyek independen dan tidak berafiliasi dengan Google atau YouTube.
