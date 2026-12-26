import { Route, Routes } from 'react-router-dom';
import { PATHS } from './routes/paths';
import { ProtectedRoute } from './routes/ProtectedRoute';
import { Layout } from './components/Layout';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import DashboardPage from './pages/DashboardPage';
import ExpensesPage from './pages/ExpensesPage';
import ExpenseFormPage from './pages/ExpenseFormPage';
import CategoriesPage from './pages/CategoriesPage';
import RulesPage from './pages/RulesPage';
import RuleTestPage from './pages/RuleTestPage';
import SummariesPage from './pages/SummariesPage';
import SummaryHistoryPage from './pages/SummaryHistoryPage';
import AdminJobsPage from './pages/AdminJobsPage';
import AdminUsersPage from './pages/AdminUsersPage';
import NotFoundPage from './pages/NotFoundPage';

export default function App() {
  return (
    <Routes>
      <Route path={PATHS.LOGIN} element={<LoginPage />} />
      <Route path={PATHS.REGISTER} element={<RegisterPage />} />

      <Route element={<ProtectedRoute />}>
        <Route element={<Layout />}>
          <Route path={PATHS.DASHBOARD} element={<DashboardPage />} />
          <Route path={PATHS.EXPENSES} element={<ExpensesPage />} />
          <Route path={PATHS.EXPENSE_NEW} element={<ExpenseFormPage />} />
          <Route path={PATHS.EXPENSE_EDIT()} element={<ExpenseFormPage />} />
          <Route path={PATHS.SUMMARIES} element={<SummariesPage />} />
          <Route path={PATHS.SUMMARY_HISTORY} element={<SummaryHistoryPage />} />

          <Route element={<ProtectedRoute requiredRole="ADMIN" />}>
            <Route path={PATHS.CATEGORIES} element={<CategoriesPage />} />
            <Route path={PATHS.RULES} element={<RulesPage />} />
            <Route path={PATHS.RULE_TEST} element={<RuleTestPage />} />
            <Route path={PATHS.ADMIN_JOBS} element={<AdminJobsPage />} />
            <Route path={PATHS.ADMIN_USERS} element={<AdminUsersPage />} />
          </Route>
        </Route>
      </Route>

      <Route path={PATHS.NOT_FOUND} element={<NotFoundPage />} />
    </Routes>
  );
}
