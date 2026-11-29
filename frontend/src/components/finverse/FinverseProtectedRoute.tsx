import { Navigate, Outlet } from 'react-router-dom';
import { useFinverseAuth } from '../../context/FinverseAuthContext';

export default function FinverseProtectedRoute() {
  const { isAuthenticated } = useFinverseAuth();
  if (!isAuthenticated) return <Navigate to="/login" replace />;
  return <Outlet />;
}
