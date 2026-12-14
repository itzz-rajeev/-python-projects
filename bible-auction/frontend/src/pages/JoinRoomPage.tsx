import { motion } from 'framer-motion';
import { LogIn } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { api, ApiRequestError } from '../api/http';
import type { RoomPreview } from '../api/types';
import { AvatarPicker } from '../components/ui/AvatarPicker';
import { Button } from '../components/ui/Button';
import { PageShell } from '../components/ui/PageShell';
import { accountStore, profileStore, seatStore } from '../lib/session';

const CODE_PATTERN = /^[A-HJ-NP-Z2-9]{6}$/;

export function JoinRoomPage() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const saved = profileStore.get();
  const account = accountStore.get();
  const [code, setCode] = useState((params.get('code') ?? '').toUpperCase());
  const [username, setUsername] = useState(saved?.username ?? account?.username ?? '');
  const [avatar, setAvatar] = useState(saved?.avatar ?? account?.avatar ?? 'dove');
  const [preview, setPreview] = useState<RoomPreview | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    setPreview(null);
    if (!CODE_PATTERN.test(code)) return;
    let cancelled = false;
    api.previewRoom(code)
      .then((p) => !cancelled && setPreview(p))
      .catch(() => !cancelled && setPreview(null));
    return () => {
      cancelled = true;
    };
  }, [code]);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!CODE_PATTERN.test(code)) {
      setError('Room codes are 6 characters, like B7K92X');
      return;
    }
    setLoading(true);
    try {
      const seat = await api.joinRoom(code, { username: username.trim(), avatar }, account?.token);
      profileStore.set({ username: username.trim(), avatar });
      seatStore.set(seat);
      navigate(`/room/${seat.roomCode}`);
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : 'Could not join the room');
    } finally {
      setLoading(false);
    }
  };

  return (
    <PageShell>
      <motion.form onSubmit={submit} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="card space-y-6 p-6 sm:p-8">
        <h1 className="font-display text-3xl text-purple">Join a Room</h1>
        <label className="block">
          <span className="text-sm font-extrabold uppercase tracking-wider text-muted">Room code</span>
          <input
            value={code}
            onChange={(e) => setCode(e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 6))}
            placeholder="B7K92X"
            required
            autoFocus
            inputMode="text"
            autoCapitalize="characters"
            aria-label="Room code"
            className="mt-2 w-full rounded-2xl border border-line bg-night/70 px-4 py-4 text-center font-display text-4xl tracking-[0.3em] outline-none focus:border-gold"
          />
        </label>
        {preview && (
          <p className={`rounded-xl px-4 py-2 text-center text-sm font-bold ${preview.joinable ? 'bg-success/15 text-success' : 'bg-danger/15 text-danger'}`}>
            {preview.joinable
              ? `${preview.hostName}'s room · ${preview.playerCount}/${preview.maxPlayers} players`
              : preview.phase !== 'WAITING' ? 'This game has already started' : 'This room is full'}
          </p>
        )}
        <label className="block">
          <span className="text-sm font-extrabold uppercase tracking-wider text-muted">Your name</span>
          <input
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            maxLength={16}
            minLength={2}
            required
            placeholder="e.g. Grace"
            className="mt-2 w-full rounded-2xl border border-line bg-night/70 px-4 py-3 text-lg font-bold outline-none focus:border-gold"
          />
        </label>
        <div>
          <span className="text-sm font-extrabold uppercase tracking-wider text-muted">Avatar</span>
          <div className="mt-2"><AvatarPicker value={avatar} onChange={setAvatar} /></div>
        </div>
        {error && <p role="alert" className="rounded-xl bg-danger/15 px-4 py-3 font-bold text-danger">{error}</p>}
        <Button type="submit" variant="purple" size="xl" className="w-full" loading={loading} icon={<LogIn className="h-6 w-6" />}>
          Join Room
        </Button>
      </motion.form>
    </PageShell>
  );
}
