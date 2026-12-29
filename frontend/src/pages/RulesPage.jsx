import { useEffect, useState } from 'react';
import { apiClient } from '../api/apiClient';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';

export default function RulesPage() {
  const [rules, setRules] = useState([]);
  const [categories, setCategories] = useState([]);
  const [keyword, setKeyword] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [editingId, setEditingId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    try {
      const [r, c] = await Promise.all([apiClient.listRules(), apiClient.listCategories()]);
      const activeCats = c.filter((cat) => cat.active !== false);
      setRules(r);
      setCategories(activeCats);
      if (!categoryId && activeCats.length > 0) setCategoryId(String(activeCats[0].id));
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    const payload = { keyword, categoryId: Number(categoryId), active: true };
    try {
      if (editingId) {
        const updated = await apiClient.updateRule(editingId, payload);
        setRules((prev) => prev.map((r) => (r.id === editingId ? updated : r)));
        setEditingId(null);
      } else {
        const created = await apiClient.createRule(payload);
        setRules((prev) => [...prev, created]);
      }
      setKeyword('');
    } catch (err) {
      setError(err.message);
    }
  };

  const handleEdit = (rule) => {
    setEditingId(rule.id);
    setKeyword(rule.keyword);
    setCategoryId(String(rule.categoryId));
  };

  const handleCancelEdit = () => {
    setEditingId(null);
    setKeyword('');
  };

  const handleDelete = async (id) => {
    const previous = rules;
    setRules((prev) => prev.filter((r) => r.id !== id));
    try {
      await apiClient.deleteRule(id);
    } catch (err) {
      setRules(previous);
      setError(err.message);
    }
  };

  return (
    <div>
      <h1>Keyword Rules</h1>
      <p className="muted">Enter one or more comma-separated keywords (e.g. <code>dinner, breakfast, lunch, snack, zomato</code>).</p>
      <form className="card form-row" onSubmit={handleSubmit}>
        <div className="field">
          <label>Keywords (comma-separated)</label>
          <input
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="dinner, breakfast, lunch, snack, zomato"
          />
        </div>
        <div className="field">
          <label>Category</label>
          <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)} required>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </div>
        <button className="btn btn-primary" type="submit" disabled={!categoryId}>
          {editingId ? 'Update Rule' : 'Add Rule'}
        </button>
        {editingId && (
          <button className="btn btn-secondary" type="button" onClick={handleCancelEdit}>
            Cancel
          </button>
        )}
      </form>
      {error && <ErrorState message={error} onClose={() => setError('')} />}
      {loading ? <LoadingState /> : rules.length === 0 ? <EmptyState message="No rules configured." /> : (
        <div className="card rules-card">
          <table className="table rules-table">
            <thead><tr><th>Keywords</th><th>Category</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>
              {rules.map((r) => (
                <tr key={r.id}>
                  <td data-label="Keywords" className="rules-keywords">{r.keyword}</td>
                  <td data-label="Category">{r.categoryName}</td>
                  <td data-label="Status">
                    <span className={`status-pill ${r.active ? 'status-low' : 'status-high'}`}>
                      {r.active ? 'Active' : 'Deactive'}
                    </span>
                  </td>
                  <td data-label="Actions">
                    <div className="action-btn-group">
                      {r.active && (
                        <>
                          <button className="btn btn-secondary action-btn" onClick={() => handleEdit(r)}>Edit</button>
                          <button className="btn btn-danger action-btn" onClick={() => handleDelete(r.id)}>Delete</button>
                        </>
                      )}
                      {!r.active && <span className="muted">Category deactivated</span>}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
