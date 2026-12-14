import { motion, type HTMLMotionProps } from 'framer-motion';
import { Loader2 } from 'lucide-react';
import type { ReactNode } from 'react';

type Variant = 'gold' | 'purple' | 'ghost' | 'danger' | 'success';
type Size = 'sm' | 'md' | 'lg' | 'xl';

const VARIANTS: Record<Variant, string> = {
  gold: 'bg-gradient-to-b from-[#ffe49a] via-gold to-gold-deep text-[#3b2a07] shadow-[0_6px_0_#8a6418] hover:brightness-105',
  purple: 'bg-gradient-to-b from-[#a988ff] via-purple to-purple-deep text-white shadow-[0_6px_0_#3d2391] hover:brightness-110',
  success: 'bg-gradient-to-b from-[#6ee79a] via-success to-[#15803d] text-[#05250f] shadow-[0_6px_0_#14532d] hover:brightness-105',
  danger: 'bg-gradient-to-b from-[#ff8a8a] via-danger to-[#b91c1c] text-white shadow-[0_6px_0_#7f1d1d] hover:brightness-110',
  ghost: 'bg-white/5 text-ink border border-line hover:bg-white/10',
};

const SIZES: Record<Size, string> = {
  sm: 'px-3 py-1.5 text-sm rounded-xl',
  md: 'px-5 py-2.5 text-base rounded-2xl',
  lg: 'px-7 py-3.5 text-lg rounded-2xl',
  xl: 'px-8 py-4 text-xl rounded-3xl',
};

interface ButtonProps extends Omit<HTMLMotionProps<'button'>, 'children'> {
  variant?: Variant;
  size?: Size;
  loading?: boolean;
  icon?: ReactNode;
  children?: ReactNode;
}

export function Button({ variant = 'gold', size = 'md', loading, icon, children, className = '', disabled, ...rest }: ButtonProps) {
  const isDisabled = disabled || loading;
  return (
    <motion.button
      whileHover={isDisabled ? undefined : { y: -2 }}
      whileTap={isDisabled ? undefined : { y: 3, scale: 0.98 }}
      className={`inline-flex items-center justify-center gap-2 font-extrabold tracking-wide transition-[filter,opacity] select-none
        ${VARIANTS[variant]} ${SIZES[size]} ${isDisabled ? 'opacity-50 cursor-not-allowed shadow-none' : 'cursor-pointer'} ${className}`}
      disabled={isDisabled}
      {...rest}
    >
      {loading ? <Loader2 className="h-5 w-5 animate-spin" aria-hidden /> : icon}
      {children}
    </motion.button>
  );
}
