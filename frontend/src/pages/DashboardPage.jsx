import { useEffect, useState } from 'react';
import { apiClient } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { formatInr } from '../utils/money';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';
import { StatCard } from '../components/dashboard/StatCard';
import { CategoryPieChart } from '../components/dashboard/CategoryPieChart';
import { CategoryProgressList } from '../components/dashboard/CategoryProgressList';

export default function DashboardPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const today = new Date().toISOString().slice(0, 10);
  const firstOfMonth = `${today.slice(0, 8)}01`;

  const [fromDate, setFromDate] = useState(firstOfMonth);
  const [toDate, setToDate] = useState(today);
  const [data, setData] = useState(null);
  const [incomeInput, setIncomeInput] = useState('');
  const [savingIncome, setSavingIncome] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await apiClient.getDashboard(fromDate, toDate);
      setData(res);
      if (isAdmin && res.totalIncome !== null && res.totalIncome !== undefined) {
        setIncomeInput(String(res.totalIncome));
      }
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, [fromDate, toDate]);

  const handleSaveIncome = async (e) => {
    e.preventDefault();
    setSavingIncome(true);
    setError('');
    try {
      await apiClient.updateAdminIncome(incomeInput);
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setSavingIncome(false);
    }
  };

  return (
    <div>
      <div className="dash-header">
        <div>
          <h1 style={{ margin: 0 }}>Financial Dashboard</h1>
          <p className="muted" style={{ margin: '0.25rem 0 0' }}>
            {isAdmin
              ? 'Organization-wide overview across all users'
              : data?.assignedCategoryName
                ? `Overview for ${data.assignedCategoryName} category`
                : 'Your expense overview'}
          </p>
        </div>

        <div className="dash-date-bar">
          <input type="date" value={fromDate} max={today} onChange={(e) => setFromDate(e.target.value)} />
          <span className="muted">to</span>
          <input type="date" value={toDate} max={today} onChange={(e) => setToDate(e.target.value)} />
        </div>
      </div>

      {isAdmin && (
        <form className="card form-row" onSubmit={handleSaveIncome}>
          <div className="field" style={{ maxWidth: 260 }}>
            <label>Total Income (INR) — Admin Only</label>
            <input
              type="number"
              step="0.01"
              min="0"
              value={incomeInput}
              onChange={(e) => setIncomeInput(e.target.value)}
              placeholder="e.g. 50000.00"
              required
            />
          </div>
          <button className="btn btn-primary" disabled={savingIncome} type="submit">
            {savingIncome ? 'Saving...' : 'Update Income'}
          </button>
        </form>
      )}

      {loading && <LoadingState />}
      {error && <ErrorState message={error} onRetry={load} />}

      {!loading && !error && data && (
        <>
          {isAdmin ? (
            <div className="stat-grid">
              <StatCard
                label="Total Income"
                value={formatInr(data.totalIncome ?? '0.00')}
                accent="cyan"
                icon="↗"
              />
              <StatCard
                label="Total Expenses"
                value={formatInr(data.totalSpending)}
                badge={data.expenseStatus || 'LOW'}
                subtitle={`${data.totalExpenses} transactions`}
                accent="rose"
                icon="↘"
              />
              <StatCard
                label="Net Savings"
                value={formatInr(data.netSavings ?? '0.00')}
                accent="emerald"
                icon="💼"
              />
              <StatCard
                label="Savings Rate"
                value={`${data.savingsRate ?? '0.00'}%`}
                accent="amber"
                icon="₹"
              />
            </div>
          ) : (
            <div className="stat-grid" style={{ gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))' }}>
              <StatCard
                label={data.assignedCategoryName ? `${data.assignedCategoryName} Expenses` : 'Total Expenses'}
                value={formatInr(data.totalSpending)}
                accent="rose"
                icon="↘"
              />
              <StatCard
                label="Total Transactions"
                value={String(data.totalExpenses)}
                accent="cyan"
                icon="📋"
              />
            </div>
          )}

          <div className="dash-charts-grid">
            <div className="card">
              <h3>Spending by Category</h3>
              <CategoryPieChart items={data.categoryBreakdown} />
            </div>

            <div className="card">
              <h3>Category Breakdown</h3>
              <CategoryProgressList items={data.categoryBreakdown} totalSpending={data.totalSpending} />
            </div>
          </div>

          <div className="card">
            <h3>Recent / Top Expenses</h3>
            {!data.topExpenses || data.topExpenses.length === 0 ? (
              <EmptyState message="No expenses in this period." />
            ) : (
              <table className="table">
                <thead>
                  <tr><th>Date</th><th>Description</th><th>Category</th><th>Amount</th></tr>
                </thead>
                <tbody>
                  {data.topExpenses.slice(0, 5).map((e) => (
                    <tr key={e.id}>
                      <td>{e.spentOn}</td>
                      <td>{e.description}</td>
                      <td><span className="badge">{e.categoryName}</span></td>
                      <td>{formatInr(e.amount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        </>
      )}
    </div>
  );
}
