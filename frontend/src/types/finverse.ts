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
