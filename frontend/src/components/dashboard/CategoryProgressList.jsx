import { formatInr } from '../../utils/money';

const FALLBACK_COLORS = ['#10b981', '#3b82f6', '#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4'];

export function CategoryProgressList({ items = [], totalSpending = '0.00' }) {
  if (!items.length) {
    return <div className="muted" style={{ padding: '1rem 0' }}>No expenses in this period.</div>;
  }

  return (
    <div className="progress-list">
      {items.map((item, idx) => {
        const pct = Math.min(100, Math.max(2, Number(item.percentageShare || 0)));
        const color = item.categoryColor || FALLBACK_COLORS[idx % FALLBACK_COLORS.length];
        return (
          <div key={item.categoryName} className="progress-item">
            <div className="progress-labels">
              <span>{item.categoryName}</span>
              <span className="muted">
                {formatInr(item.totalAmount)} / {formatInr(totalSpending)} ({item.percentageShare}%)
              </span>
            </div>
            <div className="progress-track">
              <div className="progress-fill" style={{ width: `${pct}%`, background: color }} />
            </div>
          </div>
        );
      })}
    </div>
  );
}
