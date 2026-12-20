# Arsitektur dan keputusan teknis

## Target SDK
minSdk 26 (adaptive icon, notification channel, tanpa shim lama), targetSdk dan compileSdk 35. Fitur yang butuh versi lebih baru dicek saat runtime (on-device recognizer API 33, tipe foreground service API 29).

## Modul
Satu modul Gradle dengan paket terpisah. Pemisahan ke modul Gradle sendiri dimungkinkan karena arah dependensi sudah satu arah.

| Paket | Tanggung jawab |
|---|---|
| `parser` | Normalisasi teks, deteksi nama asisten, pencocokan command. Kotlin murni, bisa diuji di JVM |
| `wake` | Antarmuka `WakeWordEngine` dan implementasi berbasis STT |
| `speech` | Pembungkus `SpeechRecognizer`, pemetaan kode galat |
| `tts` | Pembungkus `TextToSpeech`: kecepatan, volume, pilihan suara |
| `data` | Model dan penyimpanan DataStore (JSON) |
| `actions` | `ActionEngine` dan satu handler per jenis aksi; `ActivityLauncher` untuk batasan latar belakang |
| `apps` | Daftar aplikasi launcher dan ikon |
| `engine` | `VoiceEngine`: mengatur alur dengar → cocokkan → jalankan → bicara |
| `service` | Foreground service bertipe microphone |
| `ui` | Compose: onboarding, beranda, perintah, editor, pengaturan |

## Alur
```
VoiceService ──► VoiceEngine.runWakeLoop
                   ├─ WakeWordEngine.awaitWake ──► SpeechEngine.listenOnce (berulang)
                   │     └─ WakeWordMatcher.detect (nama di awal kalimat)
                   ├─ [nama saja] Speaker → SpeechEngine.listenOnce
                   └─ CommandMatcher.match ─► ActionEngine.run ─► Speaker
Tombol Bicara / PttActivity ──► VoiceEngine.pushToTalk (menghentikan sementara wake loop via Mutex)
```

## Evaluasi wake word
| Opsi | Nama bebas | Offline | Catatan |
|---|---|---|---|
| Porcupine | Tidak langsung; model `.ppn` dibuat di Picovoice Console per kata | Ya | Butuh access key; Bahasa Indonesia perlu model bahasa terpisah; lisensi komersial |
| openWakeWord | Tidak; perlu melatih model per kata | Ya | Model dilatih dengan sintesis suara; kualitas bergantung hasil latih. Belum ada runtime Android resmi |
| Android `SpeechRecognizer` + pencocokan teks | **Ya** | Ya di API 33+ dengan paket bahasa | Dipilih. Lebih boros baterai, ada bunyi sesi |

Karena syaratnya nama bebas yang bisa diganti kapan saja tanpa pelatihan, STT dipilih untuk versi pertama. Detektor khusus tetap bisa ditambahkan untuk kata yang sering dipakai dengan mengimplementasikan `WakeWordEngine` dan mengembalikan `WakeResult.Detected(null)`. Tidak ada klaim bahwa detektor khusus sudah berfungsi.

## Privasi
- Audio tidak direkam, disimpan, atau dikirim oleh kode aplikasi. Ia hanya dilewatkan ke `SpeechRecognizer`.
- Hanya pengenal on-device yang dipakai kecuali pengguna mengaktifkan "Izinkan pengenalan online".
- Tidak ada Accessibility Service, root, atau API tersembunyi. Package visibility memakai `<queries>` untuk intent launcher, bukan `QUERY_ALL_PACKAGES`.
- Aksi yang tersedia tidak bersifat merusak atau sensitif (tanpa kirim pesan, hapus data, atau pembayaran), sehingga tidak ada langkah konfirmasi. Jika aksi semacam itu ditambahkan, tambahkan konfirmasi dulu.

## Roadmap
1. Build, perbaiki galat kompilasi apa pun, jalankan `ParserTest`.
2. Uji di perangkat sesuai daftar di README, catat perilaku `SpeechRecognizer` per merek.
3. Ukur konsumsi baterai wake loop; pertimbangkan jeda adaptif atau detektor khusus.
4. Aksi tambahan dengan izin yang tepat (brightness via WRITE_SETTINGS, pelacak aplikasi musik).
5. Ekspor/impor command, Quick Settings tile untuk push-to-talk.
6. Pecah menjadi modul Gradle bila basis kode bertambah.
