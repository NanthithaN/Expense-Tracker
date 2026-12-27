import { useEffect, useState } from 'react';
import { apiClient } from '../api/apiClient';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';

export default function AdminUsersPage() {
  const [users, setUsers] = useState([]);
  const [categories, setCategories] = useState([]);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [assignedCategoryId, setAssignedCategoryId] = useState('');
  const [filterPending, setFilterPending] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const mainCategories = categories.filter((c) => !c.parentId);
  const displayedUsers = filterPending
    ? users.filter((u) => u.role === 'USER' && !u.assignedCategoryId)
    : users;

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [u, c] = await Promise.all([apiClient.listAdminUsers(), apiClient.listCategories()]);
      setUsers(u);
      setCategories(c);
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
      const created = await apiClient.createAdminUser({
        name,
        email,
        password,
        role: 'USER',
        assignedCategoryId: assignedCategoryId ? Number(assignedCategoryId) : null,
      });
      setUsers((prev) => [...prev, created]);
      setName('');
      setEmail('');
      setPassword('');
      setAssignedCategoryId('');
    } catch (err) {
      setError(err.message);
    }
  };

  const handleAssignCategory = async (userId, catId) => {
    setError('');
    try {
      const updated = await apiClient.updateAdminUser(userId, {
        assignedCategoryId: catId ? Number(catId) : null,
      });
      setUsers((prev) => prev.map((u) => (u.id === userId ? updated : u)));
    } catch (err) {
      setError(err.message);
    }
  };

  const handleDelete = async (userId) => {
    setError('');
    try {
      await apiClient.deleteAdminUser(userId);
      setUsers((prev) => prev.filter((u) => u.id !== userId));
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div>
      <div className="form-row" style={{ justifyContent: 'space-between' }}>
        <h1>Manage Users</h1>
        <div style={{ display: 'flex', gap: '0.5rem' }}>
          <button
            className={`btn ${filterPending ? 'btn-primary' : 'btn-secondary'}`}
            onClick={() => setFilterPending((p) => !p)}
          >
            {filterPending ? 'Showing Pending Setup' : 'Filter Pending Setup'}
          </button>
          <button className="btn btn-secondary" onClick={load}>Refresh</button>
        </div>
      </div>

      <form className="card form-row" onSubmit={handleCreate}>
        <div className="field">
          <label>Name</label>
          <input value={name} onChange={(e) => setName(e.target.value)} required />
        </div>
        <div className="field">
          <label>Email</label>
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        <div className="field">
          <label>Password</label>
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </div>
        <div className="field">
          <label>Assign Category</label>
          <select value={assignedCategoryId} onChange={(e) => setAssignedCategoryId(e.target.value)}>
            <option value="">None</option>
            {mainCategories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </div>
        <button className="btn btn-primary" type="submit">Create User</button>
      </form>

      {error && <ErrorState message={error} onRetry={load} />}
      {loading ? <LoadingState /> : displayedUsers.length === 0 ? <EmptyState message={filterPending ? 'No users pending category setup.' : 'No registered users found.'} /> : (
        <div className="card">
          <table className="table">
            <thead><tr><th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Assigned Category</th><th>Action</th></tr></thead>
            <tbody>
              {displayedUsers.map((u) => (
                <tr key={u.id}>
                  <td>#{u.id}</td>
                  <td>
                    {u.name}{' '}
                    {u.role === 'USER' && !u.assignedCategoryId && (
                      <span className="status-pill status-high">Pending Setup</span>
                    )}
                  </td>
                  <td>{u.email}</td>
                  <td><span className="badge">{u.role}</span></td>
                  <td>
                    <select
                      value={u.assignedCategoryId || ''}
                      onChange={(e) => handleAssignCategory(u.id, e.target.value)}
                    >
                      <option value="">None</option>
                      {mainCategories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
                    </select>
                  </td>
                  <td>
                    {u.role !== 'ADMIN' && (
                      <button className="btn btn-danger" onClick={() => handleDelete(u.id)}>Delete</button>
                    )}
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
