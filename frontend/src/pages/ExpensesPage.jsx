import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiClient } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { PATHS } from '../routes/paths';
import { formatInr } from '../utils/money';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';
import { Pagination } from '../components/Pagination';

export default function ExpensesPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const [items, setItems] = useState([]);
  const [categories, setCategories] = useState([]);
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [userName, setUserName] = useState('');
  const [approved, setApproved] = useState('');
  const [minAmount, setMinAmount] = useState('');
  const [maxAmount, setMaxAmount] = useState('');
  const [search, setSearch] = useState('');
  const [cursor, setCursor] = useState(null);
  const [nextCursor, setNextCursor] = useState(null);
  const [hasNext, setHasNext] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async (targetCursor = cursor) => {
    setLoading(true);
    setError('');
    try {
      const [page, cats] = await Promise.all([
        apiClient.listExpenses({
          fromDate,
          toDate,
          categoryId: isAdmin ? categoryId : '',
          userName: isAdmin ? userName : '',
          approved: isAdmin ? approved : '',
          minAmount,
          maxAmount,
          search,
          cursor: targetCursor,
        }),
        apiClient.listCategories(),
      ]);
      setItems(page.items);
      setNextCursor(page.nextCursor);
      setHasNext(page.hasNext);
      setCategories(cats);
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load(cursor);
  }, [fromDate, toDate, categoryId, userName, approved, minAmount, maxAmount, search, cursor]);

  const handleDelete = async (id) => {
    setError('');
    try {
      await apiClient.deleteExpense(id);
      setItems((curr) => curr.filter((x) => x.id !== id));
    } catch (err) {
      setError(`Delete failed: ${err.message}`);
    }
  };

  const handleToggleApprove = async (expense) => {
    // Optimistic UI update with rollback ONLY for approval status toggle
    const previous = items;
    const nextApproved = !expense.approved;
    setItems((curr) => curr.map((x) => (x.id === expense.id ? { ...x, approved: nextApproved } : x)));
    setError('');
    try {
      const updated = await apiClient.toggleExpenseApproval(expense.id, nextApproved);
      setItems((curr) => curr.map((x) => (x.id === expense.id ? updated : x)));
    } catch (err) {
      setItems(previous);
      setError(`Approval update failed (rolled back): ${err.message}`);
    }
  };

  return (
    <div>
      <div className="form-row" style={{ justifyContent: 'space-between' }}>
        <h1>Expenses</h1>
        <Link className="btn btn-primary" to={PATHS.EXPENSE_NEW}>Add Expense</Link>
      </div>

      <div className="card form-row">
        <div className="field">
          <label>From</label>
          <input type="date" value={fromDate} onChange={(e) => { setCursor(null); setFromDate(e.target.value); }} />
        </div>
        <div className="field">
          <label>To</label>
          <input type="date" value={toDate} onChange={(e) => { setCursor(null); setToDate(e.target.value); }} />
        </div>
        <div className="field">
          <label htmlFor="expense-min-amount">Min Amount</label>
          <input id="expense-min-amount" type="number" step="0.01" min="0" placeholder="0.00" value={minAmount} onChange={(e) => { setCursor(null); setMinAmount(e.target.value); }} />
        </div>
        <div className="field">
          <label htmlFor="expense-max-amount">Max Amount</label>
          <input id="expense-max-amount" type="number" step="0.01" min="0" placeholder="Any" value={maxAmount} onChange={(e) => { setCursor(null); setMaxAmount(e.target.value); }} />
        </div>
        <div className="field">
          <label htmlFor="expense-search">Description</label>
          <input id="expense-search" type="text" placeholder="Search text..." value={search} onChange={(e) => { setCursor(null); setSearch(e.target.value); }} />
        </div>
        {isAdmin && (
          <>
            <div className="field">
              <label>Category</label>
              <select value={categoryId} onChange={(e) => { setCursor(null); setCategoryId(e.target.value); }}>
                <option value="">All categories</option>
                {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </select>
            </div>
            <div className="field">
              <label>User Name</label>
              <input
                type="text"
                placeholder="Filter by user name"
                value={userName}
                onChange={(e) => { setCursor(null); setUserName(e.target.value); }}
              />
            </div>
            <div className="field">
              <label htmlFor="expense-status-filter">Status</label>
              <select id="expense-status-filter" value={approved} onChange={(e) => { setCursor(null); setApproved(e.target.value); }}>
                <option value="">All Statuses</option>
                <option value="false">Unapproved Only</option>
                <option value="true">Approved Only</option>
              </select>
            </div>
          </>
        )}
      </div>

      {error && <ErrorState message={error} onRetry={() => load(cursor)} />}
      {loading ? <LoadingState /> : items.length === 0 ? (
        <EmptyState message="No expenses match the current filters." />
      ) : (
        <div className="card">
          <table className="table">
            <thead>
              <tr><th>Date</th><th>Description</th><th>Category</th><th>Source</th><th>Status</th><th>Amount</th><th>Actions</th></tr>
            </thead>
            <tbody>
              {items.map((e) => (
                <tr key={e.id}>
                  <td>{e.spentOn}</td>
                  <td>{e.description}</td>
                  <td>{e.categoryName || 'Uncategorized'}</td>
                  <td><span className="badge">{e.setBy}</span></td>
                  <td>
                    <span className={`status-pill ${e.approved ? 'status-low' : 'status-high'}`}>
                      {e.approved ? 'Approved' : 'Not Approved'}
                    </span>
                  </td>
                  <td>{formatInr(e.amount)}</td>
                  <td>
                    <div className="action-btn-group">
                      {isAdmin ? (
                        <>
                          <button
                            className="btn btn-secondary action-btn"
                            onClick={() => handleToggleApprove(e)}
                          >
                            {e.approved ? 'Unapprove' : 'Approve'}
                          </button>
                          {!e.approved && (
                            <Link className="btn btn-secondary action-btn" to={PATHS.EXPENSE_EDIT(e.id)}>Edit</Link>
                          )}
                          <button className="btn btn-danger action-btn" onClick={() => handleDelete(e.id)}>Delete</button>
                        </>
                      ) : !e.approved ? (
                        <>
                          <Link className="btn btn-secondary action-btn" to={PATHS.EXPENSE_EDIT(e.id)}>Edit</Link>
                          <button className="btn btn-danger action-btn" onClick={() => handleDelete(e.id)}>Delete</button>
                        </>
                      ) : (
                        <span className="muted">No action</span>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <Pagination
            hasNext={hasNext}
            canReset={Boolean(cursor)}
            onNext={() => setCursor(nextCursor)}
            onReset={() => setCursor(null)}
          />
        </div>
      )}
    </div>
  );
}
