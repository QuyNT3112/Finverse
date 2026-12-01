import React from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard,
  ArrowLeftRight,
  PiggyBank,
  Bot,
  LogOut,
  Wallet,
  Landmark,
  HandCoins,
  TrendingUp,
  Hash,
  Users,
  Webhook,
} from 'lucide-react';
import { useFinverseAuth } from '../../context/FinverseAuthContext';

const navItems = [
  { to: '/dashboard', label: 'Tổng quan', Icon: LayoutDashboard },
  { to: '/transactions', label: 'Giao dịch', Icon: ArrowLeftRight },
  { to: '/wallets', label: 'Đa ví', Icon: Landmark },
  { to: '/budgets', label: 'Ngân sách', Icon: PiggyBank },
  { to: '/debts', label: 'Nợ & Vay', Icon: HandCoins },
  { to: '/investments', label: 'Đầu tư', Icon: TrendingUp },
  { to: '/tags', label: 'Thẻ & Sự kiện', Icon: Hash },
  { to: '/shared-groups', label: 'Ví chung', Icon: Users },
  { to: '/webhooks', label: 'Đồng bộ Bank', Icon: Webhook },
  { to: '/ai-assistant', label: 'Trợ lý AI', Icon: Bot },
];

export default function FinverseLayout({ children }: { children: React.ReactNode }) {
  const { user, logout } = useFinverseAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <div className="min-h-screen bg-gray-50 flex">
      {/* Sidebar – desktop */}
      <aside className="hidden md:flex flex-col w-56 bg-white border-r border-gray-200 py-6 px-4 fixed inset-y-0">
        {/* Logo */}
        <div className="flex items-center gap-2 mb-8 px-2">
          <Wallet className="text-indigo-600" size={22} />
          <span className="font-bold text-lg text-gray-800">FINVERSE</span>
        </div>

        {/* Nav */}
        <nav className="flex-1 space-y-1">
          {navItems.map(({ to, label, Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) =>
                `flex items-center gap-3 px-3 py-2 rounded-lg text-sm font-medium transition-colors ${
                  isActive
                    ? 'bg-indigo-50 text-indigo-700'
                    : 'text-gray-600 hover:bg-gray-100'
                }`
              }
            >
              <Icon size={18} />
              {label}
            </NavLink>
          ))}
        </nav>

        {/* User & logout */}
        <div className="border-t border-gray-200 pt-4 mt-4">
          <p className="text-xs text-gray-500 truncate px-2">{user?.email}</p>
          <button
            onClick={handleLogout}
            className="mt-2 flex items-center gap-2 text-sm text-gray-500 hover:text-red-600 px-2 py-1 rounded transition-colors w-full"
          >
            <LogOut size={16} />
            Đăng xuất
          </button>
        </div>
      </aside>

      {/* Mobile Bottom Nav */}
      <nav className="md:hidden fixed bottom-0 inset-x-0 bg-white border-t border-gray-200 flex justify-around py-2 z-50">
        {navItems.map(({ to, label, Icon }) => (
          <NavLink
            key={to}
            to={to}
            className={({ isActive }) =>
              `flex flex-col items-center gap-0.5 px-3 py-1 text-xs ${
                isActive ? 'text-indigo-600' : 'text-gray-500'
              }`
            }
          >
            <Icon size={20} />
            <span>{label}</span>
          </NavLink>
        ))}
      </nav>

      {/* Main content */}
      <main className="flex-1 md:ml-56 pb-20 md:pb-0">
        <div className="max-w-5xl mx-auto px-4 py-6">{children}</div>
      </main>
    </div>
  );
}
