export function LoadingState({ message = 'Loading...' }) {
  return <div className="state-box">{message}</div>;
}

export function ErrorState({ message = 'Something went wrong.', onRetry }) {
  return (
    <div className="state-box error-box" role="alert">
      <p>{message}</p>
      {onRetry && (
        <button className="btn btn-secondary" onClick={onRetry}>
          Retry
        </button>
      )}
    </div>
  );
}

export function EmptyState({ message = 'No records found.' }) {
  return <div className="state-box muted">{message}</div>;
}
