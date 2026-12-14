# FINORA Android (Phase 1 & 2 Foundation)

## Cara Build & Menjalankan di Android Studio

1. Buka folder `finora-android` di **Android Studio** (Ladybug / Meerkat atau lebih baru dengan JDK 17).
2. Buat atau perbarui file `finora-android/local.properties` dengan konfigurasi berikut (file ini tidak di-commit ke Git):
   ```properties
   sdk.dir=/path/to/Android/Sdk
   FINORA_WEB_CLIENT_ID=YOUR_GOOGLE_OAUTH_WEB_CLIENT_ID.apps.googleusercontent.com
   FINORA_GAS_WEB_APP_URL=https://script.google.com/macros/s/YOUR_DEPLOYMENT_ID/exec
   ```
3. Jalankan Gradle Sync, lalu jalankan unit test dan build debug APK:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
4. APK debug akan dihasilkan di `app/build/outputs/apk/debug/app-debug.apk`.
