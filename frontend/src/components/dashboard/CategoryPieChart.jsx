import { useState } from 'react';
import { formatInr } from '../../utils/money';

const FALLBACK_COLORS = ['#10b981', '#3b82f6', '#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4', '#ec4899', '#ea580c'];

export function CategoryPieChart({ items = [] }) {
  const [hovered, setHovered] = useState(null);
  const total = items.reduce((acc, i) => acc + Number(i.totalAmount || 0), 0);
  if (!items.length || total <= 0) {
    return <div className="muted" style={{ textAlign: 'center', padding: '2rem' }}>No category spending yet.</div>;
  }

  let cumulative = 0;
  const radius = 80;
  const cx = 100;
  const cy = 100;

  const slices = items.map((item, idx) => {
    const val = Number(item.totalAmount || 0);
    const startAngle = (cumulative / total) * 2 * Math.PI - Math.PI / 2;
    cumulative += val;
    const endAngle = (cumulative / total) * 2 * Math.PI - Math.PI / 2;
    const largeArc = val / total > 0.5 ? 1 : 0;

    const x1 = cx + radius * Math.cos(startAngle);
    const y1 = cy + radius * Math.sin(startAngle);
    const x2 = cx + radius * Math.cos(endAngle);
    const y2 = cy + radius * Math.sin(endAngle);

    const color = item.categoryColor || FALLBACK_COLORS[idx % FALLBACK_COLORS.length];

    const d =
      val / total >= 0.9999
        ? `M ${cx} ${cy - radius} A ${radius} ${radius} 0 1 1 ${cx - 0.01} ${cy - radius} Z`
        : `M ${cx} ${cy} L ${x1} ${y1} A ${radius} ${radius} 0 ${largeArc} 1 ${x2} ${y2} Z`;

    return {
      key: item.categoryName,
      d,
      color,
      name: item.categoryName,
      amount: item.totalAmount,
      pct: item.percentageShare,
    };
  });

  return (
    <div className="pie-wrapper">
      <div style={{ position: 'relative' }}>
        <svg viewBox="0 0 200 200" className="pie-svg" role="img" aria-label="Spending by Category">
          {slices.map((s) => (
            <path
              key={s.key}
              d={s.d}
              fill={s.color}
              stroke="#0f172a"
              strokeWidth={hovered?.key === s.key ? '3' : '1.5'}
              style={{
                cursor: 'pointer',
                opacity: hovered && hovered.key !== s.key ? 0.65 : 1,
                transition: 'opacity 0.15s ease',
              }}
              onMouseEnter={() => setHovered(s)}
              onMouseLeave={() => setHovered(null)}
            >
              <title>{`${s.name}: ${formatInr(s.amount)} (${s.pct}%)`}</title>
            </path>
          ))}
        </svg>

        {hovered && (
          <div className="pie-tooltip" role="tooltip">
            <span className="legend-dot" style={{ background: hovered.color }} />
            <strong>{hovered.name}</strong>
            <span className="muted">
              {formatInr(hovered.amount)} ({hovered.pct}%)
            </span>
          </div>
        )}
      </div>

      <div className="pie-legend">
        {slices.map((s) => (
          <div
            key={s.key}
            className="pie-legend-item"
            style={{ cursor: 'pointer', opacity: hovered && hovered.key !== s.key ? 0.6 : 1 }}
            onMouseEnter={() => setHovered(s)}
            onMouseLeave={() => setHovered(null)}
          >
            <span className="legend-dot" style={{ background: s.color }} />
            <span>{s.name}</span>
          </div>
        ))}
      </div>
    </div>
  );
}
