/**
 * Auth.gs
 * Validasi Google ID Token menggunakan endpoint tokeninfo Google serta pembatasan satu akun pemilik.
 */

function authenticateRequest(requestBody) {
  var cfg = getScriptConfig();

  if (!cfg.allowedEmail) {
    throwAuthError('Konfigurasi ALLOWED_EMAIL belum diatur pada Script Properties', 'SERVER_MISCONFIGURED');
  }
  if (!cfg.allowedClientIds || cfg.allowedClientIds.length === 0) {
    throwAuthError('Konfigurasi GOOGLE_CLIENT_ID belum diatur pada Script Properties', 'SERVER_MISCONFIGURED');
  }

  var idToken = requestBody && typeof requestBody.idToken === 'string'
    ? requestBody.idToken.trim()
    : '';

  if (!idToken) {
    throwAuthError('Google ID Token tidak ditemukan pada request', 'UNAUTHORIZED');
  }

  var url = CONFIG.TOKENINFO_URL + '?id_token=' + encodeURIComponent(idToken);
  var response = UrlFetchApp.fetch(url, {
    method: 'get',
    muteHttpExceptions: true
  });

  var statusCode = response.getResponseCode();
  var tokenInfo = safeJsonParse(response.getContentText());

  if (statusCode !== 200 || !tokenInfo) {
    throwAuthError('Google ID Token tidak valid atau telah kedaluwarsa', 'TOKEN_EXPIRED');
  }

  // 1. Periksa issuer
  var validIssuers = ['accounts.google.com', 'https://accounts.google.com'];
  if (validIssuers.indexOf(tokenInfo.iss) === -1) {
    throwAuthError('Issuer token tidak valid', 'UNAUTHORIZED');
  }

  // 2. Periksa audience (Web/Android OAuth Client ID)
  if (cfg.allowedClientIds.indexOf(tokenInfo.aud) === -1) {
    throwAuthError('Audience token tidak cocok dengan aplikasi FINORA', 'UNAUTHORIZED');
  }

  // 3. Periksa expiration
  var expMs = Number(tokenInfo.exp || 0) * 1000;
  if (!expMs || expMs <= Date.now()) {
    throwAuthError('Sesi Google Sign-In telah kedaluwarsa, silakan masuk kembali', 'TOKEN_EXPIRED');
  }

  // 4. Periksa email terverifikasi
  var isVerified = tokenInfo.email_verified === true || tokenInfo.email_verified === 'true';
  if (!isVerified || !tokenInfo.email) {
    throwAuthError('Email akun Google belum terverifikasi', 'UNAUTHORIZED');
  }

  // 5. Batasi hanya satu akun pemilik
  if (tokenInfo.email.toLowerCase() !== cfg.allowedEmail.toLowerCase()) {
    throwAuthError('Akses ditolak: akun Google tidak diizinkan mengakses FINORA pribadi ini', 'FORBIDDEN');
  }

  return {
    email: tokenInfo.email,
    name: tokenInfo.name || tokenInfo.email,
    picture: tokenInfo.picture || '',
    sub: tokenInfo.sub || '',
    expiresAtEpochSec: Number(tokenInfo.exp)
  };
}

function throwAuthError(message, errorCode) {
  var err = new Error(message);
  err.errorCode = errorCode || 'UNAUTHORIZED';
  throw err;
}

function handleVerifyAuth(authUser) {
  var ss = getSpreadsheet();
  return {
    authenticated: true,
    user: {
      email: authUser.email,
      name: authUser.name,
      picture: authUser.picture,
      expiresAtEpochSec: authUser.expiresAtEpochSec
    },
    spreadsheet: {
      id: ss.getId(),
      name: ss.getName(),
      sheetsCount: ss.getSheets().length
    },
    apiVersion: CONFIG.API_VERSION,
    serverTime: nowIso()
  };
}
