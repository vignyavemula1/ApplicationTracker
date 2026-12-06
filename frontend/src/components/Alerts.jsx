import { daysFrom, fmt } from '../dates';

/**
 * "Needs action": one line per deadline within 7 days, and one grouped line
 * for applications with no reply after 14 days (so the list never floods the page).
 */
export default function Alerts({ apps }) {
  const deadlines = [];
  const stale = [];
  apps.forEach((a) => {
    const dl = daysFrom(a.deadline);
    if (a.status === 'TODO' && dl !== null && dl >= 0 && dl <= 7) deadlines.push({ a, dl });
    const ap = daysFrom(a.appliedDate);
    if (a.status === 'APPLIED' && ap !== null && ap <= -14) stale.push({ a, days: -ap });
  });
  if (!deadlines.length && !stale.length) return null;

  stale.sort((x, y) => y.days - x.days);
  const names = stale.slice(0, 4).map((s) => `${s.a.company} (${s.days}d)`).join(', ');
  const more = stale.length > 4 ? ` and ${stale.length - 4} more` : '';

  return (
    <div className="alerts">
      {deadlines.sort((x, y) => x.dl - y.dl).map(({ a, dl }) => (
        <div key={a.id} className={`alert${dl <= 2 ? ' urgent' : ''}`}>
          <b>{a.company}</b> deadline {dl === 0 ? 'is today' : dl === 1 ? 'is tomorrow' : `in ${dl} days`} ({fmt(a.deadline)}) — not applied yet.
        </div>
      ))}
      {stale.length > 0 && (
        <div className="alert">
          <b>{stale.length} applications</b> have had no reply for 14+ days: {names}{more}. Send a follow-up, ask an alum for a referral, or mark them “No reply”.
        </div>
      )}
    </div>
  );
}
