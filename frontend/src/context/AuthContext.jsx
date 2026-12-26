import { createContext, useContext, useState } from 'react';
import { apiClient, setAuthToken } from '../api/apiClient';

const AuthContext = createContext(null);

function loadStoredUser() {
  try {
    const raw = sessionStorage.getItem('et_user');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(loadStoredUser);

  const login = async (email, password) => {
    const res = await apiClient.login(email, password);
    setAuthToken(res.token);
    sessionStorage.setItem('et_user', JSON.stringify(res.user));
    setUser(res.user);
    return res.user;
  };

  const register = async (name, email, password) => {
    const res = await apiClient.register(name, email, password);
    setAuthToken(res.token);
    sessionStorage.setItem('et_user', JSON.stringify(res.user));
    setUser(res.user);
    return res.user;
  };

  const logout = () => {
    setAuthToken(null);
    sessionStorage.removeItem('et_user');
    setUser(null);
  };

  return (
    <AuthContext.Provider value={{ user, isAuthenticated: Boolean(user), login, register, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
