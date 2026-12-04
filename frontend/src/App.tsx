import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { FinverseAuthProvider } from './context/FinverseAuthContext';
import FinverseProtectedRoute from './components/finverse/FinverseProtectedRoute';
import LoginPage from './pages/finverse/LoginPage';
import RegisterPage from './pages/finverse/RegisterPage';
import DashboardPage from './pages/finverse/DashboardPage';
import TransactionsPage from './pages/finverse/TransactionsPage';
import BudgetsPage from './pages/finverse/BudgetsPage';
import AiAssistantPage from './pages/finverse/AiAssistantPage';
import DebtsPage from './pages/finverse/DebtsPage';
import InvestmentsPage from './pages/finverse/InvestmentsPage';
import SharedGroupsPage from './pages/finverse/SharedGroupsPage';

export default function FinverseApp() {
  return (
    <FinverseAuthProvider>
      <BrowserRouter>
        <Routes>
          {/* Public */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />

          {/* Protected */}
          <Route element={<FinverseProtectedRoute />}>
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/transactions" element={<TransactionsPage />} />
            <Route path="/budgets" element={<BudgetsPage />} />
            <Route path="/wallets" element={<Navigate to="/transactions?tab=wallets" replace />} />
            <Route path="/debts" element={<DebtsPage />} />
            <Route path="/investments" element={<InvestmentsPage />} />
            <Route path="/tags" element={<Navigate to="/transactions?tab=tags" replace />} />
            <Route path="/shared-groups" element={<SharedGroupsPage />} />
            <Route path="/webhooks" element={<Navigate to="/transactions?tab=webhooks" replace />} />
            <Route path="/ai-assistant" element={<AiAssistantPage />} />
          </Route>

          {/* Default redirect */}
          <Route path="*" element={<Navigate to="/dashboard" replace />} />
        </Routes>
      </BrowserRouter>
    </FinverseAuthProvider>
  );
}
