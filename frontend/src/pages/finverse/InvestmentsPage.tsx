import { useEffect, useState } from 'react';
import { TrendingUp, Plus, Trash2, Pencil } from 'lucide-react';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import api from '../../services/finverseApi';
import type { AssetType, InvestmentAsset, InvestmentSummary } from '../../types/finverse';

const ASSET_LABELS: Record<AssetType, string> = {
  GOLD: 'Vàng',
  STOCK: 'Chứng khoán',
  TERM_DEPOSIT: 'Tiết kiệm kỳ hạn',
  CRYPTO: 'Crypto',
  REAL_ESTATE: 'Bất động sản',
  OTHER: 'Khác',
};

function formatVnd(n: number) {
  return new Intl.NumberFormat('vi-VN').format(n) + ' ₫';
}

export default function InvestmentsPage() {
  const [summary, setSummary] = useState<InvestmentSummary>({
    liquidCashNetWorth: 0,
    totalCostBasis: 0,
    totalInvestmentValue: 0,
    totalUnrealizedPnl: 0,
    totalPnlPercent: 0,
    totalDebtRemaining: 0,
    totalLoanRemaining: 0,
    overallNetWorth: 0,
    assets: [],
  });
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [editItem, setEditItem] = useState<InvestmentAsset | null>(null);
  const [error, setError] = useState('');

  const [name, setName] = useState('');
  const [assetType, setAssetType] = useState<AssetType>('STOCK');
  const [quantity, setQuantity] = useState('1');
  const [unit, setUnit] = useState('');
  const [costBasis, setCostBasis] = useState('');
  const [currentValue, setCurrentValue] = useState('');
  const [annualInterestRate, setAnnualInterestRate] = useState('');
  const [startDate, setStartDate] = useState('');
  const [maturityDate, setMaturityDate] = useState('');
  const [note, setNote] = useState('');

  const load = async () => {
    setLoading(true);
    try {
      const res = await api.get<InvestmentSummary>('/investments');
      setSummary(res.data);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const openCreate = () => {
    setEditItem(null);
    setName('');
    setAssetType('STOCK');
    setQuantity('1');
    setUnit('');
    setCostBasis('');
    setCurrentValue('');
    setAnnualInterestRate('');
    setStartDate('');
    setMaturityDate('');
    setNote('');
    setShowModal(true);
  };

  const openEdit = (a: InvestmentAsset) => {
    setEditItem(a);
    setName(a.name);
    setAssetType(a.assetType);
    setQuantity(String(a.quantity));
    setUnit(a.unit || '');
    setCostBasis(String(a.costBasis));
    setCurrentValue(String(a.currentValue));
    setAnnualInterestRate(a.annualInterestRate != null ? String(a.annualInterestRate) : '');
    setStartDate(a.startDate || '');
    setMaturityDate(a.maturityDate || '');
    setNote(a.note || '');
    setShowModal(true);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const payload = {
      name,
      assetType,
      quantity: Number(quantity || 1),
      unit: unit || null,
      costBasis: Number(costBasis),
      currentValue: Number(currentValue),
      annualInterestRate: annualInterestRate ? Number(annualInterestRate) : null,
      startDate: startDate || null,
      maturityDate: maturityDate || null,
      note: note || null,
    };
    try {
      if (editItem) {
        await api.put(`/investments/${editItem.assetId}`, payload);
      } else {
        await api.post('/investments', payload);
      }
      setShowModal(false);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi lưu tài sản');
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Xóa tài sản này?')) return;
    await api.delete(`/investments/${id}`);
    load();
  };

  return (
    <FinverseLayout>
      <div className="space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <TrendingUp className="text-indigo-600" size={24} />
              Đầu tư & Danh mục Tài sản
            </h1>
            <p className="text-sm text-slate-500 mt-1">
              Tách biệt tài sản đầu tư (Vàng, Cổ phiếu, Tiết kiệm kỳ hạn, Crypto) khỏi tiền mặt thanh khoản và tính PnL tạm tính.
            </p>
          </div>
          <button
            onClick={openCreate}
            className="px-3.5 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium flex items-center gap-1.5"
          >
            <Plus size={16} /> Thêm tài sản
          </button>
        </div>

        {/* Net Worth Breakdown */}
        <div className="bg-gradient-to-r from-slate-900 to-indigo-700 text-white rounded-2xl p-6 shadow-sm space-y-4">
          <div>
            <p className="text-xs uppercase tracking-wider text-indigo-200">Tổng Tài sản Ròng Toàn diện (Overall Net Worth)</p>
            <p className="text-3xl font-bold mt-1">{formatVnd(summary.overallNetWorth)}</p>
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-3 border-t border-white/15 text-xs">
            <div>
              <p className="text-indigo-200">Tiền mặt thanh khoản</p>
              <p className="font-semibold text-sm mt-0.5">{formatVnd(summary.liquidCashNetWorth)}</p>
            </div>
            <div>
              <p className="text-indigo-200">Danh mục đầu tư</p>
              <p className="font-semibold text-sm mt-0.5">{formatVnd(summary.totalInvestmentValue)}</p>
            </div>
            <div>
              <p className="text-indigo-200">Lãi/Lỗ tạm tính (PnL)</p>
              <p className={`font-semibold text-sm mt-0.5 ${summary.totalUnrealizedPnl >= 0 ? 'text-emerald-300' : 'text-rose-300'}`}>
                {summary.totalUnrealizedPnl >= 0 ? '+' : ''}{formatVnd(summary.totalUnrealizedPnl)} ({summary.totalPnlPercent}%)
              </p>
            </div>
            <div>
              <p className="text-indigo-200">Nợ / Cho vay ròng</p>
              <p className="font-semibold text-sm mt-0.5">
                {formatVnd(summary.totalLoanRemaining - summary.totalDebtRemaining)}
              </p>
            </div>
          </div>
        </div>

        {error && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">{error}</div>
        )}

        {loading ? (
          <p className="text-sm text-slate-400">Đang tải...</p>
        ) : summary.assets.length === 0 ? (
          <div className="bg-white border border-dashed border-slate-300 rounded-2xl p-10 text-center text-slate-500 text-sm">
            Chưa có tài sản đầu tư nào. Hãy thêm Vàng, Cổ phiếu hoặc Sổ tiết kiệm kỳ hạn.
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            {summary.assets.map((a) => (
              <div key={a.assetId} className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
                <div className="flex items-start justify-between">
                  <div>
                    <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-700">
                      {ASSET_LABELS[a.assetType]}
                    </span>
                    <h3 className="font-semibold text-slate-900 mt-1">
                      {a.name} <span className="text-xs text-slate-400">({a.quantity} {a.unit || ''})</span>
                    </h3>
                  </div>
                  <div className="flex gap-1">
                    <button onClick={() => openEdit(a)} className="text-slate-400 hover:text-indigo-600 p-1">
                      <Pencil size={15} />
                    </button>
                    <button onClick={() => handleDelete(a.assetId)} className="text-slate-400 hover:text-rose-600 p-1">
                      <Trash2 size={15} />
                    </button>
                  </div>
                </div>

                <div className="grid grid-cols-3 gap-2 text-xs pt-2 border-t border-slate-100">
                  <div>
                    <p className="text-slate-400">Giá vốn</p>
                    <p className="font-semibold text-slate-700 mt-0.5">{formatVnd(a.costBasis)}</p>
                  </div>
                  <div>
                    <p className="text-slate-400">Giá trị hiện tại</p>
                    <p className="font-semibold text-slate-900 mt-0.5">{formatVnd(a.currentValue)}</p>
                  </div>
                  <div>
                    <p className="text-slate-400">PnL tạm tính</p>
                    <p className={`font-semibold mt-0.5 ${a.unrealizedPnl >= 0 ? 'text-emerald-600' : 'text-rose-600'}`}>
                      {a.unrealizedPnl >= 0 ? '+' : ''}{a.pnlPercent}%
                    </p>
                  </div>
                </div>

                {a.assetType === 'TERM_DEPOSIT' && a.projectedMaturityValue != null && (
                  <div className="p-2.5 rounded-xl bg-emerald-50 text-emerald-800 text-xs flex justify-between">
                    <span>Dự kiến đáo hạn ({a.maturityDate}, lãi {a.annualInterestRate}%/năm):</span>
                    <span className="font-bold">{formatVnd(a.projectedMaturityValue)}</span>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}

        {showModal && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleSubmit} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3 max-h-[90vh] overflow-y-auto">
              <h2 className="text-lg font-bold text-slate-900">
                {editItem ? 'Cập nhật tài sản' : 'Thêm tài sản đầu tư'}
              </h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Tên tài sản</label>
                <input
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="VD: Cổ phiếu FPT, Vàng SJC, Tiết kiệm 12T"
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div className="grid grid-cols-3 gap-2">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Loại</label>
                  <select
                    value={assetType}
                    onChange={(e) => setAssetType(e.target.value as AssetType)}
                    className="w-full px-2 py-2 border border-slate-200 rounded-xl text-sm"
                  >
                    {Object.entries(ASSET_LABELS).map(([k, v]) => (
                      <option key={k} value={k}>{v}</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Số lượng</label>
                  <input
                    type="number"
                    step="0.0001"
                    value={quantity}
                    onChange={(e) => setQuantity(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Đơn vị</label>
                  <input
                    value={unit}
                    onChange={(e) => setUnit(e.target.value)}
                    placeholder="chỉ, cp..."
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Tổng giá vốn (VNĐ)</label>
                  <input
                    required
                    type="number"
                    value={costBasis}
                    onChange={(e) => setCostBasis(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Giá trị hiện tại (VNĐ)</label>
                  <input
                    required
                    type="number"
                    value={currentValue}
                    onChange={(e) => setCurrentValue(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
              </div>
              {assetType === 'TERM_DEPOSIT' && (
                <div className="p-3 bg-slate-50 rounded-xl border border-slate-200 space-y-2">
                  <div>
                    <label className="block text-xs font-medium text-slate-600 mb-1">Lãi suất kép (%/năm)</label>
                    <input
                      type="number"
                      step="0.1"
                      value={annualInterestRate}
                      onChange={(e) => setAnnualInterestRate(e.target.value)}
                      placeholder="6.5"
                      className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                    />
                  </div>
                  <div className="grid grid-cols-2 gap-2">
                    <div>
                      <label className="block text-xs font-medium text-slate-600 mb-1">Ngày gửi</label>
                      <input
                        type="date"
                        value={startDate}
                        onChange={(e) => setStartDate(e.target.value)}
                        className="w-full px-2 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-slate-600 mb-1">Ngày đáo hạn</label>
                      <input
                        type="date"
                        value={maturityDate}
                        onChange={(e) => setMaturityDate(e.target.value)}
                        className="w-full px-2 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                      />
                    </div>
                  </div>
                </div>
              )}
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Ghi chú</label>
                <input
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowModal(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Lưu
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </FinverseLayout>
  );
}
