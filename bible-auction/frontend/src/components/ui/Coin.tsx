import { animate, motion, useMotionValue, useTransform } from 'framer-motion';
import { useEffect, useRef, useState } from 'react';

export function CoinIcon({ className = 'h-5 w-5' }: { className?: string }) {
  return (
    <span
      aria-hidden
      className={`inline-grid place-items-center rounded-full bg-[radial-gradient(circle_at_35%_30%,#fff4c8,#f4c95d_55%,#c9962c)]
        border-2 border-[#8a6418] font-black text-[#6b4a10] shadow-[0_0_10px_rgba(244,201,93,0.55)] ${className}`}
    >
      <span className="text-[0.55em] leading-none">✝</span>
    </span>
  );
}

/** A coin balance that counts up or down and flashes green or red when it changes. */
export function CoinAmount({ value, className = '', iconClassName }: { value: number; className?: string; iconClassName?: string }) {
  const mv = useMotionValue(value);
  const rounded = useTransform(mv, (v) => Math.round(v).toLocaleString('en-US'));
  const previous = useRef(value);
  const [flash, setFlash] = useState<'up' | 'down' | null>(null);

  useEffect(() => {
    if (previous.current === value) return;
    setFlash(value > previous.current ? 'up' : 'down');
    previous.current = value;
    const controls = animate(mv, value, { duration: 0.9, ease: 'easeOut' });
    const timer = setTimeout(() => setFlash(null), 1100);
    return () => {
      controls.stop();
      clearTimeout(timer);
    };
  }, [value, mv]);

  return (
    <span
      className={`inline-flex items-center gap-1.5 font-black tabular-nums transition-colors duration-300
        ${flash === 'up' ? 'text-success' : flash === 'down' ? 'text-danger' : ''} ${className}`}
    >
      <CoinIcon className={iconClassName} />
      <motion.span>{rounded}</motion.span>
    </span>
  );
}
