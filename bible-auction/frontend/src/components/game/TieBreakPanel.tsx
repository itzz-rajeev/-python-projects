import { motion } from 'framer-motion';
import { Swords } from 'lucide-react';
import { useGameStore } from '../../store/gameStore';
import { Avatar } from '../ui/Avatar';
import { BidForm } from './BidForm';

/** Sudden death: tied top bidders secretly raise (or hold). Highest raise answers first. */
export function TieBreakPanel() {
  const game = useGameStore((s) => s.game)!;
  const me = useGameStore((s) => s.me);
  const myId = useGameStore((s) => s.seat?.playerId);
  const bid = useGameStore((s) => s.bid);
  const pending = useGameStore((s) => s.pending.bid);
  const round = game.round!;
  const tied = game.players.filter((p) => round.tiedPlayerIds.includes(p.id));
  const amIn = !!myId && round.tiedPlayerIds.includes(myId);
  const tiedAmount = round.tiedAmount ?? game.settings.minBid;

  return (
    <section className="card p-6 text-center glow-purple" aria-label="Sudden death">
      <motion.div animate={{ rotate: [0, -8, 8, 0] }} transition={{ repeat: Infinity, duration: 1.2 }} className="inline-block">
        <Swords className="h-10 w-10 text-purple" />
      </motion.div>
      <h3 className="font-display text-2xl text-gold">Sudden Death!</h3>
      <p className="font-bold text-muted">{tied.map((p) => p.username).join(' and ')} tied at {tiedAmount.toLocaleString()} coins.</p>
      <div className="my-4 flex justify-center gap-4">
        {tied.map((p) => (
          <div key={p.id} className="flex flex-col items-center gap-1">
            <Avatar avatar={p.avatar} size="lg" glow={round.tieBreakSubmittedIds.includes(p.id) ? 'success' : 'purple'} />
            <span className="text-sm font-extrabold">{p.username}</span>
          </div>
        ))}
      </div>
      {amIn && me && !me.myTieBreakSubmitted && me.coins >= tiedAmount ? (
        <div className="text-left">
          <p className="mb-3 text-center text-sm text-muted">Secretly raise your stake (at least {tiedAmount.toLocaleString()}) or hold. Highest raise answers first; equal raises go to whoever locked in first.</p>
          <BidForm balance={me.coins} min={tiedAmount} passLabel="Hold" confirmLabel="Raise" loading={pending} onBid={(a) => bid(a)} onPass={() => bid(null)} />
        </div>
      ) : amIn ? (
        <p className="font-bold text-gold">Locked in: {me?.myTieBreakBid ? `${me.myTieBreakBid.toLocaleString()} coins` : 'holding'}. Waiting...</p>
      ) : (
        <p className="font-bold text-muted">Only the tied players bid now. Get your reactions ready!</p>
      )}
    </section>
  );
}
