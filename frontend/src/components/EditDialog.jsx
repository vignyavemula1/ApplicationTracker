import { useEffect, useRef, useState } from 'react';
import { STATUSES } from '../api';
import { todayIso } from '../dates';

const EMPTY = {
  company: '', role: '', jobLink: '', status: 'TODO', appliedDate: '', deadline: '',
  resumeUsed: '', notes: '', location: '',
};

export default function EditDialog({ app, onSave, onDelete, onClose, toast }) {
  const [form, setForm] = useState(EMPTY);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [saving, setSaving] = useState(false);
  const companyRef = useRef(null);

  useEffect(() => {
    setForm(app ? { ...EMPTY, ...Object.fromEntries(Object.entries(app).map(([k, v]) => [k, v ?? ''])) } : EMPTY);
    setConfirmDelete(false);
    companyRef.current?.focus();
    const onKey = (e) => { if (e.key === 'Escape') onClose(); };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [app, onClose]);

  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const save = async () => {
    const company = form.company.trim();
    if (!company) { companyRef.current?.focus(); toast('Add the company name first.'); return; }
    const body = {
      company,
      role: form.role.trim() || 'Not specified',
      location: form.location.trim() || null,
      jobLink: form.jobLink.trim() || null,
      resumeUsed: form.resumeUsed.trim() || null,
      status: form.status,
      appliedDate: form.appliedDate || (form.status === 'APPLIED' ? todayIso() : null),
      deadline: form.deadline || null,
      notes: form.notes.trim() || null,
    };
    setSaving(true);
    try {
      await onSave(body);
    } catch (err) {
      toast(err.message);
    } finally {
      setSaving(false);
    }
  };

  const del = () => {
    if (!confirmDelete) { setConfirmDelete(true); return; }
    onDelete();
  };

  return (
    <div className="backdrop" onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}>
      <div className="dialog" role="dialog" aria-modal="true" aria-labelledby="dlg-title">
        <h2 id="dlg-title">{app ? 'Edit application' : 'Add application'}</h2>
        <form className="form" onSubmit={(e) => { e.preventDefault(); save(); }}>
          <label>Company<input ref={companyRef} value={form.company} onChange={set('company')} required /></label>
          <label>Role<input value={form.role} onChange={set('role')} /></label>
          <label>Location<input placeholder="e.g. Hyderabad / Remote" value={form.location} onChange={set('location')} /></label>
          <label>Status
            <select value={form.status} onChange={set('status')}>
              {STATUSES.map(([k, l]) => <option key={k} value={k}>{l}</option>)}
            </select>
          </label>
          <label className="full">Job link<input type="url" placeholder="https://" value={form.jobLink} onChange={set('jobLink')} /></label>
          <label>Date applied<input type="date" value={form.appliedDate} onChange={set('appliedDate')} /></label>
          <label>Deadline<input type="date" value={form.deadline} onChange={set('deadline')} /></label>
          <label className="full">Resume used<input placeholder="e.g. Resume 2026" value={form.resumeUsed} onChange={set('resumeUsed')} /></label>
          <label className="full">Notes<textarea placeholder="Referral, test date, contact name…" value={form.notes} onChange={set('notes')} /></label>
        </form>
        <div className="actions">
          <button className="btn" onClick={save} disabled={saving}>{saving ? 'Saving…' : 'Save'}</button>
          <button className="btn btn-ghost" onClick={onClose}>Cancel</button>
          <span className="spacer" />
          {app && <button className="btn btn-danger" onClick={del}>{confirmDelete ? 'Click again to delete' : 'Delete'}</button>}
        </div>
      </div>
    </div>
  );
}
