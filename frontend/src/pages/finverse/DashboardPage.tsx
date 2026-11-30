import { useEffect, useState, useCallback } from 'react';
import {
  TrendingUp,
  TrendingDown,
  Wallet,
  AlertTriangle,
  Calendar,
} from 'lucide-react';
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Tooltip,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Legend,
} from 'recharts';
import api from '../../services/finverseApi';
import type { DashboardSummary } from '../../types/finverse';
import FinverseLayout from '../../components/finverse/FinverseLayout';

const CHART_COLORS = [
  '#4f46e5',
  '#0ea5e9',
  '#10b981',
  '#f59e0b',
  '#ef4444',
  '#8b5cf6',
  '#ec4899',
  '#64748b',
];

const formatCurrency = (n: number) =>
  new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(n);

const currentMonth = () => new Date().toISOString().slice(0, 7);

export default function DashboardPage() {
  const [month, setMonth] = useState(currentMonth);
  const [data, setData] = useState<DashboardSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchDashboard = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await api.get<DashboardSummary>('/dashboard', { params: { month } });
      setData(res.data);
    } catch {
      setError('Không thể tải dữ liệu tổng quan');
    } finally {
      setLoading(false);
    }
  }, [month]);

  useEffect(() => {
    fetchDashboard();
  }, [fetchDashboard]);

  return (
    <FinverseLayout>
      <div className="space-y-6">
        {/* Header + Month Filter */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="text-xl font-semibold text-gray-900">Tổng quan tài chính</h1>
            <p className="text-sm text-gray-500">
              Số liệu tính toán từ các giao dịch đã xác nhận (CONFIRMED)
            </p>
          </div>
          <div className="flex items-center gap-2 bg-white border border-gray-200 rounded-lg px-3 py-1.5">
            <Calendar size={16} className="text-gray-400" />
            <input
              type="month"
              value={month}
              onChange={(e) => setMonth(e.target.value)}
              className="text-sm text-gray-700 focus:outline-none"
            />
          </div>
        </div>

        {error && (
          <div className="p-3 bg-red-50 border border-red-200 text-red-700 text-sm rounded-lg">
            {error}
          </div>
        )}

        {loading ? (
          <div className="bg-white rounded-xl border border-gray-200 p-10 text-center text-sm text-gray-500">
            Đang tải dữ liệu...
          </div>
        ) : data && (
          <>
            {/* 3 KPI Cards */}
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <div className="bg-white rounded-xl border border-gray-200 p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-gray-500">Tổng Thu</span>
                  <span className="p-2 rounded-lg bg-emerald-50 text-emerald-600">
                    <TrendingUp size={18} />
                  </span>
                </div>
                <p className="mt-3 text-2xl font-bold text-emerald-600">
                  {formatCurrency(data.totalIncome)}
                </p>
                <p className="mt-1 text-xs text-gray-400">
                  Kỳ {data.periodMonth} •{' '}
                  <span className={data.incomeChangePct >= 0 ? 'text-emerald-600 font-medium' : 'text-rose-600 font-medium'}>
                    {data.incomeChangePct >= 0 ? '+' : ''}{data.incomeChangePct}% so với tháng trước
                  </span>
                </p>
              </div>

              <div className="bg-white rounded-xl border border-gray-200 p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-gray-500">Tổng Chi</span>
                  <span className="p-2 rounded-lg bg-rose-50 text-rose-600">
                    <TrendingDown size={18} />
                  </span>
                </div>
                <p className="mt-3 text-2xl font-bold text-rose-600">
                  {formatCurrency(data.totalExpense)}
                </p>
                <p className="mt-1 text-xs text-gray-400">
                  Kỳ {data.periodMonth} •{' '}
                  <span className={data.expenseChangePct <= 0 ? 'text-emerald-600 font-medium' : 'text-rose-600 font-medium'}>
                    {data.expenseChangePct >= 0 ? '+' : ''}{data.expenseChangePct}% so với tháng trước
                  </span>
                </p>
              </div>

              <div className="bg-white rounded-xl border border-gray-200 p-5">
                <div className="flex items-center justify-between">
                  <span className="text-sm font-medium text-gray-500">Số dư kỳ hiện tại</span>
                  <span className="p-2 rounded-lg bg-indigo-50 text-indigo-600">
                    <Wallet size={18} />
                  </span>
                </div>
                <p
                  className={`mt-3 text-2xl font-bold ${
                    data.balance >= 0 ? 'text-gray-900' : 'text-rose-600'
                  }`}
                >
                  {formatCurrency(data.balance)}
                </p>
                <p className="mt-1 text-xs text-gray-400">Thu − Chi trong kỳ</p>
              </div>
            </div>

            {/* Budget Alerts */}
            {data.budgetAlerts.length > 0 && (
              <div className="bg-amber-50 border border-amber-200 rounded-xl p-4 space-y-2.5">
                <div className="flex items-center gap-2 text-amber-800 font-medium text-sm">
                  <AlertTriangle size={18} className="text-amber-600 shrink-0" />
                  <span>Cảnh báo ngân sách kỳ {data.periodMonth}</span>
                </div>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
                  {data.budgetAlerts.map((b) => (
                    <div
                      key={b.budgetId}
                      className="bg-white border border-amber-200 rounded-lg px-3.5 py-2.5 flex items-center justify-between gap-3"
                    >
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-gray-900 truncate">
                          {b.categoryIcon} {b.categoryName}
                        </p>
                        <p className="text-xs text-gray-500">
                          {formatCurrency(b.spentAmount)} / {formatCurrency(b.limitAmount)}
                        </p>
                      </div>
                      <span className="shrink-0 px-2 py-0.5 rounded-full text-xs font-semibold bg-rose-100 text-rose-700">
                        {b.usagePercent.toFixed(1)}%
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {/* Charts */}
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              {/* Expense Breakdown Pie Chart */}
              <div className="bg-white rounded-xl border border-gray-200 p-5">
                <h2 className="text-sm font-semibold text-gray-900 mb-4">
                  Cơ cấu chi tiêu theo danh mục ({data.periodMonth})
                </h2>
                {data.expenseByCategory.length === 0 ? (
                  <div className="h-64 flex items-center justify-center text-sm text-gray-400">
                    Chưa có giao dịch chi tiêu đã xác nhận trong kỳ này
                  </div>
                ) : (
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 items-center">
                    <div className="h-60">
                      <ResponsiveContainer width="100%" height="100%">
                        <PieChart>
                          <Pie
                            data={data.expenseByCategory}
                            dataKey="amount"
                            nameKey="categoryName"
                            cx="50%"
                            cy="50%"
                            innerRadius={48}
                            outerRadius={82}
                            paddingAngle={2}
                          >
                            {data.expenseByCategory.map((_, idx) => (
                              <Cell
                                key={idx}
                                fill={CHART_COLORS[idx % CHART_COLORS.length]}
                              />
                            ))}
                          </Pie>
                          <Tooltip
                            formatter={(value) => formatCurrency(Number(value ?? 0))}
                          />
                        </PieChart>
                      </ResponsiveContainer>
                    </div>
                    <div className="space-y-2 max-h-60 overflow-y-auto pr-1">
                      {data.expenseByCategory.map((item, idx) => (
                        <div
                          key={item.categoryName + idx}
                          className="flex items-center justify-between text-xs gap-2"
                        >
                          <div className="flex items-center gap-2 min-w-0">
                            <span
                              className="w-2.5 h-2.5 rounded-full shrink-0"
                              style={{
                                backgroundColor: CHART_COLORS[idx % CHART_COLORS.length],
                              }}
                            />
                            <span className="truncate text-gray-700">
                              {item.categoryIcon} {item.categoryName}
                            </span>
                          </div>
                          <span className="shrink-0 font-medium text-gray-900">
                            {item.percentage.toFixed(1)}%
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>

              {/* Income vs Expense Comparison Bar Chart */}
              <div className="bg-white rounded-xl border border-gray-200 p-5">
                <h2 className="text-sm font-semibold text-gray-900 mb-4">
                  So sánh Thu – Chi (6 tháng gần nhất)
                </h2>
                <div className="h-64">
                  <ResponsiveContainer width="100%" height="100%">
                    <BarChart data={data.monthlyComparison}>
                      <CartesianGrid strokeDasharray="3 3" stroke="#f1f5f9" />
                      <XAxis dataKey="month" tick={{ fontSize: 12 }} />
                      <YAxis
                        tick={{ fontSize: 11 }}
                        tickFormatter={(v) =>
                          v >= 1_000_000
                            ? `${(v / 1_000_000).toFixed(1)}M`
                            : `${Math.round(v / 1000)}k`
                        }
                      />
                      <Tooltip
                        formatter={(value) => formatCurrency(Number(value ?? 0))}
                      />
                      <Legend wrapperStyle={{ fontSize: 12 }} />
                      <Bar dataKey="income" name="Thu nhập" fill="#10b981" radius={[4, 4, 0, 0]} />
                      <Bar dataKey="expense" name="Chi tiêu" fill="#f43f5e" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                </div>
              </div>
            </div>

            {/* Extended Metrics: Net Worth, Savings Rate, Projected Spend */}
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              <div className="bg-white rounded-xl border border-gray-200 p-4">
                <span className="text-xs font-medium text-gray-500">Tổng tài sản ròng (Đa ví)</span>
                <p className="mt-1 text-xl font-bold text-indigo-700">{formatCurrency(data.totalNetWorth ?? 0)}</p>
                <p className="text-xs text-gray-400 mt-0.5">{data.wallets?.length ?? 0} nguồn tiền đang theo dõi</p>
              </div>
              <div className="bg-white rounded-xl border border-gray-200 p-4">
                <span className="text-xs font-medium text-gray-500">Tỷ lệ tiết kiệm kỳ này</span>
                <p className={`mt-1 text-xl font-bold ${data.savingsRate >= 20 ? 'text-emerald-600' : 'text-amber-600'}`}>
                  {data.savingsRate ?? 0}%
                </p>
                <p className="text-xs text-gray-400 mt-0.5">Mục tiêu khuyến nghị: ≥ 20%</p>
              </div>
              <div className="bg-white rounded-xl border border-gray-200 p-4">
                <span className="text-xs font-medium text-gray-500">Dự báo chi cuối tháng</span>
                <p className="mt-1 text-xl font-bold text-gray-900">{formatCurrency(data.projectedExpense ?? data.totalExpense)}</p>
                <p className="text-xs text-gray-400 mt-0.5">Ước tính theo tốc độ chi/ngày hiện tại</p>
              </div>
            </div>

            {/* Top 5 Largest Expenses & Wallets Breakdown */}
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <div className="bg-white rounded-xl border border-gray-200 p-5">
                <h2 className="text-sm font-semibold text-gray-900 mb-3">
                  Top 5 khoản chi lớn nhất ({data.periodMonth})
                </h2>
                {(!data.topExpenses || data.topExpenses.length === 0) ? (
                  <p className="text-xs text-gray-400 py-4">Chưa có khoản chi nào trong kỳ.</p>
                ) : (
                  <div className="space-y-2.5">
                    {data.topExpenses.map((t) => (
                      <div key={t.txId} className="flex items-center justify-between text-xs py-1.5 border-b border-gray-100 last:border-0">
                        <div className="flex items-center gap-2 min-w-0">
                          <span>{t.categoryIcon}</span>
                          <div className="min-w-0">
                            <p className="font-medium text-gray-800 truncate">{t.note || t.categoryName}</p>
                            <p className="text-[11px] text-gray-400">{t.txDate} • {t.categoryName}</p>
                          </div>
                        </div>
                        <span className="font-semibold text-rose-600 shrink-0 ml-2">{formatCurrency(t.amount)}</span>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="bg-white rounded-xl border border-gray-200 p-5">
                <h2 className="text-sm font-semibold text-gray-900 mb-3">
                  Số dư các nguồn tiền (Ví)
                </h2>
                {(!data.wallets || data.wallets.length === 0) ? (
                  <p className="text-xs text-gray-400 py-4">Chưa có ví nào.</p>
                ) : (
                  <div className="space-y-2.5">
                    {data.wallets.map((w) => (
                      <div key={w.walletId} className="flex items-center justify-between text-xs py-1.5 border-b border-gray-100 last:border-0">
                        <div className="flex items-center gap-2">
                          <span>{w.icon}</span>
                          <span className="font-medium text-gray-800">{w.name}</span>
                        </div>
                        <span className={`font-semibold ${w.balance >= 0 ? 'text-gray-900' : 'text-rose-600'}`}>
                          {formatCurrency(w.balance)}
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </>
        )}
      </div>
    </FinverseLayout>
  );
}
