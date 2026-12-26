import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from '../routes/ProtectedRoute';
import { PATHS } from '../routes/paths';

const mockUseAuth = vi.fn();
vi.mock('../context/AuthContext', () => ({
  useAuth: () => mockUseAuth(),
}));

describe('ProtectedRoute', () => {
  it('redirects unauthenticated users to login', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: false, user: null });
    render(
      <MemoryRouter initialEntries={[PATHS.EXPENSES]}>
        <Routes>
          <Route path={PATHS.LOGIN} element={<div>Login Screen</div>} />
          <Route element={<ProtectedRoute />}>
            <Route path={PATHS.EXPENSES} element={<div>Expenses</div>} />
          </Route>
        </Routes>
      </MemoryRouter>
    );
    expect(screen.getByText('Login Screen')).toBeInTheDocument();
  });

  it('blocks non-admin from admin route', () => {
    mockUseAuth.mockReturnValue({ isAuthenticated: true, user: { role: 'USER' } });
    render(
      <MemoryRouter initialEntries={[PATHS.ADMIN_JOBS]}>
        <Routes>
          <Route path={PATHS.DASHBOARD} element={<div>Dashboard</div>} />
          <Route element={<ProtectedRoute requiredRole="ADMIN" />}>
            <Route path={PATHS.ADMIN_JOBS} element={<div>Admin Jobs</div>} />
          </Route>
        </Routes>
      </MemoryRouter>
    );
    expect(screen.getByText('Dashboard')).toBeInTheDocument();
  });
});
