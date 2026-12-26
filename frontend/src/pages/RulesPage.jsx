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
      setRules(r);
      setCategories(c);
      if (!categoryId && c.length > 0) setCategoryId(String(c[0].id));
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
            required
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
      {error && <ErrorState message={error} onRetry={load} />}
      {loading ? <LoadingState /> : rules.length === 0 ? <EmptyState message="No rules configured." /> : (
        <div className="card">
          <table className="table">
            <thead><tr><th>Keywords</th><th>Category</th><th>Active</th><th>Actions</th></tr></thead>
            <tbody>
              {rules.map((r) => (
                <tr key={r.id}>
                  <td>{r.keyword}</td>
                  <td>{r.categoryName}</td>
                  <td>{r.active ? 'Yes' : 'No'}</td>
                  <td>
                    <button className="btn btn-secondary" onClick={() => handleEdit(r)}>Edit</button>{' '}
                    <button className="btn btn-danger" onClick={() => handleDelete(r.id)}>Delete</button>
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
