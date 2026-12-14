import { AnimatePresence, motion } from 'framer-motion';
import { Check, Copy, Link2, Play, Timer, Trophy, Users, WifiOff } from 'lucide-react';
import { useState } from 'react';
import { selectIsHost, selectMyPlayer, useGameStore } from '../../store/gameStore';
import { ChatPanel } from '../chat/ChatPanel';
import { ReactionBar } from '../chat/ReactionBar';
import { Avatar } from '../ui/Avatar';
import { Button } from '../ui/Button';
import { CoinIcon } from '../ui/Coin';
import { LeaveButton } from '../ui/LeaveButton';
import { Logo } from '../ui/Logo';
import { Toasts } from '../ui/Toasts';

export function Lobby() {
  const game = useGameStore((s) => s.game)!;
  const me = useGameStore(selectMyPlayer);
  const isHost = useGameStore(selectIsHost);
  const setReady = useGameStore((s) => s.setReady);
  const startGame = useGameStore((s) => s.startGame);
  const pending = useGameStore((s) => s.pending);
  const toast = useGameStore((s) => s.toast);
  const [copied, setCopied] = useState<'code' | 'link' | null>(null);

  const players = game.players.filter((p) => !p.left);
  const connected = players.filter((p) => p.connected);
  const notReady = connected.filter((p) => !p.ready && !p.host);
  const enough = connected.length >= game.settings.minPlayers;
  const canStart = isHost && enough && notReady.length === 0;
  const startHint = !enough
    ? `Waiting for ${game.settings.minPlayers - connected.length} more player${game.settings.minPlayers - connected.length === 1 ? '' : 's'}`
    : notReady.length > 0
      ? `Waiting for ${notReady.map((p) => p.username).join(', ')} to be ready`
      : 'Everyone is ready!';

  const copy = async (what: 'code' | 'link') => {
    const text = what === 'code' ? game.roomCode : `${window.location.origin}/join?code=${game.roomCode}`;
    try {
      await navigator.clipboard.writeText(text);
      setCopied(what);
      setTimeout(() => setCopied(null), 1500);
    } catch {
      toast('info', `Room code: ${game.roomCode}`);
    }
  };

  return (
    <div className="mx-auto max-w-6xl px-4 pb-28">
      <Toasts />
      <header className="flex items-center justify-between py-4">
        <Logo />
        <LeaveButton />
      </header>

      <div className="grid gap-6 lg:grid-cols-[1fr_340px]">
        <section>
          <motion.div initial={{ opacity: 0, y: -10 }} animate={{ opacity: 1, y: 0 }} className="card flex flex-col items-center gap-3 p-6 text-center glow-gold">
            <span className="text-sm font-extrabold uppercase tracking-[0.3em] text-muted">Room code</span>
            <div className="font-display text-5xl tracking-[0.25em] text-gold-gradient sm:text-6xl" data-testid="room-code">{game.roomCode}</div>
            <div className="flex flex-wrap justify-center gap-2">
              <Button size="sm" variant="ghost" icon={copied === 'code' ? <Check className="h-4 w-4 text-success" /> : <Copy className="h-4 w-4" />} onClick={() => copy('code')}>
                {copied === 'code' ? 'Copied!' : 'Copy code'}
              </Button>
              <Button size="sm" variant="ghost" icon={copied === 'link' ? <Check className="h-4 w-4 text-success" /> : <Link2 className="h-4 w-4" />} onClick={() => copy('link')}>
                {copied === 'link' ? 'Copied!' : 'Copy invite link'}
              </Button>
            </div>
            <div className="mt-2 flex flex-wrap justify-center gap-2 text-sm font-bold text-muted">
              <Chip icon={<Trophy className="h-4 w-4" />}>{game.settings.modeName}</Chip>
              <Chip icon={<Timer className="h-4 w-4" />}>{game.settings.totalRounds} rounds</Chip>
              <Chip icon={<CoinIcon className="h-4 w-4" />}>{game.settings.startingCoins.toLocaleString()} coins</Chip>
              <Chip icon={<Users className="h-4 w-4" />}>{players.length}/{game.settings.maxPlayers} players</Chip>
            </div>
          </motion.div>

          <div className="mt-6 grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4">
            <AnimatePresence>
              {players.map((p, i) => (
                <motion.div
                  key={p.id}
                  layout
                  initial={{ opacity: 0, scale: 0.6, y: 30 }}
                  animate={{ opacity: 1, scale: 1, y: 0 }}
                  exit={{ opacity: 0, scale: 0.6 }}
                  transition={{ type: 'spring', stiffness: 260, damping: 20, delay: i * 0.03 }}
                  className={`card relative flex flex-col items-center gap-2 p-4 ${p.id === me?.id ? 'glow-purple' : ''}`}
                  data-testid="lobby-player"
                >
                  <Avatar avatar={p.avatar} size="lg" host={p.host} bounce={p.ready || p.host} dimmed={!p.connected} glow={p.ready || p.host ? 'success' : null} />
                  <div className="max-w-full truncate font-extrabold">{p.username}{p.id === me?.id && <span className="text-muted"> (you)</span>}</div>
                  {!p.connected ? (
                    <span className="flex items-center gap-1 rounded-full bg-white/10 px-2 py-0.5 text-xs font-bold text-muted"><WifiOff className="h-3 w-3" /> Offline</span>
                  ) : p.host ? (
                    <span className="rounded-full bg-gold/20 px-2 py-0.5 text-xs font-extrabold text-gold">HOST</span>
                  ) : p.ready ? (
                    <span className="rounded-full bg-success/20 px-2 py-0.5 text-xs font-extrabold text-success">READY</span>
                  ) : (
                    <span className="rounded-full bg-white/10 px-2 py-0.5 text-xs font-extrabold text-muted">NOT READY</span>
                  )}
                </motion.div>
              ))}
            </AnimatePresence>
          </div>

          <div className="mt-6 flex flex-col items-center gap-2">
            {isHost ? (
              <>
                <Button size="xl" disabled={!canStart} loading={pending.start} icon={<Play className="h-6 w-6" />} onClick={startGame}>
                  Start Game
                </Button>
                <p className="text-sm font-bold text-muted" data-testid="start-hint">{startHint}</p>
              </>
            ) : (
              <>
                <Button
                  size="xl"
                  variant={me?.ready ? 'ghost' : 'success'}
                  loading={pending.ready}
                  icon={<Check className="h-6 w-6" />}
                  onClick={() => setReady(!me?.ready)}
                >
                  {me?.ready ? "I'm not ready" : "I'm Ready!"}
                </Button>
                <p className="text-sm font-bold text-muted">{me?.ready ? 'Waiting for the host to start...' : 'Tap ready when you are set.'}</p>
              </>
            )}
          </div>
        </section>

        <ChatPanel />
      </div>

      <div className="fixed inset-x-0 bottom-4 z-20 flex justify-center px-4">
        <ReactionBar />
      </div>
    </div>
  );
}

function Chip({ icon, children }: { icon: React.ReactNode; children: React.ReactNode }) {
  return <span className="flex items-center gap-1.5 rounded-full bg-white/5 px-3 py-1 ring-1 ring-line">{icon}{children}</span>;
}
