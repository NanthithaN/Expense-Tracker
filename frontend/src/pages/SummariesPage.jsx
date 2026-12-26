import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiClient } from '../api/apiClient';
import { PATHS } from '../routes/paths';
import { ErrorState } from '../components/StateViews';

export default function SummariesPage() {
  const today = new Date().toISOString().slice(0, 10);
  const firstOfMonth = `${today.slice(0, 8)}01`;
  const [periodFrom, setPeriodFrom] = useState(firstOfMonth);
  const [periodTo, setPeriodTo] = useState(today);
  const [delivery, setDelivery] = useState('CSV');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (periodFrom > today || periodTo > today) {
      setError('Summary dates cannot be in the future.');
      return;
    }
    if (periodFrom > periodTo) {
      setError('From date must be on or before To date.');
      return;
    }
    setSubmitting(true);
    try {
      await apiClient.createSummary({ periodFrom, periodTo, delivery });
      navigate(PATHS.SUMMARY_HISTORY);
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="card">
      <h1>Generate Summary</h1>
      <p className="muted">Summary requests are queued and processed in the background (HTTP 202 Accepted).</p>
      {error && <ErrorState message={error} />}
      <form onSubmit={handleSubmit}>
        <div className="form-row">
          <div className="field">
            <label>From</label>
            <input type="date" max={today} value={periodFrom} onChange={(e) => setPeriodFrom(e.target.value)} required />
          </div>
          <div className="field">
            <label>To</label>
            <input type="date" max={today} value={periodTo} onChange={(e) => setPeriodTo(e.target.value)} required />
          </div>
          <div className="field">
            <label>Delivery</label>
            <select value={delivery} onChange={(e) => setDelivery(e.target.value)}>
              <option value="CSV">CSV Download</option>
              <option value="EMAIL">Email</option>
            </select>
          </div>
        </div>
        <button className="btn btn-primary" disabled={submitting} type="submit">
          {submitting ? 'Queuing...' : 'Request Summary'}
        </button>
      </form>
    </div>
  );
}
