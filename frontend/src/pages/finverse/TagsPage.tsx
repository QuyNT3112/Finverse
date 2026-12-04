import { useEffect, useState } from 'react';
import { Hash, Plus, Trash2 } from 'lucide-react';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import api from '../../services/finverseApi';
import type { TagItem } from '../../types/finverse';

function formatVnd(n: number) {
  return new Intl.NumberFormat('vi-VN').format(n) + ' ₫';
}

export default function TagsPage({ embedded = false }: { embedded?: boolean }) {
  const [tags, setTags] = useState<TagItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [error, setError] = useState('');

  const [name, setName] = useState('');
  const [color, setColor] = useState('#6366f1');
  const [campaignName, setCampaignName] = useState('');
  const [budgetAmount, setBudgetAmount] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');

  const load = async () => {
    setLoading(true);
    try {
      const res = await api.get<TagItem[]>('/tags');
      setTags(res.data);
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
      await api.post('/tags', {
        name,
        color,
        campaignName: campaignName || null,
        budgetAmount: budgetAmount ? Number(budgetAmount) : null,
        startDate: startDate || null,
        endDate: endDate || null,
      });
      setName('');
      setCampaignName('');
      setBudgetAmount('');
      setStartDate('');
      setEndDate('');
      setShowCreate(false);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi tạo thẻ');
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Xóa thẻ/chiến dịch này?')) return;
    await api.delete(`/tags/${id}`);
    load();
  };

  const content = (
      <div className="space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <Hash className="text-indigo-600" size={24} />
              Thẻ (Tags) & Chiến dịch / Sự kiện
            </h1>
            <p className="text-sm text-slate-500 mt-1">
              Gom chi phí xuyên suốt nhiều danh mục và nhiều tháng (VD: #DuLichDaLat, #Tet2026, #HoanTien).
            </p>
          </div>
          <button
            onClick={() => setShowCreate(true)}
            className="px-3.5 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium flex items-center gap-1.5"
          >
            <Plus size={16} /> Tạo thẻ / chiến dịch
          </button>
        </div>

        {error && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">{error}</div>
        )}

        {loading ? (
          <p className="text-sm text-slate-400">Đang tải...</p>
        ) : tags.length === 0 ? (
          <div className="bg-white border border-dashed border-slate-300 rounded-2xl p-10 text-center text-slate-500 text-sm">
            Chưa có thẻ hoặc chiến dịch nào. Hãy tạo #DuLichDaLat hoặc #Tet2026 để gắn vào giao dịch!
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {tags.map((t) => {
              const pct =
                t.budgetAmount && t.budgetAmount > 0
                  ? Math.min(100, Math.round((t.totalExpense / t.budgetAmount) * 100))
                  : null;
              return (
                <div key={t.tagId} className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
                  <div className="flex items-start justify-between">
                    <div>
                      <span
                        className="inline-block text-xs font-bold px-2.5 py-1 rounded-full text-white"
                        style={{ backgroundColor: t.color || '#6366f1' }}
                      >
                        {t.name}
                      </span>
                      {t.campaignName && <h3 className="font-semibold text-slate-900 mt-1.5">{t.campaignName}</h3>}
                    </div>
                    <button onClick={() => handleDelete(t.tagId)} className="text-slate-400 hover:text-rose-600 p-1">
                      <Trash2 size={15} />
                    </button>
                  </div>

                  <div className="grid grid-cols-2 gap-2 text-xs pt-2 border-t border-slate-100">
                    <div>
                      <p className="text-slate-400">Tổng Chi</p>
                      <p className="font-bold text-rose-600">{formatVnd(t.totalExpense)}</p>
                    </div>
                    <div>
                      <p className="text-slate-400">Tổng Thu / Hoàn tiền</p>
                      <p className="font-bold text-emerald-600">{formatVnd(t.totalIncome)}</p>
                    </div>
                  </div>

                  {pct !== null && t.budgetAmount && (
                    <div className="space-y-1">
                      <div className="flex justify-between text-[11px] text-slate-500">
                        <span>Ngân sách sự kiện: {formatVnd(t.budgetAmount)}</span>
                        <span>{pct}%</span>
                      </div>
                      <div className="w-full bg-slate-100 rounded-full h-1.5 overflow-hidden">
                        <div
                          className={`h-1.5 rounded-full ${pct >= 90 ? 'bg-rose-500' : 'bg-indigo-600'}`}
                          style={{ width: `${pct}%` }}
                        />
                      </div>
                    </div>
                  )}

                  <p className="text-[11px] text-slate-400">
                    {t.transactionCount} giao dịch đã gắn thẻ
                    {t.startDate && ` · ${t.startDate} → ${t.endDate || '...'}`}
                  </p>
                </div>
              );
            })}
          </div>
        )}

        {showCreate && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleCreate} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3">
              <h2 className="text-lg font-bold text-slate-900">Tạo Thẻ / Chiến dịch mới</h2>
              <div className="grid grid-cols-3 gap-3">
                <div className="col-span-2">
                  <label className="block text-xs font-medium text-slate-600 mb-1">Tên thẻ</label>
                  <input
                    required
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="#DuLichDaLat"
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Màu</label>
                  <input
                    type="color"
                    value={color}
                    onChange={(e) => setColor(e.target.value)}
                    className="w-full h-9 p-1 border border-slate-200 rounded-xl"
                  />
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Tên chiến dịch / sự kiện (tùy chọn)</label>
                <input
                  value={campaignName}
                  onChange={(e) => setCampaignName(e.target.value)}
                  placeholder="Chuyến đi Đà Lạt 4N3Đ"
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Ngân sách dự kiến (VNĐ)</label>
                <input
                  type="number"
                  value={budgetAmount}
                  onChange={(e) => setBudgetAmount(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Từ ngày</label>
                  <input
                    type="date"
                    value={startDate}
                    onChange={(e) => setStartDate(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Đến ngày</label>
                  <input
                    type="date"
                    value={endDate}
                    onChange={(e) => setEndDate(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowCreate(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Lưu thẻ
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
  );

  return embedded ? content : <FinverseLayout>{content}</FinverseLayout>;
}
