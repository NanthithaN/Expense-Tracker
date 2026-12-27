import { useEffect, useState } from 'react';
import { apiClient } from '../api/apiClient';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';

export default function CategoriesPage() {
  const [categories, setCategories] = useState([]);
  const [name, setName] = useState('');
  const [color, setColor] = useState('#2563EB');
  const [parentId, setParentId] = useState('');
  const [editingId, setEditingId] = useState(null);
  const [editingIsMain, setEditingIsMain] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const mainCategories = categories.filter((c) => !c.parentId && c.id !== editingId);

  const load = async () => {
    setLoading(true);
    try {
      setCategories(await apiClient.listCategories());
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
    const payload = {
      name,
      color,
      parentId: parentId ? Number(parentId) : null,
    };
    try {
      if (editingId) {
        const updated = await apiClient.updateCategory(editingId, payload);
        setCategories((prev) => prev.map((c) => (c.id === editingId ? updated : c)));
        setEditingId(null);
        setEditingIsMain(false);
      } else {
        const created = await apiClient.createCategory(payload);
        setCategories((prev) => [...prev, created]);
      }
      setName('');
      setParentId('');
      setColor('#2563EB');
    } catch (err) {
      setError(err.message);
    }
  };

  const handleEdit = (category) => {
    setError('');
    setEditingId(category.id);
    setEditingIsMain(!category.parentId);
    setName(category.name);
    setColor(category.color);
    setParentId(category.parentId ? String(category.parentId) : '');
  };

  const handleCancelEdit = () => {
    setEditingId(null);
    setEditingIsMain(false);
    setName('');
    setParentId('');
    setColor('#2563EB');
    setError('');
  };

  const handleDelete = async (id) => {
    const previous = categories;
    setCategories((prev) => prev.filter((c) => c.id !== id));
    try {
      await apiClient.deleteCategory(id);
    } catch (err) {
      setCategories(previous);
      setError(err.message);
    }
  };

  return (
    <div>
      <h1>Categories &amp; Sub-Categories</h1>
      <p className="muted">
        Leave Parent Category blank to create a main category. Pick a parent to create a sub-category.
        Editing name and color safely updates across all existing expenses, rules, and charts.
      </p>
      <form className="card form-row" onSubmit={handleSubmit}>
        <div className="field">
          <label>Name</label>
          <input value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. Breakfast" required />
        </div>
        <div className="field">
          <label>Parent Category (optional)</label>
          <select value={parentId} onChange={(e) => setParentId(e.target.value)}>
            <option value="">Main Category (none)</option>
            {mainCategories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </div>
        <div className="field" style={{ maxWidth: 140 }}>
          <label>Color</label>
          <input type="color" value={color} onChange={(e) => setColor(e.target.value)} />
        </div>
        <button className="btn btn-primary" type="submit">
          {editingId ? 'Update Category' : 'Add Category'}
        </button>
        {editingId && (
          <button className="btn btn-secondary" type="button" onClick={handleCancelEdit}>
            Cancel
          </button>
        )}
      </form>
      {editingId && editingIsMain && (
        <div className="state-box" style={{ marginBottom: '1rem', textAlign: 'left' }}>
          Editing a <strong>main category</strong>: you can safely update its name and color. Converting it to a sub-category is blocked if users are assigned to it.
        </div>
      )}
      {error && <ErrorState message={error} onRetry={load} />}
      {loading ? <LoadingState /> : categories.length === 0 ? <EmptyState message="No categories yet." /> : (
        <div className="card">
          <table className="table">
            <thead><tr><th>Name</th><th>Type / Parent</th><th>Color</th><th>Actions</th></tr></thead>
            <tbody>
              {categories.map((c) => (
                <tr key={c.id}>
                  <td>{c.name}</td>
                  <td>{c.parentName ? <span className="badge">{c.parentName} → Sub</span> : <span className="badge">Main</span>}</td>
                  <td><span className="badge" style={{ background: c.color, color: '#fff' }}>{c.color}</span></td>
                  <td>
                    <div className="action-btn-group">
                      <button className="btn btn-secondary action-btn" onClick={() => handleEdit(c)}>Edit</button>
                      <button className="btn btn-danger action-btn" onClick={() => handleDelete(c.id)}>Delete</button>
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
