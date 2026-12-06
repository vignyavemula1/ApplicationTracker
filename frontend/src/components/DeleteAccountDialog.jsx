import { useEffect, useState } from 'react';

/** Asks the user to type DELETE before removing their account and all their applications. */
export default function DeleteAccountDialog({ count, onConfirm, onClose }) {
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    const onKey = (e) => { if (e.key === 'Escape') onClose(); };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [onClose]);

  const confirm = async () => {
    setBusy(true);
    setError('');
    try {
      await onConfirm();
    } catch (err) {
      setError(err.message);
      setBusy(false);
    }
  };

  return (
    <div className="backdrop" onClick={(e) => { if (e.target === e.currentTarget) onClose(); }}>
      <div className="dialog" role="dialog" aria-modal="true" aria-labelledby="del-title">
        <h2 id="del-title">Delete your account?</h2>
        <p className="muted">
          This permanently deletes your account and all {count} of your applications. It can't be undone.
          Use “Export to file” first if you want a copy.
        </p>
        <label className="confirm-label">Type DELETE to confirm
          <input value={text} onChange={(e) => setText(e.target.value)} autoFocus />
        </label>
        {error && <div className="form-error" role="alert">{error}</div>}
        <div className="actions">
          <button className="btn btn-danger" disabled={text !== 'DELETE' || busy} onClick={confirm}>
            {busy ? 'Deleting…' : 'Delete account'}
          </button>
          <button className="btn btn-ghost" onClick={onClose}>Cancel</button>
        </div>
      </div>
    </div>
  );
}
