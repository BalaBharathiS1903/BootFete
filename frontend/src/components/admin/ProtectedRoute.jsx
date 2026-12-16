import { Navigate } from 'react-router-dom';
import { clearAuthSession, getRoleHomePath, getStoredToken, getStoredUser, isTokenExpired } from '../../api/client';

export default function ProtectedRoute({
  children,
  allowedRoles = ['ADMIN'],
  allowMustChangePassword = false
}) {
  const token = getStoredToken();
  const user = getStoredUser();

  if (!token || isTokenExpired(token) || !user?.role || !user?.userId) {
    clearAuthSession();
    return <Navigate to={allowedRoles?.includes('ADMIN') ? '/admin/login' : '/login'} replace />;
  }

  if (user?.mustChangePassword && !allowMustChangePassword) {
    return <Navigate to="/change-password" replace />;
  }

  if (allowedRoles?.length && user?.role && !allowedRoles.includes(user.role)) {
    return <Navigate to={getRoleHomePath(user.role)} replace />;
  }

  return children;
}
