import { motion } from 'framer-motion';
import { Crown } from 'lucide-react';
import { useGameStore } from '../../store/gameStore';
import { Avatar } from '../ui/Avatar';
import { CoinIcon } from '../ui/Coin';

/** All sealed bids flip over at the same moment, then the top bidder is crowned. */
export function AuctionReveal() {
  const game = useGameStore((s) => s.game)!;
  const round = game.round!;
  const byId = new Map(game.players.map((p) => [p.id, p]));
  const sorted = [...round.bids].sort((a, b) => {
    if (a.rank && b.rank) return a.rank - b.rank;
    if (a.rank) return -1;
    if (b.rank) return 1;
    return 0;
  });
  const winner = sorted.find((b) => b.rank === 1);

  return (
    <section className="card p-5 sm:p-6" aria-label="Auction results">
      <h3 className="text-center font-display text-2xl text-gold">The Bids Are In!</h3>
      {sorted.every((b) => b.amount === 0) && <p className="mt-2 text-center font-bold text-muted">Everybody passed!</p>}
      <ol className="mt-5 flex flex-col gap-2" data-testid="bid-reveal">
        {sorted.map((b, i) => {
          const p = byId.get(b.playerId);
          if (!p) return null;
          const isWinner = b.rank === 1;
          const stake = b.tieBreakAmount && b.tieBreakAmount > 0 ? b.tieBreakAmount : b.amount;
          return (
            <motion.li
              key={b.playerId}
              initial={{ rotateY: 90, opacity: 0 }}
              animate={{ rotateY: 0, opacity: 1, scale: isWinner ? [1, 1.06, 1] : 1 }}
              transition={{ delay: 0.15, duration: 0.5, scale: { delay: 1, duration: 0.6 } }}
              style={{ transformPerspective: 600 }}
              className={`flex items-center gap-3 rounded-2xl px-4 py-3 ${isWinner ? 'bg-gold/15 ring-2 ring-gold glow-gold' : 'bg-white/5'}`}
            >
              <span className="w-6 font-display text-muted">{b.rank || '-'}</span>
              <Avatar avatar={p.avatar} size="md" glow={isWinner ? 'gold' : null} />
              <span className="flex-1 truncate text-lg font-black uppercase">{p.username}</span>
              {b.amount === 0 ? (
                <span className="rounded-full bg-white/10 px-3 py-1 font-display text-sm text-muted">PASS</span>
              ) : (
                <span className="flex items-center gap-1.5 font-display text-2xl text-gold">
                  <CoinIcon className="h-6 w-6 text-xs" /> {stake.toLocaleString()}
                  {b.tieBreakAmount !== null && b.tieBreakAmount > b.amount && <span className="ml-1 text-xs text-purple">raised</span>}
                </span>
              )}
              {isWinner && (
                <motion.span initial={{ scale: 0, rotate: -40 }} animate={{ scale: 1, rotate: 0 }} transition={{ delay: 1.1, type: 'spring' }}>
                  <Crown className="h-6 w-6 text-gold" />
                </motion.span>
              )}
              <span className="sr-only">{i === 0 ? 'top bid' : ''}</span>
            </motion.li>
          );
        })}
      </ol>
      {winner && (
        <motion.p initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ delay: 1.3 }} className="mt-4 text-center font-display text-lg">
          <span className="text-gold">{byId.get(winner.playerId)?.username}</span> answers first!
        </motion.p>
      )}
    </section>
  );
}
