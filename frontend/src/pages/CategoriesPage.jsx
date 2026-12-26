import { useEffect, useState } from 'react';
import { apiClient } from '../api/apiClient';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';

export default function CategoriesPage() {
  const [categories, setCategories] = useState([]);
  const [name, setName] = useState('');
  const [color, setColor] = useState('#2563EB');
  const [parentId, setParentId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const mainCategories = categories.filter((c) => !c.parentId);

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

  const handleCreate = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const created = await apiClient.createCategory({
        name,
        color,
        parentId: parentId ? Number(parentId) : null,
      });
      setCategories((prev) => [...prev, created]);
      setName('');
      setParentId('');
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
      <p className="muted">Leave Parent Category blank to create a main category (e.g. Food, Travel, Office). Pick a parent to create a sub-category (e.g. Breakfast, Cab, Equipment).</p>
      <form className="card form-row" onSubmit={handleCreate}>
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
        <button className="btn btn-primary" type="submit">Add Category</button>
      </form>
      {error && <ErrorState message={error} onRetry={load} />}
      {loading ? <LoadingState /> : categories.length === 0 ? <EmptyState message="No categories yet." /> : (
        <div className="card">
          <table className="table">
            <thead><tr><th>Name</th><th>Type / Parent</th><th>Color</th><th>Action</th></tr></thead>
            <tbody>
              {categories.map((c) => (
                <tr key={c.id}>
                  <td>{c.name}</td>
                  <td>{c.parentName ? <span className="badge">{c.parentName} → Sub</span> : <span className="badge">Main</span>}</td>
                  <td><span className="badge" style={{ background: c.color, color: '#fff' }}>{c.color}</span></td>
                  <td><button className="btn btn-danger" onClick={() => handleDelete(c.id)}>Delete</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
