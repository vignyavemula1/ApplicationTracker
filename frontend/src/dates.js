const startOfToday = () => { const d = new Date(); d.setHours(0, 0, 0, 0); return d; };

/** Days from today to an ISO date (negative = in the past). */
export const daysFrom = (iso) =>
  iso ? Math.round((new Date(iso + 'T00:00:00') - startOfToday()) / 86400000) : null;

export const fmt = (iso) =>
  iso ? new Date(iso + 'T00:00:00').toLocaleDateString('en-GB', { day: '2-digit', month: 'short' }) : '—';

export const todayIso = () => new Date().toISOString().slice(0, 10);
