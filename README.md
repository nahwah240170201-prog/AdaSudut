# AdaSudut — Arena Debat Pro vs Kontra

Aplikasi Android berbasis Kotlin untuk diskusi dan debat terstruktur **Pro vs Kontra**, dikembangkan sebagai proyek **Ujian Akhir Semester (UAS) Mata Kuliah Pemrograman Mobile (A4)** (Dosen Pengampu: **Nunsina, S.T., M.Kom**).

- **Download APK (GitHub Releases v1.0.0):** [AdaSudut v1.0.0](https://github.com/nahwah240170201-prog/AdaSudut/releases/tag/v1.0.0) · [Unduh `app-release.apk`](https://github.com/nahwah240170201-prog/AdaSudut/releases/download/v1.0.0/app-release.apk)
- **Video Demo (YouTube):** [Tonton Demo Aplikasi AdaSudut](https://youtu.be/uAH_w8utnis?si=5rgG6QSL-YMmU6X6)
- **Pengembang:** [@nahwah240170201-prog](https://github.com/nahwah240170201-prog)

---

## Fitur Utama

1. **Autentikasi Pengguna (Firebase Authentication)**
   - Registrasi akun (nama lengkap, username, email, kata sandi) dan login dengan pesan error terpetakan.
   - Sesi login tersimpan otomatis sehingga pengguna tidak perlu login ulang saat aplikasi dibuka kembali.
   - Fitur logout dengan dialog konfirmasi.

2. **Pengelolaan Data Debat (CRUD Persisten — Cloud Firestore)**
   - **Topik Debat (`Topic`):** membuat topik baru dengan pilihan durasi & aturan ruang (*Santai*, *Standar*, *Arena*), melihat daftar topik di `RecyclerView`, mengedit topik milik sendiri, serta menghapus topik dengan dialog konfirmasi.
   - **Argumen & Interaksi (`Argument`, `Rebuttal`, `Reply`):** memilih suara Pro/Kontra, menulis argumen disertai klaim/alasan/sumber, mengedit atau menghapus argumen milik sendiri, menilai argumen pengguna lain (*Meyakinkan*), menulis sanggahan & balasan, serta melaporkan konten.

3. **Pencarian, Filter, & Pengurutan (`ExploreFragment`)**
   - Pencarian real-time berdasarkan judul dan deskripsi topik.
   - Filter berdasarkan kategori (`Kampus`, `Teknologi`, `Aceh`, `Gaya Hidup`, `Hiburan`) dan status (*Semua*, *Aktif*, *Selesai*).
   - Pengurutan berdasarkan *Terbaru* dan *Terpopuler*, dilengkapi pesan *empty state* jika tidak ada data yang cocok.

4. **Navigasi & Ketahanan State**
   - Jetpack Navigation (`NavHostFragment`) dengan 4 menu utama (*Hari Ini*, *Jelajah*, *Buat*, *Profil*) serta layar detail dan form.
   - State daftar, filter, tab, dan input form dipertahankan melalui `ViewModel` saat perangkat diputar (rotasi layar).

5. **Integrasi Layanan Perangkat & Fitur Bonus**
   - **Notifikasi Lokal Terjadwal (`WorkManager`):** pengingat Topik Hari Ini pukul 07.00 dan pemeriksaan aktivitas debat, lengkap dengan runtime permission `POST_NOTIFICATIONS` (Android 13+) serta penanganan aman jika izin ditolak.
   - **Bagikan Kartu Topik (`FileProvider`):** merender ringkasan topik ke gambar PNG dan membagikannya lewat `Intent.ACTION_SEND` beserta tautan rilis aplikasi.
   - **Mode Gelap (Dark Mode):** dukungan tema terang dan gelap (`res/values-night/`) dengan saklar persisten di halaman Profil.
   - **Gamifikasi:** poin, streak harian, level, lencana, dan papan peringkat mingguan.

---

## Teknologi & Arsitektur

| Komponen | Implementasi |
| :--- | :--- |
| **Bahasa** | Kotlin (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 34`, JVM 17) |
| **UI & Layout** | XML, Material Design 3, `ConstraintLayout`, `RecyclerView`, `SwipeRefreshLayout`, ViewBinding |
| **Arsitektur** | MVVM (`ViewModel`, `LiveData`, `Repository`, `Resource<T>`, Kotlin Coroutines) |
| **Navigasi** | Jetpack Navigation (`navigation-fragment-ktx`, `navigation-ui-ktx`) |
| **Backend** | Firebase Authentication & Cloud Firestore (`firebase-bom:33.7.0`) |
| **Background Task** | AndroidX WorkManager (`work-runtime-ktx`) & `SharedPreferences` |

---

## Struktur Proyek

```text
app/src/main/java/com/adasudut/app/
├── data/
│   ├── FirestoreCollections.kt     # Konstanta nama koleksi & subkoleksi Firestore
│   ├── model/                      # Model data (Topic, Argument, Rebuttal, Reply, UserProfile, dll.)
│   └── repository/                 # Akses Firebase Auth & Cloud Firestore
├── notification/                   # AdaSudutApp, Worker & Scheduler WorkManager
├── ui/
│   ├── auth/                       # LoginActivity, RegisterActivity, AuthViewModel
│   ├── main/                       # MainActivity, Fragment, Adapter, & ViewModel utama
│   └── widget/                     # RatioBarView (komponen rasio suara Pro/Kontra)
└── util/                           # Validators, ErrorMapper, Resource, NotificationHelper, ThemePrefs, ShareCardRenderer
```

### Koleksi Cloud Firestore
- `users/{uid}` (+ subkoleksi `notifikasi`)
- `topics/{topicId}` (+ subkoleksi `votes`, `participants`, `arguments`, `convincing`, `rebuttals`, `replies`)
- `reports/{docId}`

---

## Cara Menjalankan Proyek

1. Clone repository ini:
   ```bash
   git clone https://github.com/nahwah240170201-prog/AdaSudut.git
   ```
2. Buka folder `AdaSudut` di **Android Studio**.
3. Pastikan file konfigurasi Firebase `app/google-services.json` tersedia (untuk proyek Firebase sendiri, unduh dari Firebase Console).
4. Jalankan langsung lewat Android Studio (**Run ▶**), atau build APK dari terminal:
   ```bash
   ./gradlew assembleDebug
   ```
   *(Untuk `assembleRelease`, siapkan `keystore.properties` dan file keystore release di root proyek—keduanya diabaikan oleh `.gitignore`.)*

---

## Cara Menginstal APK Rilis

1. Buka halaman [Releases v1.0.0](https://github.com/nahwah240170201-prog/AdaSudut/releases/tag/v1.0.0) dari perangkat Android.
2. Unduh file **`app-release.apk`**.
3. Jika sebelumnya terpasang versi debug dari Android Studio, hapus aplikasi lama terlebih dahulu, lalu pasang `app-release.apk`.
