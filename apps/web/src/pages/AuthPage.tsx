import { useState } from 'react';
import { ArrowRight, Check, Eye, EyeOff, ShieldCheck, Sparkles } from 'lucide-react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { ApiRequestError, api } from '../api/client';
import { useAuth } from '../auth/AuthContext';

type AuthMode = 'login' | 'register';

export function AuthPage({ mode }: { mode: AuthMode }) {
  const { user, signIn} = useAuth();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [fields, setFields] = useState<Record<string, string>>({});
  const [registered, setRegistered] = useState(false);
  if (user) return <Navigate to="/" replace />;

  const submit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setMessage(''); setFields({}); setBusy(true);
    try {
      if (mode === 'register') {
        await api.register({ name, email, password });
        setRegistered(true);
        setPassword('');
      } else {
        await signIn(email, password);
        navigate('/', { replace: true });
      }
    } catch (error) {
      if (error instanceof ApiRequestError) {
        setMessage(error.message);
        setFields(error.fieldErrors);
      } else setMessage('Something went wrong. Please try again.');
    } finally { setBusy(false); }
  };

  return <main className="auth-page">
    <section className="auth-story">
      <div className="auth-brand"><span className="brand-mark"><ShieldCheck size={22} /></span><strong>devguard</strong><span className="auth-brand-divider" /><span>API observability</span></div>
      <div className="story-content">
        <span className="story-kicker"><Sparkles size={14} /> THE PULSE OF YOUR APIS</span>
        <h1>Confidence in every<br /><span>request.</span></h1>
        <p>See what is healthy, spot what is drifting, and keep the services your team depends on running smoothly.</p>
        <div className="story-checks"><span><Check size={15} /> Real-time endpoint checks</span><span><Check size={15} /> Clear, actionable analytics</span><span><Check size={15} /> Private team workspaces</span></div>
      </div>
      <div className="story-foot"><span>Thoughtful observability for teams that ship.</span><span>© 2026 DevGuard AI</span></div>
      <div className="auth-orb auth-orb-one" /><div className="auth-orb auth-orb-two" />
    </section>
    <section className="auth-panel">
      <div className="auth-form-wrap">
        <div className="auth-mobile-brand"><span className="brand-mark"><ShieldCheck size={21} /></span><strong>devguard</strong></div>
        <p className="eyebrow">{mode === 'register' ? 'GET STARTED' : 'WELCOME BACK'}</p>
        <h2>{mode === 'register' ? 'Create your account' : 'Sign in to your workspace'}</h2>
        <p className="auth-subtitle">{mode === 'register' ? 'Start keeping an eye on the APIs that matter.' : 'Your APIs are right where you left them.'}</p>
        {registered ? <div className="success-banner" role="status"><Check size={18} /><span>Account created. You can now sign in with your new credentials.</span></div> : null}
        {message && <div className="inline-error auth-error" role="alert">{message}</div>}
        <form className="auth-form" onSubmit={submit} noValidate>
          {mode === 'register' && <label className="field"><span>Full name</span><input autoComplete="name" value={name} onChange={(event) => setName(event.target.value)} placeholder="Sadhana P D" maxLength={100} required aria-invalid={!!fields.name} />{fields.name && <small className="field-error">{fields.name}</small>}</label>}
          <label className="field"><span>Email address</span><input type="email" autoComplete="email" value={email} onChange={(event) => setEmail(event.target.value)} placeholder="you@company.com" maxLength={320} required aria-invalid={!!fields.email} />{fields.email && <small className="field-error">{fields.email}</small>}</label>
          <label className="field"><span>Password</span><div className="password-field"><input type={showPassword ? 'text' : 'password'} autoComplete={mode === 'register' ? 'new-password' : 'current-password'} value={password} onChange={(event) => setPassword(event.target.value)} placeholder={mode === 'register' ? 'At least 12 characters' : 'Enter your password'} minLength={mode === 'register' ? 12 : undefined} maxLength={72} required aria-invalid={!!fields.password} /><button type="button" className="password-toggle" onClick={() => setShowPassword(!showPassword)} aria-label={showPassword ? 'Hide password' : 'Show password'}>{showPassword ? <EyeOff size={17} /> : <Eye size={17} />}</button></div>{fields.password && <small className="field-error">{fields.password}</small>}</label>
          {mode === 'register' && <p className="password-hint">Use 12–72 characters. Your password is securely hashed by the API.</p>}
          <button className="button button-primary auth-submit" type="submit" disabled={busy}>{busy ? 'Please wait…' : mode === 'register' ? 'Create account' : 'Sign in'}{!busy && <ArrowRight size={17} />}</button>
        </form>
        <p className="auth-switch">{mode === 'register' ? 'Already have an account?' : 'New to DevGuard?'} <Link to={mode === 'register' ? '/login' : '/register'}>{mode === 'register' ? 'Sign in' : 'Create an account'}</Link></p>
        <p className="secure-note"><ShieldCheck size={14} /> Your session is protected with secure cookies and CSRF checks.</p>
      </div>
    </section>
  </main>;
}
