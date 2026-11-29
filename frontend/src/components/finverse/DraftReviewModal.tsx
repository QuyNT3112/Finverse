import { useState } from 'react';
import { AlertTriangle, CheckCircle2, Sparkles, X, Trash2 } from 'lucide-react';
import api from '../../services/finverseApi';
import type {
  Category,
  DraftItemDecision,
  ImportBatchResponse,
  Transaction,
  TransactionType,
} from '../../types/finverse';

interface DraftReviewModalProps {
  batch: ImportBatchResponse;
  categories: Category[];
  onClose: () => void;
  onConfirmed: () => void;
}

interface EditableDraft extends DraftItemDecision {
  aiConfidence: number | null;
  isDuplicateWarning: boolean;
}

export default function DraftReviewModal({
  batch,
  categories,
  onClose,
  onConfirmed,
}: DraftReviewModalProps) {
  const [items, setItems] = useState<EditableDraft[]>(() =>
    batch.transactions.map((tx: Transaction) => ({
      txId: tx.txId,
      action: 'KEEP',
      txDate: tx.txDate,
      amount: tx.amount,
      type: tx.type,
      note: tx.note || '',
      categoryId: tx.categoryId,
      aiConfidence: tx.aiConfidence,
      isDuplicateWarning: tx.isDuplicateWarning,
    }))
  );
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const updateItem = (txId: number, patch: Partial<EditableDraft>) => {
    setItems((prev) =>
      prev.map((item) => (item.txId === txId ? { ...item, ...patch } : item))
    );
  };

  const keptCount = items.filter((i) => i.action === 'KEEP').length;

  const handleConfirmAll = async () => {
    setSubmitting(true);
    setError('');
    try {
      const payload = {
        items: items.map(({ txId, action, txDate, amount, type, note, categoryId }) => ({
          txId,
          action,
          txDate,
          amount,
          type,
          note,
          categoryId,
        })),
      };
      await api.post(`/files/batches/${batch.batchId}/confirm`, payload);
      onConfirmed();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Không thể xác nhận lưu giao dịch nháp');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDiscardBatch = async () => {
    if (!confirm('Hủy toàn bộ các giao dịch nháp trong lô này?')) return;
    setSubmitting(true);
    try {
      await api.delete(`/files/batches/${batch.batchId}`);
      onConfirmed();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Không thể hủy lô giao dịch');
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4">
      <div className="bg-white rounded-xl shadow-xl w-full max-w-5xl max-h-[90vh] flex flex-col">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
          <div>
            <h2 className="text-lg font-semibold text-gray-900">
              Rà soát giao dịch nháp (DRAFT)
            </h2>
            <p className="text-xs text-gray-500 mt-0.5">
              Tệp: <span className="font-medium text-gray-700">{batch.fileName}</span> •{' '}
              {items.length} dòng trích xuất
            </p>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 text-gray-400 hover:text-gray-600 rounded-lg hover:bg-gray-100"
          >
            <X size={18} />
          </button>
        </div>

        {/* Summary Banners */}
        <div className="px-6 py-3 bg-gray-50 border-b border-gray-200 flex flex-wrap gap-3 text-xs">
          <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-indigo-50 text-indigo-700 font-medium">
            <Sparkles size={13} />
            AI đã phân loại {items.filter((i) => i.categoryId !== null).length}/{items.length} dòng
          </span>
          {batch.duplicateCount > 0 && (
            <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-amber-100 text-amber-800 font-medium">
              <AlertTriangle size={13} />
              {batch.duplicateCount} dòng nghi ngờ trùng lặp
            </span>
          )}
          {batch.lowConfidenceCount > 0 && (
            <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-orange-100 text-orange-800 font-medium">
              <AlertTriangle size={13} />
              {batch.lowConfidenceCount} dòng độ tin cậy &lt; 75% (cần kiểm tra)
            </span>
          )}
        </div>

        {error && (
          <div className="mx-6 mt-3 px-3 py-2 bg-red-50 border border-red-200 text-red-700 text-sm rounded-lg">
            {error}
          </div>
        )}

        {/* Table */}
        <div className="flex-1 overflow-auto px-6 py-3">
          <table className="w-full text-sm border-collapse">
            <thead className="bg-gray-50 text-gray-500 text-xs uppercase sticky top-0">
              <tr>
                <th className="px-2 py-2.5 text-left">Hành động</th>
                <th className="px-2 py-2.5 text-left">Ngày</th>
                <th className="px-2 py-2.5 text-left">Loại</th>
                <th className="px-2 py-2.5 text-right">Số tiền</th>
                <th className="px-2 py-2.5 text-left">Nội dung</th>
                <th className="px-2 py-2.5 text-left">Danh mục (AI)</th>
                <th className="px-2 py-2.5 text-center">Tin cậy</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {items.map((item) => {
                const isLowConf = item.aiConfidence === null || item.aiConfidence < 0.75;
                const filteredCats = categories.filter((c) => c.type === item.type);
                const rowBg =
                  item.action === 'DISCARD'
                    ? 'bg-gray-50 opacity-55'
                    : item.isDuplicateWarning
                    ? 'bg-amber-50'
                    : isLowConf
                    ? 'bg-orange-50/40'
                    : 'bg-white';

                return (
                  <tr key={item.txId} className={rowBg}>
                    <td className="px-2 py-2 whitespace-nowrap">
                      <select
                        value={item.action}
                        onChange={(e) =>
                          updateItem(item.txId, {
                            action: e.target.value as 'KEEP' | 'DISCARD',
                          })
                        }
                        className={`text-xs font-medium rounded-md px-2 py-1 border ${
                          item.action === 'KEEP'
                            ? 'border-green-300 bg-green-50 text-green-700'
                            : 'border-gray-300 bg-gray-100 text-gray-600'
                        }`}
                      >
                        <option value="KEEP">Giữ lại</option>
                        <option value="DISCARD">Bỏ qua</option>
                      </select>
                    </td>
                    <td className="px-2 py-2">
                      <input
                        type="date"
                        value={item.txDate}
                        disabled={item.action === 'DISCARD'}
                        onChange={(e) => updateItem(item.txId, { txDate: e.target.value })}
                        className="border border-gray-300 rounded px-2 py-1 text-xs w-32"
                      />
                    </td>
                    <td className="px-2 py-2">
                      <select
                        value={item.type}
                        disabled={item.action === 'DISCARD'}
                        onChange={(e) =>
                          updateItem(item.txId, {
                            type: e.target.value as TransactionType,
                            categoryId: null,
                          })
                        }
                        className="border border-gray-300 rounded px-2 py-1 text-xs"
                      >
                        <option value="EXPENSE">Chi</option>
                        <option value="INCOME">Thu</option>
                      </select>
                    </td>
                    <td className="px-2 py-2">
                      <input
                        type="number"
                        min="1"
                        value={item.amount}
                        disabled={item.action === 'DISCARD'}
                        onChange={(e) =>
                          updateItem(item.txId, { amount: Number(e.target.value) })
                        }
                        className="border border-gray-300 rounded px-2 py-1 text-xs text-right w-28"
                      />
                    </td>
                    <td className="px-2 py-2">
                      <div className="flex flex-col gap-1">
                        <input
                          type="text"
                          value={item.note}
                          disabled={item.action === 'DISCARD'}
                          onChange={(e) => updateItem(item.txId, { note: e.target.value })}
                          className="border border-gray-300 rounded px-2 py-1 text-xs w-full min-w-44"
                        />
                        {item.isDuplicateWarning && (
                          <span className="inline-flex items-center gap-1 text-[11px] text-amber-800 font-medium">
                            <AlertTriangle size={11} /> Nghi ngờ trùng giao dịch đã lưu
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="px-2 py-2">
                      <select
                        value={item.categoryId ?? ''}
                        disabled={item.action === 'DISCARD'}
                        onChange={(e) =>
                          updateItem(item.txId, {
                            categoryId: e.target.value ? Number(e.target.value) : null,
                          })
                        }
                        className="border border-gray-300 rounded px-2 py-1 text-xs w-40"
                      >
                        <option value="">— Chọn danh mục —</option>
                        {filteredCats.map((c) => (
                          <option key={c.categoryId} value={c.categoryId}>
                            {c.icon} {c.name}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td className="px-2 py-2 text-center whitespace-nowrap">
                      {item.aiConfidence !== null ? (
                        <span
                          className={`text-xs px-2 py-0.5 rounded-full font-medium ${
                            isLowConf
                              ? 'bg-orange-100 text-orange-700'
                              : 'bg-green-100 text-green-700'
                          }`}
                        >
                          {Math.round(item.aiConfidence * 100)}%
                        </span>
                      ) : (
                        <span className="text-xs text-gray-400">—</span>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        {/* Footer */}
        <div className="flex items-center justify-between px-6 py-4 border-t border-gray-200 bg-gray-50 rounded-b-xl">
          <button
            type="button"
            onClick={handleDiscardBatch}
            disabled={submitting}
            className="inline-flex items-center gap-1.5 text-sm text-red-600 hover:text-red-700 disabled:opacity-50"
          >
            <Trash2 size={15} /> Hủy bỏ lô này
          </button>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="px-4 py-2 border border-gray-300 text-gray-700 rounded-lg text-sm hover:bg-white"
            >
              Để sau
            </button>
            <button
              type="button"
              onClick={handleConfirmAll}
              disabled={submitting}
              className="inline-flex items-center gap-1.5 px-4 py-2 bg-indigo-600 text-white rounded-lg text-sm font-medium hover:bg-indigo-700 disabled:opacity-50"
            >
              <CheckCircle2 size={16} />
              {submitting ? 'Đang lưu...' : `Xác nhận lưu tất cả (${keptCount})`}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
