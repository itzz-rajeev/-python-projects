import { LogOut, UserPlus } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { api, ApiRequestError } from '../api/http';
import { AvatarPicker } from '../components/ui/AvatarPicker';
import { Avatar } from '../components/ui/Avatar';
import { Button } from '../components/ui/Button';
import { PageShell } from '../components/ui/PageShell';
import { accountStore, profileStore } from '../lib/session';

/** Optional registered account. Guests can play without one; signed-in players get their seats linked. */
export function AccountPage() {
  const [account, setAccount] = useState(accountStore.get());
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [avatar, setAvatar] = useState('lion');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const res = mode === 'login'
        ? await api.login({ username, password })
        : await api.register({ username, email: email || undefined, password, avatar });
      const saved = { token: res.token!, username: res.username, avatar: res.avatar };
      accountStore.set(saved);
      profileStore.set({ username: res.username, avatar: res.avatar });
      setAccount(saved);
      setPassword('');
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : 'Something went wrong');
    } finally {
      setLoading(false);
    }
  };

  if (account) {
    return (
      <PageShell>
        <div className="card flex flex-col items-center gap-4 p-8 text-center">
          <Avatar avatar={account.avatar} size="xl" />
          <h1 className="font-display text-3xl">{account.username}</h1>
          <p className="text-muted">You're signed in. Rooms you create or join are linked to your account.</p>
          <Button variant="ghost" icon={<LogOut className="h-5 w-5" />} onClick={() => { accountStore.clear(); setAccount(null); }}>
            Sign out
          </Button>
        </div>
      </PageShell>
    );
  }

  return (
    <PageShell>
      <form onSubmit={submit} className="card space-y-5 p-6 sm:p-8">
        <div className="flex gap-2 rounded-2xl bg-night/60 p-1">
          {(['login', 'register'] as const).map((m) => (
            <button key={m} type="button" onClick={() => setMode(m)}
              className={`flex-1 rounded-xl py-2 font-extrabold ${mode === m ? 'bg-gold text-[#3b2a07]' : 'text-muted'}`}>
              {m === 'login' ? 'Sign in' : 'Register'}
            </button>
          ))}
        </div>
        <p className="text-sm text-muted">Accounts are optional. You can always play as a guest.</p>
        <Field label="Username" value={username} onChange={setUsername} autoComplete="username" />
        {mode === 'register' && <Field label="Email (optional)" value={email} onChange={setEmail} type="email" autoComplete="email" required={false} />}
        <Field label="Password" value={password} onChange={setPassword} type="password" autoComplete={mode === 'login' ? 'current-password' : 'new-password'} minLength={mode === 'register' ? 8 : undefined} />
        {mode === 'register' && <AvatarPicker value={avatar} onChange={setAvatar} />}
        {error && <p role="alert" className="rounded-xl bg-danger/15 px-4 py-3 font-bold text-danger">{error}</p>}
        <Button type="submit" size="lg" className="w-full" loading={loading} icon={<UserPlus className="h-5 w-5" />}>
          {mode === 'login' ? 'Sign in' : 'Create account'}
        </Button>
      </form>
    </PageShell>
  );
}

function Field(props: { label: string; value: string; onChange: (v: string) => void; type?: string; autoComplete?: string; required?: boolean; minLength?: number }) {
  return (
    <label className="block">
      <span className="text-sm font-extrabold uppercase tracking-wider text-muted">{props.label}</span>
      <input
        type={props.type ?? 'text'}
        value={props.value}
        onChange={(e) => props.onChange(e.target.value)}
        autoComplete={props.autoComplete}
        required={props.required ?? true}
        minLength={props.minLength}
        className="mt-2 w-full rounded-2xl border border-line bg-night/70 px-4 py-3 font-bold outline-none focus:border-gold"
      />
    </label>
  );
}
