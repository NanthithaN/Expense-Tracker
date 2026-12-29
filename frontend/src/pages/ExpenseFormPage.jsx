import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { apiClient } from '../api/apiClient';
import { useAuth } from '../context/AuthContext';
import { PATHS } from '../routes/paths';
import { isValidAmount } from '../utils/money';
import { ErrorState, LoadingState } from '../components/StateViews';

export default function ExpenseFormPage() {
  const { user } = useAuth();
  const isAdmin = user?.role === 'ADMIN';
  const { id } = useParams();
  const isEdit = Boolean(id);
  const navigate = useNavigate();

  const [description, setDescription] = useState('');
  const [amount, setAmount] = useState('');
  const [spentOn, setSpentOn] = useState(new Date().toISOString().slice(0, 10));
  const [categoryId, setCategoryId] = useState('');
  const [existingSetBy, setExistingSetBy] = useState(null);
  const [existingCategoryName, setExistingCategoryName] = useState('');
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const init = async () => {
      try {
        const cats = await apiClient.listCategories();
        const activeCats = cats.filter((c) => c.active !== false);
        const activeParentIds = new Set(activeCats.filter((c) => !c.parentId).map((c) => c.id));
        setCategories(isAdmin ? activeCats.filter((c) => !c.parentId || activeParentIds.has(c.parentId)) : activeCats);
        if (isEdit) {
          const exp = await apiClient.getExpense(id);
          setDescription(exp.description);
          setAmount(String(exp.amount));
          setSpentOn(exp.spentOn);
          setCategoryId(exp.categoryId ? String(exp.categoryId) : '');
          setExistingSetBy(exp.setBy);
          setExistingCategoryName(exp.categoryName || '');
        }
      } catch (err) {
        setError(err.message);
      } finally {
        setLoading(false);
      }
    };
    init();
  }, [id, isEdit]);

  const today = new Date().toISOString().slice(0, 10);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (!isValidAmount(amount)) {
      setError('Enter a positive amount with up to 2 decimal places (max 9999999999.99).');
      return;
    }
    if (spentOn > today) {
      setError('Expense date cannot be in the future.');
      return;
    }
    const payload = {
      description,
      amount,
      spentOn,
      categoryId: categoryId ? Number(categoryId) : null,
    };
    try {
      if (isEdit) {
        await apiClient.updateExpense(id, payload);
      } else {
        await apiClient.createExpense(payload);
      }
      navigate(PATHS.EXPENSES);
    } catch (err) {
      setError(err.message);
    }
  };

  if (loading) return <LoadingState />;

  return (
    <div className="card">
      <h1>{isEdit ? 'Edit Expense' : 'Add Expense'}</h1>
      {error && <ErrorState message={error} />}
      <form onSubmit={handleSubmit}>
        <div className="field" style={{ marginTop: '0.75rem' }}>
          <label>Description</label>
          <input value={description} onChange={(e) => setDescription(e.target.value)} disabled={isAdmin && isEdit} required />
        </div>
        <div className="field" style={{ marginTop: '0.75rem' }}>
          <label>Amount (INR)</label>
          <input value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="100.50" disabled={isAdmin && isEdit} required />
        </div>
        <div className="field" style={{ marginTop: '0.75rem' }}>
          <label>Date</label>
          <input type="date" max={today} value={spentOn} onChange={(e) => setSpentOn(e.target.value)} disabled={isAdmin && isEdit} required />
        </div>
        {isAdmin ? (
          <div className="field" style={{ marginTop: '0.75rem' }}>
            <label>Category (leave blank for auto-categorization)</label>
            <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
              <option value="">Auto-assign using rules</option>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.parentName ? `${c.parentName} → ${c.name}` : c.name}
                </option>
              ))}
            </select>
          </div>
        ) : (
          <div className="field" style={{ marginTop: '0.75rem' }}>
            <label>Sub-Category (optional — leave blank for auto rule matching)</label>
            <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)}>
              <option value="">Auto-assign using rules</option>
              {categories.map((c) => (
                <option key={c.id} value={c.id}>{c.name}</option>
              ))}
            </select>
            {isEdit && existingSetBy === 'USER' && existingCategoryName && !categoryId && (
              <div className="state-box error-box" role="alert" style={{ marginTop: '0.5rem', textAlign: 'left' }}>
                This expense was manually assigned to <strong>{existingCategoryName}</strong>. Rules will not overwrite a manually chosen category — the existing category will be kept.
              </div>
            )}
          </div>
        )}
        <div style={{ marginTop: '1rem', display: 'flex', gap: '0.5rem' }}>
          <button className="btn btn-primary" type="submit">Save</button>
          <button className="btn btn-secondary" type="button" onClick={() => navigate(PATHS.EXPENSES)}>Cancel</button>
        </div>
      </form>
    </div>
  );
}
