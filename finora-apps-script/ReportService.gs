/**
 * ReportService.gs
 * Kalkulasi dashboard utama dan laporan keuangan berbasis transaksi aktual.
 * Transfer antar-akun dikecualikan dari total pemasukan dan pengeluaran.
 */

function resolveDateRange(period, customStart, customEnd) {
  var now = new Date();
  var tz = 'Asia/Jakarta';
  var todayStr = Utilities.formatDate(now, tz, 'yyyy-MM-dd');
  var year = parseInt(todayStr.substring(0, 4), 10);
  var month = parseInt(todayStr.substring(5, 7), 10);

  if (period === 'TODAY') {
    return { start: todayStr, end: todayStr };
  }
  if (period === 'THIS_WEEK') {
    var d = new Date(now.getTime());
    var day = d.getDay();
    var diffToMon = (day === 0 ? -6 : 1 - day);
    d.setDate(d.getDate() + diffToMon);
    return { start: Utilities.formatDate(d, tz, 'yyyy-MM-dd'), end: todayStr };
  }
  if (period === 'LAST_MONTH') {
    var prevMonth = month === 1 ? 12 : month - 1;
    var prevYear = month === 1 ? year - 1 : year;
    var lastDay = new Date(prevYear, prevMonth, 0).getDate();
    var mm = prevMonth < 10 ? '0' + prevMonth : String(prevMonth);
    return { start: prevYear + '-' + mm + '-01', end: prevYear + '-' + mm + '-' + lastDay };
  }
  if (period === 'THIS_YEAR') {
    return { start: year + '-01-01', end: year + '-12-31' };
  }
  if (period === 'CUSTOM' && customStart && customEnd) {
    return { start: customStart, end: customEnd };
  }
  // Default: THIS_MONTH
  var curMm = month < 10 ? '0' + month : String(month);
  var curLastDay = new Date(year, month, 0).getDate();
  return { start: year + '-' + curMm + '-01', end: year + '-' + curMm + '-' + curLastDay };
}

function handleGetDashboard(payload) {
  var p = payload || {};
  var period = p.period ? String(p.period) : 'THIS_MONTH';
  var range = resolveDateRange(period, p.startDate, p.endDate);

  var accounts = getAccountsWithBalances(false);
  var totalBalance = 0;
  for (var i = 0; i < accounts.length; i++) {
    totalBalance += accounts[i].current_balance;
  }

  var categories = readAllRows(CONFIG.SHEETS.CATEGORIES);
  var catMap = {};
  for (var c = 0; c < categories.length; c++) {
    catMap[String(categories[c].category_id)] = categories[c];
  }

  var transactions = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  var totalIncome = 0;
  var totalExpense = 0;
  var expenseByCat = {};
  var periodTransactions = [];

  for (var t = 0; t < transactions.length; t++) {
    var tx = transactions[t];
    if (String(tx.status).toLowerCase() !== 'posted') continue;
    var txDate = String(tx.transaction_date).substring(0, 10);
    if (txDate < range.start || txDate > range.end) continue;

    var amt = toIntegerRupiah(tx.amount || 0);
    if (tx.transaction_type === 'income') {
      totalIncome += amt;
    } else if (tx.transaction_type === 'expense') {
      totalExpense += amt;
      var cid = String(tx.category_id);
      expenseByCat[cid] = (expenseByCat[cid] || 0) + amt;
    }
    periodTransactions.push(formatTransactionDto(tx));
  }

  periodTransactions.sort(function(a, b) {
    if (b.transaction_date !== a.transaction_date) return b.transaction_date > a.transaction_date ? 1 : -1;
    return b.created_at > a.created_at ? 1 : -1;
  });

  var categoryDistribution = Object.keys(expenseByCat).map(function(cid) {
    var cat = catMap[cid];
    var amt = expenseByCat[cid];
    return {
      category_id: cid,
      category_name: cat ? String(cat.category_name) : 'Lainnya',
      color: cat ? String(cat.color) : '#64748B',
      amount: amt,
      percentage: totalExpense > 0 ? Math.round((amt / totalExpense) * 10000) / 100 : 0
    };
  }).sort(function(a, b) { return b.amount - a.amount; });

  var now = new Date();
  var budgetsRes = handleGetBudgets({ month: now.getMonth() + 1, year: now.getFullYear() });
  var savingsRes = handleGetSavingsGoals();

  return {
    period: period,
    date_range: range,
    total_balance: totalBalance,
    total_income: totalIncome,
    total_expense: totalExpense,
    cash_flow: totalIncome - totalExpense,
    accounts: accounts,
    category_distribution: categoryDistribution,
    budget_summary: budgetsRes.budgets,
    recent_transactions: periodTransactions.slice(0, 10),
    savings_goals: savingsRes.savingsGoals
  };
}

function handleGetFinancialReports(payload) {
  var dash = handleGetDashboard(payload);
  var range = dash.date_range;

  var categories = readAllRows(CONFIG.SHEETS.CATEGORIES);
  var catMap = {};
  for (var c = 0; c < categories.length; c++) {
    catMap[String(categories[c].category_id)] = categories[c];
  }

  var transactions = readAllRows(CONFIG.SHEETS.TRANSACTIONS);
  var incomeByCat = {};
  var largestExpense = null;
  var uniqueDays = {};

  for (var t = 0; t < transactions.length; t++) {
    var tx = transactions[t];
    if (String(tx.status).toLowerCase() !== 'posted') continue;
    var txDate = String(tx.transaction_date).substring(0, 10);
    if (txDate < range.start || txDate > range.end) continue;
    var amt = toIntegerRupiah(tx.amount || 0);

    if (tx.transaction_type === 'income') {
      var cid = String(tx.category_id);
      incomeByCat[cid] = (incomeByCat[cid] || 0) + amt;
    } else if (tx.transaction_type === 'expense') {
      uniqueDays[txDate] = true;
      if (!largestExpense || amt > largestExpense.amount) {
        var cat = catMap[String(tx.category_id)];
        largestExpense = {
          transaction_id: String(tx.transaction_id),
          description: String(tx.description || ''),
          category_name: cat ? String(cat.category_name) : 'Lainnya',
          amount: amt,
          date: txDate
        };
      }
    }
  }

  var incomeDistribution = Object.keys(incomeByCat).map(function(cid) {
    var cat = catMap[cid];
    var amt = incomeByCat[cid];
    return {
      category_id: cid,
      category_name: cat ? String(cat.category_name) : 'Lainnya',
      color: cat ? String(cat.color) : '#16A34A',
      amount: amt,
      percentage: dash.total_income > 0 ? Math.round((amt / dash.total_income) * 10000) / 100 : 0
    };
  }).sort(function(a, b) { return b.amount - a.amount; });

  var activeExpenseDays = Math.max(1, Object.keys(uniqueDays).length);
  var avgDailyExpense = dash.total_expense > 0 ? Math.round(dash.total_expense / activeExpenseDays) : 0;
  var savingsRatePct = dash.total_income > 0
    ? Math.round(((dash.total_income - dash.total_expense) / dash.total_income) * 10000) / 100
    : 0;

  return Object.assign({}, dash, {
    income_distribution: incomeDistribution,
    insights: {
      largest_expense: largestExpense,
      average_daily_expense: avgDailyExpense,
      savings_rate_percentage: savingsRatePct,
      cash_flow_status: dash.cash_flow >= 0 ? 'POSITIVE' : 'NEGATIVE'
    }
  });
}
