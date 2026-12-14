/**
 * Validation.gs
 * Validasi input bisnis keuangan di sisi backend.
 */

function requireNonEmptyString(val, fieldName) {
  if (typeof val !== 'string' || val.trim().length === 0) {
    throw new Error(fieldName + ' wajib diisi');
  }
  return val.trim();
}

function requirePositiveInteger(val, fieldName) {
  var num = toIntegerRupiah(val);
  if (num <= 0) {
    throw new Error(fieldName + ' harus lebih besar dari nol');
  }
  return num;
}

function requireNonNegativeInteger(val, fieldName) {
  var num = toIntegerRupiah(val);
  if (num < 0) {
    throw new Error(fieldName + ' tidak boleh bernilai negatif');
  }
  return num;
}

function requireValidDateYmd(val, fieldName) {
  var str = requireNonEmptyString(val, fieldName);
  if (!parseDateYmd(str)) {
    throw new Error(fieldName + ' harus berformat YYYY-MM-DD yang valid');
  }
  return str;
}

function requireEnum(val, allowedValues, fieldName) {
  var str = requireNonEmptyString(val, fieldName);
  if (allowedValues.indexOf(str) === -1) {
    throw new Error(fieldName + ' tidak valid. Nilai yang diizinkan: ' + allowedValues.join(', '));
  }
  return str;
}
