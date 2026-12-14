import confetti from 'canvas-confetti';
import { motion } from 'framer-motion';
import { Crown, RotateCcw } from 'lucide-react';
import { useEffect } from 'react';
import { selectIsHost, useGameStore } from '../../store/gameStore';
import { Avatar } from '../ui/Avatar';
import { Button } from '../ui/Button';
import { CoinIcon } from '../ui/Coin';
import { LeaveButton } from '../ui/LeaveButton';
import { Logo } from '../ui/Logo';
import { Toasts } from '../ui/Toasts';

const PODIUM_HEIGHT = ['h-40', 'h-28', 'h-20'];
const PODIUM_ORDER = [1, 0, 2];

export function FinalResults() {
  const game = useGameStore((s) => s.game)!;
  const isHost = useGameStore(selectIsHost);
  const playAgain = useGameStore((s) => s.playAgain);
  const pending = useGameStore((s) => s.pending.playAgain);
  const myId = useGameStore((s) => s.seat?.playerId);
  const results = game.finalResults!;
  const top = results.standings.slice(0, 3);
  const champion = results.standings[0];

  useEffect(() => {
    const end = Date.now() + 2500;
    const colors = ['#F4C95D', '#8B5CF6', '#ffffff'];
    let frame = 0;
    const tick = () => {
      confetti({ particleCount: 4, angle: 60, spread: 60, origin: { x: 0 }, colors });
      confetti({ particleCount: 4, angle: 120, spread: 60, origin: { x: 1 }, colors });
      if (Date.now() < end) frame = requestAnimationFrame(tick);
    };
    tick();
    return () => cancelAnimationFrame(frame);
  }, []);

  return (
    <div className="mx-auto max-w-4xl px-4 pb-16">
      <Toasts />
      <header className="flex items-center justify-between py-4">
        <Logo />
        <LeaveButton />
      </header>

      <motion.div initial={{ scale: 0.5, opacity: 0 }} animate={{ scale: 1, opacity: 1 }} transition={{ type: 'spring' }} className="text-center">
        <Crown className="mx-auto h-14 w-14 text-gold drop-shadow-[0_0_20px_rgba(244,201,93,0.8)]" />
        <h1 className="font-display text-4xl text-gold-gradient sm:text-5xl">{champion?.username} wins!</h1>
        <p className="mt-1 flex items-center justify-center gap-2 text-xl font-black">
          <CoinIcon className="h-6 w-6" /> {champion?.coins.toLocaleString()} coins
        </p>
      </motion.div>

      <div className="mt-8 flex items-end justify-center gap-3" aria-label="Podium">
        {PODIUM_ORDER.map((idx) => {
          const s = top[idx];
          if (!s) return <div key={idx} className="w-24" />;
          return (
            <motion.div key={s.playerId} initial={{ y: 80, opacity: 0 }} animate={{ y: 0, opacity: 1 }} transition={{ delay: 0.3 + (2 - idx) * 0.2, type: 'spring' }} className="flex w-24 flex-col items-center sm:w-32">
              <Avatar avatar={s.avatar} size={idx === 0 ? 'xl' : 'lg'} glow={idx === 0 ? 'gold' : null} bounce={idx === 0} />
              <div className="mt-1 max-w-full truncate font-extrabold">{s.username}</div>
              <div className="text-sm font-bold text-gold">{s.coins.toLocaleString()}</div>
              <div className={`mt-1 w-full rounded-t-2xl ${PODIUM_HEIGHT[idx]} grid place-items-center bg-gradient-to-b ${idx === 0 ? 'from-gold to-gold-deep text-[#3b2a07]' : 'from-purple to-purple-deep'} font-display text-3xl`}>
                {s.rank}
              </div>
            </motion.div>
          );
        })}
      </div>

      <section className="card mt-8 p-4" aria-label="Final leaderboard">
        <h2 className="mb-2 font-display text-gold">Final Leaderboard</h2>
        <ol className="flex flex-col gap-1.5" data-testid="final-standings">
          {results.standings.map((s, i) => (
            <motion.li key={s.playerId} initial={{ opacity: 0, x: -20 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: 0.8 + i * 0.07 }}
              className={`flex items-center gap-3 rounded-xl px-3 py-2 ${s.playerId === myId ? 'bg-purple/20 ring-1 ring-purple/50' : 'bg-white/[0.03]'}`}>
              <span className="w-6 text-center font-display text-muted">{s.rank}</span>
              <Avatar avatar={s.avatar} size="sm" />
              <span className="flex-1 truncate font-extrabold">{s.username}</span>
              <span className="hidden text-sm text-muted sm:inline">{s.correct}/{s.attempts} correct</span>
              <span className="flex items-center gap-1 font-black"><CoinIcon className="h-4 w-4 text-[10px]" />{s.coins.toLocaleString()}</span>
            </motion.li>
          ))}
        </ol>
      </section>

      <section className="mt-6 grid gap-3 sm:grid-cols-2" aria-label="Awards">
        {results.awards.map((a, i) => (
          <motion.div key={a.key} initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 1.2 + i * 0.1 }} className="card flex items-center gap-3 p-4">
            <Avatar avatar={a.avatar} size="md" />
            <div className="min-w-0">
              <div className="font-display text-sm text-gold">{a.title}</div>
              <div className="truncate font-extrabold">{a.username}</div>
              <div className="text-xs text-muted">{a.value} · {a.description}</div>
            </div>
          </motion.div>
        ))}
      </section>

      <div className="mt-8 flex flex-col items-center gap-2">
        {isHost ? (
          <Button size="xl" loading={pending} icon={<RotateCcw className="h-6 w-6" />} onClick={playAgain}>
            Play Again
          </Button>
        ) : (
          <p className="font-bold text-muted">Waiting for the host to start a new game (everyone returns to the lobby)...</p>
        )}
        {isHost && <p className="text-sm text-muted">Takes everyone back to the lobby with fresh coins.</p>}
      </div>
    </div>
  );
}
