# Panduan Lengkap Setup, Deployment & Koneksi Android FINORA

Proyek backend (`finora-apps-script/`) terpisah sepenuhnya dari aplikasi Android (`finora-android/`). **Spreadsheet ID, email pemilik, dan secret tidak ditanamkan di dalam APK Android.**

---

## Ringkasan Alur Urutan Kerja
1. Buat Google Sheet (`FINORA Database`) -> salin `SPREADSHEET_ID`.
2. Unggah 14 file `.gs` + `appsscript.json` ke Google Apps Script.
3. Isi `SPREADSHEET_ID` di Script Properties -> jalankan `setupInitialSpreadsheet()`.
4. Deploy sebagai **Web app** -> dapatkan **Web app URL** (`.../exec`).
5. **Uji Web App langsung di browser** (`?action=health`).
6. Buat **OAuth Client ID** di Google Cloud Console (1 **Web Client ID** + 1 **Android Client ID**).
7. Masukkan `ALLOWED_EMAIL` & `GOOGLE_CLIENT_ID` (Web Client ID) ke **Script Properties** di Apps Script.
8. Buka `finora-android/` di **Android Studio**, isi `local.properties`, jalankan aplikasi di HP/Emulator, **Masuk dengan Google**, masukkan **Web app URL** di menu **Profile**, lalu klik **Uji Koneksi**.

---

## Langkah 1–4: Setup Spreadsheet, Apps Script & Deploy Web App
1. **Google Sheets**: Buat spreadsheet **FINORA Database** dengan akses **Restricted**, lalu salin `SPREADSHEET_ID` dari URL:
   `https://docs.google.com/spreadsheets/d/<SPREADSHEET_ID>/edit`
2. **Apps Script**: Di [script.google.com](https://script.google.com), buat project baru, aktifkan `appsscript.json` di **Project Settings**, lalu salin 14 file `.gs` dan `appsscript.json` dari `finora-apps-script/`.
3. **Inisialisasi 8 Sheet**: Di **Project Settings → Script Properties**, isi `SPREADSHEET_ID`, lalu buka `Code.gs`, pilih `setupInitialSpreadsheet` → **Run**. Pastikan 8 tab muncul di spreadsheet.
4. **Deploy Web App**:
   - Klik **Deploy → New deployment → pilih Web app**.
   - **Execute as**: `Me`
   - **Who has access**: `Anyone`
   - Klik **Deploy** dan simpan **Web app URL** (`https://script.google.com/macros/s/.../exec`).

---

## Langkah 5: Uji Backend Langsung di Browser (Tanpa Android)
1. Buka tab baru di browser Anda dan tempel URL berikut:
   `https://script.google.com/macros/s/<DEPLOYMENT_ID>/exec?action=health`
2. Jika berhasil, browser akan menampilkan JSON:
   ```json
   {
     "success": true,
     "message": "FINORA Apps Script Backend Online",
     "data": { "app": "FINORA", "apiVersion": "1.0.0", "timestamp": "..." }
   }
   ```
   *Jika yang muncul halaman login Google atau error izin, pastikan saat Deploy pilihan **Who has access** adalah **Anyone**.*

---

## Langkah 6: Membuat Google OAuth Client ID (Untuk Google Sign-In)
Agar aplikasi Android bisa login dengan Google dan mengirim Google ID Token yang valid ke Apps Script:

1. Buka [Google Cloud Console](https://console.cloud.google.com/) → pilih atau buat 1 project (misal `FINORA-Personal`).
2. Masuk ke **APIs & Services → OAuth consent screen** (atau **Google Auth Platform → Branding / Audience**):
   - Pilih **External** → isi App Name `FINORA` dan email Anda (`dralesmana788@gmail.com`).
   - Pada bagian **Test users**, tambahkan email Google Anda (`dralesmana788@gmail.com`) jika status aplikasi masih *Testing*.
3. Masuk ke **Credentials → Create Credentials → OAuth client ID** dan buat **2 Client ID**:
   - **Client ID #1 — Web application** *(wajib untuk memvalidasi ID Token)*:
     - Application type: **Web application**
     - Name: `FINORA Backend Verifier`
     - Tidak perlu mengisi redirect URI.
     - Klik **Create** → **Salin Client ID-nya** (`xxxx.apps.googleusercontent.com`).
   - **Client ID #2 — Android** *(wajib agar Google Sign-In di HP/Emulator diizinkan)*:
     - Application type: **Android**
     - Package name: `com.finora.app`
     - SHA-1 certificate fingerprint: jalankan perintah berikut di terminal folder `finora-android/` untuk mendapatkan SHA-1 debug Anda:
       ```bash
       ./gradlew signingReport
       ```
       *(Pada Windows: `gradlew.bat signingReport`, lalu salin nilai `SHA1` di bawah `Variant: debug`)*.

---

## Langkah 7: Lengkapi Script Properties di Google Apps Script
1. Kembali ke [script.google.com](https://script.google.com) → **Project Settings → Script Properties → Edit script properties**.
2. Pastikan ketiga properti berikut sudah terisi:

| Property | Nilai yang Diisi |
|---|---|
| `SPREADSHEET_ID` | ID Google Sheet `FINORA Database` |
| `ALLOWED_EMAIL` | `dralesmana788@gmail.com` *(email Google pribadi Anda)* |
| `GOOGLE_CLIENT_ID` | **Web application Client ID** (`xxxx.apps.googleusercontent.com`) dari Langkah 6 *(bukan Android Client ID)* |

3. Klik **Save script properties**. *(Tidak perlu deploy ulang hanya untuk mengubah Script Properties, cukup simpan saja; deploy ulang hanya diperlukan jika mengubah kode `.gs`.)*

---

## Langkah 8: Hubungkan & Jalankan Aplikasi Android
1. Unduh/export project ini dan buka folder **`finora-android/`** di **Android Studio** (gunakan JDK 17).
2. Buka (atau buat) file `finora-android/local.properties`, lalu isi:
   ```properties
   sdk.dir=C:\\Users\\NAMA_USER\\AppData\\Local\\Android\\Sdk
   FINORA_WEB_CLIENT_ID=WEB_CLIENT_ID_ANDA.apps.googleusercontent.com
   ```
   *(Ganti `sdk.dir` sesuai lokasi Android SDK di komputer Anda; di macOS/Linux biasanya `/Users/.../Library/Android/sdk` atau `~/Android/Sdk`. Nilai `FINORA_WEB_CLIENT_ID` adalah **Web application Client ID** yang sama dengan `GOOGLE_CLIENT_ID` di Script Properties.)*
3. Jalankan **Sync Now** (Gradle Sync), lalu jalankan unit test & build:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
4. Klik **Run ▶** di Android Studio untuk memasang aplikasi ke HP Android atau Emulator (pastikan Emulator menggunakan image **Google Play** agar Google Sign-In tersedia).
5. Di aplikasi FINORA Android, buka tab **Profile**:
   - Tekan **Masuk dengan Google** dan pilih akun `dralesmana788@gmail.com`.
   - Tempel **Web app URL** (`https://script.google.com/macros/s/.../exec`) ke kolom **Web App URL**.
   - Tekan **Simpan URL** → lalu tekan **Uji Koneksi**.
   - Jika muncul status hijau **`Koneksi Android <-> Apps Script <-> Google Sheets berhasil`** dengan `Reachable: true | Auth: true | Sheets: true (8 sheet)`, integrasi backend selesai dan siap dipakai.
