// FINVERSE API types

export type TransactionType = 'INCOME' | 'EXPENSE';
export type TransactionStatus = 'DRAFT' | 'CONFIRMED';
export type LogType = 'CHAT' | 'ALERT';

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

export interface DashboardSummary {
  periodMonth: string;
  totalIncome: number;
  totalExpense: number;
  balance: number;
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
