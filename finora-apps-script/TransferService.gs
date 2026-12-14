/**
 * TransferService.gs
 * Transfer antar-akun menggunakan reference_id, idempotency_key,
 * status pending -> posted, dan rekonsiliasi jika terjadi kegagalan di tengah proses.
 */

function handleTransferFunds(payload, idempotencyKey) {
  if (idempotencyKey) {
    var prevOp = findOperationByKey(idempotencyKey);
    if (prevOp && prevOp.status === 'posted') {
      var prev = safeJsonParse(prevOp.payload);
      return { transfer: prev ? prev.result : null, deduplicated: true };
    }
  }

  var fromAccountId = requireNonEmptyString(payload.from_account_id, 'Akun asal');
  var toAccountId = requireNonEmptyString(payload.to_account_id, 'Akun tujuan');
  if (fromAccountId === toAccountId) {
    throw new Error('Akun asal dan akun tujuan tidak boleh sama');
  }
  var amount = requirePositiveInteger(payload.amount, 'Nominal transfer');
  var txDate = requireValidDateYmd(payload.transaction_date, 'Tanggal transfer');
  var description = payload.description ? String(payload.description).trim() : 'Transfer antar akun';

  assertAccountExistsAndActive(fromAccountId);
  assertAccountExistsAndActive(toAccountId);

  var referenceId = generateId('trf');
  var now = nowIso();
  var outId = generateId('tx');
  var inId = generateId('tx');

  if (idempotencyKey) {
    recordOperation(idempotencyKey, 'transferFunds', { reference_id: referenceId }, 'pending', '');
  }

  var outTx = {
    transaction_id: outId,
    transaction_date: txDate,
    transaction_type: 'transfer_out',
    category_id: '',
    account_id: fromAccountId,
    amount: amount,
    description: description,
    reference_id: referenceId,
    status: 'pending',
    created_at: now,
    updated_at: now
  };

  var inTx = {
    transaction_id: inId,
    transaction_date: txDate,
    transaction_type: 'transfer_in',
    category_id: '',
    account_id: toAccountId,
    amount: amount,
    description: description,
    reference_id: referenceId,
    status: 'pending',
    created_at: now,
    updated_at: now
  };

  try {
    appendRowObject(CONFIG.SHEETS.TRANSACTIONS, outTx);
    appendRowObject(CONFIG.SHEETS.TRANSACTIONS, inTx);

    outTx.status = 'posted';
    outTx.updated_at = nowIso();
    inTx.status = 'posted';
    inTx.updated_at = outTx.updated_at;

    updateRowObjectById(CONFIG.SHEETS.TRANSACTIONS, 'transaction_id', outId, outTx);
    updateRowObjectById(CONFIG.SHEETS.TRANSACTIONS, 'transaction_id', inId, inTx);

    var result = {
      reference_id: referenceId,
      out_transaction: formatTransactionDto(outTx),
      in_transaction: formatTransactionDto(inTx)
    };

    if (idempotencyKey) {
      recordOperation(idempotencyKey, 'transferFunds', { result: result }, 'posted', '');
    }
    appendAuditLog('TRANSFER', 'Transaction', referenceId, 'Transfer Rp' + amount + ' dari ' + fromAccountId + ' ke ' + toAccountId);
    return { transfer: result, deduplicated: false };
  } catch (err) {
    // Rekonsiliasi: tandai transaksi pending menjadi void agar saldo tidak korup
    outTx.status = 'void';
    outTx.updated_at = nowIso();
    inTx.status = 'void';
    inTx.updated_at = outTx.updated_at;
    updateRowObjectById(CONFIG.SHEETS.TRANSACTIONS, 'transaction_id', outId, outTx);
    updateRowObjectById(CONFIG.SHEETS.TRANSACTIONS, 'transaction_id', inId, inTx);

    if (idempotencyKey) {
      recordOperation(idempotencyKey, 'transferFunds', { reference_id: referenceId }, 'failed', err.message);
    }
    throw new Error('Transfer gagal dan telah direkonsiliasi (void): ' + err.message);
  }
}

function handleReconcilePendingTransfers() {
  var rows = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  var byRef = {};
  for (var i = 0; i < rows.length; i++) {
    var tx = rows[i];
    if (tx.reference_id && (tx.transaction_type === 'transfer_in' || tx.transaction_type === 'transfer_out')) {
      var ref = String(tx.reference_id);
      if (!byRef[ref]) byRef[ref] = [];
      byRef[ref].push(tx);
    }
  }

  var voidedCount = 0;
  var refs = Object.keys(byRef);
  for (var r = 0; r < refs.length; r++) {
    var pair = byRef[refs[r]];
    var hasPending = pair.some(function(t) { return String(t.status) === 'pending'; });
    var isIncomplete = pair.length !== 2;
    if (hasPending || isIncomplete) {
      for (var k = 0; k < pair.length; k++) {
        if (String(pair[k].status) !== 'void') {
          var updated = Object.assign({}, pair[k], { status: 'void', updated_at: nowIso() });
          updateRowObjectById(CONFIG.SHEETS.TRANSACTIONS, 'transaction_id', pair[k].transaction_id, updated);
          voidedCount++;
        }
      }
    }
  }

  if (voidedCount > 0) {
    appendAuditLog('RECONCILE', 'Transfer', '', 'Merekoniliasi ' + voidedCount + ' entri transfer menggantung menjadi void');
  }
  return { reconciledEntries: voidedCount };
}
