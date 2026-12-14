# Panduan Lengkap: Upload ke GitHub sampai Install APK di HP (Tanpa Android Studio)

Panduan ini memandu Anda dari nol hingga APK **FINORA** terpasang di HP Android dan terhubung ke Google Sheets pribadi Anda.

---

## Bagian 1 — Unduh Project dari AI Studio
1. Di kanan atas AI Studio, klik **Export** → **Download ZIP**.
2. Ekstrak file ZIP tersebut di komputer Anda menjadi satu folder.
3. Pastikan di dalam folder hasil ekstrak terdapat folder:
   - `.github/workflows/build-android.yml`
   - `finora-android/`
   - `finora-apps-script/`

---

## Bagian 2 — Buat Repository GitHub & Upload File
*(Gunakan repository **Private** agar proyek pribadi Anda tidak terbuka ke publik.)*

1. Buka [github.com](https://github.com) dan login.
2. Klik tombol **+** di kanan atas → **New repository**:
   - Repository name: `finora-personal-finance`
   - Visibility: pilih **Private**
   - Jangan centang *Add a README file* → klik **Create repository**.
3. **Upload file** (pilih salah satu cara):
   - **Cara A (Melalui Browser, tanpa Git CLI)**:
     - Di halaman repository kosong, klik link **uploading an existing file**.
     - Drag-and-drop seluruh isi folder hasil ekstrak *(termasuk folder `.github`, `finora-android`, `finora-apps-script`, `docs`)* ke browser.
     - *(Catatan: upload via browser GitHub kadang melewatkan folder tersembunyi `.github` jika drag-and-drop dari Windows Explorer. Pastikan setelah upload, folder `.github/workflows/build-android.yml` benar-benar terlihat di GitHub. Jika tidak, klik **Add file → Create new file**, ketik `.github/workflows/build-android.yml`, lalu salin isinya.)*
     - Klik **Commit changes**.
   - **Cara B (Via Git CLI / Command Prompt di folder hasil ekstrak)**:
     ```bash
     git init
     git branch -M main
     git add .
     git commit -m "Initial FINORA Android & Apps Script"
     git remote add origin https://github.com/USERNAME_ANDA/finora-personal-finance.git
     git push -u origin main
     ```

---

## Bagian 3 — Isi GitHub Secrets (Untuk Google Sign-In)
1. Pastikan Anda sudah membuat **Web application OAuth Client ID** di [Google Cloud Console](https://console.cloud.google.com/) (lihat `finora-apps-script/DEPLOYMENT_GUIDE.md` Langkah 6).
2. Di repository GitHub Anda, buka **Settings → Secrets and variables → Actions → New repository secret**:
   - **Secret 1 (Wajib)**:
     - Name: `FINORA_WEB_CLIENT_ID`
     - Secret: `<WEB_CLIENT_ID_ANDA>.apps.googleusercontent.com`
   - **Secret 2 (Opsional, agar tidak perlu ketik ulang URL di HP)**:
     - Name: `FINORA_GAS_WEB_APP_URL`
     - Secret: `https://script.google.com/macros/s/<DEPLOYMENT_ID>/exec`

---

## Bagian 4 — Build APK Otomatis di GitHub Actions & Ambil SHA-1
1. Buka tab **Actions** di repository GitHub Anda.
2. Jika diminta mengaktifkan workflows, klik **I understand my workflows, go ahead and enable them**.
3. Klik workflow **Build FINORA Android APK** di sebelah kiri → klik **Run workflow** (atau otomatis berjalan saat `push`).
4. Tunggu sekitar 2–4 menit sampai status berubah menjadi **centang hijau (Success)**.
5. Klik run yang baru selesai tersebut:
   - Scroll ke bagian **Summary**: catat nilai **SHA-1 Fingerprint** yang tampil di sana.
   - Scroll ke bagian **Artifacts**: klik **`finora-debug-apk`** untuk mengunduh file ZIP berisi `app-debug.apk`. *(Anda juga bisa login ke github.com langsung dari browser HP Android untuk mengunduh artifact ini langsung ke HP!)*

---

## Bagian 5 — Daftarkan SHA-1 ke Google Cloud Console
1. Buka [Google Cloud Console](https://console.cloud.google.com/) → **APIs & Services → Credentials**.
2. Klik **+ Create Credentials → OAuth client ID** (atau edit Android Client ID yang sudah ada):
   - Application type: **Android**
   - Package name: `com.finora.app`
   - SHA-1 certificate fingerprint: **tempel nilai SHA-1** yang muncul di Summary GitHub Actions tadi → **Save / Create**.
3. Pastikan di **OAuth consent screen → Test users** sudah ada email Google Anda (`dralesmana788@gmail.com`).

---

## Bagian 6 — Install APK di HP & Uji Koneksi
1. Di HP Android Anda, ekstrak file ZIP hasil unduhan **`finora-debug-apk`**, lalu tap **`app-debug.apk`** untuk menginstal *(izinkan "Install from unknown sources" untuk browser/file manager jika diminta)*.
2. Buka aplikasi **FINORA** → masuk ke tab **Profile** (menu paling kanan di bawah):
   - Tekan **Masuk dengan Google** → pilih akun `dralesmana788@gmail.com`.
   - Jika belum terisi otomatis, tempel **Web App URL** Apps Script Anda (`.../exec`) → tekan **Simpan URL**.
   - Tekan **Uji Koneksi**.
3. Jika hasil menunjukkan **`Reachable: true | Auth: true | Sheets: true (8 sheet)`**, aplikasi FINORA sudah terhubung penuh dengan Google Sheets pribadi Anda.
