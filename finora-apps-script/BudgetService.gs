/**
 * BudgetService.gs
 * Anggaran bulanan per kategori dan status realisasi (NORMAL, WARNING, EXCEEDED).
 */

function handleGetBudgets(payload) {
  var now = new Date();
  var month = payload && payload.month ? parseInt(payload.month, 10) : (now.getMonth() + 1);
  var year = payload && payload.year ? parseInt(payload.year, 10) : now.getFullYear();

  var budgets = readAllRows(CONFIG.SHEETS.BUDGETS).filter(function(b) {
    return parseInt(b.period_month, 10) === month && parseInt(b.period_year, 10) === year;
  });
  var categories = readAllRows(CONFIG.SHEETS.CATEGORIES);
  var transactions = readAllRows(CONFIG.SHEETS.TRANSACTIONS);

  var catMap = {};
  for (var i = 0; i < categories.length; i++) {
    catMap[String(categories[i].category_id)] = categories[i];
  }

  var monthPrefix = year + '-' + (month < 10 ? '0' + month : String(month));
  var spentByCategory = {};
  for (var j = 0; j < transactions.length; j++) {
    var tx = transactions[j];
    if (String(tx.status).toLowerCase() !== 'posted') continue;
    if (tx.transaction_type !== 'expense') continue;
    var txDate = String(tx.transaction_date).substring(0, 7);
    if (txDate !== monthPrefix) continue;
    var cid = String(tx.category_id);
    spentByCategory[cid] = (spentByCategory[cid] || 0) + toIntegerRupiah(tx.amount || 0);
  }

  var items = budgets.map(function(b) {
    var cid = String(b.category_id);
    var limitAmount = toIntegerRupiah(b.budget_amount || 0);
    var spent = spentByCategory[cid] || 0;
    var pct = limitAmount > 0 ? Math.round((spent / limitAmount) * 10000) / 100 : 0;
    var status = pct >= 100 ? 'EXCEEDED' : (pct >= 75 ? 'WARNING' : 'NORMAL');
    var cat = catMap[cid];
    return {
      budget_id: String(b.budget_id),
      category_id: cid,
      category_name: cat ? String(cat.category_name) : 'Lainnya',
      category_color: cat ? String(cat.color) : '#64748B',
      budget_amount: limitAmount,
      spent_amount: spent,
      remaining_amount: limitAmount - spent,
      usage_percentage: pct,
      alert_status: status,
      period_month: month,
      period_year: year
    };
  });

  return { budgets: items, period: { month: month, year: year } };
}

function handleCreateBudget(payload) {
  var categoryId = requireNonEmptyString(payload.category_id, 'Kategori');
  var amount = requirePositiveInteger(payload.budget_amount, 'Nominal anggaran');
  var month = parseInt(payload.period_month, 10);
  var year = parseInt(payload.period_year, 10);
  if (!month || month < 1 || month > 12) throw new Error('Bulan anggaran tidak valid');
  if (!year || year < 2000) throw new Error('Tahun anggaran tidak valid');

  assertCategoryExists(categoryId, 'expense');
  var existingBudgets = readAllRows(CONFIG.SHEETS.BUDGETS);
  var duplicate = existingBudgets.some(function(b) {
    return String(b.category_id) === categoryId &&
      parseInt(b.period_month, 10) === month &&
      parseInt(b.period_year, 10) === year;
  });
  if (duplicate) {
    throw new Error('Anggaran untuk kategori dan periode tersebut sudah ada');
  }

  var now = nowIso();
  var budget = {
    budget_id: generateId('bdg'),
    category_id: categoryId,
    budget_amount: amount,
    period_month: month,
    period_year: year,
    created_at: now,
    updated_at: now
  };
  appendRowObject(CONFIG.SHEETS.BUDGETS, budget);
  appendAuditLog('CREATE', 'Budget', budget.budget_id, 'Anggaran Rp' + amount);
  return { budget: budget };
}

function handleUpdateBudget(payload) {
  var budgetId = requireNonEmptyString(payload.budget_id, 'ID anggaran');
  var amount = requirePositiveInteger(payload.budget_amount, 'Nominal anggaran');
  var rows = readAllRows(CONFIG.SHEETS.BUDGETS);
  var existing = null;
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i].budget_id) === budgetId) {
      existing = rows[i];
      break;
    }
  }
  if (!existing) {
    throw new Error('Anggaran tidak ditemukan');
  }

  var updated = {
    budget_id: budgetId,
    category_id: existing.category_id,
    budget_amount: amount,
    period_month: parseInt(existing.period_month, 10),
    period_year: parseInt(existing.period_year, 10),
    created_at: existing.created_at,
    updated_at: nowIso()
  };
  updateRowObjectById(CONFIG.SHEETS.BUDGETS, 'budget_id', budgetId, updated);
  appendAuditLog('UPDATE', 'Budget', budgetId, 'Ubah anggaran menjadi Rp' + amount);
  return { budget: updated };
}

function handleDeleteBudget(payload) {
  var budgetId = requireNonEmptyString(payload.budget_id, 'ID anggaran');
  var deleted = deleteRowById(CONFIG.SHEETS.BUDGETS, 'budget_id', budgetId);
  if (!deleted) {
    throw new Error('Anggaran tidak ditemukan');
  }
  appendAuditLog('DELETE', 'Budget', budgetId, 'Menghapus anggaran');
  return { deletedBudgetId: budgetId };
}
