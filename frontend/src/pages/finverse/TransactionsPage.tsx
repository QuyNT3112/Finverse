import { useEffect, useState, useCallback, useRef } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  Plus,
  Search,
  Trash2,
  Pencil,
  ChevronLeft,
  ChevronRight,
  Upload,
  Download,
  FileSpreadsheet,
  SlidersHorizontal,
  Repeat,
  Tag,
  History,
  Scissors,
  Check,
  ArrowLeftRight,
  Landmark,
  Hash,
  Webhook,
} from 'lucide-react';
import api from '../../services/finverseApi';
import type {
  Transaction,
  Category,
  PageResponse,
  CreateTransactionPayload,
  ImportBatchResponse,
  Wallet,
  WalletSummary,
  RecurringRule,
  TransactionType,
  TagItem,
} from '../../types/finverse';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import DraftReviewModal from '../../components/finverse/DraftReviewModal';
import WalletsPage from './WalletsPage';
import TagsPage from './TagsPage';
import WebhooksPage from './WebhooksPage';

type TransactionTab = 'list' | 'wallets' | 'tags' | 'webhooks';

const SUB_TABS: { key: TransactionTab; label: string; Icon: typeof ArrowLeftRight }[] = [
  { key: 'list', label: 'Danh sách giao dịch', Icon: ArrowLeftRight },
  { key: 'wallets', label: 'Đa ví', Icon: Landmark },
  { key: 'tags', label: 'Thẻ & Sự kiện', Icon: Hash },
  { key: 'webhooks', label: 'Đồng bộ Bank', Icon: Webhook },
];

const TYPES = [
  { value: '', label: 'Tất cả' },
  { value: 'INCOME', label: 'Thu' },
  { value: 'EXPENSE', label: 'Chi' },
];

const STATUSES = [
  { value: '', label: 'Tất cả' },
  { value: 'CONFIRMED', label: 'Đã xác nhận' },
  { value: 'DRAFT', label: 'Nháp' },
];

const formatCurrency = (n: number) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n);

const emptyForm: CreateTransactionPayload = {
  txDate: new Date().toISOString().slice(0, 10),
  amount: 0,
  type: 'EXPENSE',
  note: '',
  categoryId: undefined,
};

export default function TransactionsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const rawTab = searchParams.get('tab');
  const activeTab: TransactionTab =
    rawTab === 'wallets' || rawTab === 'tags' || rawTab === 'webhooks' ? rawTab : 'list';

  const handleTabChange = (tab: TransactionTab) => {
    if (tab === 'list') {
      setSearchParams({});
    } else {
      setSearchParams({ tab });
    }
  };

  const [transactions, setTransactions] = useState<Transaction[]>([]);
  const [categories, setCategories] = useState<Category[]>([]);
  const [totalPages, setTotalPages] = useState(1);
  const [page, setPage] = useState(0);
  const [filters, setFilters] = useState({
    keyword: '',
    type: '',
    status: 'CONFIRMED',
    categoryId: '',
    tagId: '',
    from: '',
    to: '',
  });
  const [tags, setTags] = useState<TagItem[]>([]);
  const [showModal, setShowModal] = useState(false);
  const [editTx, setEditTx] = useState<Transaction | null>(null);
  const [form, setForm] = useState<CreateTransactionPayload>(emptyForm);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  // Smart import & Draft Review state
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const [dragging, setDragging] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState('');
  const [showMapping, setShowMapping] = useState(false);
  const [colMapping, setColMapping] = useState({
    dateColumn: '',
    amountColumn: '',
    noteColumn: '',
    typeColumn: '',
  });
  const [activeBatch, setActiveBatch] = useState<ImportBatchResponse | null>(null);
  const [pendingBatches, setPendingBatches] = useState<ImportBatchResponse[]>([]);
  const [allBatches, setAllBatches] = useState<ImportBatchResponse[]>([]);
  const [wallets, setWallets] = useState<Wallet[]>([]);
  const [recurringRules, setRecurringRules] = useState<RecurringRule[]>([]);

  // Extended modals
  const [showCatModal, setShowCatModal] = useState(false);
  const [newCatName, setNewCatName] = useState('');
  const [newCatType, setNewCatType] = useState<TransactionType>('EXPENSE');
  const [newCatIcon, setNewCatIcon] = useState('📌');

  const [showRecurringModal, setShowRecurringModal] = useState(false);
  const [recForm, setRecForm] = useState({
    title: '',
    amount: '',
    type: 'EXPENSE' as TransactionType,
    dayOfMonth: '1',
    categoryId: '',
    walletId: '',
  });

  const [showBatchesModal, setShowBatchesModal] = useState(false);
  const [splitTx, setSplitTx] = useState<Transaction | null>(null);
  const [splitParts, setSplitParts] = useState<Array<{ amount: string; categoryId: string; note: string }>>([]);

  const fetchWallets = useCallback(async () => {
    try {
      const { data } = await api.get<WalletSummary>('/wallets');
      setWallets(data.wallets);
    } catch { /* ignore */ }
  }, []);

  const fetchRecurring = useCallback(async () => {
    try {
      const { data } = await api.get<RecurringRule[]>('/recurring');
      setRecurringRules(data);
    } catch { /* ignore */ }
  }, []);

  const fetchPendingBatches = useCallback(async () => {
    try {
      const { data } = await api.get<ImportBatchResponse[]>('/files/batches');
      setAllBatches(data);
      setPendingBatches(data.filter((b) => b.status === 'PENDING_REVIEW' && b.totalDrafts > 0));
    } catch {
      // Ignore silent background fetch failure
    }
  }, []);

  const fetchTransactions = useCallback(async () => {
    setLoading(true);
    try {
      const params: Record<string, any> = { page, size: 20 };
      if (filters.keyword) params.keyword = filters.keyword;
      if (filters.type) params.type = filters.type;
      if (filters.status) params.status = filters.status;
      if (filters.categoryId) params.categoryId = filters.categoryId;
      if (filters.tagId) params.tagId = filters.tagId;
      if (filters.from) params.from = filters.from;
      if (filters.to) params.to = filters.to;
      const { data } = await api.get<PageResponse<Transaction>>('/transactions', { params });
      setTransactions(data.content);
      setTotalPages(data.totalPages);
    } catch {
      setError('Không thể tải danh sách giao dịch');
    } finally {
      setLoading(false);
    }
  }, [page, filters]);

  useEffect(() => {
    fetchTransactions();
  }, [fetchTransactions]);

  useEffect(() => {
    api.get<Category[]>('/categories').then(({ data }) => setCategories(data));
    api.get<TagItem[]>('/tags').then(({ data }) => setTags(data)).catch(() => {});
    fetchPendingBatches();
    fetchWallets();
    fetchRecurring();
  }, [fetchPendingBatches, fetchWallets, fetchRecurring]);

  useEffect(() => {
    if (activeTab === 'list') {
      api.get<TagItem[]>('/tags').then(({ data }) => setTags(data)).catch(() => {});
      fetchWallets();
      fetchPendingBatches();
    }
  }, [activeTab, fetchWallets, fetchPendingBatches]);

  const handleExportCsv = () => {
    const header = ['Ngày', 'Loại', 'Danh mục', 'Ví', 'Nội dung', 'Số tiền', 'Trạng thái'];
    const rows = transactions.map((t) => [
      t.txDate,
      t.type,
      t.categoryName || '',
      t.walletName || '',
      `"${(t.note || '').replace(/"/g, '""')}"`,
      t.amount,
      t.status,
    ]);
    const csv = '\uFEFF' + [header.join(','), ...rows.map((r) => r.join(','))].join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `finverse_transactions_${new Date().toISOString().slice(0, 10)}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleCreateCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newCatName.trim()) return;
    await api.post('/categories', { name: newCatName.trim(), type: newCatType, icon: newCatIcon || '📌' });
    setNewCatName('');
    const { data } = await api.get<Category[]>('/categories');
    setCategories(data);
  };

  const handleDeleteCategory = async (id: number) => {
    await api.delete(`/categories/${id}`);
    const { data } = await api.get<Category[]>('/categories');
    setCategories(data);
  };

  const handleCreateRecurring = async (e: React.FormEvent) => {
    e.preventDefault();
    await api.post('/recurring', {
      title: recForm.title,
      amount: Number(recForm.amount),
      type: recForm.type,
      dayOfMonth: Number(recForm.dayOfMonth),
      categoryId: recForm.categoryId ? Number(recForm.categoryId) : null,
      walletId: recForm.walletId ? Number(recForm.walletId) : null,
    });
    setRecForm({ title: '', amount: '', type: 'EXPENSE', dayOfMonth: '1', categoryId: '', walletId: '' });
    fetchRecurring();
  };

  const handleGenerateRecurring = async () => {
    const { data } = await api.post<Transaction[]>('/recurring/generate-due');
    fetchRecurring();
    fetchTransactions();
    alert(data.length > 0 ? `Đã tạo ${data.length} giao dịch Nháp định kỳ!` : 'Không có khoản định kỳ nào đến hạn hôm nay.');
  };

  const openSplit = (tx: Transaction) => {
    const half = Math.floor(tx.amount / 2);
    setSplitTx(tx);
    setSplitParts([
      { amount: String(half), categoryId: tx.categoryId ? String(tx.categoryId) : '', note: `${tx.note} (Phần 1)` },
      { amount: String(tx.amount - half), categoryId: tx.categoryId ? String(tx.categoryId) : '', note: `${tx.note} (Phần 2)` },
    ]);
  };

  const handleSplitSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!splitTx) return;
    await api.post(`/transactions/${splitTx.txId}/split`, {
      parts: splitParts.map((p) => ({
        amount: Number(p.amount),
        categoryId: p.categoryId ? Number(p.categoryId) : null,
        note: p.note,
      })),
    });
    setSplitTx(null);
    fetchTransactions();
  };

  const handleFileUpload = async (file: File) => {
    setUploadError('');
    setUploading(true);
    try {
      const formData = new FormData();
      formData.append('file', file);
      if (colMapping.dateColumn.trim()) formData.append('dateColumn', colMapping.dateColumn.trim());
      if (colMapping.amountColumn.trim()) formData.append('amountColumn', colMapping.amountColumn.trim());
      if (colMapping.noteColumn.trim()) formData.append('noteColumn', colMapping.noteColumn.trim());
      if (colMapping.typeColumn.trim()) formData.append('typeColumn', colMapping.typeColumn.trim());

      const { data } = await api.post<ImportBatchResponse>('/files/upload', formData, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      setActiveBatch(data);
      fetchPendingBatches();
    } catch (err: any) {
      setUploadError(
        err.response?.data?.message || 'Không thể xử lý tệp tải lên. Vui lòng kiểm tra định dạng tệp.'
      );
    } finally {
      setUploading(false);
      if (fileInputRef.current) fileInputRef.current.value = '';
    }
  };

  const handleDownloadTemplate = async () => {
    try {
      const { data } = await api.get('/files/template', { responseType: 'blob' });
      const url = window.URL.createObjectURL(new Blob([data]));
      const link = document.createElement('a');
      link.href = url;
      link.setAttribute('download', 'template_finverse.csv');
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(url);
    } catch {
      setUploadError('Không thể tải tệp CSV mẫu');
    }
  };

  const openCreate = () => { setEditTx(null); setForm(emptyForm); setShowModal(true); };
  const openEdit = (tx: Transaction) => {
    setEditTx(tx);
    setForm({
      txDate: tx.txDate,
      amount: tx.amount,
      type: tx.type,
      note: tx.note || '',
      categoryId: tx.categoryId ?? undefined,
      walletId: tx.walletId ?? undefined,
      tagIds: tx.tags ? tx.tags.map(t => t.tagId) : [],
    });
    setShowModal(true);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      if (editTx) {
        await api.put(`/transactions/${editTx.txId}`, form);
      } else {
        await api.post('/transactions', form);
      }
      setShowModal(false);
      fetchTransactions();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Lỗi khi lưu giao dịch');
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Xóa giao dịch này?')) return;
    await api.delete(`/transactions/${id}`);
    fetchTransactions();
  };

  const filteredCategories = categories.filter(c => !form.type || c.type === form.type);

  return (
    <FinverseLayout>
      {/* Sub-tabs navigation */}
      <div className="mb-5 bg-white border border-gray-200 rounded-xl p-1 flex items-center gap-1 overflow-x-auto">
        {SUB_TABS.map(({ key, label, Icon }) => {
          const isActive = activeTab === key;
          return (
            <button
              key={key}
              type="button"
              onClick={() => handleTabChange(key)}
              className={`flex items-center gap-2 px-3.5 py-2 rounded-lg text-sm font-medium whitespace-nowrap transition-colors ${
                isActive
                  ? 'bg-indigo-600 text-white shadow-sm'
                  : 'text-gray-600 hover:bg-gray-100 hover:text-gray-900'
              }`}
            >
              <Icon size={16} />
              <span>{label}</span>
            </button>
          );
        })}
      </div>

      {activeTab === 'wallets' && <WalletsPage embedded />}
      {activeTab === 'tags' && <TagsPage embedded />}
      {activeTab === 'webhooks' && <WebhooksPage embedded />}

      <div className={activeTab === 'list' ? 'space-y-4' : 'hidden'}>
        {/* Header */}
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h1 className="text-xl font-semibold text-gray-900">Quản lý Giao dịch & Nhập liệu thông minh</h1>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={handleExportCsv}
              className="flex items-center gap-1.5 border border-gray-300 bg-white text-gray-700 px-3 py-1.5 rounded-lg text-sm hover:bg-gray-50 transition-colors"
            >
              <Download size={15} /> Xuất CSV
            </button>
            <button
              type="button"
              onClick={() => setShowCatModal(true)}
              className="flex items-center gap-1.5 border border-gray-300 bg-white text-gray-700 px-3 py-1.5 rounded-lg text-sm hover:bg-gray-50 transition-colors"
            >
              <Tag size={15} /> Danh mục
            </button>
            <button
              type="button"
              onClick={() => setShowRecurringModal(true)}
              className="flex items-center gap-1.5 border border-gray-300 bg-white text-gray-700 px-3 py-1.5 rounded-lg text-sm hover:bg-gray-50 transition-colors"
            >
              <Repeat size={15} /> Định kỳ
            </button>
            <button
              type="button"
              onClick={() => setShowBatchesModal(true)}
              className="flex items-center gap-1.5 border border-gray-300 bg-white text-gray-700 px-3 py-1.5 rounded-lg text-sm hover:bg-gray-50 transition-colors"
            >
              <History size={15} /> Lịch sử Import
            </button>
            <button
              type="button"
              onClick={handleDownloadTemplate}
              className="flex items-center gap-1.5 border border-gray-300 bg-white text-gray-700 px-3 py-1.5 rounded-lg text-sm hover:bg-gray-50 transition-colors"
            >
              <Download size={15} /> Tải CSV mẫu
            </button>
            <button
              onClick={openCreate}
              className="flex items-center gap-1.5 bg-indigo-600 text-white px-3 py-1.5 rounded-lg text-sm hover:bg-indigo-700 transition-colors"
            >
              <Plus size={16} /> Thêm giao dịch
            </button>
          </div>
        </div>

        {/* Smart File Import Dropzone */}
        <div className="bg-white rounded-xl border border-gray-200 p-4 space-y-3">
          <div
            onDragOver={(e) => {
              e.preventDefault();
              setDragging(true);
            }}
            onDragLeave={() => setDragging(false)}
            onDrop={(e) => {
              e.preventDefault();
              setDragging(false);
              const file = e.dataTransfer.files?.[0];
              if (file) handleFileUpload(file);
            }}
            onClick={() => !uploading && fileInputRef.current?.click()}
            className={`border-2 border-dashed rounded-xl p-5 text-center cursor-pointer transition-colors ${
              dragging
                ? 'border-indigo-500 bg-indigo-50'
                : 'border-gray-300 hover:border-indigo-400 hover:bg-gray-50'
            }`}
          >
            <input
              ref={fileInputRef}
              type="file"
              accept=".csv,.xlsx,.xls,.jpg,.jpeg,.png,.pdf"
              className="hidden"
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) handleFileUpload(file);
              }}
            />
            <Upload size={22} className="mx-auto text-indigo-600 mb-2" />
            <p className="text-sm font-medium text-gray-800">
              {uploading
                ? 'Đang trích xuất & phân loại giao dịch bằng AI...'
                : 'Kéo thả hoặc nhấn để tải lên sao kê / hóa đơn'}
            </p>
            <p className="text-xs text-gray-500 mt-1">
              Hỗ trợ CSV, Excel (.xlsx), ảnh hóa đơn (JPG/PNG) hoặc PDF • Giao dịch mới sẽ ở trạng thái Nháp để bạn duyệt
            </p>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2">
            <button
              type="button"
              onClick={() => setShowMapping((v) => !v)}
              className="inline-flex items-center gap-1.5 text-xs text-gray-600 hover:text-indigo-600"
            >
              <SlidersHorizontal size={13} />
              {showMapping ? 'Ẩn ánh xạ cột CSV/Excel' : 'Tùy chỉnh ánh xạ cột CSV/Excel (tùy chọn)'}
            </button>

            {pendingBatches.length > 0 && (
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-xs text-amber-700 font-medium">Lô nháp chờ duyệt:</span>
                {pendingBatches.map((b) => (
                  <button
                    key={b.batchId}
                    type="button"
                    onClick={() => setActiveBatch(b)}
                    className="inline-flex items-center gap-1 text-xs bg-amber-50 border border-amber-200 text-amber-800 px-2.5 py-1 rounded-full hover:bg-amber-100"
                  >
                    <FileSpreadsheet size={12} /> {b.fileName} ({b.totalDrafts})
                  </button>
                ))}
              </div>
            )}
          </div>

          {showMapping && (
            <div className="grid grid-cols-1 sm:grid-cols-4 gap-2 pt-2 border-t border-gray-100">
              <input
                type="text"
                placeholder="Cột Ngày (vd: Ngày giao dịch)"
                value={colMapping.dateColumn}
                onChange={(e) => setColMapping((m) => ({ ...m, dateColumn: e.target.value }))}
                className="border border-gray-300 rounded-lg px-2.5 py-1.5 text-xs"
              />
              <input
                type="text"
                placeholder="Cột Số tiền (vd: Số tiền)"
                value={colMapping.amountColumn}
                onChange={(e) => setColMapping((m) => ({ ...m, amountColumn: e.target.value }))}
                className="border border-gray-300 rounded-lg px-2.5 py-1.5 text-xs"
              />
              <input
                type="text"
                placeholder="Cột Nội dung (vd: Nội dung)"
                value={colMapping.noteColumn}
                onChange={(e) => setColMapping((m) => ({ ...m, noteColumn: e.target.value }))}
                className="border border-gray-300 rounded-lg px-2.5 py-1.5 text-xs"
              />
              <input
                type="text"
                placeholder="Cột Loại (tùy chọn)"
                value={colMapping.typeColumn}
                onChange={(e) => setColMapping((m) => ({ ...m, typeColumn: e.target.value }))}
                className="border border-gray-300 rounded-lg px-2.5 py-1.5 text-xs"
              />
            </div>
          )}

          {uploadError && (
            <div className="px-3 py-2 bg-red-50 border border-red-200 text-red-700 text-xs rounded-lg">
              {uploadError}
            </div>
          )}
        </div>

        {/* Filters */}
        <div className="bg-white rounded-xl border border-gray-200 p-4 flex flex-wrap gap-3 items-end">
          <div className="flex-1 min-w-48">
            <label className="text-xs text-gray-500 mb-1 block">Tìm kiếm</label>
            <div className="relative">
              <Search size={15} className="absolute left-2.5 top-2.5 text-gray-400" />
              <input
                className="w-full pl-8 pr-3 py-2 border border-gray-300 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                placeholder="Nhập từ khóa..."
                value={filters.keyword}
                onChange={e => setFilters(f => ({ ...f, keyword: e.target.value }))}
              />
            </div>
          </div>
          <div>
            <label className="text-xs text-gray-500 mb-1 block">Loại</label>
            <select
              className="border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
              value={filters.type}
              onChange={e => setFilters(f => ({ ...f, type: e.target.value }))}
            >
              {TYPES.map(t => <option key={t.value} value={t.value}>{t.label}</option>)}
            </select>
          </div>
          <div>
            <label className="text-xs text-gray-500 mb-1 block">Trạng thái</label>
            <select
              className="border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
              value={filters.status}
              onChange={e => setFilters(f => ({ ...f, status: e.target.value }))}
            >
              {STATUSES.map(s => <option key={s.value} value={s.value}>{s.label}</option>)}
            </select>
          </div>
          <div>
            <label className="text-xs text-gray-500 mb-1 block">Danh mục</label>
            <select
              className="border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
              value={filters.categoryId}
              onChange={e => setFilters(f => ({ ...f, categoryId: e.target.value }))}
            >
              <option value="">Tất cả</option>
              {categories.map(c => (
                <option key={c.categoryId} value={c.categoryId}>{c.icon} {c.name}</option>
              ))}
            </select>
          </div>
          {tags.length > 0 && (
            <div>
              <label className="text-xs text-gray-500 mb-1 block">Thẻ / Chiến dịch</label>
              <select
                className="border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                value={filters.tagId}
                onChange={e => setFilters(f => ({ ...f, tagId: e.target.value }))}
              >
                <option value="">Tất cả</option>
                {tags.map(t => (
                  <option key={t.tagId} value={t.tagId}>{t.name}</option>
                ))}
              </select>
            </div>
          )}
          <div>
            <label className="text-xs text-gray-500 mb-1 block">Từ ngày</label>
            <input
              type="date"
              className="border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
              value={filters.from}
              onChange={e => setFilters(f => ({ ...f, from: e.target.value }))}
            />
          </div>
          <div>
            <label className="text-xs text-gray-500 mb-1 block">Đến ngày</label>
            <input
              type="date"
              className="border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
              value={filters.to}
              onChange={e => setFilters(f => ({ ...f, to: e.target.value }))}
            />
          </div>
        </div>

        {/* Error */}
        {error && <div className="text-red-600 text-sm">{error}</div>}

        {/* Table */}
        <div className="bg-white rounded-xl border border-gray-200 overflow-hidden">
          {loading ? (
            <div className="p-8 text-center text-gray-400 text-sm">Đang tải...</div>
          ) : transactions.length === 0 ? (
            <div className="p-8 text-center text-gray-400 text-sm">Không có giao dịch nào</div>
          ) : (
            <table className="w-full text-sm">
              <thead className="bg-gray-50 text-gray-500 text-xs uppercase">
                <tr>
                  <th className="px-4 py-3 text-left">Ngày</th>
                  <th className="px-4 py-3 text-left">Nội dung</th>
                  <th className="px-4 py-3 text-left">Danh mục</th>
                  <th className="px-4 py-3 text-right">Số tiền</th>
                  <th className="px-4 py-3 text-left">Trạng thái</th>
                  <th className="px-4 py-3"></th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {transactions.map(tx => (
                  <tr key={tx.txId} className={tx.isDuplicateWarning ? 'bg-yellow-50' : 'hover:bg-gray-50'}>
                    <td className="px-4 py-3 text-gray-500 whitespace-nowrap">{tx.txDate}</td>
                    <td className="px-4 py-3 text-gray-800">
                      {tx.note || '—'}
                      {tx.tags && tx.tags.length > 0 && (
                        <span className="ml-2 inline-flex flex-wrap gap-1">
                          {tx.tags.map(tg => (
                            <span
                              key={tg.tagId}
                              className="text-[10px] font-semibold px-1.5 py-0.5 rounded-full text-white"
                              style={{ backgroundColor: tg.color || '#6366f1' }}
                            >
                              {tg.name}
                            </span>
                          ))}
                        </span>
                      )}
                      {tx.isDuplicateWarning && (
                        <span className="ml-2 text-xs bg-yellow-100 text-yellow-700 px-1.5 py-0.5 rounded">
                          Trùng lặp
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-gray-500">
                      <div>{tx.categoryIcon} {tx.categoryName || <em className="text-gray-400">Chưa phân loại</em>}</div>
                      {tx.walletName && <div className="text-[11px] text-gray-400">{tx.walletIcon} {tx.walletName}</div>}
                    </td>
                    <td className={`px-4 py-3 text-right font-medium whitespace-nowrap ${
                      tx.type === 'INCOME' ? 'text-green-600' : tx.type === 'TRANSFER' ? 'text-indigo-600' : 'text-red-600'
                    }`}>
                      {tx.type === 'INCOME' ? '+' : tx.type === 'TRANSFER' ? '⇄ ' : '-'}{formatCurrency(tx.amount)}
                    </td>
                    <td className="px-4 py-3">
                      <span className={`text-xs px-2 py-0.5 rounded-full ${
                        tx.status === 'CONFIRMED'
                          ? 'bg-green-100 text-green-700'
                          : 'bg-gray-100 text-gray-600'
                      }`}>
                        {tx.status === 'CONFIRMED' ? 'Đã xác nhận' : 'Nháp'}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-2 justify-end">
                        {tx.status === 'DRAFT' && (
                          <button
                            onClick={async () => { await api.post(`/transactions/${tx.txId}/confirm`); fetchTransactions(); }}
                            className="text-emerald-600 hover:text-emerald-700"
                            title="Xác nhận lưu"
                          >
                            <Check size={15} />
                          </button>
                        )}
                        {tx.type !== 'TRANSFER' && (
                          <button onClick={() => openSplit(tx)} className="text-gray-400 hover:text-amber-600 transition-colors" title="Tách giao dịch">
                            <Scissors size={15} />
                          </button>
                        )}
                        <button onClick={() => openEdit(tx)} className="text-gray-400 hover:text-indigo-600 transition-colors" title="Sửa">
                          <Pencil size={15} />
                        </button>
                        <button onClick={() => handleDelete(tx.txId)} className="text-gray-400 hover:text-red-600 transition-colors" title="Xóa">
                          <Trash2 size={15} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        {/* Pagination */}
        {totalPages > 1 && (
          <div className="flex items-center justify-center gap-2">
            <button
              onClick={() => setPage(p => Math.max(0, p - 1))}
              disabled={page === 0}
              className="p-1 rounded hover:bg-gray-100 disabled:opacity-30"
            >
              <ChevronLeft size={18} />
            </button>
            <span className="text-sm text-gray-600">{page + 1} / {totalPages}</span>
            <button
              onClick={() => setPage(p => Math.min(totalPages - 1, p + 1))}
              disabled={page >= totalPages - 1}
              className="p-1 rounded hover:bg-gray-100 disabled:opacity-30"
            >
              <ChevronRight size={18} />
            </button>
          </div>
        )}
      </div>

      {/* Add/Edit Modal */}
      {showModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 px-4">
          <div className="bg-white rounded-xl shadow-lg w-full max-w-md p-6">
            <h2 className="text-base font-semibold text-gray-900 mb-4">
              {editTx ? 'Chỉnh sửa giao dịch' : 'Thêm giao dịch mới'}
            </h2>
            <form onSubmit={handleSubmit} className="space-y-3">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="text-xs text-gray-600 mb-1 block">Ngày giao dịch</label>
                  <input
                    type="date"
                    value={form.txDate}
                    onChange={e => setForm(f => ({ ...f, txDate: e.target.value }))}
                    required
                    className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                  />
                </div>
                <div>
                  <label className="text-xs text-gray-600 mb-1 block">Loại</label>
                  <select
                    value={form.type}
                    onChange={e => setForm(f => ({ ...f, type: e.target.value as any, categoryId: undefined }))}
                    className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                  >
                    <option value="INCOME">Thu nhập</option>
                    <option value="EXPENSE">Chi tiêu</option>
                  </select>
                </div>
              </div>
              <div>
                <label className="text-xs text-gray-600 mb-1 block">Số tiền (VND)</label>
                <input
                  type="number"
                  min="1"
                  value={form.amount || ''}
                  onChange={e => setForm(f => ({ ...f, amount: Number(e.target.value) }))}
                  required
                  placeholder="0"
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                />
              </div>
              <div>
                <label className="text-xs text-gray-600 mb-1 block">Danh mục</label>
                <select
                  value={form.categoryId ?? ''}
                  onChange={e => setForm(f => ({ ...f, categoryId: e.target.value ? Number(e.target.value) : undefined }))}
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                >
                  <option value="">— Chưa chọn —</option>
                  {filteredCategories.map(c => (
                    <option key={c.categoryId} value={c.categoryId}>{c.icon} {c.name}</option>
                  ))}
                </select>
              </div>
              <div>
                <label className="text-xs text-gray-600 mb-1 block">Ví / Nguồn tiền</label>
                <select
                  value={form.walletId ?? ''}
                  onChange={e => setForm(f => ({ ...f, walletId: e.target.value ? Number(e.target.value) : undefined }))}
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                >
                  <option value="">— Không chọn ví —</option>
                  {wallets.map(w => (
                    <option key={w.walletId} value={w.walletId}>{w.icon} {w.name}</option>
                  ))}
                </select>
              </div>
              <div>
                <label className="text-xs text-gray-600 mb-1 block">Ghi chú</label>
                <input
                  type="text"
                  value={form.note}
                  onChange={e => setForm(f => ({ ...f, note: e.target.value }))}
                  placeholder="Mô tả giao dịch..."
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                />
              </div>
              {tags.length > 0 && (
                <div>
                  <label className="text-xs text-gray-600 mb-1 block">Thẻ / Chiến dịch</label>
                  <div className="flex flex-wrap gap-1.5">
                    {tags.map(tg => {
                      const active = (form.tagIds || []).includes(tg.tagId);
                      return (
                        <button
                          type="button"
                          key={tg.tagId}
                          onClick={() => {
                            const curr = form.tagIds || [];
                            setForm(f => ({
                              ...f,
                              tagIds: active ? curr.filter(id => id !== tg.tagId) : [...curr, tg.tagId],
                            }));
                          }}
                          className={`text-xs px-2.5 py-1 rounded-full border transition ${
                            active ? 'text-white border-transparent' : 'bg-white text-gray-600 border-gray-300'
                          }`}
                          style={active ? { backgroundColor: tg.color || '#6366f1' } : undefined}
                        >
                          {tg.name}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}
              <div className="flex gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowModal(false)}
                  className="flex-1 border border-gray-300 text-gray-700 rounded-lg py-2 text-sm hover:bg-gray-50"
                >
                  Hủy
                </button>
                <button
                  type="submit"
                  className="flex-1 bg-indigo-600 text-white rounded-lg py-2 text-sm font-medium hover:bg-indigo-700"
                >
                  {editTx ? 'Lưu thay đổi' : 'Thêm giao dịch'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
      {/* Draft Review Modal */}
      {activeBatch && (
        <DraftReviewModal
          batch={activeBatch}
          categories={categories}
          onClose={() => setActiveBatch(null)}
          onConfirmed={() => {
            setActiveBatch(null);
            fetchPendingBatches();
            fetchTransactions();
          }}
        />
      )}

      {/* Custom Categories Modal */}
      {showCatModal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
          <div className="bg-white rounded-2xl w-full max-w-md p-6 space-y-4 max-h-[85vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-gray-900">Quản lý Danh mục</h2>
              <button onClick={() => setShowCatModal(false)} className="text-sm text-gray-500">Đóng</button>
            </div>
            <form onSubmit={handleCreateCategory} className="grid grid-cols-4 gap-2">
              <input value={newCatIcon} onChange={e => setNewCatIcon(e.target.value)} className="border rounded-lg px-2 py-1.5 text-sm text-center" placeholder="Icon" />
              <input required value={newCatName} onChange={e => setNewCatName(e.target.value)} className="col-span-2 border rounded-lg px-2.5 py-1.5 text-sm" placeholder="Tên danh mục" />
              <select value={newCatType} onChange={e => setNewCatType(e.target.value as TransactionType)} className="border rounded-lg px-2 py-1.5 text-xs">
                <option value="EXPENSE">Chi</option>
                <option value="INCOME">Thu</option>
              </select>
              <button type="submit" className="col-span-4 bg-indigo-600 text-white rounded-lg py-1.5 text-sm font-medium">Thêm danh mục</button>
            </form>
            <div className="divide-y divide-gray-100">
              {categories.map(c => (
                <div key={c.categoryId} className="py-2 flex items-center justify-between text-sm">
                  <span>{c.icon} {c.name} <span className="text-xs text-gray-400">({c.type === 'INCOME' ? 'Thu' : 'Chi'})</span></span>
                  <button onClick={() => handleDeleteCategory(c.categoryId)} className="text-gray-400 hover:text-rose-600"><Trash2 size={14} /></button>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Recurring Rules Modal */}
      {showRecurringModal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
          <div className="bg-white rounded-2xl w-full max-w-lg p-6 space-y-4 max-h-[85vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-gray-900">Giao dịch định kỳ hàng tháng</h2>
              <div className="flex items-center gap-2">
                <button onClick={handleGenerateRecurring} className="text-xs bg-emerald-600 text-white px-2.5 py-1 rounded-lg">Tạo nháp đến hạn</button>
                <button onClick={() => setShowRecurringModal(false)} className="text-sm text-gray-500">Đóng</button>
              </div>
            </div>
            <form onSubmit={handleCreateRecurring} className="grid grid-cols-2 gap-2">
              <input required value={recForm.title} onChange={e => setRecForm(f => ({ ...f, title: e.target.value }))} placeholder="Tên khoản (vd: Tiền nhà)" className="col-span-2 border rounded-lg px-2.5 py-1.5 text-sm" />
              <input required type="number" min="1" value={recForm.amount} onChange={e => setRecForm(f => ({ ...f, amount: e.target.value }))} placeholder="Số tiền" className="border rounded-lg px-2.5 py-1.5 text-sm" />
              <input required type="number" min="1" max="28" value={recForm.dayOfMonth} onChange={e => setRecForm(f => ({ ...f, dayOfMonth: e.target.value }))} placeholder="Ngày (1-28)" className="border rounded-lg px-2.5 py-1.5 text-sm" />
              <select value={recForm.type} onChange={e => setRecForm(f => ({ ...f, type: e.target.value as TransactionType }))} className="border rounded-lg px-2 py-1.5 text-sm">
                <option value="EXPENSE">Chi</option>
                <option value="INCOME">Thu</option>
              </select>
              <select value={recForm.categoryId} onChange={e => setRecForm(f => ({ ...f, categoryId: e.target.value }))} className="border rounded-lg px-2 py-1.5 text-sm">
                <option value="">— Danh mục —</option>
                {categories.filter(c => c.type === recForm.type).map(c => (
                  <option key={c.categoryId} value={c.categoryId}>{c.icon} {c.name}</option>
                ))}
              </select>
              <button type="submit" className="col-span-2 bg-indigo-600 text-white rounded-lg py-1.5 text-sm font-medium">Thêm quy tắc định kỳ</button>
            </form>
            <div className="divide-y divide-gray-100">
              {recurringRules.map(r => (
                <div key={r.ruleId} className="py-2 flex items-center justify-between text-xs">
                  <div>
                    <p className="font-medium text-gray-800">{r.title} (Ngày {r.dayOfMonth})</p>
                    <p className="text-gray-400">{formatCurrency(r.amount)} • {r.active ? 'Đang bật' : 'Tạm tắt'}</p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button onClick={async () => { await api.patch(`/recurring/${r.ruleId}/toggle`); fetchRecurring(); }} className="text-indigo-600">Bật/Tắt</button>
                    <button onClick={async () => { await api.delete(`/recurring/${r.ruleId}`); fetchRecurring(); }} className="text-rose-600">Xóa</button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Import Batches History Modal */}
      {showBatchesModal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
          <div className="bg-white rounded-2xl w-full max-w-lg p-6 space-y-4 max-h-[85vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-gray-900">Lịch sử các đợt Import</h2>
              <button onClick={() => setShowBatchesModal(false)} className="text-sm text-gray-500">Đóng</button>
            </div>
            <div className="divide-y divide-gray-100">
              {allBatches.map(b => (
                <div key={b.batchId} className="py-2.5 flex items-center justify-between text-xs">
                  <div>
                    <p className="font-medium text-gray-800">{b.fileName} ({b.fileType})</p>
                    <p className="text-gray-400">{new Date(b.uploadedAt).toLocaleString('vi-VN')} • Trạng thái: {b.status}</p>
                  </div>
                  {b.status === 'PENDING_REVIEW' && (
                    <button onClick={() => { setShowBatchesModal(false); setActiveBatch(b); }} className="text-indigo-600 font-medium">Duyệt nháp</button>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Split Transaction Modal */}
      {splitTx && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
          <form onSubmit={handleSplitSubmit} className="bg-white rounded-2xl w-full max-w-md p-6 space-y-3">
            <h2 className="text-base font-semibold text-gray-900">Tách giao dịch ({formatCurrency(splitTx.amount)})</h2>
            {splitParts.map((p, idx) => (
              <div key={idx} className="grid grid-cols-3 gap-2 border p-2 rounded-lg">
                <input required type="number" min="1" value={p.amount} onChange={e => setSplitParts(arr => arr.map((item, i) => i === idx ? { ...item, amount: e.target.value } : item))} placeholder="Số tiền" className="border rounded px-2 py-1 text-xs" />
                <select value={p.categoryId} onChange={e => setSplitParts(arr => arr.map((item, i) => i === idx ? { ...item, categoryId: e.target.value } : item))} className="border rounded px-2 py-1 text-xs">
                  <option value="">— Danh mục —</option>
                  {categories.filter(c => c.type === splitTx.type).map(c => (
                    <option key={c.categoryId} value={c.categoryId}>{c.icon} {c.name}</option>
                  ))}
                </select>
                <input value={p.note} onChange={e => setSplitParts(arr => arr.map((item, i) => i === idx ? { ...item, note: e.target.value } : item))} placeholder="Ghi chú" className="border rounded px-2 py-1 text-xs" />
              </div>
            ))}
            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setSplitTx(null)} className="px-3 py-1.5 text-sm text-gray-600">Hủy</button>
              <button type="submit" className="px-4 py-1.5 text-sm bg-indigo-600 text-white rounded-lg">Xác nhận tách</button>
            </div>
          </form>
        </div>
      )}
    </FinverseLayout>
  );
}
