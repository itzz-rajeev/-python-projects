import confetti from 'canvas-confetti';
import { AnimatePresence, motion } from 'framer-motion';
import { CheckCircle2, XCircle } from 'lucide-react';
import { useEffect, useState } from 'react';
import { signed } from '../../lib/format';
import { useGameStore } from '../../store/gameStore';

interface Flash {
  seq: number;
  correct: boolean;
  name: string;
  delta: number;
  timedOut: boolean;
}

/** Full-screen CORRECT! / WRONG! burst after each answer, with confetti for correct answers. */
export function ResultFlash() {
  const lastEvent = useGameStore((s) => s.lastEvent);
  const players = useGameStore((s) => s.game?.players);
  const [flash, setFlash] = useState<Flash | null>(null);

  useEffect(() => {
    if (!lastEvent || lastEvent.type !== 'ANSWER_RESULT') return;
    const p = lastEvent.payload as { playerId: string; correct: boolean; coinDelta: number; timedOut: boolean };
    const name = players?.find((pl) => pl.id === p.playerId)?.username ?? 'Someone';
    setFlash({ seq: lastEvent.seq, correct: p.correct, name, delta: p.coinDelta, timedOut: p.timedOut });
    if (p.correct) {
      confetti({ particleCount: 140, spread: 90, origin: { y: 0.6 }, colors: ['#F4C95D', '#8B5CF6', '#22C55E', '#ffffff'] });
    }
    const t = setTimeout(() => setFlash(null), 1800);
    return () => clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [lastEvent?.seq]);

  return (
    <AnimatePresence>
      {flash && (
        <motion.div
          key={flash.seq}
          className="pointer-events-none fixed inset-0 z-40 grid place-items-center bg-black/30"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          role="status"
        >
          <motion.div
            initial={{ scale: 0.3, rotate: flash.correct ? -10 : 0 }}
            animate={flash.correct ? { scale: 1, rotate: 0 } : { scale: 1, x: [0, -18, 18, -12, 12, 0] }}
            transition={{ type: 'spring', stiffness: 260, damping: 14 }}
            className="flex flex-col items-center text-center"
          >
            {flash.correct ? <CheckCircle2 className="h-24 w-24 text-success drop-shadow-[0_0_30px_rgba(34,197,94,0.8)]" /> : <XCircle className="h-24 w-24 text-danger drop-shadow-[0_0_30px_rgba(239,68,68,0.8)]" />}
            <div className={`font-display text-6xl ${flash.correct ? 'text-success' : 'text-danger'}`}>
              {flash.correct ? 'CORRECT!' : flash.timedOut ? "TIME'S UP!" : 'WRONG!'}
            </div>
            <div className="mt-2 rounded-full bg-night/80 px-5 py-2 text-xl font-black">
              {flash.name} <span className={flash.delta >= 0 ? 'text-success' : 'text-danger'}>{signed(flash.delta)}</span>
            </div>
          </motion.div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}
