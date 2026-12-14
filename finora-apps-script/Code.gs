/**
 * Code.gs
 * Entry point Google Apps Script Web App (doGet & doPost) serta setup awal spreadsheet.
 */

function doGet(e) {
  try {
    var action = e && e.parameter && e.parameter.action ? String(e.parameter.action) : 'health';
    if (action === 'health') {
      return jsonSuccess('FINORA Apps Script Backend Online', {
        app: CONFIG.APP_NAME,
        apiVersion: CONFIG.API_VERSION,
        timestamp: nowIso()
      });
    }
    return jsonError(
      'Endpoint GET hanya mendukung action=health. Gunakan POST dengan Google ID Token untuk akses data.',
      'Method Not Allowed',
      'METHOD_NOT_ALLOWED'
    );
  } catch (err) {
    return jsonError('Gagal memproses request GET', err.message, 'INTERNAL_ERROR');
  }
}

function doPost(e) {
  try {
    var rawBody = e && e.postData && e.postData.contents ? e.postData.contents : '';
    var requestBody = safeJsonParse(rawBody);
    if (!requestBody || typeof requestBody !== 'object') {
      return jsonError('Body request harus berupa JSON yang valid', 'Invalid JSON body', 'BAD_REQUEST');
    }

    var action = requestBody.action ? String(requestBody.action).trim() : '';
    if (!action) {
      return jsonError('Parameter action wajib diisi', 'Missing action', 'BAD_REQUEST');
    }

    // Validasi Google ID Token dan whitelist akun pemilik tunggal
    var authUser = authenticateRequest(requestBody);

    var payload = requestBody.payload && typeof requestBody.payload === 'object'
      ? requestBody.payload
      : {};
    var idempotencyKey = requestBody.idempotencyKey ? String(requestBody.idempotencyKey).trim() : '';

    var result = dispatchAction(action, payload, authUser, idempotencyKey);
    return jsonSuccess(result.message, result.data);
  } catch (err) {
    var code = err.errorCode || 'REQUEST_ERROR';
    return jsonError(err.message || 'Terjadi kesalahan', err.message, code);
  }
}

/**
 * Jalankan fungsi ini satu kali dari Editor Apps Script setelah mengatur Script Properties
 * untuk menginisialisasi seluruh 8 sheet dan kategori default tanpa menghapus data yang ada.
 */
function setupInitialSpreadsheet() {
  var result = initializeDatabase();
  Logger.log(JSON.stringify(result));
  return result;
}

/**
 * Jalankan fungsi ini dari Editor Apps Script untuk mendiagnosis Script Properties
 * dan akses Spreadsheet apabila setupInitialSpreadsheet() gagal.
 */
function diagnoseSetup() {
  var cfg = getScriptConfig();
  var report = {
    hasAllowedEmail: Boolean(cfg.allowedEmail),
    hasGoogleClientId: cfg.allowedClientIds.length > 0,
    spreadsheetId: cfg.spreadsheetId || '(kosong)',
    spreadsheetReachable: false,
    existingSheets: [],
    error: null
  };
  try {
    var ss = getSpreadsheet();
    report.spreadsheetReachable = true;
    report.spreadsheetName = ss.getName();
    report.existingSheets = ss.getSheets().map(function(s) { return s.getName(); });
  } catch (e) {
    report.error = e.message;
  }
  Logger.log(JSON.stringify(report, null, 2));
  return report;
}
