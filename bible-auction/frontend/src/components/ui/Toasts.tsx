import { AnimatePresence, motion } from 'framer-motion';
import { AlertTriangle, CheckCircle2, Info, X } from 'lucide-react';
import { useGameStore } from '../../store/gameStore';

export function Toasts() {
  const toasts = useGameStore((s) => s.toasts);
  const dismiss = useGameStore((s) => s.dismissToast);
  return (
    <div className="pointer-events-none fixed inset-x-0 top-3 z-[60] flex flex-col items-center gap-2 px-3" aria-live="polite">
      <AnimatePresence>
        {toasts.map((t) => (
          <motion.div
            key={t.id}
            initial={{ opacity: 0, y: -20, scale: 0.9 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: -10 }}
            className={`pointer-events-auto flex max-w-md items-center gap-3 rounded-2xl px-4 py-3 font-bold shadow-xl backdrop-blur
              ${t.kind === 'error' ? 'bg-danger/90 text-white' : t.kind === 'success' ? 'bg-success/90 text-[#05250f]' : 'bg-surface-2/95 text-ink border border-line'}`}
            role={t.kind === 'error' ? 'alert' : 'status'}
          >
            {t.kind === 'error' ? <AlertTriangle className="h-5 w-5 shrink-0" /> : t.kind === 'success' ? <CheckCircle2 className="h-5 w-5 shrink-0" /> : <Info className="h-5 w-5 shrink-0" />}
            <span className="text-sm">{t.message}</span>
            <button onClick={() => dismiss(t.id)} aria-label="Dismiss" className="ml-1 opacity-70 hover:opacity-100">
              <X className="h-4 w-4" />
            </button>
          </motion.div>
        ))}
      </AnimatePresence>
    </div>
  );
}
