import { useState } from 'react';
import { apiClient } from '../api/apiClient';
import { ErrorState } from '../components/StateViews';

export default function RuleTestPage() {
  const [description, setDescription] = useState('');
  const [keyword, setKeyword] = useState('');
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');

  const handleTest = async (e) => {
    e.preventDefault();
    setError('');
    try {
      setResult(await apiClient.testRule({ description, keyword: keyword || null }));
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="card">
      <h1>Rule Testing</h1>
      <form onSubmit={handleTest}>
        <div className="field" style={{ marginTop: '0.75rem' }}>
          <label>Sample Expense Description</label>
          <input value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Uber to airport" required />
        </div>
        <div className="field" style={{ marginTop: '0.75rem' }}>
          <label>Optional Keyword to Test (leave blank to test saved rules)</label>
          <input value={keyword} onChange={(e) => setKeyword(e.target.value)} placeholder="uber" />
        </div>
        <button className="btn btn-primary" style={{ marginTop: '1rem' }} type="submit">Test Rule</button>
      </form>
      {error && <ErrorState message={error} />}
      {result && (
        <div className="state-box" style={{ marginTop: '1rem' }}>
          {result.matched ? (
            <p>Matched keyword <strong>{result.matchedKeyword}</strong> {result.categoryName ? `→ ${result.categoryName}` : ''}</p>
          ) : (
            <p>No matching rule found.</p>
          )}
        </div>
      )}
    </div>
  );
}
