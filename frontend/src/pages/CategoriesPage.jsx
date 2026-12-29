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
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const mainCategories = categories.filter((c) => !c.parentId && c.active !== false && c.id !== editingId);
  const filteredCategories = categories.filter((c) => {
    if (statusFilter === 'ACTIVE') return c.active !== false;
    if (statusFilter === 'INACTIVE') return c.active === false;
    return true;
  });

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

  const handleToggleActive = async (category) => {
    const nextActive = category.active === false;
    setError('');
    try {
      const updated = await apiClient.toggleCategoryActive(category.id, nextActive);
      setCategories((prev) => prev.map((c) => (c.id === category.id ? updated : c)));
    } catch (err) {
      setError(err.message);
    }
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
      <div className="card form-row">
        <div className="field" style={{ maxWidth: 220 }}>
          <label htmlFor="category-status-filter">Status Filter</label>
          <select id="category-status-filter" value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="ALL">All</option>
            <option value="ACTIVE">Active</option>
            <option value="INACTIVE">Inactive</option>
          </select>
        </div>
      </div>
      {error && <ErrorState message={error} onClose={() => setError('')} />}
      {loading ? <LoadingState /> : filteredCategories.length === 0 ? <EmptyState message="No categories match the selected filter." /> : (
        <div className="card">
          <table className="table">
            <thead><tr><th>Name</th><th>Type / Parent</th><th>Color</th><th>Active</th><th>Actions</th></tr></thead>
            <tbody>
              {filteredCategories.map((c) => (
                <tr key={c.id}>
                  <td>{c.name}</td>
                  <td>{c.parentName ? <span className="badge">{c.parentName} → Sub</span> : <span className="badge">Main</span>}</td>
                  <td><span className="badge" style={{ background: c.color, color: '#fff' }}>{c.color}</span></td>
                  <td>
                    <span className={`status-pill ${c.active !== false ? 'status-low' : 'status-high'}`}>
                      {c.active !== false ? 'Active' : 'Inactive'}
                    </span>
                  </td>
                  <td>
                    <div className="action-btn-group">
                      {c.active !== false ? (
                        <>
                          <button className="btn btn-secondary action-btn" onClick={() => handleEdit(c)}>Edit</button>
                          <button className="btn btn-secondary action-btn" onClick={() => handleToggleActive(c)}>Deactivate</button>
                          <button className="btn btn-danger action-btn" onClick={() => handleDelete(c.id)}>Delete</button>
                        </>
                      ) : (
                        <button className="btn btn-primary action-btn" onClick={() => handleToggleActive(c)}>Activate</button>
                      )}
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
