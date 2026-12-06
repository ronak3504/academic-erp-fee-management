import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, setUnauthorizedHandler, tokenStore } from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [employee, setEmployee] = useState(null);
  const [checking, setChecking] = useState(true);
  const navigate = useNavigate();

  const logout = useCallback(() => {
    tokenStore.clear();
    setEmployee(null);
    navigate('/login', { replace: true });
  }, [navigate]);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    if (!tokenStore.get()) { setChecking(false); return; }
    api.me().then(setEmployee).catch(() => tokenStore.clear()).finally(() => setChecking(false));
  }, [logout]);

  const login = async (email, password) => {
    const res = await api.login(email, password);
    tokenStore.set(res.token);
    setEmployee(res.employee);
    return res.employee;
  };

  return (
    <AuthContext.Provider value={{ employee, checking, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export const useAuth = () => useContext(AuthContext);
