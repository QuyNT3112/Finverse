import { useEffect, useState } from 'react';
import { Webhook, Plus, Copy, Play, Power, Trash2, Mail, RefreshCw } from 'lucide-react';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import api from '../../services/finverseApi';
import type { Wallet, WalletSummary, WebhookConfig, WebhookProvider } from '../../types/finverse';

export default function WebhooksPage({ embedded = false }: { embedded?: boolean }) {
  const [configs, setConfigs] = useState<WebhookConfig[]>([]);
  const [wallets, setWallets] = useState<Wallet[]>([]);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [simTarget, setSimTarget] = useState<WebhookConfig | null>(null);
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');

  const [provider, setProvider] = useState<WebhookProvider>('GMAIL_IMAP');
  const [name, setName] = useState('');
  const [targetWalletId, setTargetWalletId] = useState('');
  const [imapEmail, setImapEmail] = useState('');
  const [imapAppPassword, setImapAppPassword] = useState('');
  const [imapSenderFilter, setImapSenderFilter] = useState('');
  const [syncingId, setSyncingId] = useState<number | null>(null);

  const [rawText, setRawText] = useState('TK 1029384 -150,000 VND luc 01/12/2026 ND: GrabBike di lam');

  const load = async () => {
    setLoading(true);
    try {
      const [cRes, wRes] = await Promise.all([
        api.get<WebhookConfig[]>('/webhooks/configs'),
        api.get<WalletSummary>('/wallets'),
      ]);
      setConfigs(cRes.data);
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
      await api.post('/webhooks/configs', {
        provider,
        name,
        targetWalletId: targetWalletId ? Number(targetWalletId) : null,
        imapEmail: provider === 'GMAIL_IMAP' && imapEmail ? imapEmail : null,
        imapAppPassword: provider === 'GMAIL_IMAP' && imapAppPassword ? imapAppPassword : null,
        imapSenderFilter: provider === 'GMAIL_IMAP' && imapSenderFilter ? imapSenderFilter : null,
      });
      setName('');
      setTargetWalletId('');
      setImapEmail('');
      setImapAppPassword('');
      setImapSenderFilter('');
      setShowCreate(false);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi tạo webhook');
    }
  };

  const handleToggle = async (id: number) => {
    await api.patch(`/webhooks/configs/${id}/toggle`);
    load();
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Xóa kết nối webhook này?')) return;
    await api.delete(`/webhooks/configs/${id}`);
    load();
  };

  const handleSyncNow = async (id: number) => {
    setSyncingId(id);
    setError('');
    setMessage('');
    try {
      const res = await api.post<{ message: string }>(`/webhooks/configs/${id}/sync-now`);
      setMessage(res.data.message);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi quét Gmail IMAP');
    } finally {
      setSyncingId(null);
    }
  };

  const handleSimulate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!simTarget) return;
    setError('');
    setMessage('');
    try {
      const res = await api.post(`/webhooks/configs/${simTarget.configId}/simulate`, { rawText });
      setMessage(
        `Đã đồng bộ thành công giao dịch Nháp (DRAFT): ${res.data.type} ${new Intl.NumberFormat('vi-VN').format(
          res.data.amount
        )} ₫ — "${res.data.note}". Hãy vào mục Giao dịch -> Nháp để duyệt!`
      );
      setSimTarget(null);
      load();
    } catch (err: unknown) {
      setError((err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Lỗi mô phỏng');
    }
  };

  const copyUrl = (path: string) => {
    const fullUrl = `${window.location.origin}${path}`;
    navigator.clipboard.writeText(fullUrl);
    setMessage(`Đã sao chép URL Webhook: ${fullUrl}`);
  };

  const content = (
      <div className="space-y-6">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <Webhook className="text-indigo-600" size={24} />
              Đồng bộ Biến động số dư (Webhook / Email)
            </h1>
            <p className="text-sm text-slate-500 mt-1">
              Nhận thông báo từ SePay, Casso hoặc Gmail Apps Script theo thời gian thực và tự động tạo giao dịch Nháp (DRAFT).
            </p>
          </div>
          <button
            onClick={() => setShowCreate(true)}
            className="px-3.5 py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white text-sm font-medium flex items-center gap-1.5"
          >
            <Plus size={16} /> Tạo kết nối mới
          </button>
        </div>

        {message && (
          <div className="p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-sm">{message}</div>
        )}
        {error && (
          <div className="p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-700 text-sm">{error}</div>
        )}

        {loading ? (
          <p className="text-sm text-slate-400">Đang tải...</p>
        ) : configs.length === 0 ? (
          <div className="bg-white border border-dashed border-slate-300 rounded-2xl p-10 text-center text-slate-500 text-sm">
            Chưa có kết nối Webhook/Email nào. Hãy tạo 1 kết nối SePay/Casso/Gmail để bắt đầu đồng bộ tự động.
          </div>
        ) : (
          <div className="space-y-4">
            {configs.map((c) => (
              <div key={c.configId} className="bg-white border border-slate-200 rounded-2xl p-5 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-indigo-50 text-indigo-700">
                      {c.provider}
                    </span>
                    <h3 className="font-semibold text-slate-900">{c.name}</h3>
                    <span
                      className={`text-xs px-2 py-0.5 rounded-full ${
                        c.isActive ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-100 text-slate-500'
                      }`}
                    >
                      {c.isActive ? 'Đang bật' : 'Tạm tắt'}
                    </span>
                  </div>
                  <div className="flex items-center gap-2">
                    {c.provider === 'GMAIL_IMAP' && c.hasImapCredentials && (
                      <button
                        disabled={syncingId === c.configId}
                        onClick={() => handleSyncNow(c.configId)}
                        className="px-3 py-1.5 rounded-xl bg-emerald-50 hover:bg-emerald-100 text-emerald-700 text-xs font-medium flex items-center gap-1 disabled:opacity-50"
                      >
                        <RefreshCw size={13} className={syncingId === c.configId ? 'animate-spin' : ''} />
                        {syncingId === c.configId ? 'Đang quét...' : 'Quét Email ngay'}
                      </button>
                    )}
                    <button
                      onClick={() => setSimTarget(c)}
                      className="px-3 py-1.5 rounded-xl bg-indigo-50 hover:bg-indigo-100 text-indigo-700 text-xs font-medium flex items-center gap-1"
                    >
                      <Play size={13} /> Test / Mô phỏng
                    </button>
                    <button
                      onClick={() => handleToggle(c.configId)}
                      className="p-1.5 rounded-xl border border-slate-200 text-slate-500 hover:text-indigo-600"
                      title="Bật/Tắt"
                    >
                      <Power size={15} />
                    </button>
                    <button
                      onClick={() => handleDelete(c.configId)}
                      className="p-1.5 rounded-xl border border-slate-200 text-slate-400 hover:text-rose-600"
                    >
                      <Trash2 size={15} />
                    </button>
                  </div>
                </div>

                <div className="flex items-center justify-between bg-slate-50 px-3 py-2 rounded-xl border border-slate-200 text-xs">
                  <code className="text-slate-700 truncate">POST {c.webhookUrl}</code>
                  <button
                    onClick={() => copyUrl(c.webhookUrl)}
                    className="ml-2 text-indigo-600 hover:text-indigo-800 flex items-center gap-1 shrink-0 font-medium"
                  >
                    <Copy size={13} /> Copy URL
                  </button>
                </div>

                <div className="flex flex-wrap gap-4 text-xs text-slate-500">
                  {c.hasImapCredentials && c.imapEmail && (
                    <span className="flex items-center gap-1 text-indigo-600 font-medium">
                      <Mail size={12} /> {c.imapEmail} (tự quét mỗi 60s)
                    </span>
                  )}
                  <span>Ví đích: {c.targetWalletName || 'Chưa gắn'}</span>
                  <span>Đã đồng bộ: {c.syncedCount} giao dịch</span>
                  {c.lastSyncedAt && <span>Lần cuối: {c.lastSyncedAt.replace('T', ' ').slice(0, 19)}</span>}
                </div>
              </div>
            ))}
          </div>
        )}

        {showCreate && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleCreate} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3">
              <h2 className="text-lg font-bold text-slate-900">Tạo kết nối Webhook / Email</h2>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Nguồn đồng bộ</label>
                <select
                  value={provider}
                  onChange={(e) => setProvider(e.target.value as WebhookProvider)}
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                >
                  <option value="GMAIL_IMAP">Gmail IMAP (Đọc trực tiếp hộp thư)</option>
                  <option value="SEPAY">SePay Webhook</option>
                  <option value="CASSO">Casso Webhook</option>
                  <option value="CUSTOM">Custom Webhook</option>
                </select>
              </div>
              {provider === 'GMAIL_IMAP' && (
                <div className="p-3 bg-indigo-50/70 rounded-xl border border-indigo-200 space-y-2.5">
                  <p className="text-[11px] text-indigo-800">
                    Nhập Gmail & <strong>Mật khẩu ứng dụng (App Password 16 ký tự)</strong> trong Google Account → Bảo mật → Xác minh 2 bước. Backend sẽ tự động quét email chưa đọc mỗi 60 giây.
                  </p>
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">Địa chỉ Gmail</label>
                    <input
                      type="email"
                      value={imapEmail}
                      onChange={(e) => setImapEmail(e.target.value)}
                      placeholder="tenban@gmail.com"
                      className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">App Password (16 ký tự)</label>
                    <input
                      type="password"
                      value={imapAppPassword}
                      onChange={(e) => setImapAppPassword(e.target.value)}
                      placeholder="xxxx xxxx xxxx xxxx"
                      className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-slate-700 mb-1">Lọc người gửi / từ khóa (tùy chọn)</label>
                    <input
                      value={imapSenderFilter}
                      onChange={(e) => setImapSenderFilter(e.target.value)}
                      placeholder="Mặc định: vietcombank, techcombank, vpbank, biến động..."
                      className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm bg-white"
                    />
                  </div>
                </div>
              )}
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Tên kết nối</label>
                <input
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="VD: Vietcombank SePay, Gmail Techcombank"
                  className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-slate-600 mb-1">Ví đích (tùy chọn)</label>
                <select
                  value={targetWalletId}
                  onChange={(e) => setTargetWalletId(e.target.value)}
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
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setShowCreate(false)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Tạo kết nối
                </button>
              </div>
            </form>
          </div>
        )}

        {simTarget && (
          <div className="fixed inset-0 bg-black/40 flex items-center justify-center z-50 p-4">
            <form onSubmit={handleSimulate} className="bg-white rounded-2xl p-6 w-full max-w-md space-y-3">
              <h2 className="text-lg font-bold text-slate-900">Mô phỏng biến động số dư ({simTarget.name})</h2>
              <p className="text-xs text-slate-500">
                Dán nội dung tin nhắn SMS/Email ngân hàng để kiểm tra parser tự động tạo giao dịch Nháp (DRAFT).
              </p>
              <textarea
                rows={4}
                required
                value={rawText}
                onChange={(e) => setRawText(e.target.value)}
                className="w-full px-3 py-2 border border-slate-200 rounded-xl text-sm"
              />
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setSimTarget(null)} className="px-4 py-2 text-sm text-slate-600">
                  Hủy
                </button>
                <button type="submit" className="px-4 py-2 text-sm bg-indigo-600 text-white rounded-xl font-medium">
                  Gửi vào DRAFT
                </button>
              </div>
            </form>
          </div>
        )}
      </div>
  );

  return embedded ? content : <FinverseLayout>{content}</FinverseLayout>;
}
