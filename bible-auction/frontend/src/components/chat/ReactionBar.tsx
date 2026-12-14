import { motion } from 'framer-motion';
import { useGameStore } from '../../store/gameStore';

export const QUICK_REACTIONS = ['😂', '🔥', '😱', '👀', '🙌', '💀'];

/** One-tap reactions. Optionally aimed at a player (for example the current bidder or answerer). */
export function ReactionBar({ targetPlayerId }: { targetPlayerId?: string | null }) {
  const react = useGameStore((s) => s.react);
  return (
    <div className="flex items-center justify-center gap-1 rounded-full bg-surface/90 px-2 py-1.5 shadow-xl ring-1 ring-line backdrop-blur" role="toolbar" aria-label="Quick reactions">
      {QUICK_REACTIONS.map((emoji) => (
        <motion.button
          key={emoji}
          whileHover={{ scale: 1.25, y: -4 }}
          whileTap={{ scale: 0.85 }}
          onClick={() => react(emoji, targetPlayerId ?? undefined)}
          className="grid h-10 w-10 place-items-center rounded-full text-2xl hover:bg-white/10"
          aria-label={`React ${emoji}`}
        >
          {emoji}
        </motion.button>
      ))}
    </div>
  );
}
