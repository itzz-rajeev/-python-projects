import { motion } from 'framer-motion';
import { BookMarked, ChevronRight, Hand } from 'lucide-react';
import { signed } from '../../lib/format';
import { selectIsHost, useGameStore } from '../../store/gameStore';
import { Avatar } from '../ui/Avatar';
import { Button } from '../ui/Button';
import { useCountdown } from '../../lib/useCountdown';

export function RoundResults() {
  const game = useGameStore((s) => s.game)!;
  const isHost = useGameStore(selectIsHost);
  const nextRound = useGameStore((s) => s.nextRound);
  const pending = useGameStore((s) => s.pending.next);
  const offset = useGameStore((s) => s.clockOffset);
  const left = Math.ceil(useCountdown(game.phaseEndsAt, offset) / 1000);
  const round = game.round;
  const res = round?.resolution;
  if (!round || !res) return null; // state has already moved on to the next round
  const byId = new Map(game.players.map((p) => [p.id, p]));
  const winner = res.winnerId ? byId.get(res.winnerId) : null;
  const last = game.roundNumber >= game.settings.totalRounds;

  const rows = round.bids
    .map((b) => ({ bid: b, player: byId.get(b.playerId), delta: res.coinChanges[b.playerId] ?? 0, attempt: round.attempts.find((a) => a.playerId === b.playerId) }))
    .filter((r) => r.player)
    .sort((a, b) => b.delta - a.delta || (b.bid.amount - a.bid.amount));
  // Steal attempts by players who passed still show up via coinChanges.
  const extra = Object.keys(res.coinChanges).filter((id) => !round.bids.some((b) => b.playerId === id));

  return (
    <section className="flex flex-col gap-4" aria-label="Round results">
      <motion.h2
        initial={{ scale: 0.6, opacity: 0 }}
        animate={{ scale: 1, opacity: 1 }}
        transition={{ type: 'spring' }}
        className={`text-center font-display text-2xl leading-tight sm:text-3xl ${winner ? 'text-gold' : 'text-danger'}`}
        data-testid="round-headline"
      >
        {res.message}
      </motion.h2>

      <div className="card p-5 text-center glow-gold">
        <p className="text-xs font-extrabold uppercase tracking-widest text-muted">{round.question.text}</p>
        <p className="mt-2 text-xs font-extrabold uppercase tracking-widest text-gold">Correct answer</p>
        <p className="font-display text-4xl text-success" data-testid="correct-answer">{res.correctAnswer}</p>
        <p className="mt-3 text-muted">{res.explanation}</p>
        <p className="mt-2 inline-flex items-center gap-1.5 rounded-full bg-white/5 px-3 py-1 text-sm font-bold text-gold"><BookMarked className="h-4 w-4" /> {res.reference}</p>
      </div>

      <div className="card p-4">
        <h3 className="mb-2 font-display text-sm text-gold">Coin changes</h3>
        <ul className="flex flex-col gap-1.5">
          {[...rows, ...extra.map((id) => ({ bid: null, player: byId.get(id), delta: res.coinChanges[id], attempt: round.attempts.find((a) => a.playerId === id) }))].map(({ bid, player, delta, attempt }) => (
            <motion.li key={player!.id} initial={{ x: -20, opacity: 0 }} animate={{ x: 0, opacity: 1 }} className="flex items-center gap-3 rounded-xl bg-white/[0.03] px-3 py-2">
              <Avatar avatar={player!.avatar} size="sm" glow={player!.id === res.winnerId ? 'success' : null} />
              <span className="flex-1 truncate font-extrabold">{player!.username}</span>
              <span className="text-sm text-muted">
                {bid === null ? 'steal' : bid.amount === 0 ? <span className="inline-flex items-center gap-1"><Hand className="h-3.5 w-3.5" /> pass</span> : `bid ${bid.amount.toLocaleString()}`}
                {attempt && !attempt.correct && attempt.answer ? ` · "${attempt.answer}"` : ''}
              </span>
              <motion.span
                initial={{ scale: 0 }}
                animate={{ scale: 1 }}
                transition={{ delay: 0.3, type: 'spring' }}
                className={`w-20 text-right font-display text-lg ${delta > 0 ? 'text-success' : delta < 0 ? 'text-danger' : 'text-muted'}`}
              >
                {signed(delta)}
              </motion.span>
            </motion.li>
          ))}
        </ul>
      </div>

      <div className="flex flex-col items-center gap-2">
        {isHost ? (
          <Button size="lg" loading={pending} icon={<ChevronRight className="h-5 w-5" />} onClick={nextRound}>
            {last ? 'See Final Results' : 'Next Round'} ({left}s)
          </Button>
        ) : (
          <p className="font-bold text-muted">{last ? 'Final results' : 'Next round'} in {left}s...</p>
        )}
      </div>
    </section>
  );
}
