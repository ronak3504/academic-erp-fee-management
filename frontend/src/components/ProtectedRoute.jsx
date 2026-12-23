import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import Spinner from './Spinner.jsx';

export default function ProtectedRoute({ children }) {
  const { employee, checking, sessionError, checkSession } = useAuth();
  const location = useLocation();
  if (checking) return <div className="vh-100 d-flex align-items-center justify-content-center"><Spinner label="Checking session…" /></div>;
  if (!employee && sessionError) {
    return (
      <div className="vh-100 d-flex flex-column align-items-center justify-content-center gap-3" role="alert">
        <div>Could not restore your session: {sessionError}</div>
        <button type="button" className="btn btn-primary" onClick={checkSession}>Try again</button>
      </div>
    );
  }
  if (!employee) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  return children;
}
