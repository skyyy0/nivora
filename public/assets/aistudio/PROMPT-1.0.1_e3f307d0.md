# Prompt 1.0.1 — Perbaikan, Redesign, dan Fitur Baru (Nivora)

Tempel ke AI Studio sebagai satu prompt. Kerjakan berurutan per bagian,
lalu jalankan seluruh gerbang build dan laporkan hasilnya.

---

## PRIORITAS 1 — Hapus penggunaan API key milik pengguna

1. Hapus seluruh pemakaian API key Gemini dari sisi klien.
   - Cari dulu: `grep -RIn "AIza" .` dan `grep -RIn "api_key\|API_KEY\|apiKey" .`
   - Jangan ada string kunci, konstanta, atau teks rahasia apa pun di source, di
     `local.properties`, di `google-services.json` buatan tangan, atau di APK.
   - Bila kunci pernah ter-commit, hapus dari source dan beri tahu saya agar
     saya bisa memutar kuncinya di AI Studio.
2. Panel ringkasan AI harus memakai sumber gratis, tanpa panggilan model dari klien:
   - Sumber utama: **AI Overview** yang sudah dirender Google di halaman hasil
     pencarian. Ambil dari DOM WebView setelah halaman selesai dimuat. Ambil judul
     ringkas, poin-poin, dan tautan sumbernya. Tampilkan sebagai blok ringkasan
     di atas hasil, dengan label sumber dan waktu pengambilan.
   - Sumber cadangan: **DuckDuckGo Instant Answer** (endpoint publik, tanpa kunci),
     khusus untuk kueri yang sifatnya jelas seperti definisi, konversi, atau fakta.
   - Cadan terakhir: tidak menampilkan panel ringkasan sama sekali. Jangan
     menampilkan spinner tanpa akhir.
   - Tidak ada tombol yang memanggil model apa pun. Kalau panel AI harus tetap
     ada, panel itu hanya menampilkan ringkasan yang sudah ada di halaman.
3. Cache ringkasan secara lokal saja (SharedPreferences atau Room), kedaluwarsa
   24 jam, tanpa Firestore, agar kuota tetap nol.
4. Bila kamu memang memakai Gemini, harus lewat **Firebase AI Logic + App Check**
   (kunci di sisi server) — bukan kunci di dalam APK. Kalau ragu, jangan dipakai.

## PRIORITAS 2 — Debug dan perbaikan

1. Jalankan dan perbaiki sampai hijau, berurutan:
   `./gradlew compileDebugKotlin`, `./gradlew detekt`, `./gradlew ktlintCheck`,
   `./gradlew lintDebug`, `./gradlew testDebugUnitTest`.
2. Perbaiki error yang muncul, satu per satu, dan tulis untuk tiap perbaikan:
   akar masalah, file yang diubah, dan perintah build yang dibuktikan hijau.
3. Periksa kondisi yang sering terlewat:
   - Crash saat membuka   app (state null, `!!`, lateinit yang belum diisi).
   - Error jaringan: tidak ada retry, tidak ada timeout, dan tidak ada state error.
   - Semua layar punya state Loading, Empty, dan Error. Tidak ada data dummy di
     jalur produksi.
   - Scroll panjang dan rotasi layar tidak membuat layout pecah.
4. Pastikan **login dengan Google** benar-benar bekerja:
   - Firebase Authentication dengan provider Google, dan status login tampil jelas
     di layar Pengaturan (masuk sebagai siapa, tombol keluar, dan sinkronisasi).
   - Pastikan sidik jari SHA-256 dari keystore AI Studio terdaftar di Firebase
     console. Bila `google-services.json` yang dipakai bukan milik proyek yang
     benar, laporkan ke saya dan jangan menebak.
   - Batasan yang harus ditulis di laporan: emulator tanpa Google Play Services
     tidak dapat menyelesaikan login Google, jadi pengujian login harus dilakukan
     di perangkat nyata. Jangan menandai login sebagai gagal hanya karena itu.
   - Firebase AI Logic dan App Check harus punya debug token untuk pengujian lokal.
5. Pastikan sinkronisasi hanya untuk bookmark, riwayat, folder, dan pengaturan.
   Cookie dan data situs tidak boleh pernah masuk Firestore.

## PRIORITAS 3 — Redesign tampilan (paling penting)

Tampilan sekarang terasa kotak-kotak, besar, dan jadul. Latar Belakang Reference:
token desain ada di Lampiran B KONTEKS-NIVORA.md, dan mockup acuan ada di
berkas mockup-arah-ui.png yang sudah diunggah.

1. **Hapus semua kartu persegi besar.** Grid empat kotak besar di layar Beranda
   harus hilang. Ganti dengan:
   - Satu **baris chip bulat** (tinggi 44dp, radius penuh, lebar sesuai isi,
     ikon 20dp + label 13sp) berisi shortcut: Bookmark, Riwayat, Unduhan, Setelan.
     Baris boleh digulir horizontal, tidak boleh jadi grid kotak.
   - **Daftar tautan cepat** berbentuk baris (ikon 22dp + judul 15sp + host 12sp)
     di bawah chip, dengan jarak 4dp kelipatan. Bukan kartu.
2. **Tipografi** mengikuti skala Material 3, bukan ukuran bebas:
   - Judul layar 22sp semibold, subjudul 14sp dengan warna ink sekunder.
   - "Selamat datang" diturunkan menjadi 24sp dan tidak lagi menjadi satu-satunya
     elemen besar di layar.
   - Label 12sp, body 15sp, line height 1.5. Huruf besar-besar dihindari.
3. **Glass** hanya di: baris alamat, baris bawah, tombol aksi mengambang, chip
   pintasan, dan sheet. Latar konten web dan daftar data tetap solid.
   - Blur 20dp, saturate 175%, tint putih 14% pada tema terang dan 10% pada gelap.
   - Garis tepi 1dp putih 28%, plus pantulan specular tipis di sisi atas.
   - Semua nilai warna, radius, dan spasi wajib lewat token di `core/design`.
     Dilarang warna hex langsung di komposable.
4. **Bilah bawah**: tinggi 64dp, empat tombol ikon bulat 48dp (target sentuh),
   indikator aktif berupa kapsul kecil di bawah ikon, label muncul saat ikon
   ditekan lama. Bukan bilah lebar dengan tombol besar.
5. **Radius**: 16dp untuk kartu dan baris daftar, 28dp untuk sheet, penuh untuk
   chip dan tombol bulat.
6. **Spasi**: hanya kelipatan 4dp (4, 8, 12, 16, 24, 32).
7. **Ikon**: Material Symbols atau vektor SVG, `contentDescription` di setiap
   ikon yang bisa ditekan. Tidak ada emoji sebagai ikon.
8. **Gerak**: pakai `MotionScheme.expressive()` untuk transisi dan press state.
   Jangan ada durasi atau easing yang ditulis manual.
9. **Tema terang dan gelap** keduanya harusSeen rapi, dan tombol kembali,
   maju, dan menu harus punya label yang bisa dibaca.
10. Setelah mengubah setiap layar, kirimkan tangkapan layar (screenshot) sebagai
    bukti. Jangan melapor selesai tanpa tangkapan layar.

## PRIORITAS 4 — Fitur baru: proteksi situs judi

Tujuan: mencegah agar pengguna tidak diam-diam dialihkan ke situs judi, dan
memberi peringatan yang informatif kalau pengguna sendiri yang membuka.

1. **Blokir pengalihan** (lintas domain dan lintas situs):
   - Intercept navigasi di `shouldOverrideUrlLoading` dan `shouldInterceptRequest`.
   - Kalau host tujuan ada di daftar blokir, navigasi **dihentikan** dan pengguna
     diberi halaman "Situs diblokir" milik Nivora: nama domain, alasan
     (kategori dan aturan yang cocok), tombol "Kembali", dan tombol "Buka
    $paksa" yang mencatatnya sebagai pilihan pengguna.
   - Pengalihan dari halaman yang memuat iklan ke situs judi harus dicegat
     walaupun domain asal bukan situs judi.
2. **Peringatan untuk kunjungan yang disengaja** (tidak memaksa):
   - Kalau pengguna mengetik atau mengetuk situs judi secara langsung, jangan
     blokir. Tampilkan sheet peringatan: judul, penjelasan singkat risiko
     (penipuan, pencurian data, setoran ilegal,-which consequences), lalu tiga
     tombol: "Tetap buka" (default, menutup sheet), "Kembali ke Beranda", dan
     "Tandai sebagai situs tepercaya".
   - Sheet bisa ditutup dengan mengetuk di luar. Tidak ada tombol "wajib" dan
     tidak ada yang otomatis memblokir. Keputusan sepenuhnya di tangan pengguna.
   - Peringatan hanya muncul satu kali per domain per hari agar tidak mengganggu.
3. **Sumber deteksi**, berjenjang agar tidak salah positives:
   - Level 1 — daftar domain yang sudah diverifikasi (dikemas sebagai data lokal
     di `core/data`, bukan hardcoded di Compose).
   - Level 2 — heuristik pada host: kata kunci judol, casino, slot, joker, toto,
     poker online, live casino, sports betting,judol, situsjudol, slot88, slot99,
     dan pola ekstensi berisiko seperti .site, .xyz, .top yang menggabungkan
     kata kunci tersebut. Level 2 hanya memicu **peringatan**, bukan blokir.
   - Level 3 — heuristik pada isi halaman: kata deposit, wd, withdraw, minimal
     deposit, bonus new member, dan kata kunci di atas. Level 3 hanya
     memicu peringatan, bukan blokir.
4. **Kontrol false positive**:
   - Hanya pengalihan lintas domain yang diblokir; klik langsung ke domain
     yang sama tidak diblokir.
   - Whitelist per domain, bisa diisi dari sheet peringatan dan dari Pengaturan.
   - Setiap blokir dan setiap peringatan dicatat dengan domain, kategori, waktu,
     dan aturan yang cocok, lalu ditampilkan di Site Data.
5. **Antarmuka**:
   - Pengaturan: sakelar "Proteksi situs judi" (nyala mati), daftar situs yang
     diblokir, dan daftar whitelist.
   - Site Data: bagian baru "Navigasi diblokir" berisi catatan.
   - Lencana kecil pada tab yang dinonaktifkan.

## PRIORITAS 5 — Fitur menarik tambahan (kerjakan bila tempo masih cukup)

- Riwayat cepat: ketik di bilah alamat untuk memfilter riwayat dan bookmark.
- Tahan tombol "+" untuk membuka tab langsung dari hasil pencarian.
- Swipe tab ke atas untuk menutup, dengan animasi yang mengikuti MotionScheme.
- Pencarian dalam halaman dengansorotan semua kemunculan.
- Bagikan: kirim tautan, salin tautan, dan cetak ke PDF.
- Halaman statis "Tentang" berisi versi, commit hash, dan tanggal build.

## URUTAN Pengerjaan

1. Prioritas 1 (hapus API key).
2. Prioritas 2 (debug sampai hijau).
3. Prioritas 4 (proteksi situs judi) — fitur baru, lebih berisiko bug.
4. Prioritas 3 (redesign tampilan) — setelah fungsi stabil, lalu rapikan.
5. Prioritas 5 (opsional).

## LAPORAN AKHIR WAJIB

- Ringkasan per prioritas: apa yang berubah, file mana, dan bukti tiap perintah build.
- Tangkapan layar tiap layar yang berubah.
- Daftar fitur yang selesai dan yang belum.
- Daftar asumsi yang kamu ambil sendiri, dan yang perlu keputusan saya.
- Konfirmasi bahwa `grep -RIn "AIza" .` mengembalikan kosong.
