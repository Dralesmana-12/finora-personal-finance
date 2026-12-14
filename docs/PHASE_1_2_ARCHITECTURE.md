# FINORA – Personal Finance Management (Phase 1 & Phase 2 Documentation)

## 1. Analisis Kebutuhan

FINORA adalah aplikasi Android native single-user untuk manajemen keuangan pribadi dengan sumber kebenaran tunggal di **Google Sheets**, diproses melalui **Google Apps Script Web App**, serta didukung cache lokal & antrean offline di **Room Database**.

### Kebutuhan Fungsional Utama (Phase 1 & 2)
- Autentikasi pribadi via **Google Sign-In (Credential Manager)** dengan verifikasi **Google ID Token** di sisi backend (`Auth.gs`) dan whitelist email tunggal.
- Inisialisasi otomatis struktur **8 sheet** pada Google Spreadsheet secara idempoten (aman dijalankan berulang tanpa menghapus data yang sudah ada).
- API berbasis `action` menggunakan JSON konsisten (`success`, `message`, `data`, `error`).
- Pengujian koneksi dua arah:
  1. `GET ?action=health` (health check publik tanpa data sensitif).
  2. `POST` `action=verifyAuth` (validasi ID Token + verifikasi akses spreadsheet).
  3. `POST` `action=getDashboard` (mengambil ringkasan saldo, arus kas, akun, kategori, anggaran, tabungan, dan transaksi terbaru).
- UI Android native (Jetpack Compose + Material 3) dengan arsitektur MVVM + Clean Architecture ringan, bottom navigation 5 menu, FAB tambah transaksi, filter periode dashboard, mode privasi saldo, dan layar diagnostik koneksi.

### Kebutuhan Non-Fungsional & Aturan Keuangan
- Nominal uang disimpan sebagai **integer Rupiah** (`Long` di Kotlin, integer di Sheets) untuk mencegah galat floating-point.
- Saldo akhir dihitung secara deterministik:
  `Saldo Akhir = Saldo Awal + Pemasukan + Transfer Masuk - Pengeluaran - Transfer Keluar`.
- Transfer antar-akun menggunakan `reference_id`, `idempotency_key`, `LockService`, serta status `pending` -> `posted` (karena Google Sheets bukan database transaksional atomik).
- Tidak ada secret backend, API key statis, atau password di dalam APK Android.

---

## 2. Arsitektur Aplikasi

```text
+---------------------------------------------------------------+
|                ANDROID APP (Kotlin + Compose)                 |
|  Presentation (Screens, ViewModels, Material 3 Theme)         |
|        |                                                      |
|  Domain (Models, Repository Interfaces, UseCases)             |
|        |                                                      |
|  Data (Repositories, Room Cache + Offline Queue, DataStore)   |
|        |  HTTPS POST/GET (JSON + Google ID Token in body)     |
+--------|------------------------------------------------------+
         v
+---------------------------------------------------------------+
|           GOOGLE APPS SCRIPT WEB APP (Backend API)            |
|  Code.gs -> Auth.gs (TokenInfo + Email Check) -> Router.gs    |
|          -> Validation.gs -> Services -> LockService          |
+--------|------------------------------------+-----------------+
         v                                    v
+-----------------------------+    +----------------------------+
|   GOOGLE SHEETS DATABASE    |    |       GOOGLE DRIVE         |
|  (Single Source of Truth)   |    |  (Backup & Bukti Lampiran) |
+-----------------------------+    +----------------------------+
```

### Catatan Penting HTTP Request ke Google Apps Script
Google Apps Script Web App (`https://script.google.com/macros/s/{DEPLOYMENT_ID}/exec`) selalu merespons `POST` dengan **HTTP 302 Redirect** menuju URL sementara `script.googleusercontent.com` untuk mengembalikan body JSON. Selain itu, event `doPost(e)` pada Apps Script **tidak menerima custom HTTP header** seperti `Authorization`. Oleh karena itu:
1. Semua endpoint terautentikasi dikirim via `POST` dengan `idToken` berada di dalam body JSON (`e.postData.contents`), bukan di URL query string dan bukan hanya mengandalkan header HTTP.
2. OkHttp dikonfigurasi `followRedirects(true)` sehingga setelah GAS mengeksekusi `doPost(e)`, client otomatis mengikuti redirect 302 untuk membaca output JSON.

---

## 3. Struktur Project

- `finora-android/` — Project Android Studio (Kotlin, Jetpack Compose, Material 3, Hilt, Room, DataStore, Retrofit/OkHttp, Credential Manager, Vico).
- `finora-apps-script/` — Backend modular Google Apps Script (14 file `.gs` + `appsscript.json`).
- `docs/` — Dokumentasi arsitektur, database, autentikasi, kontrak API, dan panduan setup.

---

## 4. Rancangan Database Google Sheets

Satu Google Spreadsheet berisi **8 sheet**:

1. **Accounts**: `account_id`, `account_name`, `account_type`, `initial_balance`, `is_active`, `created_at`, `updated_at`
2. **Transactions**: `transaction_id`, `transaction_date`, `transaction_type`, `category_id`, `account_id`, `amount`, `description`, `reference_id`, `status`, `created_at`, `updated_at`
3. **Categories**: `category_id`, `category_name`, `category_type`, `color`, `icon`, `is_active`, `created_at`
4. **Budgets**: `budget_id`, `category_id`, `budget_amount`, `period_month`, `period_year`, `created_at`, `updated_at`
5. **SavingsGoals**: `goal_id`, `goal_name`, `target_amount`, `current_amount`, `target_date`, `description`, `status`, `created_at`, `updated_at`
6. **Settings**: `setting_key`, `setting_value`
7. **AuditLogs**: `log_id`, `action`, `entity`, `entity_id`, `description`, `timestamp`
8. **OperationQueue**: `operation_id`, `operation_type`, `payload`, `status`, `created_at`, `processed_at`, `error_message`

---

## 5. Rancangan Autentikasi Google

1. Di Android, pengguna masuk menggunakan **Credential Manager + GoogleIdOption** (`setServerClientId(WEB_CLIENT_ID)`).
2. Android memperoleh **Google ID Token (JWT)** dari Google Identity Services.
3. Setiap request `POST` ke Apps Script menyertakan `idToken` di body JSON.
4. `Auth.gs` memanggil endpoint resmi Google `https://oauth2.googleapis.com/tokeninfo?id_token=...` lalu memvalidasi:
   - `email_verified` harus `true`.
   - `email` harus sama persis dengan `ALLOWED_EMAIL` di Script Properties.
   - `aud` harus terdaftar dalam `GOOGLE_CLIENT_ID` yang diizinkan.
   - `iss` harus `accounts.google.com` atau `https://accounts.google.com`.
   - `exp` belum kedaluwarsa (`exp * 1000 > Date.now()`).
5. Jika gagal atau kedaluwarsa, backend mengembalikan `success: false` dengan `errorCode: "UNAUTHORIZED"` atau `"TOKEN_EXPIRED"`, dan aplikasi Android membersihkan sesi lalu meminta sign-in ulang.

---

## 6. Kontrak API (Google Apps Script Web App)

### Format Request (`POST /exec`)
```json
{
  "action": "getDashboard",
  "idToken": "<GOOGLE_ID_TOKEN>",
  "idempotencyKey": "uuid-optional-for-writes",
  "payload": {
    "period": "THIS_MONTH"
  }
}
```

### Format Response Sukses
```json
{
  "success": true,
  "message": "Data dashboard berhasil dimuat",
  "data": { }
}
```

### Format Response Error
```json
{
  "success": false,
  "message": "Terjadi kesalahan",
  "error": "Penjelasan error detail",
  "errorCode": "UNAUTHORIZED"
}
```

### Daftar Endpoint Action
| Method | Action | Auth | Fungsi |
|---|---|---|---|
| `GET` | `health` | Tidak | Cek koneksi Web App tanpa membuka data |
| `POST` | `verifyAuth` | Ya | Validasi Google ID Token & status Spreadsheet |
| `POST` | `initDatabase` | Ya | Inisialisasi 8 sheet & kategori default secara aman |
| `POST` | `getDashboard` | Ya | Ringkasan saldo, arus kas, chart, akun, kategori, anggaran, tabungan |
| `POST` | `getAccounts` | Ya | Daftar akun + saldo aktual hasil kalkulasi mutasi |
| `POST` | `createAccount` | Ya | Tambah akun baru |
| `POST` | `updateAccount` | Ya | Ubah nama, tipe, atau status aktif akun |
| `POST` | `getCategories` | Ya | Daftar kategori income/expense |
| `POST` | `createCategory` | Ya | Tambah kategori baru |
| `POST` | `getTransactions` | Ya | Daftar transaksi berpaginasi & filter |
| `POST` | `createTransaction` | Ya | Buat transaksi income/expense (dengan idempotency) |
| `POST` | `updateTransaction` | Ya | Edit transaksi + hitung ulang dampak saldo |
| `POST` | `deleteTransaction` | Ya | Hapus/void transaksi |
| `POST` | `transferFunds` | Ya | Transfer antar-akun (`pending` -> `posted`, `reference_id`, `LockService`) |
| `POST` | `getBudgets` | Ya | Anggaran bulanan & realisasi persentase |
| `POST` | `createBudget` | Ya | Simpan/ubah anggaran kategori |
| `POST` | `getSavingsGoals` | Ya | Daftar target tabungan |
| `POST` | `createSavingsGoal` | Ya | Buat target tabungan baru |
| `POST` | `contributeSavingsGoal` | Ya | Tambah/kurangi dana target tabungan |
| `POST` | `getFinancialReports` | Ya | Laporan & insights keuangan |
| `POST` | `syncOfflineTransactions` | Ya | Sinkronisasi batch antrean offline dari Room |

---

## 7. Panduan Deployment & Uji Koneksi (Phase 2)

1. Buat Google Spreadsheet baru di akun pemilik dan salin **Spreadsheet ID** dari URL.
2. Buka `script.google.com` -> buat project Apps Script baru -> salin seluruh file di `finora-apps-script/`.
3. Di **Project Settings -> Script Properties**, tambahkan:
   - `ALLOWED_EMAIL` = email Google pribadi pemilik
   - `GOOGLE_CLIENT_ID` = Web OAuth 2.0 Client ID dari Google Cloud Console
   - `SPREADSHEET_ID` = ID Google Spreadsheet
4. Jalankan fungsi `setupInitialSpreadsheet()` satu kali di editor Apps Script untuk menginisialisasi 8 sheet dan kategori default.
5. **Deploy -> New deployment -> Web app**:
   - Execute as: **Me**
   - Who has access: **Anyone** *(keamanan ditegakkan melalui validasi Google ID Token + whitelist `ALLOWED_EMAIL` pada setiap request `doPost`)*
6. Salin Web App URL (`https://script.google.com/macros/s/.../exec`), masukkan di layar **Profile -> Pengaturan Koneksi Backend** pada aplikasi Android, lalu tekan **Uji Koneksi**.
