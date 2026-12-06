import { useEffect, useRef, useState } from 'react';

/** Name button with Import, Export, Log out and Delete account. */
export default function AccountMenu({ user, onImport, onExport, onLogout, onDeleteAccount }) {
  const [open, setOpen] = useState(false);
  const ref = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const close = (e) => { if (!ref.current?.contains(e.target)) setOpen(false); };
    const esc = (e) => { if (e.key === 'Escape') setOpen(false); };
    document.addEventListener('mousedown', close);
    document.addEventListener('keydown', esc);
    return () => { document.removeEventListener('mousedown', close); document.removeEventListener('keydown', esc); };
  }, [open]);

  const pick = (fn) => () => { setOpen(false); fn(); };

  return (
    <div className="menu" ref={ref}>
      <button className="btn btn-ghost" aria-haspopup="menu" aria-expanded={open} onClick={() => setOpen(!open)}>
        {user.name} ▾
      </button>
      {open && (
        <div className="menu-list" role="menu">
          <div className="menu-email">{user.email}</div>
          <button role="menuitem" onClick={pick(onImport)}>Import from file…</button>
          <button role="menuitem" onClick={pick(onExport)}>Export to file</button>
          <button role="menuitem" onClick={pick(onLogout)}>Log out</button>
          <button role="menuitem" className="danger" onClick={pick(onDeleteAccount)}>Delete account…</button>
        </div>
      )}
    </div>
  );
}
