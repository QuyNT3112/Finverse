import { useEffect, useState } from 'react';
import { ArrowRightLeft, Plus, Trash2, Wallet as WalletIcon } from 'lucide-react';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import api from '../../services/finverseApi';
import type { WalletSummary, WalletType } from '../../types/finverse';

const WALLET_TYPE_LABELS: Record<WalletType, string> = {
  CASH: 'Tiền mặt',
  BANK: 'Ngân hàng',
  EWALLET: 'Ví điện tử',
  CREDIT_CARD: 'Thẻ tín dụng',
};

function formatVnd(n: number) {
  return new Intl.NumberFormat('vi-VN').format(n) + ' ₫';
}

export default function WalletsPage({ embedded = false }: { embedded?: boolean }) {
  const [summary, setSummary] = useState<WalletSummary>({ totalNetWorth: 0, wallets: [] });
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [showTransfer, setShowTransfer] = useState(false);

  const [name, setName] = useState('');
  const [walletType, setWalletType] = useState<WalletType>('BANK');
  const [initialBalance, setInitialBalance] = useState('0');
  const [icon, setIcon] = useState('🏦');
  const [creditLimit, setCreditLimit] = useState('');
  const [statementDay, setStatementDay] = useState('');
  const [dueDay, setDueDay] = useState('');

  const [fromWalletId, setFromWalletId] = useState('');
  const [toWalletId, setToWalletId] = useState('');
  const [transferAmount, setTransferAmount] = useState('');
  const [transferNote, setTransferNote] = useState('');
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    try {
      const res = await api.get<WalletSummary>('/wallets');
      setSummary(res.data);
      if (res.data.wallets.length >= 2 && !fromWalletId) {
        setFromWalletId(String(res.data.wallets[0].walletId));
        setToWalletId(String(res.data.wallets[1].walletId));
      }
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
      await api.post('/wallets', {
        name,
        walletType,
        initialBalance: Number(initialBalance || 0),
        icon,
        creditLimit: walletType === 'CREDIT_CARD' && creditLimit ? Number(creditLimit) : undefined,
        statementDay: walletType === 'CREDIT_CARD' && statementDay ? Number(statementDay) : undefined,
        dueDay: walletType === 'CREDIT_CARD' && dueDay ? Number(dueDay) : undefined,
      });
      setName('');
      setInitialBalance('0');
      setCreditLimit('');
      setStatementDay('');
      setDueDay('');
      setShowCreate(false);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi tạo ví');
    }
  };

  const handleTransfer = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await api.post('/wallets/transfer', {
        fromWalletId: Number(fromWalletId),
        toWalletId: Number(toWalletId),
        amount: Number(transferAmount),
        note: transferNote || undefined,
      });
      setTransferAmount('');
      setTransferNote('');
      setShowTransfer(false);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi chuyển khoản');
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Xóa ví này?')) return;
    await api.delete(`/wallets/${id}`);
    load();
  };

  const content = (
      <div className="space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <WalletIcon className="text-indigo-600" size={24} />
              Quản lý Đa Ví & Nguồn tiền
            </h1>
            <p className="text-sm text-slate-500 mt-1">
              Theo dõi tài sản ròng thực tế và chuyển khoản nội bộ mà không làm sai lệch Thu/Chi.
            </p>
          </div>
          <div className="flex gap-2">
            <button
              onClick={() => setShowTransfer(true)}
              className="px-3.5 py-2 rounded-xl border border-indigo-200 bg-indigo-50 text-indigo-700 hover:bg-indigo-100 text-sm font-medium flex items-center gap-1.5"
            >
              <ArrowRightLeft size={16} /> Chuyển khoản nội bộ
            </button>
            <button
              onClick={() => setShowCreate(true)}
              className="px-3.5 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium flex items-center gap-1.5"
            >
              <Plus size={16} /> Thêm ví
            </button>
          </div>
        </div>

        {/* Total Net Worth Card */}
        <div className="bg-gradient-to-r from-indigo-600 to-slate-800 text-white rounded-2xl p-6 shadow-sm">
          <p className="text-xs uppercase tracking-wider text-indigo-100">Tổng tài sản ròng (Net Worth)</p>
          <p className="text-3xl font-bold mt-1">{formatVnd(summary.totalNetWorth)}</p>
          <p className="text-xs text-indigo-100 mt-2">Tổng hợp từ {summary.wallets.length} nguồn tiền</p>
        </div>

        {error && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">{error}</div>
        )}

        {/* Wallets Grid */}
        {loading ? (
          <p className="text-sm text-slate-400">Đang tải danh sách ví...</p>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
            {summary.wallets.map((w) => (
              <div key={w.walletId} className="bg-white border border-slate-200 rounded-2xl p-5 shadow-sm flex flex-col justify-between">
                <div className="flex items-start justify-between">
                  <div className="flex items-center gap-3">
                    <span className="text-2xl">{w.icon}</span>
                    <div>
                      <h3 className="font-semibold text-slate-900">{w.name}</h3>
                      <span className="text-xs text-slate-500">{WALLET_TYPE_LABELS[w.walletType]}</span>
                    </div>
                  </div>
                  <button
                    onClick={() => handleDelete(w.walletId)}
                    className="text-slate-400 hover:text-rose-600 p-1"
                    title="Xóa ví"
                  >
                    <Trash2 size={15} />
                  </button>
                </div>
                <div className="mt-4 pt-3 border-t border-slate-100 flex items-center justify-between">
                  <span className="text-xs text-slate-400">Số dư hiện tại</span>
                  <span className={`text-lg font-bold ${w.balance >= 0 ? 'text-slate-900' : 'text-rose-600'}`}>
                    {formatVnd(w.balance)}
                  </span>
                </div>
                {w.walletType === 'CREDIT_CARD' && w.creditLimit != null && w.creditLimit > 0 && (
                  <div className="mt-3 pt-2 border-t border-slate-100 space-y-1.5">
                    <div className="flex justify-between text-xs">
                      <span className="text-slate-500">
                        Hạn mức: {formatVnd(w.creditLimit)}
                      </span>
                      <span className={`font-semibold ${w.creditAlert ? 'text-rose-600' : 'text-emerald-600'}`}>
                        Sử dụng: {w.utilizationPercent ?? 0}%
                      </span>
                    </div>
                    <div className="w-full bg-slate-100 rounded-full h-1.5 overflow-hidden">
                      <div
                        className={`h-1.5 rounded-full ${
                          (w.utilizationPercent ?? 0) >= 70
                            ? 'bg-rose-500'
                            : (w.utilizationPercent ?? 0) >= 30
                            ? 'bg-amber-500'
                            : 'bg-emerald-500'
                        }`}
                        style={{ width: `${Math.min(100, w.utilizationPercent ?? 0)}%` }}
                      />
                    </div>
                    <div className="flex justify-between text-[11px] text-slate-400">
                      <span>Sao kê: ngày {w.statementDay ?? '-'}</span>
                      <span>Đến hạn: ngày {w.dueDay ?? '-'}</span>
                    </div>
                    {w.creditAlert && (
                      <p className="text-[11px] text-rose-600 font-medium">
                        Cảnh báo: Tỷ lệ sử dụng hạn mức vượt 30%!
                      </p>
                    )}
                  </div>
                )}
              </div>
            ))}
          </div>
        )}

        {/* Create Modal */}
        {showCreate && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleCreate} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-4">
              <h2 className="text-lg font-bold text-slate-900">Thêm ví / tài khoản mới</h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Tên ví</label>
                <input
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="VD: Vietcombank, MoMo, Tiền mặt..."
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Loại ví</label>
                  <select
                    value={walletType}
                    onChange={(e) => setWalletType(e.target.value as WalletType)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  >
                    <option value="CASH">Tiền mặt</option>
                    <option value="BANK">Ngân hàng</option>
                    <option value="EWALLET">Ví điện tử</option>
                    <option value="CREDIT_CARD">Thẻ tín dụng</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Biểu tượng</label>
                  <input
                    value={icon}
                    onChange={(e) => setIcon(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Số dư ban đầu (VNĐ)</label>
                <input
                  type="number"
                  value={initialBalance}
                  onChange={(e) => setInitialBalance(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              {walletType === 'CREDIT_CARD' && (
                <div className="space-y-3 p-3 bg-slate-50 rounded-xl border border-slate-200">
                  <div>
                    <label className="block text-xs font-medium text-slate-600 mb-1">Hạn mức tín dụng (VNĐ)</label>
                    <input
                      type="number"
                      value={creditLimit}
                      onChange={(e) => setCreditLimit(e.target.value)}
                      placeholder="VD: 50000000"
                      className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                    />
                  </div>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-medium text-slate-600 mb-1">Ngày sao kê (1-28)</label>
                      <input
                        type="number"
                        min={1}
                        max={28}
                        value={statementDay}
                        onChange={(e) => setStatementDay(e.target.value)}
                        placeholder="15"
                        className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-slate-600 mb-1">Ngày đến hạn (1-28)</label>
                      <input
                        type="number"
                        min={1}
                        max={28}
                        value={dueDay}
                        onChange={(e) => setDueDay(e.target.value)}
                        placeholder="5"
                        className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                      />
                    </div>
                  </div>
                </div>
              )}
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowCreate(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Lưu ví
                </button>
              </div>
            </form>
          </div>
        )}

        {/* Transfer Modal */}
        {showTransfer && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleTransfer} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-4">
              <h2 className="text-lg font-bold text-slate-900">Chuyển khoản nội bộ</h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Từ ví nguồn</label>
                <select
                  value={fromWalletId}
                  onChange={(e) => setFromWalletId(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  {summary.wallets.map((w) => (
                    <option key={w.walletId} value={w.walletId}>
                      {w.icon} {w.name} ({formatVnd(w.balance)})
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Đến ví đích</label>
                <select
                  value={toWalletId}
                  onChange={(e) => setToWalletId(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  {summary.wallets.map((w) => (
                    <option key={w.walletId} value={w.walletId}>
                      {w.icon} {w.name} ({formatVnd(w.balance)})
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Số tiền chuyển</label>
                <input
                  type="number"
                  required
                  min="1"
                  value={transferAmount}
                  onChange={(e) => setTransferAmount(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Ghi chú</label>
                <input
                  value={transferNote}
                  onChange={(e) => setTransferNote(e.target.value)}
                  placeholder="VD: Rút ATM, nạp MoMo..."
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowTransfer(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Chuyển tiền
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
  );

  return embedded ? content : <FinverseLayout>{content}</FinverseLayout>;
}
