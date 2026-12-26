import { Link } from 'react-router-dom';
import { PATHS } from '../routes/paths';

export default function NotFoundPage() {
  return (
    <div className="login-page">
      <div className="card login-card" style={{ textAlign: 'center' }}>
        <h1>404</h1>
        <p className="muted">Page not found.</p>
        <Link className="btn btn-primary" to={PATHS.DASHBOARD}>Back to Dashboard</Link>
      </div>
    </div>
  );
}
