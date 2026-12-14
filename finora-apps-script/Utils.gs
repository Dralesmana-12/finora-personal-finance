/**
 * Utils.gs
 * Utilitas umum: response JSON konsisten, ID unik, parsing angka integer Rupiah, dan waktu ISO-8601.
 */

function generateId(prefix) {
  var uuid = Utilities.getUuid();
  return prefix ? (prefix + '_' + uuid) : uuid;
}

function nowIso() {
  return new Date().toISOString();
}

function toBoolean(val) {
  if (typeof val === 'boolean') return val;
  if (typeof val === 'string') return val.toLowerCase() === 'true';
  return Boolean(val);
}

/**
 * Memastikan nominal selalu integer Rupiah (tidak menggunakan floating point untuk kalkulasi uang).
 */
function toIntegerRupiah(val) {
  if (typeof val === 'number') {
    if (!isFinite(val) || Math.floor(val) !== val) {
      throw new Error('Nominal harus berupa bilangan bulat Rupiah');
    }
    return Math.trunc(val);
  }
  if (typeof val === 'string' && /^-?\d+$/.test(val.trim())) {
    return parseInt(val.trim(), 10);
  }
  throw new Error('Format nominal tidak valid');
}

function safeJsonParse(raw) {
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch (err) {
    return null;
  }
}

function jsonSuccess(message, data) {
  var payload = {
    success: true,
    message: message || 'Berhasil',
    data: data !== undefined ? data : {}
  };
  return ContentService
    .createTextOutput(JSON.stringify(payload))
    .setMimeType(ContentService.MimeType.JSON);
}

function jsonError(message, errorDetail, errorCode) {
  var payload = {
    success: false,
    message: message || 'Terjadi kesalahan',
    error: errorDetail || message || 'Unknown error',
    errorCode: errorCode || 'INTERNAL_ERROR'
  };
  return ContentService
    .createTextOutput(JSON.stringify(payload))
    .setMimeType(ContentService.MimeType.JSON);
}

function parseDateYmd(dateStr) {
  if (!dateStr || typeof dateStr !== 'string') return null;
  var trimmed = dateStr.trim();
  var match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(trimmed);
  if (!match) return null;
  var year = parseInt(match[1], 10);
  var month = parseInt(match[2], 10);
  var day = parseInt(match[3], 10);
  var d = new Date(Date.UTC(year, month - 1, day));
  if (
    d.getUTCFullYear() !== year ||
    d.getUTCMonth() !== month - 1 ||
    d.getUTCDate() !== day
  ) {
    return null;
  }
  return d;
}

function formatDateYmd(date) {
  return Utilities.formatDate(date, 'Asia/Jakarta', 'yyyy-MM-dd');
}
