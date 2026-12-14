/**
 * AccountService.gs
 * Pengelolaan akun keuangan dan kalkulasi saldo berbasis mutasi transaksi yang valid.
 * Aturan: Saldo akhir = Saldo awal + Pemasukan + Transfer masuk - Pengeluaran - Transfer keluar.
 */

function getAccountsWithBalances(includeInactive) {
  var accounts = readAllRows(CONFIG.SHEETS.ACCOUNTS);
  var transactions = readAllRows(CONFIG.SHEETS.TRANSACTIONS);

  var balanceDeltaMap = {};
  for (var i = 0; i < transactions.length; i++) {
    var tx = transactions[i];
    if (String(tx.status).toLowerCase() !== 'posted') continue;
    var accId = String(tx.account_id);
    var amount = toIntegerRupiah(tx.amount || 0);
    if (!balanceDeltaMap[accId]) balanceDeltaMap[accId] = 0;

    if (tx.transaction_type === 'income' || tx.transaction_type === 'transfer_in') {
      balanceDeltaMap[accId] += amount;
    } else if (tx.transaction_type === 'expense' || tx.transaction_type === 'transfer_out') {
      balanceDeltaMap[accId] -= amount;
    }
  }

  var result = [];
  for (var j = 0; j < accounts.length; j++) {
    var acc = accounts[j];
    var isActive = toBoolean(acc.is_active);
    if (!includeInactive && !isActive) continue;

    var initialBalance = toIntegerRupiah(acc.initial_balance || 0);
    var delta = balanceDeltaMap[String(acc.account_id)] || 0;
    result.push({
      account_id: String(acc.account_id),
      account_name: String(acc.account_name),
      account_type: String(acc.account_type),
      initial_balance: initialBalance,
      current_balance: initialBalance + delta,
      is_active: isActive,
      created_at: String(acc.created_at),
      updated_at: String(acc.updated_at)
    });
  }
  return result;
}

function handleGetAccounts(payload) {
  var includeInactive = payload && toBoolean(payload.includeInactive);
  return {
    accounts: getAccountsWithBalances(includeInactive)
  };
}

function handleCreateAccount(payload) {
  var name = requireNonEmptyString(payload.account_name, 'Nama akun');
  var type = requireNonEmptyString(payload.account_type, 'Tipe akun');
  var initialBalance = payload.initial_balance !== undefined
    ? requireNonNegativeInteger(payload.initial_balance, 'Saldo awal')
    : 0;

  var now = nowIso();
  var account = {
    account_id: generateId('acc'),
    account_name: name,
    account_type: type,
    initial_balance: initialBalance,
    is_active: true,
    created_at: now,
    updated_at: now
  };

  appendRowObject(CONFIG.SHEETS.ACCOUNTS, account);
  appendAuditLog('CREATE', 'Account', account.account_id, 'Membuat akun ' + name);

  return {
    account: Object.assign({}, account, { current_balance: initialBalance })
  };
}

function handleUpdateAccount(payload) {
  var accountId = requireNonEmptyString(payload.account_id, 'ID akun');
  var accounts = readAllRows(CONFIG.SHEETS.ACCOUNTS);
  var existing = null;
  for (var i = 0; i < accounts.length; i++) {
    if (String(accounts[i].account_id) === accountId) {
      existing = accounts[i];
      break;
    }
  }
  if (!existing) {
    throw new Error('Akun tidak ditemukan');
  }

  var updated = {
    account_id: accountId,
    account_name: payload.account_name !== undefined
      ? requireNonEmptyString(payload.account_name, 'Nama akun')
      : existing.account_name,
    account_type: payload.account_type !== undefined
      ? requireNonEmptyString(payload.account_type, 'Tipe akun')
      : existing.account_type,
    initial_balance: payload.initial_balance !== undefined
      ? requireNonNegativeInteger(payload.initial_balance, 'Saldo awal')
      : toIntegerRupiah(existing.initial_balance || 0),
    is_active: payload.is_active !== undefined
      ? toBoolean(payload.is_active)
      : toBoolean(existing.is_active),
    created_at: existing.created_at,
    updated_at: nowIso()
  };

  updateRowObjectById(CONFIG.SHEETS.ACCOUNTS, 'account_id', accountId, updated);
  appendAuditLog('UPDATE', 'Account', accountId, 'Memperbarui akun ' + updated.account_name);

  var allWithBalances = getAccountsWithBalances(true);
  var found = allWithBalances.filter(function(a) { return a.account_id === accountId; })[0];
  return { account: found || updated };
}

function handleDeleteAccount(payload) {
  var accountId = requireNonEmptyString(payload.account_id, 'ID akun');
  var accounts = readAllRows(CONFIG.SHEETS.ACCOUNTS);
  var exists = accounts.some(function(a) { return String(a.account_id) === accountId; });
  if (!exists) {
    throw new Error('Akun tidak ditemukan');
  }

  var transactions = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  var hasTransactions = transactions.some(function(tx) {
    return String(tx.account_id) === accountId && String(tx.status).toLowerCase() !== 'void';
  });
  if (hasTransactions) {
    throw new Error('Akun masih memiliki transaksi aktif. Nonaktifkan akun atau pindahkan transaksi terlebih dahulu.');
  }

  deleteRowById(CONFIG.SHEETS.ACCOUNTS, 'account_id', accountId);
  appendAuditLog('DELETE', 'Account', accountId, 'Menghapus akun tanpa transaksi');
  return { deletedAccountId: accountId };
}
