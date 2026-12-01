import { useEffect, useState } from 'react';
import { Users, Plus, UserPlus, Receipt, CheckCircle2, Trash2, Shield } from 'lucide-react';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import api from '../../services/finverseApi';
import type {
  GroupRole,
  SharedGroup,
  SharedSettlement,
  SplitMode,
  Wallet,
  WalletSummary,
} from '../../types/finverse';

function formatVnd(n: number) {
  return new Intl.NumberFormat('vi-VN').format(n) + ' ₫';
}

const ROLE_BADGES: Record<GroupRole, string> = {
  OWNER: 'bg-indigo-100 text-indigo-700',
  EDITOR: 'bg-emerald-100 text-emerald-700',
  VIEWER: 'bg-slate-100 text-slate-600',
};

export default function SharedGroupsPage() {
  const [groups, setGroups] = useState<SharedGroup[]>([]);
  const [selected, setSelected] = useState<SharedGroup | null>(null);
  const [wallets, setWallets] = useState<Wallet[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Create group modal
  const [showCreateGroup, setShowCreateGroup] = useState(false);
  const [gName, setGName] = useState('');
  const [gDesc, setGDesc] = useState('');
  const [gWalletId, setGWalletId] = useState('');

  // Invite member modal
  const [showInvite, setShowInvite] = useState(false);
  const [invEmail, setInvEmail] = useState('');
  const [invRole, setInvRole] = useState<GroupRole>('EDITOR');

  // Add expense modal
  const [showExpense, setShowExpense] = useState(false);
  const [expDesc, setExpDesc] = useState('');
  const [expAmount, setExpAmount] = useState('');
  const [expPaidBy, setExpPaidBy] = useState('');
  const [expMode, setExpMode] = useState<SplitMode>('EQUAL');
  const [splitValues, setSplitValues] = useState<Record<number, string>>({});

  const load = async (keepGroupId?: number) => {
    setLoading(true);
    try {
      const [gRes, wRes] = await Promise.all([
        api.get<SharedGroup[]>('/shared-groups'),
        api.get<WalletSummary>('/wallets'),
      ]);
      setGroups(gRes.data);
      setWallets(wRes.data.wallets);
      if (gRes.data.length > 0) {
        const targetId = keepGroupId ?? selected?.groupId;
        const found = gRes.data.find((x) => x.groupId === targetId) || gRes.data[0];
        setSelected(found);
      } else {
        setSelected(null);
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleCreateGroup = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      const res = await api.post<SharedGroup>('/shared-groups', {
        name: gName,
        description: gDesc || null,
        linkedWalletId: gWalletId ? Number(gWalletId) : null,
      });
      setGName('');
      setGDesc('');
      setGWalletId('');
      setShowCreateGroup(false);
      load(res.data.groupId);
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi tạo nhóm');
    }
  };

  const handleInvite = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selected) return;
    setError('');
    try {
      const res = await api.post<SharedGroup>(`/shared-groups/${selected.groupId}/members`, {
        email: invEmail,
        role: invRole,
      });
      setSelected(res.data);
      setInvEmail('');
      setShowInvite(false);
      load(res.data.groupId);
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi mời thành viên');
    }
  };

  const handleRoleChange = async (memberUserId: number, role: GroupRole) => {
    if (!selected) return;
    setError('');
    try {
      const res = await api.patch<SharedGroup>(`/shared-groups/${selected.groupId}/members/${memberUserId}`, { role });
      setSelected(res.data);
      load(res.data.groupId);
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi phân quyền');
    }
  };

  const handleAddExpense = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selected) return;
    setError('');
    const splits =
      expMode === 'EQUAL'
        ? selected.members.map((m) => ({ userId: m.userId }))
        : expMode === 'PERCENTAGE'
        ? selected.members.map((m) => ({ userId: m.userId, percentage: Number(splitValues[m.userId] || 0) }))
        : selected.members.map((m) => ({ userId: m.userId, exactAmount: Number(splitValues[m.userId] || 0) }));

    try {
      const res = await api.post<SharedGroup>(`/shared-groups/${selected.groupId}/expenses`, {
        paidByUserId: expPaidBy ? Number(expPaidBy) : undefined,
        description: expDesc,
        totalAmount: Number(expAmount),
        splitMode: expMode,
        splits,
      });
      setSelected(res.data);
      setExpDesc('');
      setExpAmount('');
      setShowExpense(false);
      load(res.data.groupId);
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi thêm chi tiêu nhóm');
    }
  };

  const handleSettle = async (s: SharedSettlement) => {
    if (!selected) return;
    if (!confirm(`Xác nhận ${s.fromName} đã trả ${formatVnd(s.amount)} cho ${s.toName}?`)) return;
    setError('');
    try {
      const res = await api.post<SharedGroup>(`/shared-groups/${selected.groupId}/settle`, {
        fromUserId: s.fromUserId,
        toUserId: s.toUserId,
        amount: s.amount,
      });
      setSelected(res.data);
      load(res.data.groupId);
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi tất toán');
    }
  };

  const handleDeleteGroup = async (groupId: number) => {
    if (!confirm('Xóa nhóm chi tiêu này?')) return;
    await api.delete(`/shared-groups/${groupId}`);
    setSelected(null);
    load();
  };

  return (
    <FinverseLayout>
      <div className="space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <Users className="text-indigo-600" size={24} />
              Ví chung & Chia tiền Nhóm (Splitwise + RBAC)
            </h1>
            <p className="text-sm text-slate-500 mt-1">
              Mời thành viên theo vai trò OWNER / EDITOR / VIEWER, chia hóa đơn đều/phần trăm và tối ưu hóa tất toán.
            </p>
          </div>
          <button
            onClick={() => setShowCreateGroup(true)}
            className="px-3.5 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium flex items-center gap-1.5"
          >
            <Plus size={16} /> Tạo nhóm mới
          </button>
        </div>

        {error && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">{error}</div>
        )}

        {loading ? (
          <p className="text-sm text-slate-400">Đang tải...</p>
        ) : groups.length === 0 ? (
          <div className="bg-white border border-dashed border-slate-300 rounded-2xl p-10 text-center text-slate-500 text-sm">
            Bạn chưa tham gia nhóm chi tiêu chung nào. Hãy tạo nhóm (VD: Du lịch Đà Lạt, Tiền nhà chung).
          </div>
        ) : (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            {/* Group List */}
            <div className="lg:col-span-4 space-y-2">
              {groups.map((g) => (
                <button
                  key={g.groupId}
                  onClick={() => setSelected(g)}
                  className={`w-full text-left p-4 rounded-2xl border transition ${
                    selected?.groupId === g.groupId
                      ? 'bg-indigo-50 border-indigo-300'
                      : 'bg-white border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  <div className="flex justify-between items-center">
                    <h3 className="font-semibold text-slate-900">{g.name}</h3>
                    <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${ROLE_BADGES[g.myRole]}`}>
                      {g.myRole}
                    </span>
                  </div>
                  <p className="text-xs text-slate-500 mt-1">
                    {g.members.length} thành viên · Tổng chi: {formatVnd(g.totalGroupSpent)}
                  </p>
                </button>
              ))}
            </div>

            {/* Selected Group Detail */}
            {selected && (
              <div className="lg:col-span-8 space-y-5">
                <div className="bg-white border border-slate-200 rounded-2xl p-5 space-y-4">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <h2 className="text-xl font-bold text-slate-900">{selected.name}</h2>
                      {selected.description && <p className="text-xs text-slate-500 mt-0.5">{selected.description}</p>}
                      {selected.linkedWalletName && (
                        <p className="text-xs text-indigo-600 mt-1">
                          Ví liên kết: {selected.linkedWalletName} ({formatVnd(selected.linkedWalletBalance || 0)})
                        </p>
                      )}
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {selected.myRole !== 'VIEWER' && (
                        <button
                          onClick={() => {
                            setExpPaidBy(String(selected.members[0]?.userId || ''));
                            setShowExpense(true);
                          }}
                          className="px-3 py-1.5 rounded-xl bg-indigo-600 text-white text-xs font-medium flex items-center gap-1"
                        >
                          <Receipt size={14} /> Thêm chi tiêu
                        </button>
                      )}
                      {selected.myRole === 'OWNER' && (
                        <>
                          <button
                            onClick={() => setShowInvite(true)}
                            className="px-3 py-1.5 rounded-xl bg-emerald-50 text-emerald-700 border border-emerald-200 text-xs font-medium flex items-center gap-1"
                          >
                            <UserPlus size={14} /> Mời
                          </button>
                          <button
                            onClick={() => handleDeleteGroup(selected.groupId)}
                            className="p-1.5 rounded-xl text-slate-400 hover:text-rose-600 border border-slate-200"
                          >
                            <Trash2 size={14} />
                          </button>
                        </>
                      )}
                    </div>
                  </div>

                  {/* Simplified Settlements */}
                  <div className="p-4 rounded-xl bg-amber-50 border border-amber-200 space-y-2">
                    <h3 className="text-xs font-bold uppercase tracking-wider text-amber-800">
                      Gợi ý tất toán gọn nhất (Splitwise)
                    </h3>
                    {selected.settlements.length === 0 ? (
                      <p className="text-xs text-emerald-700 flex items-center gap-1">
                        <CheckCircle2 size={14} /> Mọi người đã cân bằng sòng phẳng!
                      </p>
                    ) : (
                      <div className="space-y-1.5">
                        {selected.settlements.map((s, idx) => (
                          <div key={idx} className="flex items-center justify-between text-sm bg-white px-3 py-2 rounded-lg border border-amber-100">
                            <span>
                              <strong>{s.fromName}</strong> trả <strong>{s.toName}</strong>:{' '}
                              <span className="font-bold text-rose-600">{formatVnd(s.amount)}</span>
                            </span>
                            {selected.myRole !== 'VIEWER' && (
                              <button
                                onClick={() => handleSettle(s)}
                                className="text-xs px-2.5 py-1 rounded-lg bg-emerald-600 text-white hover:bg-emerald-700"
                              >
                                Đánh dấu đã trả
                              </button>
                            )}
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  {/* Members & RBAC */}
                  <div>
                    <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-2 flex items-center gap-1">
                      <Shield size={13} /> Thành viên & Phân quyền (RBAC)
                    </h3>
                    <div className="space-y-1.5">
                      {selected.members.map((m) => {
                        const bal = selected.balances.find((b) => b.userId === m.userId)?.netBalance || 0;
                        return (
                          <div key={m.userId} className="flex items-center justify-between text-xs p-2.5 rounded-xl bg-slate-50">
                            <div>
                              <span className="font-semibold text-slate-800">{m.fullName}</span>
                              <span className="text-slate-400 ml-2">{m.email}</span>
                            </div>
                            <div className="flex items-center gap-3">
                              <span className={`font-semibold ${bal >= 0 ? 'text-emerald-600' : 'text-rose-600'}`}>
                                {bal >= 0 ? '+' : ''}{formatVnd(bal)}
                              </span>
                              {selected.myRole === 'OWNER' ? (
                                <select
                                  value={m.role}
                                  onChange={(e) => handleRoleChange(m.userId, e.target.value as GroupRole)}
                                  className="px-2 py-1 rounded-lg border border-slate-200 bg-white text-[11px] font-medium"
                                >
                                  <option value="OWNER">OWNER</option>
                                  <option value="EDITOR">EDITOR</option>
                                  <option value="VIEWER">VIEWER</option>
                                </select>
                              ) : (
                                <span className={`px-2 py-0.5 rounded-full font-semibold ${ROLE_BADGES[m.role]}`}>
                                  {m.role}
                                </span>
                              )}
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>

                  {/* Expense History */}
                  <div>
                    <h3 className="text-xs font-bold uppercase tracking-wider text-slate-500 mb-2">
                      Lịch sử chi tiêu nhóm ({selected.expenses.length})
                    </h3>
                    <div className="space-y-2 max-h-64 overflow-y-auto">
                      {selected.expenses.map((e) => (
                        <div key={e.expenseId} className="flex justify-between items-center text-xs p-3 rounded-xl border border-slate-100">
                          <div>
                            <p className="font-semibold text-slate-800">
                              {e.isSettlement ? '🤝 ' : '🧾 '}
                              {e.description}
                            </p>
                            <p className="text-slate-400">
                              {e.expenseDate} · {e.paidByName} trả · Chế độ: {e.splitMode}
                            </p>
                          </div>
                          <span className="font-bold text-slate-900">{formatVnd(e.totalAmount)}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>
        )}

        {/* Create Group Modal */}
        {showCreateGroup && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleCreateGroup} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3">
              <h2 className="text-lg font-bold text-slate-900">Tạo nhóm chi tiêu chung</h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Tên nhóm</label>
                <input
                  required
                  value={gName}
                  onChange={(e) => setGName(e.target.value)}
                  placeholder="VD: Du lịch Đà Lạt, Tiền phòng..."
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Mô tả</label>
                <input
                  value={gDesc}
                  onChange={(e) => setGDesc(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Liên kết ví chung (tùy chọn)</label>
                <select
                  value={gWalletId}
                  onChange={(e) => setGWalletId(e.target.value)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  <option value="">-- Không liên kết --</option>
                  {wallets.map((w) => (
                    <option key={w.walletId} value={w.walletId}>
                      {w.icon} {w.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowCreateGroup(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Tạo nhóm
                </button>
              </div>
            </form>
          </div>
        )}

        {/* Invite Member Modal */}
        {showInvite && selected && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleInvite} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3">
              <h2 className="text-lg font-bold text-slate-900">Mời thành viên vào "{selected.name}"</h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Email tài khoản Finverse</label>
                <input
                  required
                  type="email"
                  value={invEmail}
                  onChange={(e) => setInvEmail(e.target.value)}
                  placeholder="banbe@example.com"
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Vai trò (RBAC)</label>
                <select
                  value={invRole}
                  onChange={(e) => setInvRole(e.target.value as GroupRole)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  <option value="EDITOR">EDITOR (Thêm & tất toán chi tiêu)</option>
                  <option value="VIEWER">VIEWER (Chỉ xem)</option>
                  <option value="OWNER">OWNER (Toàn quyền)</option>
                </select>
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowInvite(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Mời ngay
                </button>
              </div>
            </form>
          </div>
        )}

        {/* Add Expense Modal */}
        {showExpense && selected && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleAddExpense} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3 max-h-[90vh] overflow-y-auto">
              <h2 className="text-lg font-bold text-slate-900">Thêm chi tiêu nhóm</h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Mô tả</label>
                <input
                  required
                  value={expDesc}
                  onChange={(e) => setExpDesc(e.target.value)}
                  placeholder="VD: Ăn tối, Thuê xe..."
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Tổng tiền (VNĐ)</label>
                  <input
                    required
                    type="number"
                    min="1"
                    value={expAmount}
                    onChange={(e) => setExpAmount(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-600 mb-1">Người trả tiền</label>
                  <select
                    value={expPaidBy}
                    onChange={(e) => setExpPaidBy(e.target.value)}
                    className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                  >
                    {selected.members.map((m) => (
                      <option key={m.userId} value={m.userId}>
                        {m.fullName}
                      </option>
                    ))}
                  </select>
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Chế độ chia</label>
                <select
                  value={expMode}
                  onChange={(e) => setExpMode(e.target.value as SplitMode)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  <option value="EQUAL">Chia đều (EQUAL)</option>
                  <option value="PERCENTAGE">Theo phần trăm (%)</option>
                  <option value="EXACT">Số tiền cụ thể (EXACT)</option>
                </select>
              </div>
              {expMode !== 'EQUAL' && (
                <div className="space-y-2 p-3 bg-slate-50 rounded-xl">
                  {selected.members.map((m) => (
                    <div key={m.userId} className="flex items-center justify-between gap-2 text-xs">
                      <span>{m.fullName}</span>
                      <input
                        type="number"
                        placeholder={expMode === 'PERCENTAGE' ? '%' : 'VNĐ'}
                        value={splitValues[m.userId] || ''}
                        onChange={(e) => setSplitValues({ ...splitValues, [m.userId]: e.target.value })}
                        className="w-28 px-2 py-1 border border-slate-200 rounded-lg bg-white"
                      />
                    </div>
                  ))}
                </div>
              )}
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowExpense(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Lưu chi tiêu
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
    </FinverseLayout>
  );
}
