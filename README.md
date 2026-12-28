<div align="center">
  <img src="Logo.png" alt="Lirika logo" width="104" />

  # Lirika

  **Pemutar musik desktop YouTube Music dengan lirik tersinkronisasi mulus dan Dynamic Island.**<br />
  Dibangun dengan Kotlin & Jetpack Compose Multiplatform · Windows & Linux

  [Unduh Rilis Terbaru](https://github.com/daffa-789/Lirika/releases/latest) · [Masalah & Solusi](#masalah-yang-diselesaikan) · [Fitur Utama](#fitur-utama) · [Desain UI](#desain-ui)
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

> **Tidak perlu install Java atau Gradle:** seluruh paket di atas sudah membundel Java runtime (JRE) beserta library aplikasinya. Pengguna umum cukup mengunduh dan menjalankan installer — tanpa menyiapkan tooling tambahan apa pun.

## Arsitektur Proyek

| Modul | Tanggung jawab |
|---|---|
| `:shared` | Model data, klien Innertube/InnerTubeX & NewPipe, agregator lirik multi-sumber, mesin pemutar audio (DSP, equalizer, crossfade), dan logika antrean. JVM target Java 25. |
| `:desktopUi` | UI Compose Multiplatform: tema "Velvet Indigo", layar Home/Explore/Library/Search, Now Playing, dan mesin animasi lirik. |
| `:desktopApp` | Entry point desktop, jendela Dynamic Island & tray, integrasi native Windows/Linux, dan packaging installer. |

## Cara Mencoba untuk Penilaian (Tanpa Akun Demo)

Aplikasi desktop ini dapat langsung dicoba **tanpa login** melalui menu *Open YouTube link* (cukup tempel tautan video YouTube) atau dengan memutar file musik lokal. Fitur personalisasi akun YouTube Music memakai alur login resmi ke akun Google milik pengguna sendiri — tidak ada akun demo yang disertakan demi keamanan, dan tidak ada file `.env` maupun API key pribadi di dalam repositori ini.

## Cara Login dengan Cookie YouTube Music (Opsional)

Jika penguji ingin mencoba fitur akun penuh (Home, library, playlist, dan rekomendasi personal), Lirika **tidak meminta password atau kunci API**. Ia memakai sesi/cookie resmi dari `music.youtube.com` milik akun Anda sendiri:

1. **Siapkan sesi di browser** — buka [music.youtube.com](https://music.youtube.com) di Chrome, Edge, atau Firefox lalu login ke akun Google yang aktif.
2. **Buka Lirika** → klik **Sign in with Google** (atau ikon akun → **Add account** → **Continue with Google**).
3. Jendela login Google akan terbuka **di dalam aplikasi**. Jika sesi browser sudah aktif, akun biasanya langsung terdeteksi; jika belum, login seperti biasa di jendela tersebut.
4. Setelah halaman `music.youtube.com` terbuka dan akun sudah terpilih, klik tombol **"Use this profile"** di bagian bawah jendela.
5. Lirika akan mengambil cookie sesi `music.youtube.com` dan menyimpannya **secara lokal di perangkat Anda** (di Windows Credential Manager), lalu menampilkan akun di sidebar.
6. Untuk mengganti akun, klik **Start over** di jendela login yang sama. Jika cookie kedaluwarsa, Lirika dapat membaca ulang cookie dari profil browser yang masih aktif.

> **Catatan privasi:** cookie hanya dipakai untuk menandatangani permintaan ke YouTube Music dari komputer Anda sendiri, tidak pernah dikirim ke server pihak ketiga, dan tidak disertakan dalam repositori ini. Login sepenuhnya opsional — semua fitur pemutaran dan lirik tetap berfungsi tanpa login.

## Lisensi & Disclaimer

Lirika dirilis di bawah lisensi **GNU General Public License v3.0** (lihat berkas [LICENSE](LICENSE)). Lirika adalah proyek independen dan tidak berafiliasi dengan Google atau YouTube.
