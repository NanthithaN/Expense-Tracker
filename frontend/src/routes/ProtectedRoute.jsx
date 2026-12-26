import { Navigate, Outlet } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { PATHS } from '../routes/paths';

export function ProtectedRoute({ requiredRole }) {
  const { isAuthenticated, user } = useAuth();

  if (!isAuthenticated) {
    return <Navigate to={PATHS.LOGIN} replace />;
  }
  if (requiredRole && user?.role !== requiredRole) {
    return <Navigate to={PATHS.DASHBOARD} replace />;
  }
  return <Outlet />;
}
