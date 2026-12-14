/**
 * CategoryService.gs
 * Pengelolaan kategori pemasukan dan pengeluaran.
 */

function handleGetCategories(payload) {
  var includeInactive = payload && toBoolean(payload.includeInactive);
  var filterType = payload && payload.category_type ? String(payload.category_type) : null;
  var rows = readAllRows(CONFIG.SHEETS.CATEGORIES);

  var categories = [];
  for (var i = 0; i < rows.length; i++) {
    var row = rows[i];
    var isActive = toBoolean(row.is_active);
    if (!includeInactive && !isActive) continue;
    if (filterType && String(row.category_type) !== filterType) continue;

    categories.push({
      category_id: String(row.category_id),
      category_name: String(row.category_name),
      category_type: String(row.category_type),
      color: String(row.color || '#2563EB'),
      icon: String(row.icon || 'category'),
      is_active: isActive,
      created_at: String(row.created_at)
    });
  }
  return { categories: categories };
}

function handleCreateCategory(payload) {
  var name = requireNonEmptyString(payload.category_name, 'Nama kategori');
  var type = requireEnum(payload.category_type, CONFIG.CATEGORY_TYPES, 'Tipe kategori');
  var color = payload.color ? String(payload.color).trim() : '#2563EB';
  var icon = payload.icon ? String(payload.icon).trim() : 'category';

  var category = {
    category_id: generateId('cat'),
    category_name: name,
    category_type: type,
    color: color,
    icon: icon,
    is_active: true,
    created_at: nowIso()
  };

  appendRowObject(CONFIG.SHEETS.CATEGORIES, category);
  appendAuditLog('CREATE', 'Category', category.category_id, 'Membuat kategori ' + name);
  return { category: category };
}

function handleUpdateCategory(payload) {
  var categoryId = requireNonEmptyString(payload.category_id, 'ID kategori');
  var rows = readAllRows(CONFIG.SHEETS.CATEGORIES);
  var existing = null;
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i].category_id) === categoryId) {
      existing = rows[i];
      break;
    }
  }
  if (!existing) {
    throw new Error('Kategori tidak ditemukan');
  }

  var updated = {
    category_id: categoryId,
    category_name: payload.category_name !== undefined
      ? requireNonEmptyString(payload.category_name, 'Nama kategori')
      : existing.category_name,
    category_type: existing.category_type,
    color: payload.color !== undefined ? String(payload.color).trim() : String(existing.color || '#2563EB'),
    icon: payload.icon !== undefined ? String(payload.icon).trim() : String(existing.icon || 'category'),
    is_active: payload.is_active !== undefined ? toBoolean(payload.is_active) : toBoolean(existing.is_active),
    created_at: existing.created_at
  };

  updateRowObjectById(CONFIG.SHEETS.CATEGORIES, 'category_id', categoryId, updated);
  appendAuditLog('UPDATE', 'Category', categoryId, 'Memperbarui kategori ' + updated.category_name);
  return { category: updated };
}

function handleDeleteCategory(payload) {
  var categoryId = requireNonEmptyString(payload.category_id, 'ID kategori');
  var transactions = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  var usedInTx = transactions.some(function(tx) {
    return String(tx.category_id) === categoryId && String(tx.status).toLowerCase() !== 'void';
  });
  if (usedInTx) {
    throw new Error('Kategori sudah digunakan pada transaksi dan tidak dapat dihapus');
  }
  var budgets = readAllRows(CONFIG.SHEETS.BUDGETS);
  var usedInBudget = budgets.some(function(b) { return String(b.category_id) === categoryId; });
  if (usedInBudget) {
    throw new Error('Kategori masih terhubung dengan anggaran');
  }

  var deleted = deleteRowById(CONFIG.SHEETS.CATEGORIES, 'category_id', categoryId);
  if (!deleted) {
    throw new Error('Kategori tidak ditemukan');
  }
  appendAuditLog('DELETE', 'Category', categoryId, 'Menghapus kategori');
  return { deletedCategoryId: categoryId };
}
