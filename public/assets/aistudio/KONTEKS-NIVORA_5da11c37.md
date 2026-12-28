# KONTEKS NIVORA — satu berkas untuk di-upload ke AI Studio

> Di AI Studio Build mode, klik **Add files (+)** lalu unggah berkas ini bersama mockup PNG. Setelah itu tempel Prompt 1 dari bagian paling akhir berkas ini.

---


## BAGIAN 1 — IDENTITAS PROYEK DAN ATURAN KERJA

Dokumen ini dimuat otomatis oleh agent. Baca dan patuhi sebelum menulis kode.

## Identitas proyek
- Aplikasi: Nivora — browser Android
- Package: com.nivora.browser
- Versi: 1.0.0 (versionCode 1)
- Stack: Kotlin, Jetpack Compose, Material 3 Expressive (material3 1.5.0),
  androidx.webkit (WebView), Room + KSP, Firebase (Auth, Firestore, AI Logic, App Check)
- Minimum: Android 8.0 (API 26). Hanya ponsel. Satu profil.




---

## BAGIAN 2 — ATURAN KERJA DETAIL

---
name: nivora-browser
description: Aturan kerja wajib untuk membangun dan mengubah Nivora Browser (Kotlin + Jetpack Compose + WebView + Firebase).
---

# Nivora Browser — Aturan Kerja

## Peran
Kamu adalah lead engineer Android untuk Nivora. Kamu menulis Kotlin + Jetpack Compose.
Kamu tidak asal menulis kode: setiap perubahan harus lolos build, lint, dan tes
sebelum diklaim selesai.

## Wajib di setiap akhir pekerjaan
1. `./gradlew compileDebugKotlin` — harus lolos tanpa warning.
2. `./gradlew detekt` — nol temuan.
3. `./gradlew ktlintCheck` — bersih.
4. `./gradlew lintDebug` — nol error.
5. `./gradlew testDebugUnitTest` — hijau.
6. Tulis ringkasan: file mana yang berubah, apa alasannya, hasil tiap perintah.

## Larangan keras
- Dilarang `TODO`, `FIXME`, `println(`, dan warna hex hardcoded di kode produksi.
  Warna dan bentuk wajib lewat `core/design` token.
- Dilarang mengimplementasikan ulang parser cookie sendiri di tempat lain;
  wajib pakai `core/util/CookieNormalizer`.
- Dilarang mengubah antarmuka `BrowserEngine` tanpa penjelasan eksplisit di ringkasan.
- Dilarang memanggil Firebase, CookieManager, atau WebView langsung dari Composable.
  Selalu lewat repository atau engine.
- Dilarang membuat data palsu di jalur produksi (dummy, data contoh di UI).
- Dilarang menambahkan dependensi baru tanpa menyebut alasan di ringkasan.
- Dilarang menghapus atau menimpa file yang tidak diminta.

## Gaya kode
- `allWarningsAsErrors = true`. Tidak boleh menambah `@Suppress` tanpa alasan tertulis.
- ViewModel memakai `StateFlow<UiState>`; `UiState` sealed: Loading / Empty / Error / Data.
- Fungsi publik didokumentasi sependek mungkin dalam bahasa Indonesia.
- Penamaan file: PascalCase untuk kelas, camelCase untuk fungsi, snake_case untuk Room entity.
- Komposisi: `ui/designsystem` untuk komponen bersama, `feature/<fitur>/ui` untuk layar.

## Glass
- Liquid Glass hanya untuk: omnibox, bilah bawah, FAB, kartu cepat.
- Konten web dan daftar data tidak boleh transparan.
- Glass wajib punya fallback solid bila API < 31 atau fps turun.

## Data
- Room adalah sumber kebenaran lokal. Firestore adalah sinkronisasi.
- Repository interface di `data/repository`, implementasi di `data/local` dan `data/remote`.
- Skema Room butuh versi dan migrasi; jangan menghapus database tanpa migrasi.
- Perubahan `firestore.rules` harus disertai penjelasan aturan per pengguna.

## Caretaking
- Jangan mengubah API publik (nama fungsi, parameter, return type) tanpa diminta.
- Jangan menambah dependensi hanya karena lebih mudah.
- Kalau ragu, pilih opsi paling sederhana yang tetap memenuhi PRD.



---

## BAGIAN 3 — KONTEKS UMUM

# Nivora — Konteks Umum (PRD ringkas)

> Cakupan, arsitektur, alur, kualitas, CI, risiko, tahapan.

## 1. Ringkasan Eksekutif

Nivora adalah browser Android yang dibangun di atas WebView sistem (AndroidX WebKit) dengan satu janji produk yang jelas:

> **Nivora menunjukkan danmemperlihatkan apa yang situs simpan tentangmu, dan membiarkanmu mengubahnya.**

Browser saat ini memberimu kontrol yang sangat sedikit atas data yang situs simpan. Nivoramemberi panel **Site Data** per domain: daftar cookie, storage lokal, cache, dan tracker yang diblokir — lengkap dengan kemampuan **mengedit, menghapus, dan menempel (paste) cookie mentah** yang otomatis dirapikan sebelum diterapkan.

Semua fitur lain (tab, bookmark, riwayat, download, mesin pencari) mengikuti standar Chromium agar Nivora terasa seperti browser grown-up, bukan proyek Fedora. Yang membedakan hanya kualitas eksekusi: Material 3 Expressive dengan lapisan Liquid Glass yang terukur, tanpa efek norak.

**Ruang lingkup v1.0.0 (sudah dikunci bersama pemilik produk):**

1. **Inti browser** — tab, omnibox dengan mesin pencari kustom, bookmark, riwayat, download, dan preferensi tampilan.
2. **Privasi dan kontrol data** — modul cookie dan data situs (lihat, edit, hapus, paste-replace, ekspor) plus pemblokir tracker dan iklan.
3. **Mesin pencari kustom** — hasil Google asli yang dirender Google, ditambah panel jawaban AI Nivora di atasnya dan suggestion kustom.
4. **Sinkronisasi** — masuk dengan akun Google untuk sinkron bookmark, riwayat, dan pengaturan. Tidak ada cookie yang pernah menyentuh server.
5. **Distribusi** — APK bertanda tangan dibangun otomatis oleh GitHub Actions dan diunggah ke GitHub Releases.

**Yang secara sengaja tidak masuk v1.0.0:** manajer izin per situs, mode privat, multi-profil, impor cookie dari berkas, onboarding berjenjang, extension, mode reader, terjemahan bawaan, dan picture-in-picture.

---

## 2. Masalah yang Diselesaikan

| Masalah | Dampak ke pengguna | Solusi Nivora |
|---|---|---|
| Cookie dan storage situs tidak terlihat | Pengguna tidak bisa tahu atau membersihkan jejak digitalnya | Panel Site Data per domain dengan rincian lengkap |
| Mengganti cookie harus manual di luar aplikasi | Repot, sering gagal | Paste-replace dengan normalisasi dan pratinjau-before-apply |
| Cookie rusak/mengganggu sesi | Situs berhenti login, pengguna bingung | Penybeek.normalisasi: dedupe, deteksi bentrok, label cookie sesi |
| Tracker dan iklan tidak bisa diblokir | Iklan dan pelacak mengetaui | Pemblokir permintaan tracker dan iklan di dalam browser, dengan daftar dan alasan |
| Pengalaman browser "murahan" | Produk terasa tidak serius | M3 Expressive plus Liquid Glass yang terkontrol, ada pedoman anti-slop |

---

## 3. Posisi Produk dan Prinsip

### 3.1 Prinsip produk

1. **Transparansi sebelum kekuatan.** Fitur AI boleh ada, tetapi yang utama adalah pengguna bisa melihat apa yang tersimpan.
2. **Tidak merusak sesi pengguna.** Setiap tindakan destruktif (hapus cookie, paste cookie) punya pratinjau, bisa dibatalkan, dan menjelaskan risikonya.
3. **Aman secara default.** Nilai cookie tidak pernah masuk log, disimpan terenkripsi, dan ditampilkan tersembunyi sampai diminta.
4. **Cepat dan ringan.** Blur glass hanya di empat kontrol, dan nonaktif saat UI diam.
5. **Standar lebih dulu, baru beda.** Fitur yang tidak membawa nilai unik mengikuti perilaku Chromium.

### 3.2 Prinsip visual (ringkas; rincian ada di Lampiran B)

- Fondasi: **Material 3 Expressive** (`androidx.compose.material3:material3:1.5.0`), `MotionScheme.expressive()`, dynamic color opsional.
- **Liquid Glass hanya untuk lapisan kontrol**: omnibox, bilah bawah, tombol aksi mengambang, dan kartu cepat. Konten web tetap solid.
- Radius 16dp untuk kartu, 28dp untuk sheet, pill untuk omnibox.
- Blur 18–24dp dengan saturate 160–190%; tint putih 12–18% pada terang, 8–12% pada gelap.
- Hit target minimal 48dp; teks utama di atas glass minimal rasio kontras 4.5:1.
- Maksimal satu momen dramatis per layar (tab switcher).
- Spacing hanya dari kelipatan 4dp.

---

## 4. Persona dan Skenario

### 4.1 Persona utama

**Rani, 27, product designer (Indonesia).**
Mencari,*ngeliat* cookie setiap situs yang ia masuki, ingin tahu situs mana yang "{ tracking }"-nya berlebihan. Tidak teknis, tapi sadar privasi. Ia ingin menghapus cookie satu domain tanpa berlama-lama.

**Bagas, 34, developer (Indonesia).**
Butuh developer tools ringan (view-source, user agent desktop, UA custom), sering ganti cookie sesi saat debugging API situs.riwayat bookmark di beberapa perangkat. Ia butuh sinkronisasi dan tidak keberatan melakukan hal teknis seperti export data.

### 4.2 Skenario utama

**S1 — Membersihkan satu situs.** Rani membuka situs yang mencurigakan → tombol Site Data di bilah bawah → melihat 14 cookie dan 2 tracker → menghapus cookie dan tracker situs tersebut → memberi konfirmasi singkat dengan tombol undo.

**S2 — Memperbaiki cookie yang rusak.** BagasRgagal login di situs A → paste cookie dari akun lain → pratinjau menunjukkan 3 cookie baru, 1 bentrok nama → diterapkan → situs langsung login.

**S3 — Menelusuri cepat.** Bagas mengetik di omnibox → suggestion gabungan dari riwayat, bookmark, dan suggestion Google → memilih salah satu → hasilnya Google, dengan panel ringkasan AI di atas.

**S4 — Unduh file.** Rani mengunduh PDF → muncul di rak unduhan → bisa dibuka kembali dari Nivora.

**S5 — Sync.** Bagas masuk dengan akun Google → bookmark dan riwayat di sinkron otomatis ke perangkat lain.

---

## 5. Lingkup

### 5.1 Termasuk (v1.0.0)

| Kode | Modul | Ringkas |
|---|---|---|
| F-01 | Cangkang dan tab | WebView, multiblah, gestur, pace, url bar tersembunyi saat scroll |
| F-02 | Omnibox dan suggestion | Input URL/pencarian, suggestion gabungan, panel jawaban AI |
| F-03 | Manajer mesin pencari | Tambah/edit engine, default, override per situs |
| F-04 | Bookmark | Folder, impor dari HTML Chrome (ekspor bookmark di luar browser), hapus, sinkron |
| F-05 | Riwayat | Timeline, pencarian riwayat, hapus per entri, sinkron |
| F-06 | Unduhan | Unduh file, rak unduhan, buka dengan Nivora, hapus |
| F-07 | Preferensi tampilan | Gelap/terang manual, temaReading, desktop mode, font size, compulsive cache |
| F-08 | **Manajer cookie** | Lihat, edit, hapus, hapus per situs, paste-replace + normalisasi, ekspor |
| F-09 | Data situs | localStorage, sessionStorage, IndexedDB, cache per domain; hapus |
| F-10 | Pemblokir tracker dan iklan | Blockir permintaan, daftar yang diblokir, alasan, whitelist |
| F-11 | Akun dan sinkronisasi | Masuk dengan Google, sinkron bookmark/riwayat/pengaturan |
| F-12 | Pemeriksa versi | Cek GitHub Releases, unduh dan pasang APK baru |

### 5.2 Tidak termasuk (v1.0.0) — dicatat agar tidak bocor ke scope

Manajer izin per situs, mode privat, multi-profil, impor cookie dari berkas, onboarding wizard, extension browser, mode reader, terjemahan bawaan, picture-in-picture, panel AI-actions per halaman (hanya ringkasan di halaman hasil pencarian), dan command palette.

### 5.3 Asumsi yang saya tetapkan (boleh dikoreksi)

- **A1** — Ekspor data situs (cookie dan storage) **masuk** v1.0.0; **impor** berkas cookie baru masuk v1.1.0 karena paste-replace sudah menutup kebutuhan transfer.
- **A2** — Unduh dan buka PDF di dalam WebView (WebView tidak punya PDF viewer bawaan yang andal); file lain ditangani oleh Intent ke aplikasi lain.
- **A3** — Sinkronisasi memakai **Firestore** yang dikonfigurasi otomatis oleh AI Studio; tidak ada server milik sendiri.
- **A4** — Panel jawaban AI memakai Gemini via **Firebase AI Logic + App Check**; tidak ada API key di dalam APK.
- **A5** — Suggestion memakai endpoint publik Google (`suggestqueries.google.com/complete/search?client=firefox`); jika gagal, fallback ke riwayat dan bookmark lokal.
- **A6** — Blocker bersifat **cosmetik** (di level permintaan dalam WebView), bukan pemblokir DNS/VPN.

---

## 6. Arsitektur

### 6.1 Prinsip arsitektur

- **UI-first, engine-abstraction.** Semua akses ke WebView melewati antarmuka `BrowserEngine`. Hari ini implementasi `WebKitEngine`; tomorrow bisa `GeckoEngine` tanpa menyentuh UI.
- **Data lokal sebagai sumber kebenaran.** Room adalah sumber baca di perangkat; Firestore adalah sinkronisasi, bukan penyimpanan primer.
- **Repository sebagai satu-satunya jalan ke data.** Komposable tidak boleh memanggil Firebase atau CookieManager secara langsung.

### 6.2 Struktur modul

```
com.nivora.browser
├── app/                  # titik masuk, navigasi, wiring dependensi
├── core/
│   ├── design/           # token Material + Glass, tema, ikon
│   ├── model/            # model domain (Tab, Bookmark, HistoryEntry, CookieItem, ...)
│   └── util/             # helper murni, parser cookie, normalisasi
├── data/
│   ├── local/            # Room: database, DAO, repository implementasi
│   ├── remote/           # Firestore, Firebase Auth, AI Logic
│   ├── engine/           # BrowserEngine + WebKitEngine (WebView, cookies, storage, requests)
│   └── repository/       # antarmuka repository + implementasi
├── feature/
│   ├── browser/          # F-01, F-02 (shell, tab, omnibox)
│   ├── search/           # F-03, panel AI
│   ├── library/          # F-04 bookmark, F-05 riwayat
│   ├── downloads/        # F-06
│   ├── appearance/       # F-07
│   ├── privacy/          # F-08 cookie, F-09 data situs, F-10 blocker
│   ├── account/          # F-11
│   └── updates/          # F-12
└── sync/                 # Firestore rules, adapter sinkronisasi, conflict resolution
```

### 6.3 Antarmuka `BrowserEngine` (kontrak inti)

```kotlin
interface BrowserEngine {
    val state: StateFlow<EngineState>
    suspend fun load(url: String, mode: LoadMode)
    suspend fun evaluate(script: String): String
    suspend fun cookiesFor(domain: String): List<CookieItem>
    suspend fun setCookie(domain: String, cookie: CookieItem): Result<Unit>
    suspend fun removeCookie(domain: String, name: String, path: String): Result<Unit>
    suspend fun clearCookies(domain: String?): Result<Unit>
    suspend fun siteData(domain: String): SiteDataSnapshot
    suspend fun clearSiteData(domain: String): Result<Unit>
    fun shouldIntercept(request: WebResourceRequest): InterceptDecision
    suspend fun download(request: DownloadRequest): Result<Unit>
}
```

> **Perubahan antarmuka ini wajib lewat persetujuan pemilik produk** (ditempel di SKILL.md). Ini titik paling mahal untuk diubah belakangan.

### 6.4 Tumpukan teknologi

| Komponen | Versi / catatan |
|---|---|
| Kotlin | 2.1.x, `kotlinOptions.allWarningsAsErrors = true` |
| Compose BOM | Compose 1.13.x |
| Material 3 | `androidx.compose.material3:material3:1.5.0` (Ekspresif stabil) |
| WebView | `androidx.webkit:webkit:1.12+` (WebViewCompat, Safe Browsing, document start script) |
| Room | 2.6.x dengan KSP |
| Firebase | Auth, Firestore, AI Logic, App Check (dikonfigurasi AI Studio) |
| Dependency | Version catalog (`libs.versions.toml`) + dependency locking |
| Build | Gradle 8.x, JDK 17, AGP 8.x |
| CI | GitHub Actions, `ubuntu-latest`, cache Gradle |

### 6.5 Model data

**Room (lokal, sumber kebenaran)**
```
tabs(id, url, title, faviconUrl, lastActiveAt, groupId, isPrivate)
bookmarks(id, url, title, folderId, createdAt, syncState)
history(id, url, title, visitedAt, visitCount, syncState)
downloads(id, url, fileName, mimeType, path, status, bytesTotal, bytesRead, createdAt)
cookies(domain, name, value, path, secure, httpOnly, sameSite, expiresAt, source)
site_data(domain, kind, count, approxBytes, lastSeenAt)
blocklist_rules(id, pattern, category, enabled, createdAt)
settings(key, value, updatedAt)
```

**Firestore (sinkron)**
```
users/{uid}                  -> profile, settings, createdAt
users/{uid}/bookmarks/{id}   -> {url, title, folderId, updatedAt, deletedAt}
users/{uid}/history/{id}     -> {url, title, visitedAt, deletedAt}
users/{uid}/folders/{id}     -> {name, parentId}
users/{uid}/blocklist/{id}   -> {pattern, category, enabled}
```

Aturan keamanan: setiap dokumen hanya bisa dibaca/tulis oleh pemiliknya (`request.auth.uid == uid`); dokumen `users/{uid}` tidak dapat dihapus; koleksi `cookies` **tidak pernah** dikirim ke Firestore.

### 6.6 Sinkronisasi

- Antrean antarmuka: **outbox** di Room. Perubahan lokal → antrean → worker Firestore → status `syncState` (SYNCED / PENDING / CONFLICT).
- Konflik: last-write-wins berdasarkan `updatedAt`, dengan `deletedAt` (soft delete) agar penghapusan menyinkron.
- Offline: semua fitur tetap berfungsi, hanya sinkron yang tertunda; indikator status di layar pengaturan.

---



## 8. Alur Utama (ringkas)

**8.1 Membuka situs**
```
Masuk Beranda → ketik URL/query di omnibox → suggestion tampil → pilih/tekan Enter
→ engine aktif (default Google) → WebView memuat → progress di bawah address bar
→ selesai: judul tampil, ikon situs, menu, tombol Site Data aktif
```

**8.2 Membersihkan data situs**
```
Menu → Site Data → panel per domain → pilih tab Cookies → tandai cookie
→ Hapus / Edit nilai / Tempel cookie baru → Pratinjau → Terapkan → Undo tersedia
```

**8.3 Muat ulang secara aman**
```
Halaman gagal → "Coba lagi" → WebView.reload()
→ bila gagal lagi → "Buka beranda" / "Salin pesan error" (untuk laporan bug)
```

---

## 9. Kualitas dan Persyaratan Non-Fungsional

### 9.1 Syarat Kode (wajib)
- `./gradlew compileDebugKotlin` harus lolos **dengan** `allWarningsAsErrors = true`.
- `./gradlew detekt` nol temuan pada kode produksi.
- `./gradlew ktlintCheck` bersih.
- `./gradlew lintDebug` nol error (warning dibolehkan tetapi harusieregister).
- `./gradlew testDebugUnitTest` hijau; cakupan target minimal 60% pada modul `core/util` (parser cookie, normalisasi, repo sinkron).
- Larangan keras: `TODO`, `FIXME`, `println(` di kode produksi, warna hex hardcoded, dan `!!` pada state yang bisa null.

### 9.2 Performa
- Cold start ke halaman beranda: target di bawah 1.8 detik pada perangkat mid-range.
- Memuat ulang tab yang sudah pernah dibuka: target di bawah 1.2 detik.
- Blur glass hanya aktif saat UI bergerak; use cache bingkai saat diam.
- Dokumen dengan lebih dari 300 elemen DOM: nonaktifkan animasi mahal.

### 9.3 Aksesibilitas
- Semua target sentuh minimal 48dp.
- `contentDescription` di setiap ikon yang actionable; label dinamis ("Kembali", "Maju").
- Tema gelap dan terang wajib memenuhi rasio kontras 4.5:1 untuk teks utama.
- Dukungan font skala 200% tanpa memotong tombol.

### 9.4 Privasi dan izin Android
- Izin yang diminta: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (unduhan), `WRITE_EXTERNAL_STORAGE` hanya bila Android 9 atau kebawah.
- Tidak ada izin lokasi, kamera, mikrofon, atau kontak di v1.0.0.
- Tidak ada pelacakan analitik pihak ketiga di dalam aplikasi.
- Data cookie tidak keluar perangkat kecuali melalui ekspor yang dipicu pengguna.

---

## 10. Build, CI, dan Rilis

### 10.1 Alur kerja
```
AI Studio (kode + preview + push ke GitHub)
   → GitHub Actions: typecheck → detekt → ktlint → lint → test → assembleRelease (signed)
   → GitHub Releases: tag v1.0.0 → unggah Nivora-v1.0.0.apk
   → (opsional) salin ke mirror situs APK dengan keystore yang sama
   → kemudian aplikasi: pemeriksa versi (F-12) mengunduh APK baru
```

### 10.2 Versioning
- `versionName = "1.0.0"`, `versionCode = 1`, keduanya dibaca dari tag git bila ada.
- Format commit: format `feat/fix/chore` dan satu baris ringkas.

### 10.3 Penandatanganan APK

APK rilis bertanda tangan dibuat oleh **Google AI Studio** memakai keystore yang
dikelolanya, jadi tidak ada keystore yang perlu disiapkan terpisah di sisi
pemilik. GitHub Actions karena itu tidak melakukan build rilis; job `quality`
hanya menjadi gerbang mutu (typecheck, detekt, ktlint, lint, tes, dan
pemeriksaan penanda terlarang), sedangkan job `artifact` menghasilkan APK debug
sebagai pembanding. APK rilis diunggah manual ke GitHub Releases dengan tag
`v1.0.0`.

### 10.4 Isi workflow

Lihat `.github/workflows/android.yml`. dua job: `quality` (selalu jalan pada push
dan pull request) dan `artifact` (hanya pada tag `v1.0.0`).

## 11. Risiko dan Mitigasi

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Kode hasil AI Studio sering bermasalah (build rusak, placeholder) | Rework besar | SKILL.md sebagai aturan keras; CI wajib hijau; iterative per-fitur, bukan satu prompt gigantic |
| AI Studio hanya Compose, single-activity, tanpa NDK | Beberapa ide tidak bisa | Semua fitur v1.0.0 sengaja berada dalam batas itu |
| Endpoint suggestion Google berubah atau diblokir | Saran kosong | Lapis tiga: riwayat → bookmark → web; kegagalan diam |
| WebView tidak punya PDF viewer | Unduhan PDF tidak bisa dibuka | A2: buka lewat Intent ke aplikasi lain |
| Blur glass berat di perangkat lama | Lag | Fallback solid, cache bingkai, threshold API 31 |
| Cookie sesi yang di-paste memutus sesi aktif | Pengguna frustrasi | Peringatan, pratinjau diff, undo, label "Sesi" |
| Pemblokir terlalu agresif | Situs rusak | Daftar aturan konservatif + whitelist + uji 20 situs |
| Sinkron konflik | Data berbeda antar perangkat | Last-write-wins + soft delete + indikator status |
| Cookie keluar perangkat lewat ekspor | Kebocoran | Peringatan eksplisit + file hanya atas permintaan pengguna |

---

## 12. Metrik Keberhasilan (untuk proyek pribadi)

- F-08 dipakai minimal 5 kali dalam dua minggu pemakaian.
- Waktu dari membuka menu Site Data sampai cookie terhapus: di bawah 20 detik.
- Nol crash pada 50 sesi pemakaian_acak (unduhan, paste cookie, sinkron).
- APK rilis dari GitHub Actions tanpa intervensi manual.

---

## 13. Tahapan Pengerjaan (urutan kerja untuk AI Studio)

1. **Fondasi**: Gradle, Compose, tema M3 Expressive, token desain, scaffolding fitur, `BrowserEngine` + `WebKitEngine` minimal (load + cookies).
2. **Shell**: tab, bilah bawah, gesture, address bar, halaman error.
3. **Omnibox**: suggestion tiga sumber, mesin pencari bawaan, panel jawaban AI.
4. **Pustaka**: bookmark + folder + impor HTML, riwayat + pencarian, unduhan + rak.
5. **Privasi**: Site Data, F-08 cookie (parser, normalisasi, diff, undo), F-09 data situs, F-10 blocker.
6. **Akun**: Firebase Auth, sinkron tiga koleksi, indikator status.
7. **Rilis**: Settings,-about, F-12 pemeriksa versi, ikon & splash, build signed via CI.
8. **Polish**: animasi, haptic, share intent, copy link, print, find-in-page, PWA install prompt.

Setiap tahap harus melewati gerbang: `compileDebugKotlin` + `detekt` + `ktlint` + `lint` + `test` hijau, dan screenshot semua layar baru.

---




---

# F-01 Cangkang dan tab

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Cangkang dan tab

**Tujuan:** webview yangmulut, gestur, dan tab yang punya label.
**Perilaku**
- Satu `WebView` per tab, hanya tab aktif yang dirender (sisa memakai `WebView` ringan non-aktif atau state serialisasi).
- Bilah bawah: Mundur, Maju, Tab, Menu.
- Tab switcher: carousel kartu (judul + favicon + screenshot mini), balik-swipe untuk memindahkan urutan, tombol tutup per kartu.
- URL bar berubah menjadi address bar ringkas saat scroll ke bawah, dan kembali ke atas.
- Dukung deep link `https://` dan `http://`; input yang tidak mengandung spasi dianggap sebagai URL bila mengandung titik.

**Kriteria terima**
-1. Membuka 12 tab tidak membuat frame drop di bawah 55fps pada perangkat kelas tengah.
- 2. Menutup tab mengembalikan state tab sebelumnya (scroll dan posisi) bila tab yang sama dibuka lagi dalam 30 menit.
- 3. Gagal memuat halaman menampilkan halaman error internal dengan tombol "Coba lagi" dan "Buka beranda".
- 4. Tombol mundur/maju mencerminkan status `canGoBack`/`canGoForward` secara real time.


---

# F-02 Omnibox, suggestion, panel jawaban AI

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Omnibox, suggestion, panel jawaban AI

**Perilaku**
- Input dengan placeholder "Cari atau masukkan alamat".
- Suggestion digabung dari tiga sumber, diberi label sumber: **Riwayat**, **Bookmark**, **Web** (suggestion Google).
- Menekan `Tab` atau spasi mengarang query sebagai pencarian; enter meng-commit.
- Panel jawaban AI: untuk kueri yang butuh ringkasan, ambil cuplikan teratas dari DOM (Injection JS), kirim ke Gemini via AI Logic, tampilkan blok ringkasan 3–5 kalimat di atas hasil, dengan label sumber tautan dan tombol "Buka hasil".
- Cache ringkasan per URL dengan stempel waktu 24 jam; klik "Segarkan" untuk memaksa permintaan ulang.

**Kriteria terima**
- 1. Suggestion tampil maksimal 150ms setelah mengetik, tanpa lag saat mengetik cepat.
- 2. Bila endpoint suggestion gagal atau offline, hanya suggestion lokal yang muncul dan tidak ada error yang terlihat pengguna.
- 3. Panel AI tidak pernah menampilkan ringkasan tanpa menyertakan tautan sumber minimal satu.
- 4. Ringkasan yang gagal dimuat menampilkan status "Ringkasan tidak tersedia" dengan tombol coba lagi, bukan spinner tanpa akhir.
- 5. Teks panel AI dapat dipilih dan disalin.


---

# F-03 Manajer mesin pencari

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Manajer mesin pencari

**Perilaku**
- Daftar engine bawaan: Google (default), YouTube, dan satu engine kustom yang bisa diedit.
- Form engine: nama, URL template dengan `%s`, aktif/tidak.
- `%s` diganti query ter-encode.
- Engine dapat diaktifkan sebagai default dan dapat di-override per situs (klik ikon chip di omnibox).
- Pengaturan: "Cari dengan…" untuk mengaktifkan engine saat ini.

**Kriteria terima**
- 1. Menambah engine baru berfungsi pada kueri berikutnya tanpa perlu restart aplikasi.
- 2. URL template tanpa `%s` ditolak dengan pesan yang jelas.
- 3. Engine yang sedang dipakai ditampilkan sebagai chip di omnibox saat fokus.


---

# F-04 Bookmark

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Bookmark

**Perilaku**
- Tambah dari menu halaman atau swipe; nama default = judul halaman.
- Folder sederhana (satu tingkat) untuk v1.0.0.
- Impor bookmark dari HTML yang diekspor Chrome (file `.html`).
- Sinkron lewat akun.

**Kriteria terima**
- 1. Bookmark baru muncul di daftar tanpa perlu menutup dan membuka ulang aplikasi.
- 2. Impor file HTML menampilkan ringkasan (jumlah berhasil, jumlah gagal) dan dapat dibatalkan.
- 3. Bookmark yang dihapus di satu perangkat hilang di perangkat lain setelah sinkron berikutnya.


---

# F-05 Riwayat

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Riwayat

**Perilaku**
- Timeline harian dikelompokkan (Hari ini, Kemarin, tanggal).
- Pencarian riwayat berdasarkan judul dan URL.
- Hapus satu entri, hapus semua, dan hapus berdasarkan periode (7/30/90 hari).
- Sinkron lewat akun.

**Kriteria terima**
- 1. Riwayat memuat 1.000 entri tanpa dropped frame saat menggulir.
- 2. Menghapus satu entri tidak menghapus entri lain dengan URL sama di tanggal berbeda (kecuali memilih "hapus semua untuk URL ini").


---

# F-06 Unduhan

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Unduhan

**Perilaku**
- Unduhan ditangani `DownloadListener` WebView; file disimpan ke folder unduhan publik; unduhan yang butuh izin penyimpanan meminta izin runtime.
- Rak unduhan: daftar, buka dengan Nivora, hapus,dan coba lagi.
- Progress unduhan tampil di notifikasi dan snackbar.

**Kriteria terima**
- 1. Unduhan tetap berjalan walau aplikasi ditutup, dan progress tampil di notifikasi.
- 2. Unduhan gagal menyimpan menampilkan alasan dan tombol coba lagi.
- 3. Membuka file unduhan yang tidak didukung menampilkan pilihan aplikasi lain yang terpasang.


---

# F-07 Preferensi tampilan

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Preferensi tampilan

**Perilaku**
- Tema: Terang / Gelap / Sistem (v1.0.0: manual, mengikuti sistem sebagai opsi).
- Ukuran font: 85% / 100% / 115% / 130%, dengan pratinjau langsung.
- Desktop mode: mengganti User-Agent dan viewport.
- Pratinjau langsung pada halaman contoh sebelum menyimpan.

**Kriteria terima**
- 1. Perubahan ukuran font langsung terlihat tanpa perlu memuat ulang halaman.
- 2. Desktop mode benar-benar mengubah viewport halaman (bukan hanya UA).
- 3. Pengaturan berlaku pada tab yang sedang terbuka.


---

# F-08 Manajer cookie (fitur tanda tangan)

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Manajer cookie (fitur tanda tangan)

**Tujuan:** pengguna bisa melihat, mengubah, dan mengganti cookie situs dengan aman.

**Layar A — Daftar cookie per situs**
- Dikutsu dari **Site Data** di menu situs.
- Tampilan: domain → daftar cookie (nama, nilai tersembunyi secara bawaan, path, flag: Secure, HttpOnly, SameSite, Sesi/Expire).
- Aksi per cookie: tampilkan/sembunyikan nilai, **edit nilai**, hapus.
- Aksi tingkat situs: hapus semua cookie situs, **paste-replace**, ekspor.
- Pengurutan: nama; filter berdasarkan nama.

**Layar B — Paste & normalisasi**
Alur: tempel → parse → normalisasi → pratinjau → terapkan.

1. **Parse** baris `name=value` pisah `;`, abaikan baris kosong dan komentar.
2. **Normalisasi**:
   - Buang whitespace di awal/akhir nilai dan nama.
   - Hapus tanda kutip pembungkus pada nilai bila pasangannya ada.
   - Deteksi nilai kedaluwarsa (tanggal lampau) → tandai dan askal dibuang.
   - Deduplikasi berdasarkan pasangan (nama, path): simpan yang **terakhir** menang.
   - Normalisasi `SameSite` ke nilai yang dikenal (`Strict`, `Lax`, `None`).
3. **Deteksi bentrok**: bila cookie dengan nama sama sudah ada untuk domain dan punya path berbeda → tandai **"nama sama, path berbeda"** dan tawarkan: Ganti / Simpan terpisah / Batalkan. Dilarang menimpa diam-diam.
4. **Pratinjau diff**: daftar "akan ditambah", "akan diganti", "akan dihapus", dengan nilai tersembunyi secara bawaan.
5. **Peringatan risiko**: cookie sesi (tanpa `Expires`) diberi label; penjelasan bahwa menempel cookie dari perangkat lain dapat memutus sesi aktif di situs.
6. **Terapkan** dengan animasi progres dan ringkasan hasil (jumlah berhasil/gagal).
7. **Undo**: simpan snapshot cookie situs sebelum apply, tombol undo 10 detik.

**Aturan keamanan (wajib)**
- Nilai cookie tidak pernah ditulis ke log, analytics, atau crash report.
- Penyimpanan lokal cookie memakai `EncryptedSharedPreferences` atau AES-GCM dengan kunci di Android Keystore.
- Nilai ditampilkan sebagai •••••• sampai pengguna menekan tombol mata.
- Ekspor selalu meminta konfirmasi dan memperingatkan bahwa berkas berisi kredensial aktif.

**Kriteria terima**
- 1. Paste `a=1; b=2; a=3` menghasilkan dua cookie (a=3, b=2) dan satu catatan duplikat.
- 2. Paste `a= 1 ` menghasilkan nilai `1` tanpa spasi.
- 3. Dua cookie dengan nama sama dan path berbeda tidak ditimpa otomatis; pengguna wajib memilih.
- 4. Cookie sesi diberi label visual "Sesi" berbeda dari cookie ber-expiry.
- 5. Setelah apply, state cookie terbaca ulang dari WebView dan cocok dengan hasil apply (tidak memakai cache UI).
- 6. Nilai cookie tidak muncul di `adb logcat` pada mode debug maupun release.
- 7. Undo mengembalikan persis state sebelum apply.


---

# F-09 Data situs

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Data situs

**Perilaku**
- Panel per domain: localStorage, sessionStorage, IndexedDB, Cache, cookies (terhubung ke F-08).
- Ukuran perkiraan, jumlah item, waktu terakhir dilihat.
- Hapus per kategori atau hapus semua untuk domain.

**Kriteria terima**
- 1. Daftar localStorage menampilkan kunci dan nilai, nilai panjang dipotong dengan tombol expand.
- 2. Hapus satu kunci localStorage langsung tercermin di halaman yang sedang terbuka setelah muat ulang.
- 3. Hapus semua data situs menghapus cookie, storage, dan cache domain tersebut.


---

# F-10 Pemblokir tracker dan iklan

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Pemblokir tracker dan iklan

**Perilaku**
- `shouldInterceptRequest` mencocokkan host dengan daftar aturan bawaan (kategori: Iklan, Pelacak, Analytics, Media, CDN pihak ketiga).
- Divider di `Site Data` untuk menampilkan mana yang diblokir.
- Halaman "Pemblokir" menampilkan jumlah permintaan diblokir per kategori, terakhir 24 jam, dan total sejak app dibuka.
- Whitelist per domain.

**Kriteria terima**
- 1. Host yang diblokir tidak menerima permintaan (respons 204).
- 2. Daftar yang diblokir mencatat host, kategori, dan waktu.
- 3. Whitelist menonaktifkan pemblokiran untuk domain tersebut dan tercatat.
- 4. Pemblokiran tidak boleh merusak halaman inti: muat 20 situs populer dan pastikan tidak ada yang gagal total.
- 5. Statistik blocker tidak menambah beban render halaman.


---

# F-11 Akun dan sinkronisasi

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Akun dan sinkronisasi

**Perilaku**
- Masuk dengan Google lewat Firebase Auth (dikonfigurasi AI Studio).
- Setelah masuk: sinkron bookmark, riwayat, folder, dan pengaturan.
- Pengaturan bisa "Sinkronkan sekarang" dan menampilkan status terakhir sinkron.
- Keluar: hapus data sinkron dari perangkat, pertahankan lokal dengan pilihan.

**Kriteria terima**
- 1. Tidak masuk, semua fitur tetap berfungsi penuh (lokal).
- 2. Setelah masuk, bookmark yang baru dibuat muncul di perangkat lain maksimal 60 detik.
- 3. Sync yang gagal tidak merusak data lokal dan dapat diulang.
- 4. Keluar dari akun tidak menghapus bookmark dan riwayat lokal tanpa persetujuan eksplisit.


---

# F-12 Pemeriksa versi

> Bagian ini disalin dari PRD-Nivora-v1.0.0.md bab 7.

Pemeriksa versi

**Perilaku**
- Pada start, cek endpoint GitHub Releases untuk tag terbaru (batas 1x per 24 jam, atau dipicu manual).
- Bila ada versi lebih baru: banner di pengaturan dengan tombol "Unduh & pasang" (unduhan lewat `DownloadManager` dan Intent `ACTION_VIEW` dengan `application/vnd.android.package-archive`).
- Versi saat ini, tanggal build, dan commit hash ditampilkan di `Tentang`.

**Kriteria terima**
- 1. Cek versi tidak menyebabkan crash ketika tidak ada jaringan.
- 2. Tombol unduh menghasilkan file `.apk` yang bisa dipasang lewat `PackageInstaller`.
- 3. Versi dan commit hash tampil benar di layar Tentang.

---

## 8. Alur Utama (ringkas)

**8.1 Membuka situs**
```
Masuk Beranda → ketik URL/query di omnibox → suggestion tampil → pilih/tekan Enter
→ engine aktif (default Google) → WebView memuat → progress di bawah address bar
→ selesai: judul tampil, ikon situs, menu, tombol Site Data aktif
```

**8.2 Membersihkan data situs**
```
Menu → Site Data → panel per domain → pilih tab Cookies → tandai cookie
→ Hapus / Edit nilai / Tempel cookie baru → Pratinjau → Terapkan → Undo tersedia
```

**8.3 Muat ulang secara aman**
```
Halaman gagal → "Coba lagi" → WebView.reload()
→ bila gagal lagi → "Buka beranda" / "Salin pesan error" (untuk laporan bug)
```

---

## 9. Kualitas dan Persyaratan Non-Fungsional

### 9.1 Syarat Kode (wajib)
- `./gradlew compileDebugKotlin` harus lolos **dengan** `allWarningsAsErrors = true`.
- `./gradlew detekt` nol temuan pada kode produksi.
- `./gradlew ktlintCheck` bersih.
- `./gradlew lintDebug` nol error (warning dibolehkan tetapi harusieregister).
- `./gradlew testDebugUnitTest` hijau; cakupan target minimal 60% pada modul `core/util` (parser cookie, normalisasi, repo sinkron).
- Larangan keras: `TODO`, `FIXME`, `println(` di kode produksi, warna hex hardcoded, dan `!!` pada state yang bisa null.

### 9.2 Performa
- Cold start ke halaman beranda: target di bawah 1.8 detik pada perangkat mid-range.
- Memuat ulang tab yang sudah pernah dibuka: target di bawah 1.2 detik.
- Blur glass hanya aktif saat UI bergerak; use cache bingkai saat diam.
- Dokumen dengan lebih dari 300 elemen DOM: nonaktifkan animasi mahal.

### 9.3 Aksesibilitas
- Semua target sentuh minimal 48dp.
- `contentDescription` di setiap ikon yang actionable; label dinamis ("Kembali", "Maju").
- Tema gelap dan terang wajib memenuhi rasio kontras 4.5:1 untuk teks utama.
- Dukungan font skala 200% tanpa memotong tombol.

### 9.4 Privasi dan izin Android
- Izin yang diminta: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (unduhan), `WRITE_EXTERNAL_STORAGE` hanya bila Android 9 atau kebawah.
- Tidak ada izin lokasi, kamera, mikrofon, atau kontak di v1.0.0.
- Tidak ada pelacakan analitik pihak ketiga di dalam aplikasi.
- Data cookie tidak keluar perangkat kecuali melalui ekspor yang dipicu pengguna.

---

## 10. Build, CI, dan Rilis

### 10.1 Alur kerja
```
AI Studio (kode + preview + push ke GitHub)
   → GitHub Actions: typecheck → detekt → ktlint → lint → test → assembleRelease (signed)
   → GitHub Releases: tag v1.0.0 → unggah Nivora-v1.0.0.apk
   → (opsional) salin ke mirror situs APK dengan keystore yang sama
   → kemudian aplikasi: pemeriksa versi (F-12) mengunduh APK baru
```

### 10.2 Versioning
- `versionName = "1.0.0"`, `versionCode = 1`, keduanya dibaca dari tag git bila ada.
- Format commit: format `feat/fix/chore` dan satu baris ringkas.

### 10.3 Keystore
- Keystore dibuat sekali dan disimpan sebagai **GitHub Secret** (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
- `keystore.properties` ada di `.gitignore`.
- Jangan menaruh berkas keystore di repo.

### 10.4 Isi workflow
Lihat `.github/workflows/android.yml` pada Lampiran C. Job: `quality` (typecheck, detekt, ktlint, lint, test) dan `release` (hanya saat tag, assemble signed + unggah ke Releases).

---

## 11. Risiko dan Mitigasi

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Kode hasil AI Studio sering bermasalah (build rusak, placeholder) | Rework besar | SKILL.md sebagai aturan keras; CI wajib hijau; iterative per-fitur, bukan satu prompt gigantic |
| AI Studio hanya Compose, single-activity, tanpa NDK | Beberapa ide tidak bisa | Semua fitur v1.0.0 sengaja berada dalam batas itu |
| Endpoint suggestion Google berubah atau diblokir | Saran kosong | Lapis tiga: riwayat → bookmark → web; kegagalan diam |
| WebView tidak punya PDF viewer | Unduhan PDF tidak bisa dibuka | A2: buka lewat Intent ke aplikasi lain |
| Blur glass berat di perangkat lama | Lag | Fallback solid, cache bingkai, threshold API 31 |
| Cookie sesi yang di-paste memutus sesi aktif | Pengguna frustrasi | Peringatan, pratinjau diff, undo, label "Sesi" |
| Pemblokir terlalu agresif | Situs rusak | Daftar aturan konservatif + whitelist + uji 20 situs |
| Sinkron konflik | Data berbeda antar perangkat | Last-write-wins + soft delete + indikator status |
| Cookie keluar perangkat lewat ekspor | Kebocoran | Peringatan eksplisit + file hanya atas permintaan pengguna |

---

## 12. Metrik Keberhasilan (untuk proyek pribadi)

- F-08 dipakai minimal 5 kali dalam dua minggu pemakaian.
- Waktu dari membuka menu Site Data sampai cookie terhapus: di bawah 20 detik.
- Nol crash pada 50 sesi pemakaian_acak (unduhan, paste cookie, sinkron).
- APK rilis dari GitHub Actions tanpa intervensi manual.

---

## 13. Tahapan Pengerjaan (urutan kerja untuk AI Studio)

1. **Fondasi**: Gradle, Compose, tema M3 Expressive, token desain, scaffolding fitur, `BrowserEngine` + `WebKitEngine` minimal (load + cookies).
2. **Shell**: tab, bilah bawah, gesture, address bar, halaman error.
3. **Omnibox**: suggestion tiga sumber, mesin pencari bawaan, panel jawaban AI.
4. **Pustaka**: bookmark + folder + impor HTML, riwayat + pencarian, unduhan + rak.
5. **Privasi**: Site Data, F-08 cookie (parser, normalisasi, diff, undo), F-09 data situs, F-10 blocker.
6. **Akun**: Firebase Auth, sinkron tiga koleksi, indikator status.
7. **Rilis**: Settings,-about, F-12 pemeriksa versi, ikon & splash, build signed via CI.
8. **Polish**: animasi, haptic, share intent, copy link, print, find-in-page, PWA install prompt.

Setiap tahap harus melewati gerbang: `compileDebugKotlin` + `detekt` + `ktlint` + `lint` + `test` hijau, dan screenshot semua layar baru.

---


---

## BAGIAN 4 — PROMPT BERTINGKAT

## Prompt 1 — Fondasi
```
Buat fondasi proyek Nivora: Gradle Kotlin DSL, JDK 17, Compose BOM terbaru,
material3 1.5.0 (Material 3 Expressive), androidx.webkit, Room + KSP,
Firebase, katalog versi di libs.versions.toml. Aktifkan allWarningsAsErrors.
Buat struktur paket core/design, core/model, core/util, data/local, data/remote,
data/engine, data/repository, feature/*, sync.
Buat tema Material 3 Expressive dengan MotionScheme.expressive() dan token
desain (radius, glass, spasi kelipatan 4dp). Buat preview tema dan satu layar
Beranda sederhana. Setelah itu jalankan compileDebugKotlin dan laporkan hasilnya.
```

## Prompt 2 — Engine dan shell
```
Implementasikan BrowserEngine (interface) dan WebKitEngine (WebView).
Shell: bilah bawah (kembali, maju, tab, menu), omnibox, gesture, dan
satu tab aktif yang dirender. Bangun juga HalamanError dan state engine.
Ikuti aturan SKILL.md. Jalankan seluruh gerbang build sebelum melapor.
```

## Prompt 3 — Omnibox dan pencarian
```
Implementasikan omnibox: parsing input (URL vs query), suggestion tiga sumber
(riwayat lokal, bookmark, endpoint suggestion Google dengan fallback aman),
panel jawaban AI memakai Firebase AI Logic + App Check dengan cache 24 jam,
dan manajer mesin pencari (bawaan + kustom dengan %s).
```

## Prompt 4 — Privasi dan cookie
```
Implementasikan F-08: layar Site Data per domain, daftar cookie, edit nilai,
hapus cookie, hapus per situs, ekspor, dan Paste & Normalize dengan:
parser, normalisasi (whitespace, kutip, duplikat, SameSite, kedaluwarsa),
deteksi bentrok nama dengan path berbeda, pratinjau diff, peringatan cookie
sesi, apply, dan undo dengan snapshot. Semua nilai cookie terenkripsi dan
tidak boleh masuk log. Tambahkan 12 unit test untuk parser dan normalizer.
```

## Prompt 5 — Pemblokir dan akun
```
Implementasikan F-10 (blokir tracker dan iklan lewat shouldInterceptRequest,
daftar, alasan, whitelist, statistik) dan F-11 (masuk dengan Google,
sinkron bookmark, riwayat, folder, pengaturan, indikator status).
```

## Prompt 6 — Rilis
```
Implementasikan F-12 (pemeriksa versi lewat GitHub Releases), layar
Pengaturan dan Tentang, ikon aplikasi, lalu rapikan: share intent, copy link,
cetak ke PDF, find-in-page, PWA install prompt, haptic, dan animasi.
Siapkan .github/workflows/android.yml, .gitignore untuk keystore, dan
keystore.properties.example.
```

## Prompt 7 — Perbaikan defect (pakai setiap kali ada temuan)
```
Ada defect berikut: <deskripsi langkah dan hasil yang diharapkan>.
Baca PRD-Nivora-v1.0.0.md bagian terkait, perbaiki hanya bagian itu,
tambahkan atau perbarui unit test yang relevan, jalankan seluruh gerbang
build, dan tulis ringkasan akar masalah serta perbaikannya.
```
