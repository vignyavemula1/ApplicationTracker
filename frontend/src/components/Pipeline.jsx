import { STATUSES } from '../api';

export default function Pipeline({ apps, filter, onFilter }) {
  const counts = {};
  apps.forEach((a) => { counts[a.status] = (counts[a.status] || 0) + 1; });
  return (
    <div className="pipeline" role="group" aria-label="Filter by status">
      {STATUSES.map(([k, label, css]) => (
        <button
          key={k}
          className={`stage s-${css}`}
          aria-pressed={filter === k}
          onClick={() => onFilter(filter === k ? null : k)}
        >
          <div className="n">{counts[k] || 0}</div>
          <div className="l">{label}</div>
        </button>
      ))}
    </div>
  );
}
