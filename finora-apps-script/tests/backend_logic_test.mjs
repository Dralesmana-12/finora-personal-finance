import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';

const GAS_DIR = path.resolve(process.cwd(), 'finora-apps-script');

function createMockGasEnvironment() {
  const sheetsStore = new Map();
  const scriptProps = {
    ALLOWED_EMAIL: 'dralesmana788@gmail.com',
    GOOGLE_CLIENT_ID: 'finora-web-client.apps.googleusercontent.com',
    SPREADSHEET_ID: 'sheet_test_123'
  };

  let lockHeld = false;
  let lockAcquireCount = 0;

  class MockRange {
    constructor(sheet, row, col, numRows, numCols) {
      this.sheet = sheet;
      this.row = row;
      this.col = col;
      this.numRows = numRows;
      this.numCols = numCols;
    }
    getValues() {
      const out = [];
      for (let r = 0; r < this.numRows; r++) {
        const srcRow = this.sheet._rows[this.row - 1 + r] || [];
        const slice = [];
        for (let c = 0; c < this.numCols; c++) {
          slice.push(srcRow[this.col - 1 + c] !== undefined ? srcRow[this.col - 1 + c] : '');
        }
        out.push(slice);
      }
      return out;
    }
    setValues(values) {
      for (let r = 0; r < values.length; r++) {
        const targetIdx = this.row - 1 + r;
        if (!this.sheet._rows[targetIdx]) this.sheet._rows[targetIdx] = [];
        for (let c = 0; c < values[r].length; c++) {
          this.sheet._rows[targetIdx][this.col - 1 + c] = values[r][c];
        }
      }
    }
  }

  class MockSheet {
    constructor(name) {
      this.name = name;
      this._rows = [];
      this.frozenRows = 0;
    }
    getName() { return this.name; }
    getLastRow() { return this._rows.length; }
    setFrozenRows(n) { this.frozenRows = n; }
    getRange(row, col, numRows = 1, numCols = 1) {
      return new MockRange(this, row, col, numRows, numCols);
    }
    appendRow(rowArr) {
      this._rows.push([...rowArr]);
    }
    deleteRow(rowNumber) {
      this._rows.splice(rowNumber - 1, 1);
    }
  }

  const mockSpreadsheet = {
    getId: () => 'sheet_test_123',
    getName: () => 'FINORA Test Spreadsheet',
    getSheetByName: (name) => sheetsStore.get(name) || null,
    insertSheet: (name) => {
      const s = new MockSheet(name);
      sheetsStore.set(name, s);
      return s;
    },
    getSheets: () => Array.from(sheetsStore.values())
  };

  let tokenFetcher = (url) => {
    const token = decodeURIComponent(url.split('id_token=')[1] || '');
    const futureExp = Math.floor(Date.now() / 1000) + 3600;
    const tokens = {
      VALID_OWNER: {
        iss: 'https://accounts.google.com',
        aud: 'finora-web-client.apps.googleusercontent.com',
        email: 'dralesmana788@gmail.com',
        email_verified: 'true',
        name: 'Owner Finora',
        exp: String(futureExp)
      },
      WRONG_USER: {
        iss: 'https://accounts.google.com',
        aud: 'finora-web-client.apps.googleusercontent.com',
        email: 'intruder@gmail.com',
        email_verified: 'true',
        exp: String(futureExp)
      },
      EXPIRED_TOKEN: {
        iss: 'https://accounts.google.com',
        aud: 'finora-web-client.apps.googleusercontent.com',
        email: 'dralesmana788@gmail.com',
        email_verified: 'true',
        exp: String(Math.floor(Date.now() / 1000) - 60)
      }
    };
    const body = tokens[token];
    if (!body) {
      return { getResponseCode: () => 400, getContentText: () => '{"error_description":"Invalid"}' };
    }
    return { getResponseCode: () => 200, getContentText: () => JSON.stringify(body) };
  };

  const sandbox = {
    console,
    Date,
    Math,
    JSON,
    Object,
    Array,
    String,
    Number,
    Boolean,
    Error,
    parseInt,
    isFinite,
    encodeURIComponent,
    Logger: { log: () => {} },
    PropertiesService: {
      getScriptProperties: () => ({
        getProperty: (k) => scriptProps[k] ?? null
      })
    },
    SpreadsheetApp: {
      openById: (id) => {
        assert.equal(id, 'sheet_test_123');
        return mockSpreadsheet;
      },
      getActiveSpreadsheet: () => mockSpreadsheet,
      flush: () => {}
    },
    LockService: {
      getScriptLock: () => ({
        tryLock: () => {
          if (lockHeld) return false;
          lockHeld = true;
          lockAcquireCount++;
          return true;
        },
        releaseLock: () => {
          lockHeld = false;
        }
      })
    },
    UrlFetchApp: {
      fetch: (url) => tokenFetcher(url)
    },
    Utilities: {
      getUuid: () => crypto.randomUUID(),
      formatDate: (date, _tz, _fmt) => date.toISOString().substring(0, 10)
    },
    ContentService: {
      MimeType: { JSON: 'application/json' },
      createTextOutput: (text) => ({
        _text: text,
        setMimeType() { return this; },
        getContent() { return this._text; }
      })
    }
  };

  vm.createContext(sandbox);

  const loadOrder = [
    'Config.gs',
    'Utils.gs',
    'Validation.gs',
    'Auth.gs',
    'Database.gs',
    'AccountService.gs',
    'CategoryService.gs',
    'TransactionService.gs',
    'TransferService.gs',
    'BudgetService.gs',
    'SavingsService.gs',
    'ReportService.gs',
    'Router.gs',
    'Code.gs'
  ];

  for (const file of loadOrder) {
    const code = fs.readFileSync(path.join(GAS_DIR, file), 'utf8');
    vm.runInContext(code, sandbox, { filename: file });
  }

  return {
    sandbox,
    sheetsStore,
    getLockAcquireCount: () => lockAcquireCount
  };
}

function post(sandbox, action, payload = {}, idToken = 'VALID_OWNER', idempotencyKey = undefined) {
  const raw = sandbox.doPost({
    postData: {
      contents: JSON.stringify({ action, idToken, idempotencyKey, payload })
    }
  }).getContent();
  return JSON.parse(raw);
}

// --- RUN TEST SUITE ---
const { sandbox, sheetsStore, getLockAcquireCount } = createMockGasEnvironment();

// 1. Health Check (doGet)
const healthRes = JSON.parse(sandbox.doGet({ parameter: { action: 'health' } }).getContent());
assert.equal(healthRes.success, true);
assert.equal(healthRes.data.app, 'FINORA');

// 2. Auth Validation Tests
assert.equal(post(sandbox, 'verifyAuth', {}, '').errorCode, 'UNAUTHORIZED');
assert.equal(post(sandbox, 'verifyAuth', {}, 'WRONG_USER').errorCode, 'FORBIDDEN');
assert.equal(post(sandbox, 'verifyAuth', {}, 'EXPIRED_TOKEN').errorCode, 'TOKEN_EXPIRED');
const validAuth = post(sandbox, 'verifyAuth', {}, 'VALID_OWNER');
assert.equal(validAuth.success, true);
assert.equal(validAuth.data.user.email, 'dralesmana788@gmail.com');

// 3. Idempotent Database Initialization (8 sheets + seeded categories)
const init1 = post(sandbox, 'initDatabase');
assert.equal(init1.success, true);
assert.equal(init1.data.totalSheets, 8);
assert.equal(init1.data.createdSheets.length, 8);
assert.ok(init1.data.seededCategories >= 19);

// Running initDatabase again must NOT wipe or duplicate categories
const init2 = post(sandbox, 'initDatabase');
assert.equal(init2.success, true);
assert.equal(init2.data.createdSheets.length, 0);
assert.equal(init2.data.seededCategories, 0);

// 4. Accounts + Balance Calculation + Safe Delete
const accBca = post(sandbox, 'createAccount', { account_name: 'BCA', account_type: 'Bank', initial_balance: 1000000 }).data.account;
const accDana = post(sandbox, 'createAccount', { account_name: 'DANA', account_type: 'E-Wallet', initial_balance: 0 }).data.account;
const accTemp = post(sandbox, 'createAccount', { account_name: 'Temp', account_type: 'Cash', initial_balance: 0 }).data.account;

assert.equal(post(sandbox, 'deleteAccount', { account_id: accTemp.account_id }).success, true);

// 5. Categories & Transactions + Positive Integer Validation + Idempotency
const cats = post(sandbox, 'getCategories').data.categories;
const gajiCat = cats.find((c) => c.category_name === 'Gaji' && c.category_type === 'income');
const makanCat = cats.find((c) => c.category_name === 'Makanan' && c.category_type === 'expense');
assert.ok(gajiCat && makanCat);

// Reject non-integer or <=0 amount
assert.equal(post(sandbox, 'createTransaction', {
  transaction_date: '2026-12-10',
  transaction_type: 'expense',
  category_id: makanCat.category_id,
  account_id: accBca.account_id,
  amount: 0
}).success, false);

assert.equal(post(sandbox, 'createTransaction', {
  transaction_date: '2026-12-10',
  transaction_type: 'expense',
  category_id: makanCat.category_id,
  account_id: accBca.account_id,
  amount: 12.5
}).success, false);

const txIncome = post(sandbox, 'createTransaction', {
  transaction_date: '2026-12-10',
  transaction_type: 'income',
  category_id: gajiCat.category_id,
  account_id: accBca.account_id,
  amount: 5000000,
  description: 'Gaji Desember'
}, 'VALID_OWNER', 'idem_tx_1');
assert.equal(txIncome.success, true);
assert.equal(txIncome.data.deduplicated, false);

// Duplicate idempotencyKey must NOT create second transaction
const txIncomeDup = post(sandbox, 'createTransaction', {
  transaction_date: '2026-12-10',
  transaction_type: 'income',
  category_id: gajiCat.category_id,
  account_id: accBca.account_id,
  amount: 5000000,
  description: 'Gaji Desember'
}, 'VALID_OWNER', 'idem_tx_1');
assert.equal(txIncomeDup.success, true);
assert.equal(txIncomeDup.data.deduplicated, true);

const txExpense = post(sandbox, 'createTransaction', {
  transaction_date: '2026-12-11',
  transaction_type: 'expense',
  category_id: makanCat.category_id,
  account_id: accBca.account_id,
  amount: 250000,
  description: 'Makan Siang'
}, 'VALID_OWNER', 'idem_tx_2');
assert.equal(txExpense.success, true);

// Cannot delete account that has active transactions
assert.equal(post(sandbox, 'deleteAccount', { account_id: accBca.account_id }).success, false);

// 6. Transfer Funds (excluded from income/expense, updates both accounts, LockService used)
const transferRes = post(sandbox, 'transferFunds', {
  from_account_id: accBca.account_id,
  to_account_id: accDana.account_id,
  amount: 500000,
  transaction_date: '2026-12-12',
  description: 'Top up DANA'
}, 'VALID_OWNER', 'idem_trf_1');
assert.equal(transferRes.success, true);
assert.equal(transferRes.data.transfer.out_transaction.reference_id, transferRes.data.transfer.in_transaction.reference_id);

// Verify account balances: BCA = 1,000,000 + 5,000,000 - 250,000 - 500,000 = 5,250,000; DANA = 500,000
const accountsAfter = post(sandbox, 'getAccounts').data.accounts;
assert.equal(accountsAfter.find((a) => a.account_id === accBca.account_id).current_balance, 5250000);
assert.equal(accountsAfter.find((a) => a.account_id === accDana.account_id).current_balance, 500000);

// 7. Budgets (250,000 spent / 300,000 budget = 83.33% -> WARNING)
const budgetRes = post(sandbox, 'createBudget', {
  category_id: makanCat.category_id,
  budget_amount: 300000,
  period_month: 12,
  period_year: 2026
});
assert.equal(budgetRes.success, true);
const budgetsList = post(sandbox, 'getBudgets', { month: 12, year: 2026 }).data.budgets;
assert.equal(budgetsList[0].alert_status, 'WARNING');
assert.equal(budgetsList[0].remaining_amount, 50000);

// 8. Savings Goals (create + deposit + withdraw guard)
const goalRes = post(sandbox, 'createSavingsGoal', {
  goal_name: 'Laptop Kerja',
  target_amount: 15000000,
  current_amount: 5000000
});
assert.equal(goalRes.success, true);
const goalId = goalRes.data.savingsGoal.goal_id;
assert.equal(post(sandbox, 'contributeSavingsGoal', { goal_id: goalId, operation: 'withdraw', amount: 6000000 }).success, false);
const depRes = post(sandbox, 'contributeSavingsGoal', { goal_id: goalId, operation: 'deposit', amount: 10000000 }, 'VALID_OWNER', 'idem_goal_1');
assert.equal(depRes.success, true);
assert.equal(depRes.data.savingsGoal.status, 'completed');

// 9. Dashboard & Financial Reports (transfer excluded from income/expense!)
const dash = post(sandbox, 'getDashboard', { period: 'THIS_MONTH' }).data;
assert.equal(dash.total_balance, 5750000);
assert.equal(dash.total_income, 5000000);
assert.equal(dash.total_expense, 250000);
assert.equal(dash.cash_flow, 4750000);

const report = post(sandbox, 'getFinancialReports', { period: 'THIS_MONTH' }).data;
assert.equal(report.insights.cash_flow_status, 'POSITIVE');
assert.equal(report.insights.largest_expense.amount, 250000);

// Ensure LockService was acquired for write operations
assert.ok(getLockAcquireCount() >= 8);
assert.ok(sheetsStore.get('AuditLogs').getLastRow() > 1);

// 10. URL Spreadsheet ID normalization & diagnoseSetup
assert.equal(
  sandbox.normalizeSpreadsheetId('https://docs.google.com/spreadsheets/d/1AbC_xYz-999/edit#gid=0'),
  '1AbC_xYz-999'
);
const diag = sandbox.diagnoseSetup();
assert.equal(diag.spreadsheetReachable, true);
assert.equal(diag.existingSheets.length, 8);

console.log('ALL FINORA APPS SCRIPT BACKEND TESTS PASSED:', {
  sheets: sheetsStore.size,
  lockAcquisitions: getLockAcquireCount(),
  totalBalance: dash.total_balance,
  cashFlow: dash.cash_flow
});
