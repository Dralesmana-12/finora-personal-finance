/**
 * TransactionService.gs
 * CRUD transaksi, filter, pagination, idempotency, dan sinkronisasi antrean offline.
 */

function handleGetTransactions(payload) {
  var p = payload || {};
  var page = Math.max(1, parseInt(p.page || 1, 10));
  var pageSize = Math.min(100, Math.max(1, parseInt(p.pageSize || 25, 10)));
  var startDate = p.startDate ? String(p.startDate).trim() : null;
  var endDate = p.endDate ? String(p.endDate).trim() : null;
  var categoryId = p.categoryId ? String(p.categoryId).trim() : null;
  var accountId = p.accountId ? String(p.accountId).trim() : null;
  var type = p.transactionType ? String(p.transactionType).trim() : null;
  var query = p.query ? String(p.query).trim().toLowerCase() : null;

  var rows = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  var filtered = rows.filter(function(tx) {
    if (String(tx.status).toLowerCase() === 'void') return false;
    var txDate = String(tx.transaction_date).substring(0, 10);
    if (startDate && txDate < startDate) return false;
    if (endDate && txDate > endDate) return false;
    if (categoryId && String(tx.category_id) !== categoryId) return false;
    if (accountId && String(tx.account_id) !== accountId) return false;
    if (type && String(tx.transaction_type) !== type) return false;
    if (query && String(tx.description || '').toLowerCase().indexOf(query) === -1) return false;
    return true;
  });

  filtered.sort(function(a, b) {
    if (String(b.transaction_date) !== String(a.transaction_date)) {
      return String(b.transaction_date) > String(a.transaction_date) ? 1 : -1;
    }
    return String(b.created_at) > String(a.created_at) ? 1 : -1;
  });

  var total = filtered.length;
  var offset = (page - 1) * pageSize;
  var items = filtered.slice(offset, offset + pageSize).map(formatTransactionDto);

  return {
    transactions: items,
    pagination: {
      page: page,
      pageSize: pageSize,
      totalItems: total,
      totalPages: Math.ceil(total / pageSize)
    }
  };
}

function handleGetTransactionDetail(payload) {
  var txId = requireNonEmptyString(payload.transaction_id, 'ID transaksi');
  var rows = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i].transaction_id) === txId) {
      return { transaction: formatTransactionDto(rows[i]) };
    }
  }
  throw new Error('Transaksi tidak ditemukan');
}

function handleCreateTransaction(payload, idempotencyKey) {
  if (idempotencyKey) {
    var prevOp = findOperationByKey(idempotencyKey);
    if (prevOp && prevOp.status === 'posted') {
      var prevPayload = safeJsonParse(prevOp.payload);
      return {
        transaction: prevPayload && prevPayload.result ? prevPayload.result : null,
        deduplicated: true
      };
    }
  }

  var txDate = requireValidDateYmd(payload.transaction_date, 'Tanggal transaksi');
  var txType = requireEnum(payload.transaction_type, ['income', 'expense'], 'Jenis transaksi');
  var categoryId = requireNonEmptyString(payload.category_id, 'Kategori');
  var accountId = requireNonEmptyString(payload.account_id, 'Akun');
  var amount = requirePositiveInteger(payload.amount, 'Nominal');
  var description = payload.description ? String(payload.description).trim() : '';

  assertAccountExistsAndActive(accountId);
  assertCategoryExists(categoryId, txType);

  var now = nowIso();
  var tx = {
    transaction_id: payload.transaction_id || generateId('tx'),
    transaction_date: txDate,
    transaction_type: txType,
    category_id: categoryId,
    account_id: accountId,
    amount: amount,
    description: description,
    reference_id: payload.reference_id || '',
    status: 'posted',
    created_at: now,
    updated_at: now
  };

  appendRowObject(CONFIG.SHEETS.TRANSACTIONS, tx);
  if (idempotencyKey) {
    recordOperation(idempotencyKey, 'createTransaction', { result: tx }, 'posted', '');
  }
  appendAuditLog('CREATE', 'Transaction', tx.transaction_id, txType + ' Rp' + amount);

  return { transaction: formatTransactionDto(tx), deduplicated: false };
}

function handleUpdateTransaction(payload) {
  var txId = requireNonEmptyString(payload.transaction_id, 'ID transaksi');
  var rows = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  var existing = null;
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i].transaction_id) === txId) {
      existing = rows[i];
      break;
    }
  }
  if (!existing) {
    throw new Error('Transaksi tidak ditemukan');
  }
  if (existing.transaction_type === 'transfer_in' || existing.transaction_type === 'transfer_out') {
    throw new Error('Transaksi transfer tidak dapat diedit secara parsial');
  }

  var txDate = payload.transaction_date !== undefined
    ? requireValidDateYmd(payload.transaction_date, 'Tanggal transaksi')
    : String(existing.transaction_date).substring(0, 10);
  var txType = payload.transaction_type !== undefined
    ? requireEnum(payload.transaction_type, ['income', 'expense'], 'Jenis transaksi')
    : existing.transaction_type;
  var categoryId = payload.category_id !== undefined
    ? requireNonEmptyString(payload.category_id, 'Kategori')
    : existing.category_id;
  var accountId = payload.account_id !== undefined
    ? requireNonEmptyString(payload.account_id, 'Akun')
    : existing.account_id;
  var amount = payload.amount !== undefined
    ? requirePositiveInteger(payload.amount, 'Nominal')
    : toIntegerRupiah(existing.amount);
  var description = payload.description !== undefined
    ? String(payload.description).trim()
    : String(existing.description || '');

  assertAccountExistsAndActive(accountId);
  assertCategoryExists(categoryId, txType);

  var updated = {
    transaction_id: txId,
    transaction_date: txDate,
    transaction_type: txType,
    category_id: categoryId,
    account_id: accountId,
    amount: amount,
    description: description,
    reference_id: existing.reference_id || '',
    status: existing.status,
    created_at: existing.created_at,
    updated_at: nowIso()
  };

  updateRowObjectById(CONFIG.SHEETS.TRANSACTIONS, 'transaction_id', txId, updated);
  appendAuditLog('UPDATE', 'Transaction', txId, 'Edit transaksi Rp' + amount);
  return { transaction: formatTransactionDto(updated) };
}

function handleDeleteTransaction(payload) {
  var txId = requireNonEmptyString(payload.transaction_id, 'ID transaksi');
  var deleted = deleteRowById(CONFIG.SHEETS.TRANSACTIONS, 'transaction_id', txId);
  if (!deleted) {
    throw new Error('Transaksi tidak ditemukan');
  }
  appendAuditLog('DELETE', 'Transaction', txId, 'Menghapus transaksi');
  return { deletedTransactionId: txId };
}

function handleSyncOfflineTransactions(payload) {
  var items = Array.isArray(payload.operations) ? payload.operations : [];
  var results = [];
  for (var i = 0; i < items.length; i++) {
    var op = items[i];
    try {
      var res = handleCreateTransaction(op.payload || {}, op.idempotencyKey);
      results.push({
        idempotencyKey: op.idempotencyKey,
        success: true,
        deduplicated: res.deduplicated,
        transaction: res.transaction
      });
    } catch (err) {
      results.push({
        idempotencyKey: op.idempotencyKey,
        success: false,
        error: err.message
      });
    }
  }
  return { results: results };
}

function assertAccountExistsAndActive(accountId) {
  var accounts = readAllRows(CONFIG.SHEETS.ACCOUNTS);
  for (var i = 0; i < accounts.length; i++) {
    if (String(accounts[i].account_id) === String(accountId)) {
      if (!toBoolean(accounts[i].is_active)) {
        throw new Error('Akun sedang nonaktif');
      }
      return accounts[i];
    }
  }
  throw new Error('Akun tidak ditemukan');
}

function assertCategoryExists(categoryId, expectedType) {
  var cats = readAllRows(CONFIG.SHEETS.CATEGORIES);
  for (var i = 0; i < cats.length; i++) {
    if (String(cats[i].category_id) === String(categoryId)) {
      if (expectedType && String(cats[i].category_type) !== expectedType) {
        throw new Error('Tipe kategori tidak sesuai dengan jenis transaksi');
      }
      return cats[i];
    }
  }
  throw new Error('Kategori tidak ditemukan');
}

function formatTransactionDto(tx) {
  return {
    transaction_id: String(tx.transaction_id),
    transaction_date: String(tx.transaction_date).substring(0, 10),
    transaction_type: String(tx.transaction_type),
    category_id: String(tx.category_id || ''),
    account_id: String(tx.account_id),
    amount: toIntegerRupiah(tx.amount || 0),
    description: String(tx.description || ''),
    reference_id: String(tx.reference_id || ''),
    status: String(tx.status),
    created_at: String(tx.created_at),
    updated_at: String(tx.updated_at)
  };
}
