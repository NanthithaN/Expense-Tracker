import { useEffect, useState } from 'react';
import { apiClient } from '../api/apiClient';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';

const PAGE_SIZE = 10;

export default function SummaryHistoryPage() {
  const [jobs, setJobs] = useState([]);
  const [page, setPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    try {
      setJobs(await apiClient.listSummaries());
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, []);

  useEffect(() => {
    const hasPending = jobs.some((j) => j.status === 'QUEUED' || j.status === 'PROCESSING');
    if (!hasPending) return undefined;
    const timer = setInterval(load, 3000);
    return () => clearInterval(timer);
  }, [jobs]);

  const handleDownload = async (id) => {
    try {
      const blob = await apiClient.downloadSummaryCsv(id);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `summary-${id}.csv`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err.message);
    }
  };

  const totalPages = Math.max(1, Math.ceil(jobs.length / PAGE_SIZE));
  const currentPage = Math.min(page, totalPages);
  const pageJobs = jobs.slice((currentPage - 1) * PAGE_SIZE, currentPage * PAGE_SIZE);

  return (
    <div>
      <div className="form-row" style={{ justifyContent: 'space-between' }}>
        <h1>Summary History</h1>
        <button className="btn btn-secondary" onClick={load}>Refresh</button>
      </div>
      {error && <ErrorState message={error} onRetry={load} />}
      {loading ? <LoadingState /> : jobs.length === 0 ? <EmptyState message="No summary requests yet." /> : (
        <div className="card">
          <table className="table">
            <thead><tr><th>ID</th><th>Period</th><th>Delivery</th><th>Status</th><th>Attempts</th><th>Action</th></tr></thead>
            <tbody>
              {pageJobs.map((j) => (
                <tr key={j.id}>
                  <td>#{j.id}</td>
                  <td>{j.periodFrom} → {j.periodTo}</td>
                  <td>{j.delivery}</td>
                  <td><span className="badge">{j.status}</span></td>
                  <td>{j.attemptCount}</td>
                  <td>
                    {j.delivery === 'CSV' && j.status === 'DONE' && (
                      <button className="btn btn-primary" onClick={() => handleDownload(j.id)}>Download CSV</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          {totalPages > 1 && (
            <div className="pagination">
              <button className="btn btn-secondary" disabled={currentPage <= 1} onClick={() => setPage((p) => p - 1)}>
                Previous
              </button>
              <span className="muted" style={{ alignSelf: 'center', fontSize: '0.85rem' }}>
                Page {currentPage} of {totalPages}
              </span>
              <button className="btn btn-primary" disabled={currentPage >= totalPages} onClick={() => setPage((p) => p + 1)}>
                Next Page
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
