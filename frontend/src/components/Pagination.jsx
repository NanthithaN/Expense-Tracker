export function Pagination({ hasNext, onNext, onReset, canReset }) {
  return (
    <div className="pagination">
      {canReset && (
        <button className="btn btn-secondary" onClick={onReset}>
          First Page
        </button>
      )}
      <button className="btn btn-primary" disabled={!hasNext} onClick={onNext}>
        Next Page
      </button>
    </div>
  );
}
