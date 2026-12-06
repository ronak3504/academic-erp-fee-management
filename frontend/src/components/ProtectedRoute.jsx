import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import Spinner from './Spinner.jsx';

export default function ProtectedRoute({ children }) {
  const { employee, checking } = useAuth();
  const location = useLocation();
  if (checking) return <div className="vh-100 d-flex align-items-center justify-content-center"><Spinner label="Checking session…" /></div>;
  if (!employee) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return children;
}
