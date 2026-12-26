export function StatCard({ label, value, subtitle, badge, accent = 'cyan', icon = '↗' }) {
  return (
    <div className={`stat-card stat-${accent}`}>
      <div className="stat-header">
        <span className={`stat-icon stat-icon-${accent}`}>{icon}</span>
        {badge && <span className={`status-pill status-${badge.toLowerCase()}`}>{badge}</span>}
      </div>
      <div className="stat-label">{label}</div>
      <div className="stat-value">{value}</div>
      {subtitle && <div className="stat-subtitle">{subtitle}</div>}
    </div>
  );
}
