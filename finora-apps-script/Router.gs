/**
 * Router.gs
 * Action-based router dengan LockService pada operasi tulis.
 */

var WRITE_ACTIONS = {
  initDatabase: true,
  createAccount: true,
  updateAccount: true,
  deleteAccount: true,
  createCategory: true,
  updateCategory: true,
  deleteCategory: true,
  createTransaction: true,
  updateTransaction: true,
  deleteTransaction: true,
  transferFunds: true,
  reconcilePendingTransfers: true,
  createBudget: true,
  updateBudget: true,
  deleteBudget: true,
  createSavingsGoal: true,
  updateSavingsGoal: true,
  contributeSavingsGoal: true,
  deleteSavingsGoal: true,
  syncOfflineTransactions: true
};

function dispatchAction(action, payload, authUser, idempotencyKey) {
  var isWrite = Boolean(WRITE_ACTIONS[action]);
  var lock = isWrite ? LockService.getScriptLock() : null;

  if (lock) {
    var acquired = lock.tryLock(CONFIG.LOCK_TIMEOUT_MS);
    if (!acquired) {
      throw new Error('Server sedang memproses operasi lain, silakan coba kembali');
    }
  }

  try {
    switch (action) {
      case 'verifyAuth':
        return { message: 'Autentikasi berhasil', data: handleVerifyAuth(authUser) };
      case 'initDatabase':
        return { message: 'Database FINORA berhasil diinisialisasi', data: initializeDatabase() };
      case 'getDashboard':
        return { message: 'Dashboard berhasil dimuat', data: handleGetDashboard(payload) };
      case 'getAccounts':
        return { message: 'Daftar akun berhasil dimuat', data: handleGetAccounts(payload) };
      case 'createAccount':
        return { message: 'Akun berhasil dibuat', data: handleCreateAccount(payload) };
      case 'updateAccount':
        return { message: 'Akun berhasil diperbarui', data: handleUpdateAccount(payload) };
      case 'deleteAccount':
        return { message: 'Akun berhasil dihapus', data: handleDeleteAccount(payload) };
      case 'getCategories':
        return { message: 'Daftar kategori berhasil dimuat', data: handleGetCategories(payload) };
      case 'createCategory':
        return { message: 'Kategori berhasil dibuat', data: handleCreateCategory(payload) };
      case 'updateCategory':
        return { message: 'Kategori berhasil diperbarui', data: handleUpdateCategory(payload) };
      case 'deleteCategory':
        return { message: 'Kategori berhasil dihapus', data: handleDeleteCategory(payload) };
      case 'getTransactions':
        return { message: 'Daftar transaksi berhasil dimuat', data: handleGetTransactions(payload) };
      case 'getTransactionDetail':
        return { message: 'Detail transaksi berhasil dimuat', data: handleGetTransactionDetail(payload) };
      case 'createTransaction':
        return { message: 'Transaksi berhasil disimpan', data: handleCreateTransaction(payload, idempotencyKey) };
      case 'updateTransaction':
        return { message: 'Transaksi berhasil diperbarui', data: handleUpdateTransaction(payload) };
      case 'deleteTransaction':
        return { message: 'Transaksi berhasil dihapus', data: handleDeleteTransaction(payload) };
      case 'transferFunds':
        return { message: 'Transfer antar-akun berhasil', data: handleTransferFunds(payload, idempotencyKey) };
      case 'reconcilePendingTransfers':
        return { message: 'Rekonsiliasi transfer selesai', data: handleReconcilePendingTransfers() };
      case 'getBudgets':
        return { message: 'Anggaran berhasil dimuat', data: handleGetBudgets(payload) };
      case 'createBudget':
        return { message: 'Anggaran berhasil disimpan', data: handleCreateBudget(payload) };
      case 'updateBudget':
        return { message: 'Anggaran berhasil diperbarui', data: handleUpdateBudget(payload) };
      case 'deleteBudget':
        return { message: 'Anggaran berhasil dihapus', data: handleDeleteBudget(payload) };
      case 'getSavingsGoals':
        return { message: 'Target tabungan berhasil dimuat', data: handleGetSavingsGoals() };
      case 'createSavingsGoal':
        return { message: 'Target tabungan berhasil dibuat', data: handleCreateSavingsGoal(payload) };
      case 'updateSavingsGoal':
        return { message: 'Target tabungan berhasil diperbarui', data: handleUpdateSavingsGoal(payload) };
      case 'contributeSavingsGoal':
        return { message: 'Dana target tabungan berhasil diperbarui', data: handleContributeSavingsGoal(payload, idempotencyKey) };
      case 'deleteSavingsGoal':
        return { message: 'Target tabungan berhasil dihapus', data: handleDeleteSavingsGoal(payload) };
      case 'getFinancialReports':
        return { message: 'Laporan keuangan berhasil dimuat', data: handleGetFinancialReports(payload) };
      case 'syncOfflineTransactions':
        return { message: 'Sinkronisasi transaksi offline selesai', data: handleSyncOfflineTransactions(payload) };
      default:
        throw new Error('Action "' + action + '" tidak dikenali');
    }
  } finally {
    if (lock) {
      lock.releaseLock();
    }
  }
}
