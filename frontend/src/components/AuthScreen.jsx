import { useState } from 'react';
import { api, auth } from '../api';

/** Log in or create an account. Each account has its own private tracker. */
export default function AuthScreen({ onAuthed }) {
  const [mode, setMode] = useState('login'); // 'login' | 'register'
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const isRegister = mode === 'register';

  const set = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    if (isRegister && form.password.length < 8) {
      setError('Password must be at least 8 characters.');
      return;
    }
    setBusy(true);
    try {
      const res = isRegister
        ? await api.register({ name: form.name.trim(), email: form.email.trim(), password: form.password })
        : await api.login({ email: form.email.trim(), password: form.password });
      auth.save(res.token);
      onAuthed(res.user);
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const switchTo = (m) => { setMode(m); setError(''); };

  return (
    <div className="auth-page">
      <div className="auth-intro">
        <h1>Job Application Tracker</h1>
        <p>Keep every job you've applied to in one place. See your pipeline at a glance, get reminded about deadlines, and know which applications need a follow-up.</p>
        <ul>
          <li>Pipeline from “To apply” to “Offer”</li>
          <li>Deadline and no-reply reminders</li>
          <li>Private to you. Export your data any time.</li>
        </ul>
      </div>
      <form className="auth-card" onSubmit={submit} noValidate>
        <div className="tabs" role="tablist">
          <button type="button" role="tab" aria-selected={!isRegister} onClick={() => switchTo('login')}>Log in</button>
          <button type="button" role="tab" aria-selected={isRegister} onClick={() => switchTo('register')}>Create account</button>
        </div>
        {isRegister && (
          <label>Name
            <input value={form.name} onChange={set('name')} autoComplete="name" required maxLength={80} />
          </label>
        )}
        <label>Email
          <input type="email" value={form.email} onChange={set('email')} autoComplete="email" required />
        </label>
        <label>Password
          <input
            type="password"
            value={form.password}
            onChange={set('password')}
            autoComplete={isRegister ? 'new-password' : 'current-password'}
            required
            minLength={isRegister ? 8 : undefined}
          />
          {isRegister && <span className="hint">At least 8 characters.</span>}
        </label>
        {error && <div className="form-error" role="alert">{error}</div>}
        <button className="btn auth-submit" disabled={busy}>
          {busy ? 'Please wait…' : isRegister ? 'Create account' : 'Log in'}
        </button>
        <p className="auth-switch">
          {isRegister
            ? <>Already have an account? <button type="button" className="link" onClick={() => switchTo('login')}>Log in</button></>
            : <>New here? <button type="button" className="link" onClick={() => switchTo('register')}>Create a free account</button></>}
        </p>
      </form>
    </div>
  );
}
