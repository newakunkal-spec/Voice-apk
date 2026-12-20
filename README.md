# Asisten Suara

Asisten suara pribadi untuk Android. Pengguna menentukan sendiri nama asisten, yang sekaligus menjadi kata pemanggil, lalu membuat perintah suara kustom, misalnya "Nexus, buka WhatsApp".

Status: **versi 0.1.0, belum pernah dibuild atau dijalankan di perangkat.** Kode ditulis tanpa Android SDK; satu-satunya pemeriksaan yang dilakukan adalah uji logika parser lewat port Python dan pengecekan keseimbangan kurung. Anggap semua fitur "belum teruji di perangkat" sampai Anda menjalankannya. Lihat bagian *Yang perlu diuji*.

## Cara build APK debug

Prasyarat: JDK 17, Android SDK (platform 35), Gradle 8.9 atau Android Studio Ladybug+.

```bash
gradle wrapper --gradle-version 8.9   # sekali saja, membuat ./gradlew
./gradlew testDebugUnitTest assembleDebug
```

APK ada di `app/build/outputs/apk/debug/app-debug.apk`. Pasang dengan `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

### Build otomatis di GitHub

Workflow `.github/workflows/android.yml` menjalankan unit test dan membuild APK debug setiap push ke `main`. Setelah push, buka tab **Actions**, pilih run terbaru, lalu unduh artifact `asisten-suara-debug-apk`.

```bash
git remote add origin git@github.com:USERNAME/asisten-suara.git
git push -u origin main
```

## Cara menjalankan di Android Studio

Buka folder proyek, tunggu Gradle sync, pilih perangkat fisik (emulator sering tidak punya paket suara offline Indonesia), lalu Run. Minimum Android 8.0 (API 26); target API 35.

## Cara memberikan izin

| Izin | Fungsi | Cara |
|---|---|---|
| Mikrofon | Wajib untuk perintah suara | Diminta saat menekan **Bicara** atau mengaktifkan layanan; atau Pengaturan > Izin |
| Notifikasi (Android 13+) | Notifikasi layanan, tombol Bicara, fallback ketuk-untuk-buka | Diminta bersama mikrofon |
| Tampil di atas aplikasi lain | Opsional; hanya berguna di Android 10–14 | Pengaturan > Izin > Buka pengaturan |
| Tanpa pembatasan baterai | Disarankan agar layanan tidak dihentikan | Pengaturan > Izin > Buka pengaturan |

## Cara mengaktifkan layanan latar belakang

1. Beri nama asisten saat pertama kali membuka aplikasi.
2. Di Beranda, tekan **Aktifkan layanan latar belakang**. Layanan harus dimulai dari layar aplikasi yang sedang tampil; Android 14+ menolak memulai layanan mikrofon dari latar belakang.
3. Notifikasi "Asisten suara aktif" muncul selama mikrofon dipakai. Tombol **Hentikan** di notifikasi mematikannya, dan tombol **Bicara** menjalankan push-to-talk dari aplikasi apa pun.

Layanan tidak menyala sendiri setelah restart perangkat atau setelah dimatikan sistem. Itu disengaja: Android melarang layanan mikrofon dimulai dari boot atau latar belakang.

## Cara membuat custom command

1. Tab **Perintah** > **Perintah baru**.
2. Isi nama, lalu frasa pemicu satu per baris, tanpa nama asisten. Contoh: `buka WhatsApp`, `tolong bukakan WhatsApp`, `ayo chat`.
3. Tambah aksi. Untuk "Buka aplikasi", pilih dari daftar aplikasi terpasang; Anda tidak perlu tahu package name. Beberapa aksi dijalankan berurutan.
4. Isi respons suara (opsional). `{nama}` diganti nama asisten.
5. **Simpan perintah**. Frasa yang sama persis dengan perintah aktif lain ditolak. Bila dua perintah sama-sama cocok, yang lebih spesifik atau berprioritas lebih tinggi menang.
6. Tombol **Uji** di daftar menjalankan aksi dan respons tanpa perlu bicara.

Aksi yang tersedia: buka aplikasi, buka browser/URL, kamera, senter (nyala/mati/bergantian), volume media (naik/turun/atur persen), pengaturan Wi-Fi, Bluetooth, dan Android.

## Batasan teknis

- **Wake word memakai speech-to-text, bukan detektor khusus.** Nama bebas tanpa pelatihan model, tetapi layanan memutar pengenal suara terus-menerus, jadi lebih boros baterai dan dapat memunculkan bunyi mulai/selesai mendengarkan di sebagian perangkat. Porcupine dan openWakeWord memerlukan model per kata yang dilatih lebih dulu, sehingga tidak cocok untuk nama bebas. Antarmuka `WakeWordEngine` disiapkan untuk menggantinya. Lihat `docs/ARSITEKTUR.md`.
- **Pengenalan offline hanya terjamin di Android 13+** dengan paket bahasa Indonesia terpasang. Di bawah itu, atau bila paket belum ada, aplikasi menolak mendengarkan sampai Anda mengaktifkan "Izinkan pengenalan online" (nonaktif secara bawaan).
- **Membuka aplikasi dari latar belakang dibatasi Android.** Dari layanan, `startActivity` diblokir sejak Android 10. Aplikasi mencoba langsung hanya bila ia sedang tampil atau (Android 10–14) izin "tampil di atas aplikasi lain" diberikan. Selain itu muncul notifikasi "Ketuk untuk membuka". Di Android 15+, cara paling andal adalah tombol **Bicara** di notifikasi.
- **Tidak ada aksi screenshot dan brightness.** Screenshot tanpa Accessibility Service tidak punya API publik, dan Accessibility Service sengaja tidak dipakai. Brightness perlu izin WRITE_SETTINGS khusus; ditunda.
- Tidak ada deep link ke halaman dalam aplikasi pihak ketiga.
- Pengenalan nama dan perintah bergantung pada mutu STT; nama pendek (≤3 huruf) harus cocok persis dan nama yang mirip kata umum bisa salah aktif.
- Riwayat di Beranda hanya disimpan di memori. Audio tidak direkam atau disimpan.

## Yang perlu diuji di perangkat

Belum ada yang diverifikasi di perangkat. Urutan uji yang disarankan: (1) build lolos, (2) onboarding dan nama tersimpan setelah aplikasi ditutup, (3) buat perintah buka aplikasi dan tekan **Uji**, (4) **Bicara** dengan perintah tersebut, (5) layanan latar belakang dan nama asisten, (6) senter, volume, (7) perilaku saat izin ditolak.
