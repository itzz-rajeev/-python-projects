import { motion } from 'framer-motion';
import { MessageSquare, MessageSquareOff, Rocket } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { api, ApiRequestError } from '../api/http';
import type { GameModeId } from '../api/types';
import { AvatarPicker } from '../components/ui/AvatarPicker';
import { Button } from '../components/ui/Button';
import { PageShell } from '../components/ui/PageShell';
import { accountStore, profileStore, seatStore } from '../lib/session';

const MODES: { id: GameModeId; name: string; text: string; available: boolean }[] = [
  { id: 'CLASSIC', name: 'Classic', text: 'Thoughtful bidding, 20s to bid, 15s to answer.', available: true },
  { id: 'SPEED', name: 'Speed', text: '15s to bid, 10s to answer. Think fast!', available: true },
  { id: 'TEAM', name: 'Team', text: 'Shared team treasuries. Coming soon.', available: false },
];

export function CreateRoomPage() {
  const navigate = useNavigate();
  const saved = profileStore.get();
  const account = accountStore.get();
  const [username, setUsername] = useState(saved?.username ?? account?.username ?? '');
  const [avatar, setAvatar] = useState(saved?.avatar ?? account?.avatar ?? 'lion');
  const [mode, setMode] = useState<GameModeId>('CLASSIC');
  const [totalRounds, setTotalRounds] = useState(10);
  const [startingCoins, setStartingCoins] = useState(1000);
  const [minPlayers, setMinPlayers] = useState(2);
  const [maxPlayers, setMaxPlayers] = useState(10);
  const [bidSeconds, setBidSeconds] = useState(20);
  const [answerSeconds, setAnswerSeconds] = useState(15);
  const [chatEnabled, setChatEnabled] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const seat = await api.createRoom(
        { username: username.trim(), avatar, mode, totalRounds, startingCoins, minPlayers, maxPlayers, chatEnabled, bidSeconds, answerSeconds },
        account?.token,
      );
      profileStore.set({ username: username.trim(), avatar });
      seatStore.set(seat);
      navigate(`/room/${seat.roomCode}`);
    } catch (err) {
      setError(err instanceof ApiRequestError ? err.message : 'Could not create the room');
    } finally {
      setLoading(false);
    }
  };

  const speed = mode === 'SPEED';
  return (
    <PageShell>
      <motion.form onSubmit={submit} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="card space-y-6 p-6 sm:p-8">
        <h1 className="font-display text-3xl text-gold">Create a Room</h1>

        <label className="block">
          <span className="text-sm font-extrabold uppercase tracking-wider text-muted">Your name</span>
          <input
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            maxLength={16}
            required
            minLength={2}
            placeholder="e.g. Rajeev"
            className="mt-2 w-full rounded-2xl border border-line bg-night/70 px-4 py-3 text-lg font-bold outline-none focus:border-gold"
          />
        </label>

        <div>
          <span className="text-sm font-extrabold uppercase tracking-wider text-muted">Avatar</span>
          <div className="mt-2"><AvatarPicker value={avatar} onChange={setAvatar} /></div>
        </div>

        <div>
          <span className="text-sm font-extrabold uppercase tracking-wider text-muted">Game mode</span>
          <div className="mt-2 grid grid-cols-3 gap-2">
            {MODES.map((m) => (
              <button
                type="button"
                key={m.id}
                disabled={!m.available}
                onClick={() => setMode(m.id)}
                aria-pressed={mode === m.id}
                className={`rounded-2xl border p-3 text-left transition ${mode === m.id ? 'border-gold bg-gold/10 glow-gold' : 'border-line bg-night/40 hover:border-purple'}
                  ${m.available ? '' : 'cursor-not-allowed opacity-40'}`}
              >
                <div className="font-display text-sm">{m.name}</div>
                <div className="mt-1 text-xs text-muted">{m.text}</div>
              </button>
            ))}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-4">
          <NumberField label="Rounds" value={totalRounds} onChange={setTotalRounds} min={3} max={20} />
          <NumberField label="Starting coins" value={startingCoins} onChange={setStartingCoins} min={100} max={10000} step={100} />
          <NumberField label="Min players" value={minPlayers} onChange={setMinPlayers} min={2} max={maxPlayers} />
          <NumberField label="Max players" value={maxPlayers} onChange={setMaxPlayers} min={minPlayers} max={10} />
          <NumberField label="Bid timer (s)" value={speed ? 15 : bidSeconds} onChange={setBidSeconds} min={10} max={60} disabled={speed} />
          <NumberField label="Answer timer (s)" value={speed ? 10 : answerSeconds} onChange={setAnswerSeconds} min={8} max={45} disabled={speed} />
        </div>

        <button
          type="button"
          onClick={() => setChatEnabled((v) => !v)}
          aria-pressed={chatEnabled}
          className="flex w-full items-center justify-between rounded-2xl border border-line bg-night/40 px-4 py-3 font-bold"
        >
          <span className="flex items-center gap-2">
            {chatEnabled ? <MessageSquare className="h-5 w-5 text-gold" /> : <MessageSquareOff className="h-5 w-5 text-muted" />}
            Room chat
          </span>
          <span className={`rounded-full px-3 py-1 text-sm ${chatEnabled ? 'bg-success/20 text-success' : 'bg-white/10 text-muted'}`}>
            {chatEnabled ? 'On' : 'Off'}
          </span>
        </button>

        {error && <p role="alert" className="rounded-xl bg-danger/15 px-4 py-3 font-bold text-danger">{error}</p>}

        <Button type="submit" size="xl" className="w-full" loading={loading} icon={<Rocket className="h-6 w-6" />}>
          Create Room
        </Button>
      </motion.form>
    </PageShell>
  );
}

function NumberField(props: { label: string; value: number; onChange: (v: number) => void; min: number; max: number; step?: number; disabled?: boolean }) {
  return (
    <label className={`block ${props.disabled ? 'opacity-50' : ''}`}>
      <span className="text-xs font-extrabold uppercase tracking-wider text-muted">{props.label}</span>
      <input
        type="number"
        value={props.value}
        min={props.min}
        max={props.max}
        step={props.step ?? 1}
        disabled={props.disabled}
        onChange={(e) => props.onChange(Number(e.target.value))}
        className="mt-1 w-full rounded-xl border border-line bg-night/70 px-3 py-2 text-lg font-bold tabular-nums outline-none focus:border-gold"
      />
    </label>
  );
}
