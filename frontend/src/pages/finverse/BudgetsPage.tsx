import { useEffect, useState, useCallback } from 'react';
import {
  Plus,
  Pencil,
  Trash2,
  PiggyBank,
  Target,
  Bell,
  Calendar,
  PlusCircle,
} from 'lucide-react';
import api from '../../services/finverseApi';
import type {
  Budget,
  Category,
  SavingGoal,
  AiLogAlert,
} from '../../types/finverse';
import FinverseLayout from '../../components/finverse/FinverseLayout';

const formatCurrency = (n: number) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n);

const currentMonth = () => new Date().toISOString().slice(0, 7);

export default function BudgetsPage() {
  const [month, setMonth] = useState(currentMonth);
  const [budgets, setBudgets] = useState<Budget[]>([]);
  const [goals, setGoals] = useState<SavingGoal[]>([]);
  const [alerts, setAlerts] = useState<AiLogAlert[]>([]);
  const [expenseCategories, setExpenseCategories] = useState<Category[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Budget Modal
  const [showBudgetModal, setShowBudgetModal] = useState(false);
  const [editBudget, setEditBudget] = useState<Budget | null>(null);
  const [budgetForm, setBudgetForm] = useState({
    categoryId: '',
    limitAmount: '',
    alertThreshold: '90',
  });

  // Goal Modal
  const [showGoalModal, setShowGoalModal] = useState(false);
  const [editGoal, setEditGoal] = useState<SavingGoal | null>(null);
  const [goalForm, setGoalForm] = useState({
    goalName: '',
    targetAmount: '',
    currentAmount: '0',
    deadline: '',
  });

  // Deposit Modal
  const [depositGoal, setDepositGoal] = useState<SavingGoal | null>(null);
  const [depositAmount, setDepositAmount] = useState('');

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [bRes, gRes, aRes, cRes] = await Promise.all([
        api.get<Budget[]>('/budgets', { params: { month } }),
        api.get<SavingGoal[]>('/goals'),
        api.get<AiLogAlert[]>('/budgets/alerts'),
        api.get<Category[]>('/categories'),
      ]);
      setBudgets(bRes.data);
      setGoals(gRes.data);
      setAlerts(aRes.data);
      setExpenseCategories(cRes.data.filter((c) => c.type === 'EXPENSE'));
    } catch {
      setError('Không thể tải dữ liệu ngân sách & mục tiêu');
    } finally {
      setLoading(false);
    }
  }, [month]);

  useEffect(() => {
    fetchData();
  }, [fetchData]);

  // ── Budget Handlers ────────────────────────────────────────────────

  const openCreateBudget = () => {
    setEditBudget(null);
    setBudgetForm({
      categoryId: expenseCategories[0]?.categoryId ? String(expenseCategories[0].categoryId) : '',
      limitAmount: '',
      alertThreshold: '90',
    });
    setShowBudgetModal(true);
  };

  const openEditBudget = (b: Budget) => {
    setEditBudget(b);
    setBudgetForm({
      categoryId: String(b.categoryId),
      limitAmount: String(b.limitAmount),
      alertThreshold: String(b.alertThreshold),
    });
    setShowBudgetModal(true);
  };

  const handleBudgetSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      if (editBudget) {
        await api.put(`/budgets/${editBudget.budgetId}`, {
          limitAmount: Number(budgetForm.limitAmount),
          alertThreshold: Number(budgetForm.alertThreshold),
        });
      } else {
        await api.post('/budgets', {
          categoryId: Number(budgetForm.categoryId),
          periodMonth: month,
          limitAmount: Number(budgetForm.limitAmount),
          alertThreshold: Number(budgetForm.alertThreshold),
        });
      }
      setShowBudgetModal(false);
      fetchData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Lỗi khi lưu ngân sách');
    }
  };

  const handleDeleteBudget = async (id: number) => {
    if (!confirm('Xóa ngân sách này?')) return;
    await api.delete(`/budgets/${id}`);
    fetchData();
  };

  const handleCopyPreviousMonth = async () => {
    setError('');
    try {
      await api.post('/budgets/copy-previous', null, { params: { month } });
      fetchData();
    } catch {
      setError('Không thể sao chép ngân sách tháng trước');
    }
  };

  // ── Goal Handlers ──────────────────────────────────────────────────

  const openCreateGoal = () => {
    setEditGoal(null);
    const defaultDeadline = new Date();
    defaultDeadline.setMonth(defaultDeadline.getMonth() + 6);
    setGoalForm({
      goalName: '',
      targetAmount: '',
      currentAmount: '0',
      deadline: defaultDeadline.toISOString().slice(0, 10),
    });
    setShowGoalModal(true);
  };

  const openEditGoal = (g: SavingGoal) => {
    setEditGoal(g);
    setGoalForm({
      goalName: g.goalName,
      targetAmount: String(g.targetAmount),
      currentAmount: String(g.currentAmount),
      deadline: g.deadline,
    });
    setShowGoalModal(true);
  };

  const handleGoalSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      const payload = {
        goalName: goalForm.goalName.trim(),
        targetAmount: Number(goalForm.targetAmount),
        currentAmount: Number(goalForm.currentAmount || 0),
        deadline: goalForm.deadline,
      };
      if (editGoal) {
        await api.put(`/goals/${editGoal.goalId}`, payload);
      } else {
        await api.post('/goals', payload);
      }
      setShowGoalModal(false);
      fetchData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Lỗi khi lưu mục tiêu tiết kiệm');
    }
  };

  const handleDeposit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!depositGoal) return;
    try {
      await api.patch(`/goals/${depositGoal.goalId}/deposit`, {
        amount: Number(depositAmount),
      });
      setDepositGoal(null);
      setDepositAmount('');
      fetchData();
    } catch (err: any) {
      setError(err.response?.data?.message || 'Lỗi khi nạp thêm tiền tích lũy');
    }
  };

  const handleDeleteGoal = async (id: number) => {
    if (!confirm('Xóa mục tiêu tiết kiệm này?')) return;
    await api.delete(`/goals/${id}`);
    fetchData();
  };

  const barColor = (status: Budget['statusLevel']) => {
    if (status === 'DANGER') return 'bg-rose-500';
    if (status === 'WARNING') return 'bg-amber-400';
    return 'bg-emerald-500';
  };

  return (
    <FinverseLayout>
      <div className="space-y-6">
        {error && (
          <div className="p-3 bg-red-50 border border-red-200 text-red-700 text-sm rounded-lg">
            {error}
          </div>
        )}

        {/* ── Section 1: Budgets ─────────────────────────────────────── */}
        <section className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <PiggyBank size={20} className="text-indigo-600" />
              <h1 className="text-xl font-semibold text-gray-900">
                Ngân sách chi tiêu
              </h1>
            </div>
            <div className="flex items-center gap-2">
              <div className="flex items-center gap-1.5 bg-white border border-gray-200 rounded-lg px-2.5 py-1.5">
                <Calendar size={15} className="text-gray-400" />
                <input
                  type="month"
                  value={month}
                  onChange={(e) => setMonth(e.target.value)}
                  className="text-sm text-gray-700 focus:outline-none"
                />
              </div>
              <button
                onClick={handleCopyPreviousMonth}
                className="flex items-center gap-1.5 bg-white border border-gray-300 text-gray-700 px-3 py-1.5 rounded-lg text-sm hover:bg-gray-50 transition-colors"
                title="Sao chép các hạn mức từ tháng trước sang tháng này"
              >
                Sao chép tháng trước
              </button>
              <button
                onClick={openCreateBudget}
                className="flex items-center gap-1.5 bg-indigo-600 text-white px-3 py-1.5 rounded-lg text-sm hover:bg-indigo-700 transition-colors"
              >
                <Plus size={16} /> Đặt ngân sách
              </button>
            </div>
          </div>

          {loading ? (
            <div className="bg-white rounded-xl border border-gray-200 p-8 text-center text-sm text-gray-500">
              Đang tải...
            </div>
          ) : budgets.length === 0 ? (
            <div className="bg-white rounded-xl border border-gray-200 p-8 text-center text-sm text-gray-500">
              Chưa có ngân sách nào cho tháng {month}. Nhấn "Đặt ngân sách" để bắt đầu theo dõi.
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {budgets.map((b) => {
                const widthPct = Math.min(100, b.usagePercent);
                return (
                  <div
                    key={b.budgetId}
                    className="bg-white rounded-xl border border-gray-200 p-4 space-y-3"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <h3 className="text-sm font-semibold text-gray-900">
                          {b.categoryIcon} {b.categoryName}
                        </h3>
                        <p className="text-xs text-gray-500 mt-0.5">
                          Đã chi {formatCurrency(b.spentAmount)} / {formatCurrency(b.limitAmount)}
                        </p>
                      </div>
                      <div className="flex items-center gap-1">
                        <span
                          className={`text-xs font-semibold px-2 py-0.5 rounded-full ${
                            b.statusLevel === 'DANGER'
                              ? 'bg-rose-100 text-rose-700'
                              : b.statusLevel === 'WARNING'
                              ? 'bg-amber-100 text-amber-700'
                              : 'bg-emerald-100 text-emerald-700'
                          }`}
                        >
                          {b.usagePercent.toFixed(1)}%
                        </span>
                        <button
                          onClick={() => openEditBudget(b)}
                          className="p-1 text-gray-400 hover:text-indigo-600"
                          title="Chỉnh sửa"
                        >
                          <Pencil size={14} />
                        </button>
                        <button
                          onClick={() => handleDeleteBudget(b.budgetId)}
                          className="p-1 text-gray-400 hover:text-rose-600"
                          title="Xóa"
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    </div>

                    <div className="w-full bg-gray-100 rounded-full h-2.5 overflow-hidden">
                      <div
                        className={`h-2.5 rounded-full transition-all ${barColor(b.statusLevel)}`}
                        style={{ width: `${widthPct}%` }}
                      />
                    </div>

                    <div className="flex items-center justify-between text-xs text-gray-400">
                      <span>Ngưỡng cảnh báo: {b.alertThreshold}%</span>
                      <span>
                        Còn lại:{' '}
                        <strong className="text-gray-700">
                          {formatCurrency(Math.max(0, b.limitAmount - b.spentAmount))}
                        </strong>
                      </span>
                    </div>

                    {b.projectedSpent > 0 && (
                      <div className="text-[11px] text-gray-500 bg-gray-50 rounded-lg px-2.5 py-1.5 flex items-center justify-between">
                        <span>Dự kiến cuối tháng: <strong>{formatCurrency(b.projectedSpent)}</strong></span>
                        {b.estimatedDaysToLimit !== null && b.estimatedDaysToLimit > 0 && (
                          <span className="text-amber-700 font-medium">
                            ~{b.estimatedDaysToLimit} ngày chạm trần
                          </span>
                        )}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </section>

        {/* ── Section 2: Saving Goals ────────────────────────────────── */}
        <section className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-2">
              <Target size={20} className="text-indigo-600" />
              <h2 className="text-lg font-semibold text-gray-900">Mục tiêu tiết kiệm</h2>
            </div>
            <button
              onClick={openCreateGoal}
              className="flex items-center gap-1.5 bg-white border border-indigo-600 text-indigo-600 px-3 py-1.5 rounded-lg text-sm hover:bg-indigo-50 transition-colors"
            >
              <Plus size={16} /> Thêm mục tiêu
            </button>
          </div>

          {goals.length === 0 ? (
            <div className="bg-white rounded-xl border border-gray-200 p-8 text-center text-sm text-gray-500">
              Chưa có mục tiêu tiết kiệm nào. Hãy tạo mục tiêu để hệ thống tính số tiền cần tích lũy mỗi tháng.
            </div>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {goals.map((g) => (
                <div
                  key={g.goalId}
                  className="bg-white rounded-xl border border-gray-200 p-4 space-y-3"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <h3 className="text-sm font-semibold text-gray-900">{g.goalName}</h3>
                      <p className="text-xs text-gray-500 mt-0.5">
                        Hạn chót: {g.deadline} • Còn {g.remainingMonths} tháng
                      </p>
                    </div>
                    <div className="flex items-center gap-1">
                      <button
                        onClick={() => {
                          setDepositGoal(g);
                          setDepositAmount('');
                        }}
                        className="p-1 text-emerald-600 hover:bg-emerald-50 rounded"
                        title="Nạp thêm tiền"
                      >
                        <PlusCircle size={15} />
                      </button>
                      <button
                        onClick={() => openEditGoal(g)}
                        className="p-1 text-gray-400 hover:text-indigo-600"
                        title="Chỉnh sửa"
                      >
                        <Pencil size={14} />
                      </button>
                      <button
                        onClick={() => handleDeleteGoal(g.goalId)}
                        className="p-1 text-gray-400 hover:text-rose-600"
                        title="Xóa"
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  </div>

                  <div className="w-full bg-gray-100 rounded-full h-2.5 overflow-hidden">
                    <div
                      className={`h-2.5 rounded-full ${
                        g.completed ? 'bg-emerald-500' : 'bg-indigo-600'
                      }`}
                      style={{ width: `${Math.min(100, g.progressPercent)}%` }}
                    />
                  </div>

                  <div className="flex items-center justify-between text-xs">
                    <span className="text-gray-500">
                      {formatCurrency(g.currentAmount)} / {formatCurrency(g.targetAmount)} ({g.progressPercent.toFixed(1)}%)
                    </span>
                    <span className="font-medium text-indigo-700">
                      {g.completed
                        ? 'Đã hoàn thành!'
                        : `Cần ${formatCurrency(g.monthlyRequiredAmount)}/tháng`}
                    </span>
                  </div>

                  {/* Milestones 25% / 50% / 75% / 100% */}
                  <div className="flex items-center gap-1.5 pt-1">
                    {[25, 50, 75, 100].map((m) => (
                      <span
                        key={m}
                        className={`text-[10px] px-2 py-0.5 rounded-full font-medium ${
                          g.progressPercent >= m
                            ? 'bg-emerald-100 text-emerald-700'
                            : 'bg-gray-100 text-gray-400'
                        }`}
                      >
                        {m}%
                      </span>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        {/* ── Section 3: Recent Alert Logs ───────────────────────────── */}
        {alerts.length > 0 && (
          <section className="bg-white rounded-xl border border-gray-200 p-4 space-y-2.5">
            <div className="flex items-center gap-2 text-sm font-semibold text-gray-900">
              <Bell size={16} className="text-amber-600" />
              <span>Lịch sử cảnh báo vượt ngưỡng</span>
            </div>
            <div className="divide-y divide-gray-100">
              {alerts.slice(0, 5).map((a) => (
                <div key={a.logId} className="py-2 flex items-center justify-between gap-3 text-xs">
                  <span className="text-gray-700">{a.responseContent}</span>
                  <span className="shrink-0 text-gray-400">
                    {new Date(a.createdAt).toLocaleString('vi-VN')}
                  </span>
                </div>
              ))}
            </div>
          </section>
        )}
      </div>

      {/* ── Budget Modal ─────────────────────────────────────────────── */}
      {showBudgetModal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form
            onSubmit={handleBudgetSubmit}
            className="bg-white rounded-xl max-w-md w-full p-5 space-y-4"
          >
            <h3 className="text-base font-semibold text-gray-900">
              {editBudget ? 'Chỉnh sửa ngân sách' : `Đặt ngân sách tháng ${month}`}
            </h3>

            {!editBudget && (
              <div>
                <label className="block text-xs font-medium text-gray-700 mb-1">
                  Danh mục chi tiêu
                </label>
                <select
                  value={budgetForm.categoryId}
                  onChange={(e) => setBudgetForm({ ...budgetForm, categoryId: e.target.value })}
                  required
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
                >
                  {expenseCategories.map((c) => (
                    <option key={c.categoryId} value={c.categoryId}>
                      {c.icon} {c.name}
                    </option>
                  ))}
                </select>
              </div>
            )}

            <div>
              <label className="block text-xs font-medium text-gray-700 mb-1">
                Hạn mức chi tiêu (VND)
              </label>
              <input
                type="number"
                min="1"
                required
                value={budgetForm.limitAmount}
                onChange={(e) => setBudgetForm({ ...budgetForm, limitAmount: e.target.value })}
                className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-gray-700 mb-1">
                Ngưỡng cảnh báo (%)
              </label>
              <input
                type="number"
                min="1"
                max="100"
                required
                value={budgetForm.alertThreshold}
                onChange={(e) => setBudgetForm({ ...budgetForm, alertThreshold: e.target.value })}
                className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
              />
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowBudgetModal(false)}
                className="px-3 py-1.5 text-sm text-gray-600 hover:bg-gray-100 rounded-lg"
              >
                Hủy
              </button>
              <button
                type="submit"
                className="px-4 py-1.5 text-sm bg-indigo-600 text-white rounded-lg hover:bg-indigo-700"
              >
                Lưu
              </button>
            </div>
          </form>
        </div>
      )}

      {/* ── Saving Goal Modal ────────────────────────────────────────── */}
      {showGoalModal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form
            onSubmit={handleGoalSubmit}
            className="bg-white rounded-xl max-w-md w-full p-5 space-y-4"
          >
            <h3 className="text-base font-semibold text-gray-900">
              {editGoal ? 'Chỉnh sửa mục tiêu tiết kiệm' : 'Thêm mục tiêu tiết kiệm'}
            </h3>

            <div>
              <label className="block text-xs font-medium text-gray-700 mb-1">
                Tên mục tiêu
              </label>
              <input
                type="text"
                required
                value={goalForm.goalName}
                onChange={(e) => setGoalForm({ ...goalForm, goalName: e.target.value })}
                placeholder="VD: Quỹ dự phòng 6 tháng"
                className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-medium text-gray-700 mb-1">
                  Số tiền mục tiêu
                </label>
                <input
                  type="number"
                  min="1"
                  required
                  value={goalForm.targetAmount}
                  onChange={(e) => setGoalForm({ ...goalForm, targetAmount: e.target.value })}
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-gray-700 mb-1">
                  Đã tích lũy
                </label>
                <input
                  type="number"
                  min="0"
                  value={goalForm.currentAmount}
                  onChange={(e) => setGoalForm({ ...goalForm, currentAmount: e.target.value })}
                  className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-medium text-gray-700 mb-1">
                Hạn chót
              </label>
              <input
                type="date"
                required
                value={goalForm.deadline}
                onChange={(e) => setGoalForm({ ...goalForm, deadline: e.target.value })}
                className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
              />
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowGoalModal(false)}
                className="px-3 py-1.5 text-sm text-gray-600 hover:bg-gray-100 rounded-lg"
              >
                Hủy
              </button>
              <button
                type="submit"
                className="px-4 py-1.5 text-sm bg-indigo-600 text-white rounded-lg hover:bg-indigo-700"
              >
                Lưu
              </button>
            </div>
          </form>
        </div>
      )}

      {/* ── Deposit Modal ────────────────────────────────────────────── */}
      {depositGoal && (
        <div className="fixed inset-0 bg-black/40 flex items-center justify-center p-4 z-50">
          <form
            onSubmit={handleDeposit}
            className="bg-white rounded-xl max-w-sm w-full p-5 space-y-4"
          >
            <h3 className="text-base font-semibold text-gray-900">
              Nạp thêm vào "{depositGoal.goalName}"
            </h3>
            <div>
              <label className="block text-xs font-medium text-gray-700 mb-1">
                Số tiền nạp thêm (VND)
              </label>
              <input
                type="number"
                min="1"
                required
                value={depositAmount}
                onChange={(e) => setDepositAmount(e.target.value)}
                className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setDepositGoal(null)}
                className="px-3 py-1.5 text-sm text-gray-600 hover:bg-gray-100 rounded-lg"
              >
                Hủy
              </button>
              <button
                type="submit"
                className="px-4 py-1.5 text-sm bg-emerald-600 text-white rounded-lg hover:bg-emerald-700"
              >
                Xác nhận
              </button>
            </div>
          </form>
        </div>
      )}
    </FinverseLayout>
  );
}
