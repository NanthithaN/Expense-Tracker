import { useEffect, useState } from 'react';
import { apiClient } from '../api/apiClient';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';

export default function AdminJobsPage() {
  const [jobs, setJobs] = useState([]);
  const [statusFilter, setStatusFilter] = useState('FAILED');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      setJobs(await apiClient.listAdminJobs(statusFilter || undefined));
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, [statusFilter]);

  const handleRetry = async (id) => {
    setError('');
    try {
      await apiClient.retryAdminJob(id);
      await load();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div>
      <div className="form-row" style={{ justifyContent: 'space-between' }}>
        <h1>Admin Job Management</h1>
        <select style={{ maxWidth: 200 }} value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
          <option value="FAILED">FAILED</option>
          <option value="QUEUED">QUEUED</option>
          <option value="PROCESSING">PROCESSING</option>
          <option value="DONE">DONE</option>
          <option value="">All</option>
        </select>
      </div>
      {error && <ErrorState message={error} onRetry={load} />}
      {loading ? <LoadingState /> : jobs.length === 0 ? <EmptyState message="No jobs match this filter." /> : (
        <div className="card">
          <table className="table">
            <thead><tr><th>ID</th><th>Owner</th><th>Delivery</th><th>Status</th><th>Attempts</th><th>Last Error</th><th>Action</th></tr></thead>
            <tbody>
              {jobs.map((j) => (
                <tr key={j.id}>
                  <td>#{j.id}</td>
                  <td>{j.ownerEmail}</td>
                  <td>{j.delivery}</td>
                  <td><span className="badge">{j.status}</span></td>
                  <td>{j.attemptCount}</td>
                  <td>{j.lastError || '-'}</td>
                  <td>
                    {(j.status === 'FAILED' || j.status === 'QUEUED') && (
                      <button className="btn btn-primary" onClick={() => handleRetry(j.id)}>
                        {j.status === 'QUEUED' ? 'Process Now' : 'Retry'}
                      </button>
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
