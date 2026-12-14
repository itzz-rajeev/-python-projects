import { motion } from 'framer-motion';
import { Check, Mic, WifiOff } from 'lucide-react';
import { useGameStore } from '../../store/gameStore';
import { Avatar } from '../ui/Avatar';
import { CoinAmount } from '../ui/Coin';

/** Live leaderboard. Rows re-order with a layout animation when balances change. */
export function Scoreboard() {
  const game = useGameStore((s) => s.game)!;
  const myId = useGameStore((s) => s.seat?.playerId);
  const round = game.round;
  const ranked = [...game.players].sort((a, b) => b.coins - a.coins);
  return (
    <section className="card p-3" aria-label="Leaderboard">
      <h3 className="px-2 pb-2 font-display text-sm text-gold">Leaderboard</h3>
      <ol className="flex flex-col gap-1.5">
        {ranked.map((p, i) => {
          const submitted = game.phase === 'BIDDING' && round?.submittedPlayerIds.includes(p.id);
          const tieSubmitted = game.phase === 'TIE_BREAK' && round?.tieBreakSubmittedIds.includes(p.id);
          const answering = game.phase === 'ANSWERING' && round?.currentAnswererId === p.id;
          return (
            <motion.li
              key={p.id}
              layout
              transition={{ type: 'spring', stiffness: 300, damping: 28 }}
              className={`flex items-center gap-2 rounded-2xl px-2 py-1.5 ${p.id === myId ? 'bg-purple/20 ring-1 ring-purple/50' : 'bg-white/[0.03]'} ${p.left ? 'opacity-40' : ''}`}
              data-testid="score-row"
            >
              <span className="w-5 text-center font-display text-sm text-muted">{i + 1}</span>
              <Avatar avatar={p.avatar} size="sm" host={p.host} dimmed={!p.connected} glow={answering ? 'gold' : null} />
              <span className="min-w-0 flex-1 truncate text-sm font-extrabold">{p.username}</span>
              {!p.connected && !p.left && <WifiOff className="h-3.5 w-3.5 text-muted" aria-label="offline" />}
              {(submitted || tieSubmitted) && (
                <motion.span initial={{ scale: 0 }} animate={{ scale: 1 }} className="grid h-5 w-5 place-items-center rounded-full bg-success text-[#05250f]" title="Bid submitted">
                  <Check className="h-3.5 w-3.5" />
                </motion.span>
              )}
              {answering && <Mic className="h-4 w-4 animate-pulse text-gold" aria-label="answering" />}
              <CoinAmount value={p.coins} className="text-sm" iconClassName="h-4 w-4 text-[10px]" />
            </motion.li>
          );
        })}
      </ol>
    </section>
  );
}
