import { Eye, Lightbulb, Shield, Swords, Zap } from 'lucide-react';
import { useState } from 'react';
import type { PowerType } from '../../api/types';
import { POWER_INFO } from '../../lib/format';
import { useGameStore } from '../../store/gameStore';
import { ConfirmDialog } from '../ui/ConfirmDialog';

const ICONS: Record<PowerType, typeof Zap> = { DOUBLE_DOWN: Zap, SHIELD: Shield, HINT: Eye, STEAL: Swords };
const ORDER: PowerType[] = ['DOUBLE_DOWN', 'SHIELD', 'HINT', 'STEAL'];

/**
 * Power buttons. Availability shown here is a convenience; the server enforces every rule
 * and replies with an error toast if a power is not allowed.
 */
export function PowerBar() {
  const game = useGameStore((s) => s.game)!;
  const me = useGameStore((s) => s.me);
  const myId = useGameStore((s) => s.seat?.playerId);
  const usePower = useGameStore((s) => s.usePower);
  const [confirm, setConfirm] = useState<PowerType | null>(null);
  if (!me || !game.round) return null;
  const round = game.round;
  const active = new Set(me.activePowers);
  const placedBid = me.myBidSubmitted && (me.myBid ?? 0) > 0;
  const biddingPhase = game.phase === 'BIDDING' || game.phase === 'TIE_BREAK';

  const available = (type: PowerType): boolean => {
    if ((me.powers[type] ?? 0) <= 0 || active.has(type)) return false;
    switch (type) {
      case 'DOUBLE_DOWN':
        return biddingPhase && placedBid && !active.has('SHIELD');
      case 'SHIELD':
        return biddingPhase && placedBid && !active.has('DOUBLE_DOWN');
      case 'HINT':
        return round.question.hasHint && ['BIDDING', 'TIE_BREAK', 'AUCTION_REVEAL', 'ANSWERING'].includes(game.phase);
      case 'STEAL':
        return game.phase === 'ANSWERING' && !round.stealUsed && !round.currentIsSteal && round.currentAnswererId !== myId
          && !round.attempts.some((a) => a.playerId === myId) && me.coins >= game.settings.stealFee;
    }
  };

  return (
    <section className="card p-3" aria-label="Special powers">
      {me.hint && game.phase !== 'ANSWERING' && (
        <p className="mb-2 flex items-center gap-2 rounded-xl bg-purple/20 px-3 py-2 text-sm font-bold"><Lightbulb className="h-4 w-4 text-gold" /> Hint: {me.hint}</p>
      )}
      <div className="grid grid-cols-4 gap-2">
        {ORDER.map((type) => {
          const Icon = ICONS[type];
          const info = POWER_INFO[type];
          const left = me.powers[type] ?? 0;
          const isActive = active.has(type);
          const can = available(type);
          return (
            <button
              key={type}
              onClick={() => setConfirm(type)}
              disabled={!can}
              title={`${info.name}: ${info.description}`}
              aria-label={`${info.name} (${left} left)`}
              className={`relative flex flex-col items-center gap-0.5 rounded-2xl px-1 py-2 text-center transition
                ${isActive ? 'bg-gold/25 ring-2 ring-gold' : can ? 'bg-purple/20 ring-1 ring-purple hover:bg-purple/35' : 'bg-white/[0.03] opacity-45'}
                disabled:cursor-not-allowed`}
            >
              <Icon className={`h-6 w-6 ${isActive ? 'text-gold' : 'text-purple-200'}`} />
              <span className="text-[11px] font-extrabold leading-tight">{info.name}</span>
              <span className="text-[10px] text-muted">{isActive ? 'ACTIVE' : `${left} left`}</span>
            </button>
          );
        })}
      </div>
      <ConfirmDialog
        open={confirm !== null}
        title={confirm ? POWER_INFO[confirm].name : ''}
        confirmLabel="Use it!"
        variant="purple"
        onCancel={() => setConfirm(null)}
        onConfirm={() => {
          if (confirm) usePower(confirm);
          setConfirm(null);
        }}
      >
        {confirm && (
          <>
            <p>{POWER_INFO[confirm].description}</p>
            <p className="mt-2 text-xs">You have {me.powers[confirm]} left this game.</p>
          </>
        )}
      </ConfirmDialog>
    </section>
  );
}
