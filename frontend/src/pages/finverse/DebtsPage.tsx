import { useEffect, useState } from 'react';
import { Bell, HandCoins, Plus, Trash2, CheckCircle2, AlertTriangle } from 'lucide-react';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import api from '../../services/finverseApi';
import type { DebtLoan, DebtLoanSummary, DebtType, Wallet, WalletSummary } from '../../types/finverse';

function formatVnd(n: number) {
  return new Intl.NumberFormat('vi-VN').format(n) + ' ₫';
}

export default function DebtsPage() {
  const [summary, setSummary] = useState<DebtLoanSummary>({
    totalDebtRemaining: 0,
    totalLoanRemaining: 0,
    netDebtPosition: 0,
    overdueCount: 0,
    dueSoonCount: 0,
    items: [],
  });
  const [wallets, setWallets] = useState<Wallet[]>([]);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [payTarget, setPayTarget] = useState<DebtLoan | null>(null);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  // Create form
  const [type, setType] = useState<DebtType>('DEBT');
  const [counterpartyName, setCounterpartyName] = useState('');
  const [principalAmount, setPrincipalAmount] = useState('');
  const [interestRate, setInterestRate] = useState('0');
  const [dueDate, setDueDate] = useState('');
  const [installmentMonths, setInstallmentMonths] = useState('');
  const [walletId, setWalletId] = useState('');
  const [note, setNote] = useState('');

  // Pay form
  const [payAmount, setPayAmount] = useState('');
  const [payWalletId, setPayWalletId] = useState('');
  const [recordTx, setRecordTx] = useState(true);

  const load = async () => {
    setLoading(true);
    try {
      const [dRes, wRes] = await Promise.all([
        api.get<DebtLoanSummary>('/debts'),
        api.get<WalletSummary>('/wallets'),
      ]);
      setSummary(dRes.data);
      setWallets(wRes.data.wallets);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await api.post('/debts', {
        type,
        counterpartyName,
        principalAmount: Number(principalAmount),
        interestRate: Number(interestRate || 0),
        dueDate: dueDate || null,
        installmentMonths: installmentMonths ? Number(installmentMonths) : null,
        walletId: walletId ? Number(walletId) : null,
        note: note || null,
      });
      setCounterpartyName('');
      setPrincipalAmount('');
      setInterestRate('0');
      setDueDate('');
      setInstallmentMonths('');
      setNote('');
      setShowCreate(false);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi tạo khoản nợ');
    }
  };

  const handlePay = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!payTarget) return;
    setError('');
    try {
      await api.post(`/debts/${payTarget.debtId}/pay`, {
        amount: Number(payAmount),
        walletId: payWalletId ? Number(payWalletId) : null,
        recordTransaction: recordTx,
      });
      setPayTarget(null);
      setPayAmount('');
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi thanh toán');
    }
  };

  const handleCheckReminders = async () => {
    const res = await api.post<{ message: string }>('/debts/check-reminders');
    setMessage(res.data.message);
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Xóa khoản nợ/cho vay này?')) return;
    await api.delete(`/debts/${id}`);
    load();
  };

  return (
    <FinverseLayout>
      <div className="space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <HandCoins className="text-indigo-600" size={24} />
              Quản lý Nợ & Cho vay
            </h1>
            <p className="text-sm text-slate-500 mt-1">
              Theo dõi khoản phải trả, phải thu, lãi suất trả góp và nhắc nhở đến hạn tự động.
            </p>
          </div>
          <div className="flex gap-2">
            <button
              onClick={handleCheckReminders}
              className="px-3.5 py-2 rounded-xl border border-amber-200 bg-amber-50 text-amber-700 hover:bg-amber-100 text-sm font-medium flex items-center gap-1.5"
            >
              <Bell size={16} /> Kiểm tra nhắc hạn
            </button>
            <button
              onClick={() => setShowCreate(true)}
              className="px-3.5 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium flex items-center gap-1.5"
            >
              <Plus size={16} /> Thêm khoản mới
            </button>
          </div>
        </div>

        {/* KPI Cards */}
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <div className="bg-white border border-slate-200 rounded-2xl p-5">
            <p className="text-xs text-slate-500">Tổng phải trả (Mình nợ)</p>
            <p className="text-2xl font-bold text-rose-600 mt-1">{formatVnd(summary.totalDebtRemaining)}</p>
          </div>
          <div className="bg-white border border-slate-200 rounded-2xl p-5">
            <p className="text-xs text-slate-500">Tổng phải thu (Cho vay)</p>
            <p className="text-2xl font-bold text-emerald-600 mt-1">{formatVnd(summary.totalLoanRemaining)}</p>
          </div>
          <div className="bg-white border border-slate-200 rounded-2xl p-5">
            <p className="text-xs text-slate-500">Vị thế nợ ròng</p>
            <p className={`text-2xl font-bold mt-1 ${summary.netDebtPosition >= 0 ? 'text-indigo-600' : 'text-rose-600'}`}>
              {formatVnd(summary.netDebtPosition)}
            </p>
            {(summary.overdueCount > 0 || summary.dueSoonCount > 0) && (
              <p className="text-xs text-amber-600 mt-1 flex items-center gap-1">
                <AlertTriangle size={12} /> {summary.overdueCount} quá hạn · {summary.dueSoonCount} sắp đến hạn
              </p>
            )}
          </div>
        </div>

        {message && (
          <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-700 text-sm">{message}</div>
        )}
        {error && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">{error}</div>
        )}

        {/* List */}
        {loading ? (
          <p className="text-sm text-slate-400">Đang tải...</p>
        ) : summary.items.length === 0 ? (
          <div className="bg-white border border-dashed border-slate-300 rounded-2xl p-10 text-center text-slate-500 text-sm">
            Chưa có khoản nợ hoặc cho vay nào.
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {summary.items.map((item) => (
              <div key={item.debtId} className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
                <div className="flex items-start justify-between">
                  <div>
                    <div className="flex items-center gap-2">
                      <span
                        className={`text-xs font-semibold px-2 py-0.5 rounded-full ${
                          item.type === 'DEBT' ? 'bg-rose-50 text-rose-700' : 'bg-emerald-50 text-emerald-700'
                        }`}
                      >
                        {item.type === 'DEBT' ? 'Phải trả' : 'Cho vay'}
                      </span>
                      {item.status === 'PAID' && (
                        <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-slate-100 text-slate-600 flex items-center gap-1">
                          <CheckCircle2 size={12} /> Đã tất toán
                        </span>
                      )}
                      {item.overdue && (
                        <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-rose-600 text-white">
                          Quá hạn
                        </span>
                      )}
                    </div>
                    <h3 className="font-semibold text-slate-900 mt-1">{item.counterpartyName}</h3>
                    {item.note && <p className="text-xs text-slate-500">{item.note}</p>}
                  </div>
                  <button
                    onClick={() => handleDelete(item.debtId)}
                    className="text-slate-400 hover:text-rose-600 p-1"
                  >
                    <Trash2 size={15} />
                  </button>
                </div>

                <div className="flex justify-between text-sm">
                  <span className="text-slate-500">Còn lại / Gốc</span>
                  <span className="font-bold text-slate-900">
                    {formatVnd(item.remainingAmount)} / {formatVnd(item.principalAmount)}
                  </span>
                </div>

                <div className="w-full bg-slate-100 rounded-full h-2 overflow-hidden">
                  <div
                    className="bg-indigo-600 h-2 rounded-full"
                    style={{ width: `${Math.min(100, item.progressPercent)}%` }}
                  />
                </div>

                <div className="flex flex-wrap justify-between text-xs text-slate-500 gap-2">
                  <span>Lãi suất: {item.interestRate}%/năm</span>
                  {item.monthlyPayment && <span>Trả góp: {formatVnd(item.monthlyPayment)}/tháng</span>}
                  {item.dueDate && <span>Hạn: {item.dueDate}</span>}
                </div>

                {item.status === 'ACTIVE' && (
                  <button
                    onClick={() => {
                      setPayTarget(item);
                      setPayAmount(String(item.monthlyPayment || item.remainingAmount));
                      setPayWalletId(item.walletId ? String(item.walletId) : '');
                    }}
                    className="w-full py-2 rounded-xl bg-indigo-50 hover:bg-indigo-100 text-indigo-700 text-sm font-medium"
                  >
                    {item.type === 'DEBT' ? 'Ghi nhận trả nợ' : 'Ghi nhận thu hồi nợ'}
                  </button>
                )}
              </div>
            ))}
          </div>
        )}

        {/* Create Modal */}
        {showCreate && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleCreate} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3">
              <h2 className="text-lg font-bold text-slate-900">Thêm khoản Nợ / Cho vay</h2>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Loại</label>
                  <select
                    value={type}
                    onChange={(e) => setType(e.target.value as DebtType)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  >
                    <option value="DEBT">Tôi đi vay (Phải trả)</option>
                    <option value="LOAN">Tôi cho vay (Phải thu)</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Đối tác / Ngân hàng</label>
                  <input
                    required
                    value={counterpartyName}
                    onChange={(e) => setCounterpartyName(e.target.value)}
                    placeholder="VD: Nguyễn Văn A, VPBank"
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Số tiền gốc (VNĐ)</label>
                  <input
                    required
                    type="number"
                    min="1"
                    value={principalAmount}
                    onChange={(e) => setPrincipalAmount(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Lãi suất (%/năm)</label>
                  <input
                    type="number"
                    step="0.1"
                    value={interestRate}
                    onChange={(e) => setInterestRate(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Hạn thanh toán</label>
                  <input
                    type="date"
                    value={dueDate}
                    onChange={(e) => setDueDate(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Số kỳ trả góp (tháng)</label>
                  <input
                    type="number"
                    min="1"
                    value={installmentMonths}
                    onChange={(e) => setInstallmentMonths(e.target.value)}
                    placeholder="VD: 12"
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Ví liên kết (tùy chọn)</label>
                <select
                  value={walletId}
                  onChange={(e) => setWalletId(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  <option value="">-- Không chọn --</option>
                  {wallets.map((w) => (
                    <option key={w.walletId} value={w.walletId}>
                      {w.icon} {w.name}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Ghi chú</label>
                <input
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowCreate(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Lưu
                </button>
              </div>
            </form>
          </div>
        )}

        {/* Pay Modal */}
        {payTarget && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handlePay} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-4">
              <h2 className="text-lg font-bold text-slate-900">
                {payTarget.type === 'DEBT' ? 'Trả nợ: ' : 'Thu hồi nợ: '} {payTarget.counterpartyName}
              </h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Số tiền (VNĐ)</label>
                <input
                  required
                  type="number"
                  min="1"
                  value={payAmount}
                  onChange={(e) => setPayAmount(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Ví thanh toán</label>
                <select
                  value={payWalletId}
                  onChange={(e) => setPayWalletId(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  <option value="">-- Không cập nhật ví --</option>
                  {wallets.map((w) => (
                    <option key={w.walletId} value={w.walletId}>
                      {w.icon} {w.name} ({formatVnd(w.balance)})
                    </option>
                  ))}
                </select>
              </div>
              <label className="flex items-center gap-2 text-sm text-slate-700">
                <input
                  type="checkbox"
                  checked={recordTx}
                  onChange={(e) => setRecordTx(e.target.checked)}
                />
                Tự động ghi nhận vào Lịch sử Giao dịch (CONFIRMED)
              </label>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setPayTarget(null)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Xác nhận
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </FinverseLayout>
  );
}
