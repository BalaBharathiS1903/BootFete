import { Navigate } from 'react-router-dom';
import { getRoleHomePath, getStoredToken, getStoredUser } from '../../api/client';
import { NotAuthorisedState } from '../ui';

export default function ProtectedRoute({ requiredRole = undefined, allowedRoles = undefined, children }) {
  const token = getStoredToken();
  const user = getStoredUser();
  const role = user?.role;

  if (!token) {
    return <Navigate to={requiredRole === 'ADMIN' ? '/admin/login' : '/login'} replace />;
  }

  const permitted = allowedRoles || (requiredRole ? [requiredRole] : null);
  if (permitted && !permitted.includes(role)) {
    return <NotAuthorisedState homePath={getRoleHomePath(role)} />;
  }


  return children;
}
