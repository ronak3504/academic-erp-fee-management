import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';

export default function LoginPage() {
  const { employee, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [touched, setTouched] = useState(false);

  if (employee) return <Navigate to="/dashboard" replace />;

  const emailError = !email.trim() ? 'Email is required' : !/^\S+@\S+\.\S+$/.test(email.trim()) ? 'Enter a valid email address' : '';
  const passwordError = !password ? 'Password is required' : '';

  const submit = async (e) => {
    e.preventDefault();
    setTouched(true);
    if (emailError || passwordError) return;
    setBusy(true);
    setError('');
    try {
      await login(email.trim(), password);
      navigate(location.state?.from || '/dashboard', { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="login-page">
      <div className="login-panel-left d-none d-lg-flex">
        <div>
          <i className="bi bi-mortarboard-fill display-4 text-warning" />
          <h1 className="mt-3 fw-bold">Academic ERP</h1>
          <p className="lead opacity-75">Accounts Department · Fee Management</p>
          <ul className="list-unstyled mt-4 opacity-75">
            <li className="mb-2"><i className="bi bi-person-check me-2" />Assign fees to individual students</li>
            <li className="mb-2"><i className="bi bi-diagram-3 me-2" />Apply fees to an entire domain at once</li>
            <li className="mb-2"><i className="bi bi-search me-2" />Search, update and delete fee records</li>
          </ul>
        </div>
      </div>

      <div className="login-panel-right">
        <form className="login-card" onSubmit={submit} noValidate>
          <div className="d-lg-none text-center mb-3">
            <i className="bi bi-mortarboard-fill fs-1 text-primary" />
            <div className="fw-bold">Academic ERP</div>
          </div>
          <h2 className="h4 fw-semibold mb-1">Employee Login</h2>
          <p className="text-secondary mb-4">Sign in with your Accounts Department credentials.</p>

          {error && (
            <div className="alert alert-danger d-flex gap-2 py-2" role="alert">
              <i className="bi bi-shield-exclamation" /><div>{error}</div>
            </div>
          )}

          <div className="mb-3">
            <label htmlFor="email" className="form-label">Email</label>
            <div className="input-group has-validation">
              <span className="input-group-text"><i className="bi bi-envelope" /></span>
              <input id="email" type="email" autoComplete="username" autoFocus
                     className={`form-control ${touched && emailError ? 'is-invalid' : ''}`}
                     placeholder="name@erp.local" value={email} onChange={(e) => setEmail(e.target.value)} />
              <div className="invalid-feedback">{emailError}</div>
            </div>
          </div>

          <div className="mb-4">
            <label htmlFor="password" className="form-label">Password</label>
            <div className="input-group has-validation">
              <span className="input-group-text"><i className="bi bi-lock" /></span>
              <input id="password" type={showPassword ? 'text' : 'password'} autoComplete="current-password"
                     className={`form-control ${touched && passwordError ? 'is-invalid' : ''}`}
                     value={password} onChange={(e) => setPassword(e.target.value)} />
              <button type="button" className="btn btn-outline-secondary" onClick={() => setShowPassword((s) => !s)}
                      aria-label={showPassword ? 'Hide password' : 'Show password'}>
                <i className={`bi ${showPassword ? 'bi-eye-slash' : 'bi-eye'}`} />
              </button>
              <div className="invalid-feedback">{passwordError}</div>
            </div>
          </div>

          <button type="submit" className="btn btn-primary w-100 py-2" disabled={busy}>
            {busy ? <><span className="spinner-border spinner-border-sm me-2" />Signing in…</> : 'Sign in'}
          </button>

          <div className="demo-creds mt-4">
            <div className="fw-semibold mb-1"><i className="bi bi-info-circle me-1" />Demo credentials</div>
            <div>Accounts: <code>suresh.kumar@erp.local</code> / <code>Accounts@123</code></div>
            <div>Non-accounts (rejected): <code>ramesh.iyer@erp.local</code> / <code>Faculty@123</code></div>
          </div>
        </form>
      </div>
    </div>
  );
}
