import { AnimatePresence, motion } from 'framer-motion';
import { useGameStore } from '../../store/gameStore';

/** Emoji reactions float up the side of the screen without blocking gameplay. */
export function ReactionOverlay() {
  const reactions = useGameStore((s) => s.reactions);
  return (
    <div className="pointer-events-none fixed bottom-24 right-3 z-30 flex w-44 flex-col items-end gap-1 sm:right-6" aria-live="polite">
      <AnimatePresence>
        {reactions.map((r, i) => (
          <motion.div
            key={r.id}
            initial={{ opacity: 0, y: 40, scale: 0.5, x: (i % 3) * -12 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -60, scale: 0.8 }}
            transition={{ type: 'spring', stiffness: 300, damping: 18 }}
            className="flex items-center gap-1.5 rounded-full bg-surface-2/90 px-3 py-1 shadow-lg backdrop-blur"
          >
            <span className="text-2xl">{r.emoji}</span>
            <span className="max-w-[7rem] truncate text-xs font-bold text-muted">
              {r.username}{r.targetName ? ` → ${r.targetName}` : ''}
            </span>
          </motion.div>
        ))}
      </AnimatePresence>
    </div>
  );
}
