import { STATUSES, CSS } from '../api';
import { daysFrom, fmt } from '../dates';

const ORDER = Object.fromEntries(STATUSES.map(([k], i) => [k, i]));

export default function ApplicationTable({ apps, filter, query, sortKey, onSort, onStatus, onEdit, loading }) {
  const q = query.trim().toLowerCase();
  const shown = apps
    .filter((a) => !filter || a.status === filter)
    .filter((a) => !q || `${a.company} ${a.role} ${a.notes || ''}`.toLowerCase().includes(q))
    .sort((x, y) => {
      if (sortKey === 'status') {
        return (ORDER[x.status] - ORDER[y.status])
          || (x.deadline || '9').localeCompare(y.deadline || '9')
          || x.company.localeCompare(y.company);
      }
      if (sortKey === 'company') return x.company.localeCompare(y.company);
      return (y[sortKey] || '').localeCompare(x[sortKey] || '');
    });

  return (
    <>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th><button onClick={() => onSort('company')}>Company</button></th>
              <th><button onClick={() => onSort('status')}>Status</button></th>
              <th className="hide-sm"><button onClick={() => onSort('appliedDate')}>Applied</button></th>
              <th className="hide-sm"><button onClick={() => onSort('deadline')}>Deadline</button></th>
              <th className="hide-sm">Resume</th>
              <th className="hide-sm">Notes</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {shown.map((a) => {
              const dl = daysFrom(a.deadline);
              let due = null;
              if (a.status === 'TODO' && dl !== null) {
                if (dl < 0) due = <div className="due over">Passed</div>;
                else if (dl <= 7) due = <div className="due">{dl === 0 ? 'Today' : `${dl}d left`}</div>;
              }
              return (
                <tr key={a.id}>
                  <td>
                    <div className="co">{a.company}</div>
                    <div className="role">
                      {a.jobLink ? <a href={a.jobLink} target="_blank" rel="noopener noreferrer">{a.role || 'Open job'}</a> : a.role}
                    </div>
                  </td>
                  <td>
                    <select
                      className={`status s-${CSS[a.status]}`}
                      value={a.status}
                      aria-label={`Status for ${a.company}`}
                      onChange={(e) => onStatus(a, e.target.value)}
                    >
                      {STATUSES.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
                    </select>
                  </td>
                  <td className="hide-sm num">{fmt(a.appliedDate)}</td>
                  <td className="hide-sm num">{fmt(a.deadline)}{due}</td>
                  <td className="hide-sm">{a.resumeUsed || '—'}</td>
                  <td className="hide-sm notes">{a.notes}</td>
                  <td><button className="icon-btn" onClick={() => onEdit(a)}>Edit</button></td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {!loading && shown.length === 0 && (
        <div className="empty">
          {apps.length
            ? <><strong>Nothing matches</strong>Clear the search or pick a different stage.</>
            : <><strong>No applications yet</strong>Use “Add application” to record the first job you apply to, or import a file you exported earlier from the menu under your name.</>}
        </div>
      )}
    </>
  );
}
