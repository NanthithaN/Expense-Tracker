import { useState } from 'react';
import { Link, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { PATHS } from '../routes/paths';

export function Layout() {
  const { user, logout } = useAuth();
  const location = useLocation();
  const [menuOpen, setMenuOpen] = useState(false);

  const navItems = [
    { label: 'Dashboard', to: PATHS.DASHBOARD },
    { label: 'Expenses', to: PATHS.EXPENSES },
    { label: 'Summaries', to: PATHS.SUMMARIES },
    { label: 'History', to: PATHS.SUMMARY_HISTORY },
  ];

  if (user?.role === 'ADMIN') {
    navItems.push(
      { label: 'Categories', to: PATHS.CATEGORIES },
      { label: 'Rules', to: PATHS.RULES },
      { label: 'Test Rule', to: PATHS.RULE_TEST },
      { label: 'Users', to: PATHS.ADMIN_USERS },
      { label: 'Admin Jobs', to: PATHS.ADMIN_JOBS }
    );
  }

  return (
    <div className="app-shell">
      <header className="mobile-header">
        <button
          type="button"
          className="hamburger-btn"
          aria-label="Toggle navigation menu"
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((open) => !open)}
        >
          <span />
          <span />
          <span />
        </button>
        <div className="brand">Expense Tracker</div>
      </header>

      <aside className={`sidebar ${menuOpen ? 'sidebar-open' : ''}`}>
        <div className="sidebar-brand">
          <div className="brand">Expense Tracker</div>
          <div className="muted" style={{ fontSize: '0.78rem' }}>Manage your finances</div>
        </div>

        <nav className="sidebar-nav">
          {navItems.map((item) => (
            <Link
              key={item.to}
              to={item.to}
              onClick={() => setMenuOpen(false)}
              className={location.pathname === item.to ? 'nav-link active' : 'nav-link'}
            >
              {item.label}
            </Link>
          ))}
        </nav>

        <div className="sidebar-footer">
          <div className="muted" style={{ fontSize: '0.82rem', marginBottom: '0.5rem' }}>
            {user?.name} ({user?.role})
          </div>
          <button className="btn btn-secondary" style={{ width: '100%' }} onClick={logout}>
            Logout
          </button>
        </div>
      </aside>

      {menuOpen && <div className="sidebar-backdrop" onClick={() => setMenuOpen(false)} />}

      <main className="main-content">
        <div className="container">
          <Outlet />
        </div>
      </main>
    </div>
  );
}
