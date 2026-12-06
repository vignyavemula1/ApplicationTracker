import { useCallback, useEffect, useRef, useState } from 'react';
import { api, auth, LABEL, STATUSES } from './api';
import { todayIso } from './dates';
import AuthScreen from './components/AuthScreen.jsx';
import AccountMenu from './components/AccountMenu.jsx';
import DeleteAccountDialog from './components/DeleteAccountDialog.jsx';
import Pipeline from './components/Pipeline.jsx';
import Alerts from './components/Alerts.jsx';
import ApplicationTable from './components/ApplicationTable.jsx';
import EditDialog from './components/EditDialog.jsx';

const STATUS_KEYS = new Set(STATUSES.map(([k]) => k));
const EXPORT_FIELDS = ['company', 'role', 'location', 'jobLink', 'resumeUsed', 'status', 'appliedDate', 'deadline', 'notes'];

/** Decides between the login screen and the tracker. */
export default function App() {
  const [user, setUser] = useState(null);
  const [checking, setChecking] = useState(Boolean(auth.token));
  const [startError, setStartError] = useState('');

  const checkSession = useCallback(async () => {
    if (!auth.token) { setChecking(false); return; }
    setChecking(true);
    setStartError('');
    try {
      setUser(await api.me());
    } catch (err) {
      if (auth.token) setStartError(err.message); // network problem, keep the saved login
    } finally {
      setChecking(false);
    }
  }, []);

  useEffect(() => {
    auth.onLoggedOut(() => setUser(null));
    checkSession();
  }, [checkSession]);

  if (checking) return <div className="center-msg">Loading…</div>;
  if (startError) {
    return (
      <div className="center-msg">
        <p>{startError}</p>
        <button className="btn" onClick={checkSession}>Try again</button>
      </div>
    );
  }
  if (!user) return <AuthScreen onAuthed={setUser} />;
  return (
    <Tracker
      key={user.id}
      user={user}
      onLogout={() => { auth.clear(); setUser(null); }}
    />
  );
}

function Tracker({ user, onLogout }) {
  const [apps, setApps] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');
  const [filter, setFilter] = useState(null);
  const [query, setQuery] = useState('');
  const [sortKey, setSortKey] = useState('status');
  const [dialog, setDialog] = useState(null); // null = closed, {} = add, {app} = edit
  const [deleting, setDeleting] = useState(false);
  const [toastMsg, setToastMsg] = useState('');
  const toastTimer = useRef(null);
  const fileInput = useRef(null);

  const toast = useCallback((msg) => {
    setToastMsg(msg);
    clearTimeout(toastTimer.current);
    toastTimer.current = setTimeout(() => setToastMsg(''), 3200);
  }, []);

  const load = useCallback(async () => {
    try {
      setApps(await api.list());
      setLoadError('');
    } catch (err) {
      setLoadError(err.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load]);

  const changeStatus = async (a, status) => {
    try {
      if (status === 'APPLIED' && !a.appliedDate) {
        await api.update(a.id, { ...a, status, appliedDate: todayIso() });
      } else {
        await api.updateStatus(a.id, status);
      }
      toast(`${a.company}: ${LABEL[status]}`);
      load();
    } catch (err) {
      toast(err.message);
    }
  };

  const save = async (body) => {
    const editing = dialog?.app;
    if (editing) await api.update(editing.id, body);
    else await api.create(body);
    setDialog(null);
    toast(editing ? 'Saved.' : `${body.company} added.`);
    load();
  };

  const remove = async () => {
    try {
      await api.remove(dialog.app.id);
      setDialog(null);
      toast('Deleted.');
      load();
    } catch (err) {
      toast(err.message);
    }
  };

  const exportFile = () => {
    if (!apps.length) { toast('Nothing to export yet.'); return; }
    const rows = apps.map((a) => Object.fromEntries(EXPORT_FIELDS.map((f) => [f, a[f] ?? null])));
    const blob = new Blob([JSON.stringify(rows, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `job-applications-${todayIso()}.json`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    toast(`Exported ${rows.length} applications.`);
  };

  const importFile = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (file.size > 2_000_000) { toast('That file is too big (max 2 MB).'); return; }
    let rows;
    try {
      rows = JSON.parse(await file.text());
    } catch {
      toast("That file isn't valid JSON. Use a file made with “Export to file”.");
      return;
    }
    if (!Array.isArray(rows)) { toast('The file should contain a list of applications.'); return; }
    const bad = rows.findIndex((r) => !r || typeof r !== 'object' || !STATUS_KEYS.has(r.status));
    if (bad >= 0) { toast(`Row ${bad + 1} has a missing or unknown status.`); return; }
    try {
      const res = await api.importAll(rows.map((r) => ({ ...r, role: r.role || 'Not specified' })));
      toast(`Imported ${res.imported} applications.`);
      load();
    } catch (err) {
      toast(err.message);
    }
  };

  const deleteAccount = async () => {
    await api.deleteAccount();
    onLogout();
  };

  const q = query.trim().toLowerCase();
  const shownCount = apps
    .filter((a) => !filter || a.status === filter)
    .filter((a) => !q || `${a.company} ${a.role} ${a.notes || ''}`.toLowerCase().includes(q)).length;

  return (
    <div className="wrap">
      <header className="top">
        <div>
          <h1>Job Application Tracker</h1>
          <p>Every job you've applied to or plan to apply to. Change a status from the dropdown; anything applied 14+ days ago with no reply is flagged for a follow-up.</p>
        </div>
        <div className="spacer" />
        <div className="top-actions">
          <button className="btn" onClick={() => setDialog({})}>+ Add application</button>
          <AccountMenu
            user={user}
            onImport={() => fileInput.current?.click()}
            onExport={exportFile}
            onLogout={onLogout}
            onDeleteAccount={() => setDeleting(true)}
          />
        </div>
        <input ref={fileInput} type="file" accept="application/json,.json" hidden onChange={importFile} />
      </header>

      <Pipeline apps={apps} filter={filter} onFilter={setFilter} />
      <Alerts apps={apps} />

      <section className="card">
        <div className="toolbar">
          <input
            type="search"
            placeholder="Search company, role or notes"
            aria-label="Search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
          <span className="count">{shownCount} of {apps.length}</span>
        </div>
        {loading && <div className="state">Loading your applications…</div>}
        {loadError && <div className="state error">{loadError} <button className="link" onClick={load}>Retry</button></div>}
        <ApplicationTable
          apps={apps}
          filter={filter}
          query={query}
          sortKey={sortKey}
          onSort={setSortKey}
          onStatus={changeStatus}
          onEdit={(app) => setDialog({ app })}
          loading={loading || Boolean(loadError)}
        />
      </section>

      <footer className="foot">Your applications are private to your account. Use Export to keep a copy.</footer>

      {dialog && (
        <EditDialog
          app={dialog.app}
          onSave={save}
          onDelete={remove}
          onClose={() => setDialog(null)}
          toast={toast}
        />
      )}
      {deleting && (
        <DeleteAccountDialog count={apps.length} onConfirm={deleteAccount} onClose={() => setDeleting(false)} />
      )}
      {toastMsg && <div className="toast" role="status">{toastMsg}</div>}
    </div>
  );
}
