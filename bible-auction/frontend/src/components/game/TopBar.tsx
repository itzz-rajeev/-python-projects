import { Wifi } from 'lucide-react';
import { selectMyPlayer, useGameStore } from '../../store/gameStore';
import { CoinAmount } from '../ui/Coin';
import { Countdown } from '../ui/Countdown';
import { LeaveButton } from '../ui/LeaveButton';
import { Logo } from '../ui/Logo';

const PHASE_LABEL: Record<string, string> = {
  QUESTION_REVEAL: 'Question',
  BIDDING: 'Secret bidding',
  TIE_BREAK: 'Sudden death',
  AUCTION_REVEAL: 'The reveal',
  ANSWERING: 'Answering',
  ROUND_RESULT: 'Round results',
};

export function TopBar() {
  const game = useGameStore((s) => s.game)!;
  const offset = useGameStore((s) => s.clockOffset);
  const me = useGameStore(selectMyPlayer);
  const total = phaseSeconds(game.phase, game.settings.bidSeconds, game.settings.answerSeconds, game.phaseEndsAt, game.serverTime);
  return (
    <header className="flex items-center justify-between gap-3 py-3">
      <div className="hidden sm:block"><Logo /></div>
      <div className="flex items-center gap-3">
        <div className="text-center">
          <div className="font-display text-xl text-gold sm:text-2xl" data-testid="round-label">Round {game.roundNumber}/{game.settings.totalRounds}</div>
          <div className="text-xs font-extrabold uppercase tracking-widest text-muted">{PHASE_LABEL[game.phase] ?? ''}</div>
        </div>
        {game.phaseEndsAt && <Countdown endsAt={game.phaseEndsAt} totalSeconds={total} clockOffset={offset} size={58} />}
      </div>
      <div className="flex items-center gap-2">
        {me && (
          <div className="rounded-2xl bg-surface/80 px-3 py-2 ring-1 ring-line" data-testid="my-balance">
            <CoinAmount value={me.coins} className="text-lg" iconClassName="h-5 w-5 text-sm" />
          </div>
        )}
        <span className="hidden sm:block" title="Connected"><Wifi className="h-4 w-4 text-success" /></span>
        <LeaveButton inGame />
      </div>
    </header>
  );
}

/** Length of the current phase, so the countdown ring starts full. */
function phaseSeconds(phase: string, bid: number, answer: number, endsAt: number | null, serverTime: number) {
  if (phase === 'BIDDING') return bid;
  if (phase === 'ANSWERING') return answer;
  if (!endsAt) return 1;
  return Math.max(1, Math.round((endsAt - serverTime) / 1000));
}
