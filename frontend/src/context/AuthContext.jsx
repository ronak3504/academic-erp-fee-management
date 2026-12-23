import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, setUnauthorizedHandler, tokenStore } from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [employee, setEmployee] = useState(null);
  const [checking, setChecking] = useState(true);
  const [sessionError, setSessionError] = useState('');
  const navigate = useNavigate();

  const logout = useCallback(() => {
    tokenStore.clear();
    setEmployee(null);
    navigate('/login', { replace: true });
  }, [navigate]);

  useEffect(() => { setUnauthorizedHandler(logout); }, [logout]);

  // Restores the session after a page reload. Only a 401 ends it (handled by logout above); if the
  // server is unreachable or failing, the token is kept so the user can simply retry.
  const checkSession = useCallback(() => {
    if (!tokenStore.get()) { setChecking(false); return; }
    setChecking(true);
    setSessionError('');
    api.me()
      .then(setEmployee)
      .catch((e) => { if (e.status !== 401) setSessionError(e.message); })
      .finally(() => setChecking(false));
  }, []);

  useEffect(checkSession, [checkSession]);

  const login = async (email, password) => {
    const res = await api.login(email, password);
    tokenStore.set(res.token);
    setEmployee(res.employee);
    setSessionError('');
    return res.employee;
  };

  return (
    <AuthContext.Provider value={{ employee, checking, sessionError, checkSession, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
