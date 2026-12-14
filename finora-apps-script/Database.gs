/**
 * Database.gs
 * Pengelolaan koneksi Google Sheets, inisialisasi 8 sheet secara idempoten,
 * pembacaan/penulisan baris, idempotency OperationQueue, dan AuditLogs.
 */

function getSpreadsheet() {
  var cfg = getScriptConfig();
  if (cfg.spreadsheetId) {
    try {
      return SpreadsheetApp.openById(cfg.spreadsheetId);
    } catch (err) {
      throw new Error(
        'Gagal membuka Spreadsheet dengan ID "' + cfg.spreadsheetId + '". ' +
        'Pastikan SPREADSHEET_ID di Script Properties benar dan akun pemilik memiliki akses edit. Detail: ' + err.message
      );
    }
  }
  var active = SpreadsheetApp.getActiveSpreadsheet();
  if (!active) {
    throw new Error('SPREADSHEET_ID belum dikonfigurasi di Script Properties dan script tidak terikat pada Spreadsheet');
  }
  return active;
}

/**
 * Menginisialisasi seluruh sheet dan header jika belum tersedia.
 * Aman dijalankan ulang: tidak pernah menghapus data yang sudah ada.
 */
function initializeDatabase() {
  var ss = getSpreadsheet();
  var sheetNames = Object.keys(CONFIG.HEADERS);
  var createdSheets = [];

  for (var i = 0; i < sheetNames.length; i++) {
    var name = sheetNames[i];
    var expectedHeaders = CONFIG.HEADERS[name];
    var sheet = ss.getSheetByName(name);

    if (!sheet) {
      sheet = ss.insertSheet(name);
      sheet.getRange(1, 1, 1, expectedHeaders.length).setValues([expectedHeaders]);
      sheet.setFrozenRows(1);
      createdSheets.push(name);
    } else if (sheet.getLastRow() === 0) {
      sheet.getRange(1, 1, 1, expectedHeaders.length).setValues([expectedHeaders]);
      sheet.setFrozenRows(1);
    }
  }

  // Seed kategori default hanya jika sheet Categories masih kosong (hanya header)
  var catSheet = ss.getSheetByName(CONFIG.SHEETS.CATEGORIES);
  var seededCategories = 0;
  if (catSheet && catSheet.getLastRow() <= 1) {
    var now = nowIso();
    var rows = CONFIG.DEFAULT_CATEGORIES.map(function(cat) {
      return [
        generateId('cat'),
        cat.name,
        cat.type,
        cat.color,
        cat.icon,
        true,
        now
      ];
    });
    if (rows.length > 0) {
      catSheet.getRange(2, 1, rows.length, CONFIG.HEADERS.Categories.length).setValues(rows);
      seededCategories = rows.length;
    }
  }

  SpreadsheetApp.flush();
  appendAuditLog('INIT_DATABASE', 'Spreadsheet', ss.getId(), 'Inisialisasi struktur database FINORA');

  return {
    spreadsheetId: ss.getId(),
    spreadsheetName: ss.getName(),
    createdSheets: createdSheets,
    seededCategories: seededCategories,
    totalSheets: sheetNames.length
  };
}

function getSheetOrThrow(sheetName) {
  var ss = getSpreadsheet();
  var sheet = ss.getSheetByName(sheetName);
  if (!sheet) {
    throw new Error('Sheet "' + sheetName + '" belum tersedia. Jalankan initDatabase terlebih dahulu.');
  }
  return sheet;
}

function readAllRows(sheetName) {
  var sheet = getSheetOrThrow(sheetName);
  var lastRow = sheet.getLastRow();
  var headers = CONFIG.HEADERS[sheetName];
  if (lastRow <= 1) {
    return [];
  }

  var values = sheet.getRange(2, 1, lastRow - 1, headers.length).getValues();
  var records = [];

  for (var i = 0; i < values.length; i++) {
    var row = values[i];
    if (row[0] === '' || row[0] === null) continue;
    var obj = { _rowIndex: i + 2 };
    for (var j = 0; j < headers.length; j++) {
      obj[headers[j]] = row[j];
    }
    records.push(obj);
  }
  return records;
}

function appendRowObject(sheetName, obj) {
  var sheet = getSheetOrThrow(sheetName);
  var headers = CONFIG.HEADERS[sheetName];
  var row = headers.map(function(h) {
    return obj[h] !== undefined ? obj[h] : '';
  });
  sheet.appendRow(row);
  return obj;
}

function updateRowObjectById(sheetName, idField, idValue, updatedObj) {
  var sheet = getSheetOrThrow(sheetName);
  var headers = CONFIG.HEADERS[sheetName];
  var rows = readAllRows(sheetName);
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i][idField]) === String(idValue)) {
      var rowIndex = rows[i]._rowIndex;
      var newRow = headers.map(function(h) {
        return updatedObj[h] !== undefined ? updatedObj[h] : rows[i][h];
      });
      sheet.getRange(rowIndex, 1, 1, headers.length).setValues([newRow]);
      return true;
    }
  }
  return false;
}

function deleteRowById(sheetName, idField, idValue) {
  var sheet = getSheetOrThrow(sheetName);
  var rows = readAllRows(sheetName);
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i][idField]) === String(idValue)) {
      sheet.deleteRow(rows[i]._rowIndex);
      return true;
    }
  }
  return false;
}

function appendAuditLog(action, entity, entityId, description) {
  try {
    var sheet = getSpreadsheet().getSheetByName(CONFIG.SHEETS.AUDIT_LOGS);
    if (!sheet) return;
    sheet.appendRow([
      generateId('log'),
      action,
      entity,
      entityId || '',
      description || '',
      nowIso()
    ]);
  } catch (e) {
    // Audit log tidak boleh menggagalkan pembacaan non-kritis
  }
}

function findOperationByKey(idempotencyKey) {
  if (!idempotencyKey) return null;
  var rows = readAllRows(CONFIG.SHEETS.OPERATION_QUEUE);
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i].operation_id) === String(idempotencyKey)) {
      return rows[i];
    }
  }
  return null;
}

function recordOperation(idempotencyKey, operationType, payloadObj, status, errorMessage) {
  if (!idempotencyKey) return;
  var now = nowIso();
  var existing = findOperationByKey(idempotencyKey);
  var record = {
    operation_id: idempotencyKey,
    operation_type: operationType,
    payload: JSON.stringify(payloadObj || {}),
    status: status,
    created_at: existing ? existing.created_at : now,
    processed_at: status === 'posted' || status === 'failed' ? now : '',
    error_message: errorMessage || ''
  };
  if (existing) {
    updateRowObjectById(CONFIG.SHEETS.OPERATION_QUEUE, 'operation_id', idempotencyKey, record);
  } else {
    appendRowObject(CONFIG.SHEETS.OPERATION_QUEUE, record);
  }
}
