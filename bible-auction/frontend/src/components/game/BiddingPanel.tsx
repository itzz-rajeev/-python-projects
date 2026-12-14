import { motion } from 'framer-motion';
import { Lock } from 'lucide-react';
import { selectMyPlayer, useGameStore } from '../../store/gameStore';
import { CoinAmount } from '../ui/Coin';
import { BidForm } from './BidForm';

export function BiddingPanel() {
  const game = useGameStore((s) => s.game)!;
  const me = useGameStore((s) => s.me);
  const myPlayer = useGameStore(selectMyPlayer);
  const bid = useGameStore((s) => s.bid);
  const pending = useGameStore((s) => s.pending.bid);
  const round = game.round!;
  const active = game.players.filter((p) => !p.left);
  const submittedCount = round.submittedPlayerIds.length;

  if (!me || !myPlayer) return null;

  if (me.myBidSubmitted) {
    return (
      <motion.div initial={{ scale: 0.9 }} animate={{ scale: 1 }} className="card flex flex-col items-center gap-3 p-6 text-center">
        <motion.div initial={{ rotate: -30, scale: 0 }} animate={{ rotate: 0, scale: 1 }} transition={{ type: 'spring' }}>
          <Lock className="h-10 w-10 text-gold" />
        </motion.div>
        <p className="text-sm font-extrabold uppercase tracking-widest text-muted">Your sealed bid</p>
        <div className="font-display text-4xl text-gold" data-testid="my-sealed-bid">{me.myBid ? `${me.myBid.toLocaleString()} coins` : 'PASS'}</div>
        <p className="font-bold text-muted">{submittedCount} of {active.length} bids are in. Hold your nerve...</p>
      </motion.div>
    );
  }

  if (me.coins < game.settings.minBid) {
    return <div className="card p-6 text-center font-bold text-muted">You are out of coins this round. Sit tight and cheer on the others!</div>;
  }

  return (
    <section className="card p-5 sm:p-6" aria-label="Place your bid">
      <div className="mb-4 flex items-center justify-between">
        <div>
          <p className="text-xs font-extrabold uppercase tracking-widest text-muted">Your balance</p>
          <CoinAmount value={me.coins} className="text-2xl" iconClassName="h-6 w-6 text-sm" />
        </div>
        <p className="max-w-[12rem] text-right font-display text-lg leading-tight text-gold">How much will you risk?</p>
      </div>
      <BidForm balance={me.coins} min={game.settings.minBid} loading={pending} onBid={(a) => bid(a)} onPass={() => bid(null)} />
      <p className="mt-3 text-center text-xs text-muted">Bids are secret and final. {submittedCount}/{active.length} players have bid.</p>
    </section>
  );
}
