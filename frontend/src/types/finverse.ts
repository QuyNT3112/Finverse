// FINVERSE API types

export type TransactionType = 'INCOME' | 'EXPENSE' | 'TRANSFER';
export type TransactionStatus = 'DRAFT' | 'CONFIRMED';
export type LogType = 'CHAT' | 'ALERT';
export type WalletType = 'CASH' | 'BANK' | 'EWALLET' | 'CREDIT_CARD';

export interface User {
  userId: number;
  email: string;
  fullName: string;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  userId: number;
  email: string;
  fullName: string;
  createdAt: string;
}

export interface Category {
  categoryId: number;
  name: string;
  type: TransactionType;
  icon: string;
}

export interface Transaction {
  txId: number;
  txDate: string;
  amount: number;
  type: TransactionType;
  note: string;
  status: TransactionStatus;
  aiConfidence: number | null;
  isDuplicateWarning: boolean;
  categoryId: number | null;
  categoryName: string | null;
  categoryIcon: string | null;
  batchId: number | null;
  walletId: number | null;
  walletName: string | null;
  walletIcon: string | null;
  targetWalletId: number | null;
  targetWalletName: string | null;
  tags?: TagRef[];
}

export interface TagRef {
  tagId: number;
  name: string;
  color: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface CreateTransactionPayload {
  txDate: string;
  amount: number;
  type: TransactionType;
  note: string;
  categoryId?: number | null;
  walletId?: number | null;
  tagIds?: number[];
}

export interface AiLogAlert {
  logId: number;
  logType: LogType;
  promptOrTrigger: string;
  responseContent: string;
  createdAt: string;
}

export type FileType = 'CSV' | 'XLSX' | 'IMAGE' | 'PDF';
export type BatchStatus = 'PROCESSING' | 'PENDING_REVIEW' | 'COMPLETED' | 'FAILED';

export interface ImportBatchResponse {
  batchId: number;
  fileName: string;
  fileType: FileType;
  status: BatchStatus;
  uploadedAt: string;
  errorMessage: string | null;
  totalDrafts: number;
  duplicateCount: number;
  lowConfidenceCount: number;
  transactions: Transaction[];
}

export interface DraftItemDecision {
  txId: number;
  action: 'KEEP' | 'DISCARD';
  txDate: string;
  amount: number;
  type: TransactionType;
  note: string;
  categoryId: number | null;
}

export type BudgetStatusLevel = 'SAFE' | 'WARNING' | 'DANGER';

export interface Budget {
  budgetId: number;
  categoryId: number;
  categoryName: string;
  categoryIcon: string;
  periodMonth: string;
  limitAmount: number;
  spentAmount: number;
  usagePercent: number;
  alertThreshold: number;
  statusLevel: BudgetStatusLevel;
  alertTriggered: boolean;
  projectedSpent: number;
  estimatedDaysToLimit: number | null;
}

export interface CreateBudgetPayload {
  categoryId: number;
  periodMonth: string;
  limitAmount: number;
  alertThreshold: number;
}

export interface SavingGoal {
  goalId: number;
  goalName: string;
  targetAmount: number;
  currentAmount: number;
  remainingAmount: number;
  progressPercent: number;
  deadline: string;
  remainingMonths: number;
  monthlyRequiredAmount: number;
  completed: boolean;
}

export interface CreateSavingGoalPayload {
  goalName: string;
  targetAmount: number;
  currentAmount: number;
  deadline: string;
}

export interface CategoryBreakdownItem {
  categoryId: number | null;
  categoryName: string;
  categoryIcon: string;
  amount: number;
  percentage: number;
}

export interface MonthlyComparisonItem {
  month: string;
  income: number;
  expense: number;
}

export interface TopExpenseItem {
  txId: number;
  txDate: string;
  amount: number;
  note: string;
  categoryName: string;
  categoryIcon: string;
}

export interface Wallet {
  walletId: number;
  name: string;
  walletType: WalletType;
  balance: number;
  icon: string;
  isDefault: boolean;
  creditLimit?: number | null;
  statementDay?: number | null;
  dueDay?: number | null;
  creditUsed?: number;
  utilizationPercent?: number;
  creditAlert?: boolean;
  createdAt: string;
}

export interface WalletSummary {
  totalNetWorth: number;
  wallets: Wallet[];
}

export interface RecurringRule {
  ruleId: number;
  title: string;
  amount: number;
  type: TransactionType;
  dayOfMonth: number;
  active: boolean;
  lastGeneratedMonth: string | null;
  categoryId: number | null;
  categoryName: string | null;
  categoryIcon: string | null;
  walletId: number | null;
  walletName: string | null;
}

export interface HealthScore {
  periodMonth: string;
  score: number;
  grade: string;
  savingsRate: number;
  budgetsWithinLimit: number;
  totalBudgets: number;
  advice: string;
}

export interface DashboardSummary {
  periodMonth: string;
  totalIncome: number;
  totalExpense: number;
  balance: number;
  prevIncome: number;
  prevExpense: number;
  incomeChangePct: number;
  expenseChangePct: number;
  savingsRate: number;
  projectedExpense: number;
  totalNetWorth: number;
  wallets: Wallet[];
  topExpenses: TopExpenseItem[];
  expenseByCategory: CategoryBreakdownItem[];
  monthlyComparison: MonthlyComparisonItem[];
  budgetAlerts: Budget[];
}

export interface AiChatResponse {
  logId: number;
  periodMonth: string;
  question: string;
  answer: string;
  dataAvailable: boolean;
  usedGemini: boolean;
  createdAt: string;
}

// ── Debt / Loan ──────────────────────────────────────────────────────
export type DebtType = 'DEBT' | 'LOAN';
export type DebtStatus = 'ACTIVE' | 'PAID';

export interface DebtLoan {
  debtId: number;
  type: DebtType;
  counterpartyName: string;
  principalAmount: number;
  remainingAmount: number;
  paidAmount: number;
  progressPercent: number;
  interestRate: number;
  startDate: string;
  dueDate: string | null;
  daysUntilDue: number | null;
  overdue: boolean;
  installmentMonths: number | null;
  monthlyPayment: number | null;
  status: DebtStatus;
  note: string | null;
  walletId: number | null;
  walletName: string | null;
  createdAt: string;
}

export interface DebtLoanSummary {
  totalDebtRemaining: number;
  totalLoanRemaining: number;
  netDebtPosition: number;
  overdueCount: number;
  dueSoonCount: number;
  items: DebtLoan[];
}

// ── Investment Portfolio ─────────────────────────────────────────────
export type AssetType = 'GOLD' | 'STOCK' | 'TERM_DEPOSIT' | 'CRYPTO' | 'REAL_ESTATE' | 'OTHER';

export interface InvestmentAsset {
  assetId: number;
  name: string;
  assetType: AssetType;
  quantity: number;
  unit: string | null;
  costBasis: number;
  currentValue: number;
  unrealizedPnl: number;
  pnlPercent: number;
  annualInterestRate: number | null;
  startDate: string | null;
  maturityDate: string | null;
  projectedMaturityValue: number | null;
  note: string | null;
  updatedAt: string;
}

export interface InvestmentSummary {
  liquidCashNetWorth: number;
  totalCostBasis: number;
  totalInvestmentValue: number;
  totalUnrealizedPnl: number;
  totalPnlPercent: number;
  totalDebtRemaining: number;
  totalLoanRemaining: number;
  overallNetWorth: number;
  assets: InvestmentAsset[];
}

// ── Tags & Campaigns ─────────────────────────────────────────────────
export interface TagItem {
  tagId: number;
  name: string;
  color: string;
  campaignName: string | null;
  budgetAmount: number | null;
  startDate: string | null;
  endDate: string | null;
  totalIncome: number;
  totalExpense: number;
  transactionCount: number;
}

// ── Bank Webhook / Email Sync ────────────────────────────────────────
export type WebhookProvider = 'SEPAY' | 'CASSO' | 'GMAIL_IMAP' | 'CUSTOM';

export interface WebhookConfig {
  configId: number;
  provider: WebhookProvider;
  name: string;
  webhookSecret: string;
  webhookUrl: string;
  targetWalletId: number | null;
  targetWalletName: string | null;
  isActive: boolean;
  syncedCount: number;
  lastSyncedAt: string | null;
  imapHost?: string | null;
  imapEmail?: string | null;
  imapSenderFilter?: string | null;
  hasImapCredentials?: boolean;
  createdAt: string;
}

// ── Shared Wallets / Splitwise + RBAC ────────────────────────────────
export type GroupRole = 'OWNER' | 'EDITOR' | 'VIEWER';
export type SplitMode = 'EQUAL' | 'PERCENTAGE' | 'EXACT';

export interface SharedGroupMember {
  userId: number;
  fullName: string;
  email: string;
  role: GroupRole;
}

export interface SharedMemberBalance {
  userId: number;
  fullName: string;
  netBalance: number;
}

export interface SharedSettlement {
  fromUserId: number;
  fromName: string;
  toUserId: number;
  toName: string;
  amount: number;
}

export interface SharedExpenseSplit {
  userId: number;
  fullName: string;
  shareAmount: number;
  percentage: number | null;
}

export interface SharedExpense {
  expenseId: number;
  paidByUserId: number;
  paidByName: string;
  description: string;
  totalAmount: number;
  splitMode: SplitMode;
  expenseDate: string;
  isSettlement: boolean;
  splits: SharedExpenseSplit[];
}

export interface SharedGroup {
  groupId: number;
  name: string;
  description: string | null;
  linkedWalletId: number | null;
  linkedWalletName: string | null;
  linkedWalletBalance: number | null;
  myRole: GroupRole;
  totalGroupSpent: number;
  members: SharedGroupMember[];
  balances: SharedMemberBalance[];
  settlements: SharedSettlement[];
  expenses: SharedExpense[];
  createdAt: string;
}
