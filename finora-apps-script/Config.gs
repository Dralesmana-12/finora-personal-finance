/**
 * Config.gs
 * Konfigurasi global, nama sheet, definisi kolom, dan pembacaan Script Properties.
 * Jangan menanamkan secret atau credential sensitif secara langsung di kode.
 */

var CONFIG = {
  APP_NAME: 'FINORA',
  API_VERSION: '1.0.0',
  TOKENINFO_URL: 'https://oauth2.googleapis.com/tokeninfo',
  LOCK_TIMEOUT_MS: 20000,

  SHEETS: {
    ACCOUNTS: 'Accounts',
    TRANSACTIONS: 'Transactions',
    CATEGORIES: 'Categories',
    BUDGETS: 'Budgets',
    SAVINGS_GOALS: 'SavingsGoals',
    SETTINGS: 'Settings',
    AUDIT_LOGS: 'AuditLogs',
    OPERATION_QUEUE: 'OperationQueue'
  },

  HEADERS: {
    Accounts: [
      'account_id', 'account_name', 'account_type', 'initial_balance',
      'is_active', 'created_at', 'updated_at'
    ],
    Transactions: [
      'transaction_id', 'transaction_date', 'transaction_type', 'category_id',
      'account_id', 'amount', 'description', 'reference_id', 'status',
      'created_at', 'updated_at'
    ],
    Categories: [
      'category_id', 'category_name', 'category_type', 'color', 'icon',
      'is_active', 'created_at'
    ],
    Budgets: [
      'budget_id', 'category_id', 'budget_amount', 'period_month',
      'period_year', 'created_at', 'updated_at'
    ],
    SavingsGoals: [
      'goal_id', 'goal_name', 'target_amount', 'current_amount',
      'target_date', 'description', 'status', 'created_at', 'updated_at'
    ],
    Settings: ['setting_key', 'setting_value'],
    AuditLogs: ['log_id', 'action', 'entity', 'entity_id', 'description', 'timestamp'],
    OperationQueue: [
      'operation_id', 'operation_type', 'payload', 'status',
      'created_at', 'processed_at', 'error_message'
    ]
  },

  TRANSACTION_TYPES: ['income', 'expense', 'transfer_in', 'transfer_out'],
  CATEGORY_TYPES: ['income', 'expense'],
  TRANSACTION_STATUSES: ['pending', 'posted', 'void'],

  DEFAULT_CATEGORIES: [
    // Income
    { name: 'Gaji', type: 'income', color: '#16A34A', icon: 'payments' },
    { name: 'Freelance', type: 'income', color: '#0D9488', icon: 'work' },
    { name: 'Bisnis', type: 'income', color: '#2563EB', icon: 'storefront' },
    { name: 'Bonus', type: 'income', color: '#7C3AED', icon: 'card_giftcard' },
    { name: 'Investasi', type: 'income', color: '#0284C7', icon: 'trending_up' },
    { name: 'Hadiah', type: 'income', color: '#DB2777', icon: 'redeem' },
    { name: 'Lainnya', type: 'income', color: '#64748B', icon: 'category' },
    // Expense
    { name: 'Makanan', type: 'expense', color: '#EA580C', icon: 'restaurant' },
    { name: 'Transportasi', type: 'expense', color: '#2563EB', icon: 'directions_car' },
    { name: 'Belanja', type: 'expense', color: '#9333EA', icon: 'shopping_bag' },
    { name: 'Kebutuhan rumah', type: 'expense', color: '#0D9488', icon: 'home' },
    { name: 'Pendidikan', type: 'expense', color: '#4F46E5', icon: 'school' },
    { name: 'Kesehatan', type: 'expense', color: '#DC2626', icon: 'medical_services' },
    { name: 'Hiburan', type: 'expense', color: '#EC4899', icon: 'movie' },
    { name: 'Tagihan', type: 'expense', color: '#D97706', icon: 'receipt_long' },
    { name: 'Internet', type: 'expense', color: '#0284C7', icon: 'wifi' },
    { name: 'Cicilan', type: 'expense', color: '#B91C1C', icon: 'credit_card' },
    { name: 'Langganan', type: 'expense', color: '#7C3AED', icon: 'subscriptions' },
    { name: 'Lainnya', type: 'expense', color: '#64748B', icon: 'category' }
  ]
};

function normalizeSpreadsheetId(raw) {
  if (!raw) return '';
  var cleaned = String(raw).trim().replace(/^["']|["']$/g, '').trim();
  var urlMatch = /\/spreadsheets\/d\/([a-zA-Z0-9-_]+)/.exec(cleaned);
  if (urlMatch && urlMatch[1]) {
    return urlMatch[1];
  }
  return cleaned;
}

/**
 * Mengambil nilai konfigurasi dari PropertiesService.
 */
function getScriptConfig() {
  var props = PropertiesService.getScriptProperties();
  var allowedEmail = (props.getProperty('ALLOWED_EMAIL') || '').trim();
  var clientIdsRaw = (props.getProperty('GOOGLE_CLIENT_ID') || '').trim();
  var spreadsheetId = normalizeSpreadsheetId(props.getProperty('SPREADSHEET_ID') || '');
  var backupFolderId = (props.getProperty('BACKUP_FOLDER_ID') || '').trim();

  var allowedClientIds = clientIdsRaw
    ? clientIdsRaw.split(',').map(function(id) { return id.trim(); }).filter(Boolean)
    : [];

  return {
    allowedEmail: allowedEmail,
    allowedClientIds: allowedClientIds,
    spreadsheetId: spreadsheetId,
    backupFolderId: backupFolderId
  };
}
