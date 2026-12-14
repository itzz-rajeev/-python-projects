import { motion } from 'framer-motion';
import { useCountdown } from '../../lib/useCountdown';

interface CountdownProps {
  endsAt: number | null;
  totalSeconds: number;
  clockOffset: number;
  size?: number;
  label?: string;
}

/** Circular server-synchronised countdown. Turns red and pulses in the last five seconds. */
export function Countdown({ endsAt, totalSeconds, clockOffset, size = 76, label }: CountdownProps) {
  const left = useCountdown(endsAt, clockOffset);
  const seconds = Math.ceil(left / 1000);
  const fraction = totalSeconds > 0 ? Math.min(1, left / (totalSeconds * 1000)) : 0;
  const urgent = seconds <= 5;
  const radius = size / 2 - 6;
  const circumference = 2 * Math.PI * radius;
  return (
    <div className="flex flex-col items-center gap-1" role="timer" aria-label={`${seconds} seconds left`}>
      <motion.div
        className="relative"
        style={{ width: size, height: size }}
        animate={urgent && seconds > 0 ? { scale: [1, 1.08, 1] } : { scale: 1 }}
        transition={{ repeat: urgent ? Infinity : 0, duration: 1 }}
      >
        <svg width={size} height={size} className="-rotate-90">
          <circle cx={size / 2} cy={size / 2} r={radius} stroke="#3a3358" strokeWidth="8" fill="rgba(17,16,28,0.6)" />
          <circle
            cx={size / 2}
            cy={size / 2}
            r={radius}
            stroke={urgent ? '#ef4444' : '#f4c95d'}
            strokeWidth="8"
            strokeLinecap="round"
            fill="none"
            strokeDasharray={circumference}
            strokeDashoffset={circumference * (1 - fraction)}
            style={{ transition: 'stroke-dashoffset 0.1s linear, stroke 0.3s' }}
          />
        </svg>
        <span className={`absolute inset-0 grid place-items-center font-display text-2xl ${urgent ? 'text-danger' : 'text-gold'}`}>
          {seconds}
        </span>
      </motion.div>
      {label && <span className="text-xs font-bold uppercase tracking-widest text-muted">{label}</span>}
    </div>
  );
}
