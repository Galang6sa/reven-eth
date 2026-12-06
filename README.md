# Sinau

Teman kuliah untuk mahasiswa PENS. Jadwal, tugas, materi, presensi, dan ujian dari ETHOL dalam satu app Android,
ditemani **Blek**, maskot sekaligus asisten AI-nya.

> **Bukan aplikasi resmi PENS atau ETHOL.** Sinau hanya membaca data dari akun ETHOL-mu sendiri lewat login SSO biasa.

- Android 8.0 ke atas (dioptimalkan untuk HP kelas menengah, termasuk ColorOS)
- Data tersimpan di HP; cookie login dan API key AI dienkripsi dengan Android Keystore
- Gratis. APK terbaru selalu ada di halaman **Releases** repo ini

---

## Daftar isi

- [Fitur](#fitur)
- [Pasang](#pasang)
- [Setelah pasang](#setelah-pasang)
- [Mengatur asisten AI](#mengatur-asisten-ai)
- [Persetujuan HP lain (opsional)](#persetujuan-hp-lain-opsional)
- [Privasi dan keamanan](#privasi-dan-keamanan)
- [Izin Android yang dipakai](#izin-android-yang-dipakai)
- [Cara repo ini dibangun](#cara-repo-ini-dibangun)
- [Struktur kode](#struktur-kode)
- [Masalah umum](#masalah-umum)
- [Riwayat versi](#riwayat-versi)

---

## Fitur

### Harian
- **Beranda**: kuliah berikutnya, tenggat tugas, to-do hari ini, ujian, dan materi terbaru.
- **Kuliah berlangsung**: notifikasi hitung mundur sampai kuliah selesai, dengan tombol Presensi dan Catatan.
  Presensi selalu kamu yang menekan.
- **Saran jam tidur** dan **checklist sebelum berangkat** (barang yang perlu dibawa per matkul).
- **Libur nasional otomatis** (SKB 2026–2027). Cuti bersama bisa ikut dihitung lewat Pengaturan.
- **Widget**: kuliah berikutnya, dan to-do yang bisa dicentang langsung dari layar utama.
- **Ekspor jadwal** jadi gambar, PDF, atau wallpaper layar kunci.
- **Mode senyap otomatis** saat kuliah dan **ringkasan mingguan** tiap Minggu malam.
- **Bagikan ke Sinau**: tempel pengumuman dari grup WA (teks atau foto), lalu Blek mengusulkan perubahan jadwal atau to-do.

### Kuliah dan tugas
- Jadwal, tugas, ujian, dan detail kehadiran per matkul (termasuk jatah absen).
- Halaman matkul dengan ringkasan, info dosen (WA, email, ruang, jam konsultasi), dan tampilan folder yang bisa diubah.
- To-do manual dan otomatis dari tugas, kalender dengan penanda hari ini, sinkron ke kalender HP.
- **Mode persiapan UTS/UAS**: hitung mundur, checklist materi yang sudah dibaca, rencana belajar dari AI,
  kuis campuran, glosarium, dan catatan matkul dalam satu layar.

### Materi dan belajar
- **Penampil dokumen**: PDF dibuka langsung; PPT/PPTX/DOC/DOCX dikonversi lewat ETHOL lalu disimpan untuk offline.
  Cubit atau ketuk dua kali untuk zoom (tetap tajam), layar penuh, putar mendatar, dan lompat ke halaman.
- **Stabilo** (pink, biru, hijau) dan **catatan per halaman**; semua catatan halaman bisa dijadikan satu catatan.
- **Tanya dari halaman**: gambar dan teks halaman dikirim ke Blek (jelaskan, ringkas, buat soal, terjemahkan).
- **Kartu belajar dan kuis** dari materi (sistem kotak Leitner), dan **glosarium otomatis** per matkul.
- **Catatan** dengan judul, tebal, miring, poin, checklist yang bisa dicentang, kode, kutipan, dan gambar.
- **Foto papan tulis jadi catatan**, **catatan otomatis**, dan **rekam kuliah jadi ringkasan**
  (transkripsi dan ringkasan lewat AI; minta izin dosen dulu sebelum merekam).
- **Pencarian global**: tugas, judul dan isi materi, catatan, glosarium, kartu, dan riwayat chat.
- **Rekap semester** ala "Wrapped".

### Asisten AI (Blek)
- Membaca jadwal, tugas, presensi, catatan, dan isi file materimu lewat alat lokal di HP, lalu menjawab.
- Jawaban muncul bertahap dan bisa dihentikan, dengan format rapi. Nama tugas, materi, dan kutipan halaman
  di jawaban bisa diketuk.
- **Semua perubahan hanya diusulkan.** Alarm, to-do, perubahan jadwal, catatan, kartu belajar, glosarium, dan memori
  baru terjadi setelah kamu menekan **Setujui**, dan bisa dibatalkan lagi dari Riwayat aksi AI.
- Lampirkan gambar atau dokumen, sebut tugas atau materi dengan @, chat khusus per matkul.
- Salin, bacakan dengan suara, bagikan, simpan ke catatan, ulangi jawaban, beri nilai 👍/👎.
- Memori pribadi, tanya cepat yang bisa diatur, judul chat otomatis, ringkas obrolan panjang otomatis,
  model cadangan, dan mode hemat kuota.

### Alarm
- Alarm Sinau berbunyi seperti jam alarm (layar penuh, getar), bisa juga dipasang di app Jam HP.
- Pengingat presensi, tenggat, dan alarm bangun dari saran jam tidur.

### Tampilan
- Mode terang dan gelap, ikon app alternatif (pink, biru, hijau, hitam).
- Blek yang bisa diketuk untuk info singkat, dan tur perkenalan saat pertama kali dibuka.

---

## Pasang

1. Buka halaman **Releases** repo ini dan unduh file `sinau-N.apk` terbaru (N = nomor build).
2. Buka file APK di HP. Bila diminta, izinkan pemasangan dari sumber ini.
3. Untuk update, pasang APK baru di atas yang lama. Data tetap aman.
   Sinau juga memberi tahu di Beranda bila ada build yang lebih baru.

Bila tombol Unduh dari dalam app tidak bisa dibuka (misalnya repo sedang private), unduh APK dari halaman Releases
dalam keadaan login GitHub.

---

## Setelah pasang

1. **Login** dengan akun SSO PENS di layar login Sinau.
2. Ikuti **tur perkenalan**. Di halaman terakhir, izinkan:
   - Notifikasi
   - Alarm tepat waktu
   - Alarm layar penuh
   - Baterai tanpa batasan
3. **Khusus ColorOS / HP OPPO, realme, OnePlus**: aktifkan juga *Mulai otomatis* untuk Sinau di Setelan HP.
   Tanpa ini, notifikasi dan alarm bisa telat atau tidak muncul.
4. Atur **asisten AI** (lihat bagian berikut) bila ingin memakai Blek.

---

## Mengatur asisten AI

Sinau memakai API dengan format OpenAI dari penyedia pilihanmu. API key-mu sendiri dipakai langsung dari HP
ke penyedia, tanpa server perantara.

| Penyedia | Ambil API key | Catatan |
|---|---|---|
| **Gemini** (bawaan) | aistudio.google.com/app/apikey | Ada kuota gratis. Mendukung gambar dan audio (rekam kuliah). |
| **Groq** | console.groq.com/keys | Cepat. Rekam kuliah memakai Whisper dari Groq. |
| **OpenRouter** | openrouter.ai/keys | Banyak pilihan model. |
| **Lainnya** | – | Isi sendiri Base URL dan model (format OpenAI). |

Langkah:

1. Buka **Pengaturan → Asisten AI**, pilih penyedia, lalu tempel API key.
2. Ketuk **Muat model** dan pilih model, atau biarkan model bawaan.
3. Opsional: isi **model cadangan** (dipakai otomatis saat model utama sibuk) dan nyalakan **Hemat kuota**.
4. Ketuk **Simpan**, lalu **Tes**.

Pemakaian hari ini (jumlah permintaan dan token) tampil di bawah pengaturan tersebut.

---

## Persetujuan HP lain (opsional)

Bila diaktifkan, HP baru harus diizinkan pemilik sebelum bisa memakai Sinau, dan tiap HP bisa diberi masa
langganan. Fitur ini **mati** selama
`sinau-online.properties` masih kosong.

1. Buat proyek gratis di [supabase.com](https://supabase.com).
2. Buka **SQL Editor → New query**, tempel isi [`supabase/sinau-online.sql`](supabase/sinau-online.sql),
   ganti `GANTI-SANDI-PEMILIK` di baris paling bawah dengan sandi pemilikmu (minimal 12 karakter), lalu **Run**.
3. Buka **Project Settings → API** dan salin *Project URL* serta *anon/publishable key*.
4. Edit [`sinau-online.properties`](sinau-online.properties) di repo ini:

   ~~~properties
   SUPABASE_URL=https://xxxx.supabase.co
   SUPABASE_ANON_KEY=isi-key-di-sini
   ~~~

   Commit, lalu tunggu GitHub Actions membangun APK baru.
5. Pasang APK baru, ketuk **Aku pemilik app ini**, lalu masukkan sandi pemilik. HP-mu langsung disetujui.

Setelah itu, kelola izin dari **Pengaturan → Akses & versi → Kelola izin HP** (setujui, perpanjang, tolak, cabut, hapus).
Pemilik mendapat notifikasi saat ada permintaan baru dan saat masa langganan sebuah HP habis hari itu.
HP yang sudah disetujui tetap bisa dipakai tanpa internet sampai 14 hari sejak cek izin terakhir.

**Masa langganan** (v1.5): saat menyetujui atau memperpanjang, pilih *2 minggu*, *1 bulan*, *Pilih tanggal…*, atau
*Tanpa batas*. Masa berakhir pukul 23.59 WIB; setelah itu app di HP tersebut terkunci (juga saat offline) sampai
diperpanjang, dan terbuka sendiri begitu diperpanjang. Perpanjang menambah dari akhir masa yang masih berjalan.
Pengguna melihat sisa masanya di Pengaturan dan mendapat pengingat di Beranda 3 hari sebelum habis.

**Sudah memasang Supabase sebelum v1.5?** Jalankan sekali
[`supabase/sinau-online-v1.5.sql`](supabase/sinau-online-v1.5.sql) di SQL Editor. File ini tidak mengubah sandi
pemilik maupun daftar HP; HP yang sudah disetujui menjadi *tanpa batas* sampai kamu atur masanya.
Jangan jalankan ulang `sinau-online.sql` karena baris terakhirnya menimpa sandi pemilik.

**Mengganti sandi pemilik**: jalankan di SQL Editor, lalu di HP pemilik pilih *Keluar dari mode pemilik*
dan masuk lagi dengan sandi baru.

~~~sql
update public.pemilik
set sandi_hash = public.sinau_hash('SANDI-BARU-KAMU')
where id = 1;
~~~

Catatan:
- Key Supabase memang dirancang untuk ditanam di app. Tabelnya dikunci (RLS tanpa policy) dan hanya bisa diakses
  lewat fungsi yang memeriksa kunci perangkat atau sandi pemilik.
- Sandi contoh dan sandi yang lebih pendek dari 12 karakter selalu ditolak.
- Gerbang ini membatasi pemakaian lewat APK biasa, bukan perlindungan dari orang yang memodifikasi APK.
- Proyek Supabase gratis dijeda bila 7 hari tidak dipakai.

---

## Privasi dan keamanan

- **Data kuliah** (jadwal, tugas, materi, catatan, chat) tersimpan di database lokal HP.
- **Cookie login ETHOL** dan **API key AI** dienkripsi dengan kunci Android Keystore.
- **Yang dikirim ke penyedia AI** hanya isi percakapan dan data yang dibaca Blek untuk menjawab
  (misalnya daftar tugas atau isi materi yang ditanyakan), memakai API key-mu sendiri.
- **Rekam kuliah**: audio disimpan di HP dan dikirim ke penyedia AI hanya saat kamu menekan *Transkripsi & ringkas*.
  Minta izin dosen sebelum merekam.
- **Cadangan** (manual dan mingguan) berisi catatan, chat, to-do, kartu belajar, glosarium, stabilo, info dosen,
  memori Blek, serta transkrip dan ringkasan rekaman. Audio dan gambar catatan tidak ikut. File disimpan di folder
  pilihanmu.
- **Persetujuan HP lain** hanya mengirim nama yang kamu ketik, model HP, kode HP acak, dan versi app ke Supabase
  milik pemilik.
- **Jangan commit file HAR** atau data hasil tangkapan ETHOL ke repo, karena berisi nama dan NRP mahasiswa lain.

---

## Izin Android yang dipakai

| Izin | Untuk |
|---|---|
| Internet | ETHOL, AI, cek izin, cek update |
| Notifikasi | Pengingat presensi, tenggat, kuliah berlangsung, ringkasan mingguan |
| Alarm tepat waktu, layar penuh, getar, mulai saat HP menyala | Alarm yang berbunyi tepat dan muncul di layar kunci |
| Abaikan optimasi baterai | Supaya pengingat tidak dihentikan sistem |
| Kalender (baca/tulis) | Sinkron jadwal, to-do, dan blok belajar ke kalender HP (opsional) |
| Akses Jangan Ganggu | Mode senyap otomatis saat kuliah (opsional) |
| Set alarm | Memasang alarm cadangan di app Jam HP (opsional) |
| Wallpaper | Ekspor jadwal jadi wallpaper layar kunci |
| Mikrofon | Rekam kuliah, hanya saat kamu menekan *Mulai merekam* |
| Layanan latar (pemutaran, mikrofon), wake lock | Bunyi alarm dan rekaman yang tetap jalan saat layar mati |

---

## Cara repo ini dibangun

Repo ini tidak dikembangkan dengan Android Studio lokal. Semua perubahan datang sebagai satu file `update.md`:

1. `update.md` berisi file-file lengkap. Setiap file ditulis sebagai judul berisi path di dalam backtick,
   diikuti blok kode berisi seluruh isi file itu.
2. Unggah `update.md` ke akar repo lalu commit.
3. GitHub Actions (`.github/workflows`) menjalankan [`apply_update.py`](apply_update.py): file-file ditulis ke repo,
   `update.md` dihapus, lalu dibuat commit **"Terapkan update"**.
4. Gradle 8.11.1 membangun APK debug, lalu APK diterbitkan ke **Releases** dengan tag `build-N`.

Aturan penting:
- Terapkan update **berurutan** (misalnya v1.4, lalu v1.4.1, lalu v1.5) dan tunggu build sebelumnya selesai.
- File di `.github/` tidak pernah diubah lewat `update.md`.
- Isi file di dalam `update.md` tidak boleh punya baris yang diawali tiga backtick. Untuk blok kode di dokumen
  seperti README ini, pakai `~~~`.
- [`build_project.py`](build_project.py) dan [`sinau.md`](sinau.md) hanya dipakai sekali untuk merakit proyek awal.

Build lokal (opsional):

~~~bash
gradle assembleDebug
# hasil: app/build/outputs/apk/debug/app-debug.apk
~~~

---

## Struktur kode

~~~text
app/src/main/java/id/sinau/
├── ai/       Klien AI (streaming, model cadangan), alat-alat Blek, aksi yang perlu persetujuan,
│             lampiran gambar/dokumen, transkripsi rekaman
├── data/     ETHOL API dan parser, database Room, penyimpanan JSON (to-do & perubahan jadwal,
│             kartu belajar, glosarium, anotasi, rekaman, memori AI), cadangan, libur nasional
├── system/   Alarm dan bunyinya, pengingat harian, widget, sinkron kalender, rutinitas,
│             rekam kuliah, cadangan mingguan, persetujuan online, cek update
└── ui/       Semua layar Jetpack Compose, tema, Blek (maskot), penampil dokumen, markdown
supabase/     SQL untuk persetujuan dan masa langganan HP lain
~~~

Teknologi: Kotlin, Jetpack Compose (Material 3), Room, OkHttp, kotlinx.serialization, WorkManager,
PdfRenderer dan PDFBox (teks dokumen), MediaRecorder (rekam kuliah). Min SDK 26, target SDK 35.

---

## Masalah umum

**Notifikasi atau alarm telat / tidak muncul**
Izinkan semua izin di tur perkenalan (bisa diputar lagi di Pengaturan → Bantuan), matikan optimasi baterai, dan
di ColorOS aktifkan *Mulai otomatis*. Pengingat yang memakai WorkManager bisa tetap telat sekitar 15 menit;
alarm Sinau tidak terpengaruh.

**AI menjawab "Gagal menghubungi AI"**
- `401/403`: API key salah atau kedaluwarsa.
- `429`: batas pemakaian tercapai. Tunggu sebentar, isi model cadangan, atau nyalakan Hemat kuota.
- `400` dengan *thought_signature*: perbarui ke v1.4.1 atau lebih baru.

**PPT/DOC tidak bisa dibuka di Sinau**
Pembukaan pertama butuh internet karena dikonversi lewat ETHOL (bisa sampai sekitar 1 menit). Bila gagal,
Sinau membukanya di app lain.

**Rekaman tidak bisa ditranskripsi**
Pastikan AI sudah diatur dan modelnya mendukung audio (misalnya Gemini Flash), atau pakai Groq.

**Bacakan jawaban memakai suara bahasa Inggris**
Pasang paket suara Bahasa Indonesia di setelan *Text-to-speech* HP.

**Kartu "Versi baru tersedia" tidak pernah muncul**
Pengecekan memakai API GitHub tanpa login, jadi tidak berjalan bila repo private. Build lokal juga tidak dicek.

---

## Riwayat versi

| Versi | Isi utama |
|---|---|
| **1.5** | Masa langganan per HP (2 minggu, 1 bulan, tanggal, tanpa batas), kunci otomatis saat habis, pengingat 3 hari sebelumnya |
| **1.4.1** | Perbaikan AI Gemini 3 (thought_signature hilang saat streaming) |
| **1.4** | Persetujuan HP lain (Supabase), pemberitahuan versi baru dari GitHub Releases |
| **1.3** | AI v2: streaming, format rapi, aksi per jawaban, bacakan, chat per matkul, memori, riwayat aksi + Batalkan, cek sebelum mengusulkan, cari di isi materi, kutipan halaman, model cadangan, hemat kuota, tanya cepat |
| **1.2** | Penampil dokumen baru (zoom, layar penuh, PPT/DOC), stabilo dan catatan halaman, tanya dari halaman, lampiran dokumen di chat, catatan kaya, glosarium, mode persiapan UTS/UAS, rekam kuliah |
| **1.1** | Bagikan dari WA, kuliah berlangsung, saran jam tidur, checklist berangkat, libur nasional, info dosen, ekspor jadwal, widget to-do, cadangan mingguan, ikon alternatif, ketuk Blek, tur perkenalan |
| **1.0** | Widget, ringkasan mingguan, kartu belajar dan kuis, pencarian global, mode gelap, sinkron kalender, mode senyap, foto papan tulis jadi catatan, Wrapped, AI dengan persetujuan aksi, detail kehadiran |

---

Blek adalah maskot orisinal Sinau. Font: Plus Jakarta Sans (SIL Open Font License).
