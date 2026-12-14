/**
 * SavingsService.gs
 * Pengelolaan target tabungan (Savings Goals).
 */

function handleGetSavingsGoals() {
  var rows = readAllRows(CONFIG.SHEETS.SAVINGS_GOALS);
  var goals = rows.map(function(g) {
    var target = toIntegerRupiah(g.target_amount || 0);
    var current = toIntegerRupiah(g.current_amount || 0);
    var progress = target > 0 ? Math.min(100, Math.round((current / target) * 10000) / 100) : 0;
    return {
      goal_id: String(g.goal_id),
      goal_name: String(g.goal_name),
      target_amount: target,
      current_amount: current,
      progress_percentage: progress,
      target_date: String(g.target_date || '').substring(0, 10),
      description: String(g.description || ''),
      status: String(g.status || 'active'),
      created_at: String(g.created_at),
      updated_at: String(g.updated_at)
    };
  });
  return { savingsGoals: goals };
}

function handleCreateSavingsGoal(payload) {
  var name = requireNonEmptyString(payload.goal_name, 'Nama target');
  var targetAmount = requirePositiveInteger(payload.target_amount, 'Nominal target');
  var currentAmount = payload.current_amount !== undefined
    ? requireNonNegativeInteger(payload.current_amount, 'Dana awal')
    : 0;
  var targetDate = payload.target_date ? requireValidDateYmd(payload.target_date, 'Tanggal target') : '';
  var description = payload.description ? String(payload.description).trim() : '';

  var now = nowIso();
  var goal = {
    goal_id: generateId('goal'),
    goal_name: name,
    target_amount: targetAmount,
    current_amount: currentAmount,
    target_date: targetDate,
    description: description,
    status: currentAmount >= targetAmount ? 'completed' : 'active',
    created_at: now,
    updated_at: now
  };
  appendRowObject(CONFIG.SHEETS.SAVINGS_GOALS, goal);
  appendAuditLog('CREATE', 'SavingsGoal', goal.goal_id, 'Target tabungan ' + name);
  return { savingsGoal: goal };
}

function handleUpdateSavingsGoal(payload) {
  var goalId = requireNonEmptyString(payload.goal_id, 'ID target');
  var rows = readAllRows(CONFIG.SHEETS.SAVINGS_GOALS);
  var existing = null;
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i].goal_id) === goalId) {
      existing = rows[i];
      break;
    }
  }
  if (!existing) {
    throw new Error('Target tabungan tidak ditemukan');
  }

  var targetAmount = payload.target_amount !== undefined
    ? requirePositiveInteger(payload.target_amount, 'Nominal target')
    : toIntegerRupiah(existing.target_amount);
  var currentAmount = toIntegerRupiah(existing.current_amount || 0);
  var updated = {
    goal_id: goalId,
    goal_name: payload.goal_name !== undefined
      ? requireNonEmptyString(payload.goal_name, 'Nama target')
      : existing.goal_name,
    target_amount: targetAmount,
    current_amount: currentAmount,
    target_date: payload.target_date !== undefined
      ? (payload.target_date ? requireValidDateYmd(payload.target_date, 'Tanggal target') : '')
      : String(existing.target_date || '').substring(0, 10),
    description: payload.description !== undefined ? String(payload.description).trim() : String(existing.description || ''),
    status: payload.status ? String(payload.status) : (currentAmount >= targetAmount ? 'completed' : 'active'),
    created_at: existing.created_at,
    updated_at: nowIso()
  };
  updateRowObjectById(CONFIG.SHEETS.SAVINGS_GOALS, 'goal_id', goalId, updated);
  appendAuditLog('UPDATE', 'SavingsGoal', goalId, 'Memperbarui target tabungan ' + updated.goal_name);
  return { savingsGoal: updated };
}

function handleContributeSavingsGoal(payload, idempotencyKey) {
  if (idempotencyKey) {
    var prevOp = findOperationByKey(idempotencyKey);
    if (prevOp && prevOp.status === 'posted') {
      var prev = safeJsonParse(prevOp.payload);
      return { savingsGoal: prev ? prev.result : null, deduplicated: true };
    }
  }

  var goalId = requireNonEmptyString(payload.goal_id, 'ID target');
  var actionType = requireEnum(payload.operation || 'deposit', ['deposit', 'withdraw'], 'Jenis operasi tabungan');
  var amount = requirePositiveInteger(payload.amount, 'Nominal dana');
  var note = payload.description ? String(payload.description).trim() : '';

  var rows = readAllRows(CONFIG.SHEETS.SAVINGS_GOALS);
  var existing = null;
  for (var i = 0; i < rows.length; i++) {
    if (String(rows[i].goal_id) === goalId) {
      existing = rows[i];
      break;
    }
  }
  if (!existing) {
    throw new Error('Target tabungan tidak ditemukan');
  }

  var current = toIntegerRupiah(existing.current_amount || 0);
  var target = toIntegerRupiah(existing.target_amount || 0);
  var nextAmount = actionType === 'deposit' ? (current + amount) : (current - amount);
  if (nextAmount < 0) {
    throw new Error('Dana tabungan tidak mencukupi untuk penarikan');
  }

  var updated = {
    goal_id: goalId,
    goal_name: existing.goal_name,
    target_amount: target,
    current_amount: nextAmount,
    target_date: String(existing.target_date || '').substring(0, 10),
    description: existing.description || '',
    status: nextAmount >= target ? 'completed' : 'active',
    created_at: existing.created_at,
    updated_at: nowIso()
  };

  updateRowObjectById(CONFIG.SHEETS.SAVINGS_GOALS, 'goal_id', goalId, updated);
  if (idempotencyKey) {
    recordOperation(idempotencyKey, 'contributeSavingsGoal', { result: updated }, 'posted', '');
  }
  appendAuditLog(
    actionType === 'deposit' ? 'SAVINGS_DEPOSIT' : 'SAVINGS_WITHDRAW',
    'SavingsGoal',
    goalId,
    (actionType === 'deposit' ? 'Tambah' : 'Tarik') + ' Rp' + amount + (note ? ' (' + note + ')' : '')
  );
  return { savingsGoal: updated, deduplicated: false };
}

function handleDeleteSavingsGoal(payload) {
  var goalId = requireNonEmptyString(payload.goal_id, 'ID target');
  var deleted = deleteRowById(CONFIG.SHEETS.SAVINGS_GOALS, 'goal_id', goalId);
  if (!deleted) {
    throw new Error('Target tabungan tidak ditemukan');
  }
  appendAuditLog('DELETE', 'SavingsGoal', goalId, 'Menghapus target tabungan');
  return { deletedGoalId: goalId };
}
