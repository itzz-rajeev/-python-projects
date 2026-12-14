import { motion } from 'framer-motion';
import { Crown } from 'lucide-react';
import { avatarInfo } from '../../lib/avatars';

interface AvatarProps {
  avatar: string;
  size?: 'sm' | 'md' | 'lg' | 'xl';
  host?: boolean;
  dimmed?: boolean;
  glow?: 'gold' | 'purple' | 'success' | 'danger' | null;
  bounce?: boolean;
}

const SIZE = {
  sm: 'h-9 w-9 text-lg',
  md: 'h-12 w-12 text-2xl',
  lg: 'h-16 w-16 text-3xl',
  xl: 'h-24 w-24 text-5xl',
};

const GLOW = {
  gold: 'ring-4 ring-gold shadow-[0_0_24px_rgba(244,201,93,0.7)]',
  purple: 'ring-4 ring-purple shadow-[0_0_24px_rgba(139,92,246,0.7)]',
  success: 'ring-4 ring-success shadow-[0_0_24px_rgba(34,197,94,0.7)]',
  danger: 'ring-4 ring-danger shadow-[0_0_24px_rgba(239,68,68,0.7)]',
};

export function Avatar({ avatar, size = 'md', host, dimmed, glow, bounce }: AvatarProps) {
  const info = avatarInfo(avatar);
  return (
    <div className="relative inline-block shrink-0">
      <motion.div
        animate={bounce ? { y: [0, -6, 0] } : undefined}
        transition={bounce ? { repeat: Infinity, duration: 1.6, ease: 'easeInOut' } : undefined}
        className={`grid place-items-center rounded-full bg-gradient-to-br ${info.gradient} ${SIZE[size]}
          ${glow ? GLOW[glow] : 'ring-2 ring-white/20'} ${dimmed ? 'opacity-40 grayscale' : ''}`}
        title={info.label}
      >
        <span aria-hidden className="drop-shadow">{info.emoji}</span>
      </motion.div>
      {host && (
        <span className="absolute -top-2 -right-1 rounded-full bg-gold p-1 text-[#3b2a07] shadow" title="Host">
          <Crown className="h-3.5 w-3.5" aria-label="Host" />
        </span>
      )}
    </div>
  );
}
