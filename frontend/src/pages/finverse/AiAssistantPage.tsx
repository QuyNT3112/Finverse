import { useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  Bot,
  Calendar,
  History,
  Send,
  Sparkles,
  User as UserIcon,
} from 'lucide-react';
import FinverseLayout from '../../components/finverse/FinverseLayout';
import api from '../../services/finverseApi';
import type { AiChatResponse, AiLogAlert, HealthScore, LogType, Transaction } from '../../types/finverse';

interface ChatMessage {
  id: string;
  role: 'user' | 'assistant';
  content: string;
  periodMonth: string;
  usedGemini?: boolean;
  dataAvailable?: boolean;
  timestamp: string;
}

const SUGGESTED_QUESTIONS = [
  'Tháng này khoản chi nào tăng bất thường?',
  'Tôi cần cắt giảm nhóm chi nào để đạt mục tiêu tiết kiệm?',
  'Tình hình ngân sách tháng này thế nào?',
  'Nếu giảm chi Ăn uống 15% mỗi tháng thì bao lâu đạt mục tiêu tiết kiệm?',
  'Tổng thu, tổng chi và số dư các ví hiện tại là bao nhiêu?',
];

function currentYearMonth(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  return `${y}-${m}`;
}

export default function AiAssistantPage() {
  const [periodMonth, setPeriodMonth] = useState(currentYearMonth);
  const [question, setQuestion] = useState('');
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [history, setHistory] = useState<AiLogAlert[]>([]);
  const [historyFilter, setHistoryFilter] = useState<'ALL' | LogType>('ALL');
  const [sending, setSending] = useState(false);
  const [loadingHistory, setLoadingHistory] = useState(true);
  const [error, setError] = useState('');
  const [healthScore, setHealthScore] = useState<HealthScore | null>(null);
  const [quickTxText, setQuickTxText] = useState('');
  const [quickDrafts, setQuickDrafts] = useState<Transaction[]>([]);
  const [parsingTx, setParsingTx] = useState(false);
  const chatEndRef = useRef<HTMLDivElement>(null);

  const parseStoredPrompt = (raw: string): { period: string; text: string } => {
    const match = raw.match(/^\[(\d{4}-\d{2})\]\s*(.*)$/s);
    if (match) {
      return { period: match[1], text: match[2] };
    }
    return { period: periodMonth, text: raw };
  };

  useEffect(() => {
    const loadSavedChat = async () => {
      try {
        const res = await api.get<AiLogAlert[]>('/ai/history', { params: { type: 'CHAT' } });
        const chronological = [...res.data].reverse();
        const restored: ChatMessage[] = [];
        for (const log of chronological) {
          const { period, text } = parseStoredPrompt(log.promptOrTrigger);
          restored.push({
            id: `user-log-${log.logId}`,
            role: 'user',
            content: text,
            periodMonth: period,
            timestamp: log.createdAt,
          });
          restored.push({
            id: `ai-log-${log.logId}`,
            role: 'assistant',
            content: log.responseContent,
            periodMonth: period,
            timestamp: log.createdAt,
          });
        }
        setMessages(restored);
      } catch {
        // Ignore initial load error
      }
    };
    loadSavedChat();
  }, []);

  const fetchHistory = async (filter: 'ALL' | LogType) => {
    setLoadingHistory(true);
    try {
      const params = filter === 'ALL' ? {} : { type: filter };
      const res = await api.get<AiLogAlert[]>('/ai/history', { params });
      setHistory(res.data);
    } catch {
      // Ignore transient history load error
    } finally {
      setLoadingHistory(false);
    }
  };

  useEffect(() => {
    fetchHistory(historyFilter);
  }, [historyFilter]);

  useEffect(() => {
    api.get<HealthScore>('/ai/health-score', { params: { month: periodMonth } })
      .then((res) => setHealthScore(res.data))
      .catch(() => setHealthScore(null));
  }, [periodMonth]);

  const handleQuickParseTx = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!quickTxText.trim() || parsingTx) return;
    setParsingTx(true);
    setError('');
    try {
      const res = await api.post<Transaction[]>('/ai/parse-transaction', { text: quickTxText.trim() });
      setQuickDrafts((prev) => [...res.data, ...prev]);
      setQuickTxText('');
    } catch (err: unknown) {
      const msg = (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Không thể tách giao dịch';
      setError(msg);
    } finally {
      setParsingTx(false);
    }
  };

  const confirmQuickDraft = async (txId: number) => {
    await api.post(`/transactions/${txId}/confirm`);
    setQuickDrafts((prev) => prev.filter((t) => t.txId !== txId));
    api.get<HealthScore>('/ai/health-score', { params: { month: periodMonth } })
      .then((res) => setHealthScore(res.data))
      .catch(() => {});
  };

  useEffect(() => {
    chatEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  const sendQuestion = async (textToSend?: string) => {
    const q = (textToSend ?? question).trim();
    if (!q || sending) return;

    setError('');
    if (!textToSend) setQuestion('');

    const userMsg: ChatMessage = {
      id: `user-${Date.now()}`,
      role: 'user',
      content: q,
      periodMonth,
      timestamp: new Date().toISOString(),
    };
    setMessages((prev) => [...prev, userMsg]);
    setSending(true);

    try {
      const res = await api.post<AiChatResponse>('/ai/chat', {
        question: q,
        periodMonth,
      });
      const data = res.data;
      const aiMsg: ChatMessage = {
        id: `ai-${data.logId}`,
        role: 'assistant',
        content: data.answer,
        periodMonth: data.periodMonth,
        usedGemini: data.usedGemini,
        dataAvailable: data.dataAvailable,
        timestamp: data.createdAt,
      };
      setMessages((prev) => [...prev, aiMsg]);
      fetchHistory(historyFilter);
    } catch (err: unknown) {
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data?.message ||
        'Không thể kết nối tới trợ lý AI. Vui lòng thử lại.';
      setError(msg);
    } finally {
      setSending(false);
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    sendQuestion();
  };

  return (
    <FinverseLayout>
      <div className="space-y-6">
        {/* Header & Period Selector */}
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold text-slate-900 flex items-center gap-2">
              <Sparkles className="text-indigo-600" size={24} />
              Trợ lý Tài chính AI
            </h1>
            <p className="text-sm text-slate-500 mt-1">
              Phân tích và tư vấn dựa hoàn toàn trên các giao dịch{' '}
              <span className="font-medium text-emerald-700">Đã xác nhận (CONFIRMED)</span> của bạn.
            </p>
          </div>

          <div className="flex items-center gap-2 bg-white border border-slate-200 rounded-xl px-3 py-2 shadow-sm">
            <Calendar size={16} className="text-slate-400" />
            <span className="text-xs font-medium text-slate-500">Kỳ dữ liệu:</span>
            <input
              type="month"
              value={periodMonth}
              onChange={(e) => setPeriodMonth(e.target.value)}
              className="text-sm font-semibold text-slate-800 bg-transparent focus:outline-none"
            />
          </div>
        </div>

        {/* Financial Health Score + Chat-to-Transaction Quick Bar */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
          {healthScore && (
            <div className="bg-white border border-slate-200 rounded-2xl p-4 shadow-sm flex items-center justify-between gap-4">
              <div>
                <p className="text-xs text-slate-500 font-medium">Điểm sức khỏe tài chính ({healthScore.periodMonth})</p>
                <div className="flex items-baseline gap-2 mt-1">
                  <span className="text-2xl font-bold text-indigo-700">{healthScore.score}/100</span>
                  <span className="text-xs font-semibold px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-700">
                    {healthScore.grade}
                  </span>
                </div>
                <p className="text-[11px] text-slate-500 mt-1">{healthScore.advice}</p>
              </div>
            </div>
          )}

          <div className={`${healthScore ? 'lg:col-span-2' : 'lg:col-span-3'} bg-white border border-slate-200 rounded-2xl p-4 shadow-sm space-y-2.5`}>
            <form onSubmit={handleQuickParseTx} className="flex flex-col sm:flex-row gap-2">
              <input
                type="text"
                value={quickTxText}
                onChange={(e) => setQuickTxText(e.target.value)}
                placeholder="Nhập nhanh bằng câu nói (VD: Sáng ăn phở 50k, trưa đổ xăng 80k)..."
                className="flex-1 px-3 py-2 text-sm border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500"
              />
              <button
                type="submit"
                disabled={parsingTx || !quickTxText.trim()}
                className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 disabled:opacity-50 text-white text-sm font-medium whitespace-nowrap"
              >
                {parsingTx ? 'Đang tách...' : 'Tách thành Nháp'}
              </button>
            </form>
            {quickDrafts.length > 0 && (
              <div className="flex flex-wrap gap-2 pt-1">
                {quickDrafts.map((d) => (
                  <div key={d.txId} className="flex items-center gap-2 text-xs bg-amber-50 border border-amber-200 rounded-xl px-3 py-1.5">
                    <span>{d.categoryIcon || '📦'}</span>
                    <span className="font-medium text-slate-800">{d.note}</span>
                    <span className="font-semibold text-rose-600">{new Intl.NumberFormat('vi-VN').format(d.amount)} ₫</span>
                    <button
                      type="button"
                      onClick={() => confirmQuickDraft(d.txId)}
                      className="ml-1 px-2 py-0.5 rounded-lg bg-emerald-600 text-white text-[11px] hover:bg-emerald-700"
                    >
                      Xác nhận lưu
                    </button>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Chat Panel */}
          <div className="lg:col-span-2 bg-white border border-slate-200 rounded-2xl shadow-sm flex flex-col h-[600px]">
            {/* Cited Period Banner */}
            <div className="px-5 py-3 border-b border-slate-100 flex items-center justify-between bg-slate-50/70 rounded-t-2xl">
              <div className="flex items-center gap-2 text-xs text-slate-600">
                <Bot size={16} className="text-indigo-600" />
                <span>
                  Đang trích dẫn dữ liệu kỳ <strong className="text-slate-900">{periodMonth}</strong>
                </span>
              </div>
              <span className="text-[11px] px-2 py-0.5 rounded-full bg-indigo-50 text-indigo-700 font-medium">
                Grounded AI
              </span>
            </div>

            {/* Messages */}
            <div className="flex-1 overflow-y-auto p-5 space-y-4">
              {messages.length === 0 ? (
                <div className="h-full flex flex-col items-center justify-center text-center px-4">
                  <div className="w-12 h-12 rounded-2xl bg-indigo-50 text-indigo-600 flex items-center justify-center mb-3">
                    <Bot size={26} />
                  </div>
                  <p className="text-sm font-medium text-slate-800">
                    Xin chào! Hãy đặt câu hỏi về tình hình tài chính kỳ {periodMonth}.
                  </p>
                  <p className="text-xs text-slate-500 mt-1 max-w-md">
                    Mọi câu trả lời đều được đối chiếu với số liệu thu/chi, ngân sách và mục tiêu tiết kiệm đã xác nhận.
                  </p>

                  <div className="mt-5 flex flex-wrap justify-center gap-2 max-w-lg">
                    {SUGGESTED_QUESTIONS.map((q) => (
                      <button
                        key={q}
                        type="button"
                        onClick={() => sendQuestion(q)}
                        disabled={sending}
                        className="text-xs px-3 py-2 rounded-xl border border-slate-200 bg-slate-50 hover:bg-indigo-50 hover:border-indigo-200 hover:text-indigo-700 text-slate-700 transition text-left"
                      >
                        {q}
                      </button>
                    ))}
                  </div>
                </div>
              ) : (
                messages.map((m) => (
                  <div
                    key={m.id}
                    className={`flex gap-3 ${m.role === 'user' ? 'justify-end' : 'justify-start'}`}
                  >
                    {m.role === 'assistant' && (
                      <div className="w-8 h-8 rounded-xl bg-indigo-50 text-indigo-600 flex items-center justify-center shrink-0 mt-0.5">
                        <Bot size={16} />
                      </div>
                    )}
                    <div
                      className={`max-w-[82%] rounded-2xl px-4 py-3 text-sm whitespace-pre-line ${
                        m.role === 'user'
                          ? 'bg-indigo-600 text-white'
                          : 'bg-slate-100 text-slate-800'
                      }`}
                    >
                      <p>{m.content}</p>
                      <div
                        className={`mt-2 flex items-center gap-2 text-[11px] ${
                          m.role === 'user' ? 'text-indigo-100' : 'text-slate-400'
                        }`}
                      >
                        <span>Kỳ {m.periodMonth}</span>
                        {m.role === 'assistant' && m.dataAvailable !== undefined && (
                          <span>
                            •{' '}
                            {!m.dataAvailable
                              ? 'Chưa có dữ liệu'
                              : m.usedGemini
                                ? 'Gemini AI'
                                : 'Tổng hợp tất định'}
                          </span>
                        )}
                      </div>
                    </div>
                    {m.role === 'user' && (
                      <div className="w-8 h-8 rounded-xl bg-slate-200 text-slate-700 flex items-center justify-center shrink-0 mt-0.5">
                        <UserIcon size={16} />
                      </div>
                    )}
                  </div>
                ))
              )}

              {sending && (
                <div className="flex gap-3 justify-start">
                  <div className="w-8 h-8 rounded-xl bg-indigo-50 text-indigo-600 flex items-center justify-center shrink-0">
                    <Bot size={16} />
                  </div>
                  <div className="bg-slate-100 text-slate-500 rounded-2xl px-4 py-3 text-sm">
                    Đang phân tích dữ liệu kỳ {periodMonth}...
                  </div>
                </div>
              )}
              <div ref={chatEndRef} />
            </div>

            {/* Quick chips when conversation started */}
            {messages.length > 0 && (
              <div className="px-4 py-2 border-t border-slate-100 flex gap-2 overflow-x-auto">
                {SUGGESTED_QUESTIONS.map((q) => (
                  <button
                    key={q}
                    type="button"
                    onClick={() => sendQuestion(q)}
                    disabled={sending}
                    className="text-[11px] whitespace-nowrap px-2.5 py-1 rounded-lg border border-slate-200 bg-white hover:bg-indigo-50 hover:text-indigo-700 text-slate-600 transition"
                  >
                    {q}
                  </button>
                ))}
              </div>
            )}

            {/* Input */}
            <form onSubmit={handleSubmit} className="p-4 border-t border-slate-200">
              {error && (
                <p className="text-xs text-rose-600 mb-2">{error}</p>
              )}
              <div className="flex gap-2">
                <input
                  type="text"
                  value={question}
                  onChange={(e) => setQuestion(e.target.value)}
                  placeholder={`Hỏi trợ lý AI về tài chính kỳ ${periodMonth}...`}
                  disabled={sending}
                  className="flex-1 px-4 py-2.5 text-sm border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-indigo-500"
                />
                <button
                  type="submit"
                  disabled={sending || !question.trim()}
                  className="px-4 py-2.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white text-sm font-medium flex items-center gap-1.5 transition"
                >
                  <Send size={16} />
                  Gửi
                </button>
              </div>
            </form>
          </div>

          {/* History & Alerts Panel */}
          <div className="bg-white border border-slate-200 rounded-2xl shadow-sm flex flex-col h-[600px]">
            <div className="px-5 py-3.5 border-b border-slate-100 flex items-center justify-between">
              <div className="flex items-center gap-2 font-semibold text-slate-800 text-sm">
                <History size={16} className="text-slate-500" />
                Lịch sử & Cảnh báo
              </div>
              <select
                value={historyFilter}
                onChange={(e) => setHistoryFilter(e.target.value as 'ALL' | LogType)}
                className="text-xs border border-slate-200 rounded-lg px-2 py-1 text-slate-600 bg-white"
              >
                <option value="ALL">Tất cả</option>
                <option value="CHAT">Hỏi – đáp</option>
                <option value="ALERT">Cảnh báo</option>
              </select>
            </div>

            <div className="flex-1 overflow-y-auto p-4 space-y-3">
              {loadingHistory ? (
                <p className="text-xs text-slate-400 text-center py-8">Đang tải lịch sử...</p>
              ) : history.length === 0 ? (
                <p className="text-xs text-slate-400 text-center py-8">
                  Chưa có lịch sử hỏi – đáp hoặc cảnh báo nào.
                </p>
              ) : (
                history.map((item) => (
                  <div
                    key={item.logId}
                    className={`p-3 rounded-xl border text-xs space-y-1.5 ${
                      item.logType === 'ALERT'
                        ? 'bg-amber-50/70 border-amber-200'
                        : 'bg-slate-50 border-slate-200'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span
                        className={`inline-flex items-center gap-1 font-semibold px-2 py-0.5 rounded-full text-[10px] ${
                          item.logType === 'ALERT'
                            ? 'bg-amber-100 text-amber-800'
                            : 'bg-indigo-100 text-indigo-700'
                        }`}
                      >
                        {item.logType === 'ALERT' ? (
                          <>
                            <AlertTriangle size={11} /> Cảnh báo
                          </>
                        ) : (
                          <>
                            <Bot size={11} /> Hỏi đáp
                          </>
                        )}
                      </span>
                      <span className="text-[10px] text-slate-400">
                        {new Date(item.createdAt).toLocaleString('vi-VN')}
                      </span>
                    </div>
                    <p className="font-medium text-slate-800 line-clamp-2">
                      {item.promptOrTrigger}
                    </p>
                    <p className="text-slate-600 whitespace-pre-line line-clamp-4">
                      {item.responseContent}
                    </p>
                  </div>
                ))
              )}
            </div>
          </div>
        </div>
      </div>
    </FinverseLayout>
  );
}
