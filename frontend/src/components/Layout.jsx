import { useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';

const NAV = [
  { to: '/dashboard', icon: 'bi-speedometer2', label: 'Dashboard' },
  { to: '/fees', icon: 'bi-table', label: 'Fee Records', end: true },
  { to: '/fees/new', icon: 'bi-plus-circle', label: 'Add Fee' },
];

const TITLES = {
  '/dashboard': 'Fee Management Dashboard',
  '/fees': 'Fee Records',
  '/fees/new': 'Add Fee',
};

export default function Layout() {
  const { employee, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const { pathname } = useLocation();
  const title = TITLES[pathname] || (pathname.endsWith('/edit') ? 'Edit Fee' : 'Student Fee Records');
  const initials = employee.fullName.split(' ').map((p) => p[0]).slice(0, 2).join('');

  return (
    <div className="erp-shell">
      <aside className={`erp-sidebar ${open ? 'open' : ''}`}>
        <div className="erp-brand">
          <i className="bi bi-mortarboard-fill" />
          <div>
            <div className="fw-semibold">Academic ERP</div>
            <div className="erp-brand-sub">Accounts Module</div>
          </div>
        </div>
        <div className="erp-nav-section">Fee Details</div>
        <nav className="nav flex-column">
          {NAV.map((n) => (
            <NavLink key={n.to} to={n.to} end={n.end} className="erp-nav-link" onClick={() => setOpen(false)}>
              <i className={`bi ${n.icon}`} />{n.label}
            </NavLink>
          ))}
        </nav>
        <div className="erp-sidebar-footer">
          <div className="small opacity-75">Use Case 6.2 · CRUD Fee Details</div>
        </div>
      </aside>
      {open && <div className="erp-sidebar-backdrop" onClick={() => setOpen(false)} />}

      <div className="erp-main">
        <header className="erp-topbar">
          <button className="btn btn-link text-dark d-lg-none p-0 me-3" onClick={() => setOpen(true)} aria-label="Open menu">
            <i className="bi bi-list fs-3" />
          </button>
          <h1 className="erp-page-title">{title}</h1>
          <div className="ms-auto d-flex align-items-center gap-3">
            <div className="text-end d-none d-sm-block">
              <div className="fw-semibold small">{employee.fullName}</div>
              <div className="text-secondary" style={{ fontSize: '.75rem' }}>{employee.employeeCode} · Accounts Department</div>
            </div>
            <div className="erp-avatar">{initials}</div>
            <button className="btn btn-outline-secondary btn-sm" onClick={logout}>
              <i className="bi bi-box-arrow-right me-1" />Logout
            </button>
          </div>
        </header>
        <main className="erp-content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
