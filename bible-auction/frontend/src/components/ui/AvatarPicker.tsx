import { motion } from 'framer-motion';
import { AVATARS, AVATAR_IDS } from '../../lib/avatars';

export function AvatarPicker({ value, onChange }: { value: string; onChange: (id: string) => void }) {
  return (
    <div role="radiogroup" aria-label="Choose an avatar" className="grid grid-cols-8 gap-2">
      {AVATAR_IDS.map((id) => {
        const info = AVATARS[id];
        const selected = id === value;
        return (
          <motion.button
            type="button"
            key={id}
            role="radio"
            aria-checked={selected}
            aria-label={info.label}
            title={info.label}
            whileHover={{ scale: 1.12 }}
            whileTap={{ scale: 0.92 }}
            onClick={() => onChange(id)}
            className={`grid aspect-square place-items-center rounded-2xl bg-gradient-to-br text-2xl ${info.gradient}
              ${selected ? 'ring-4 ring-gold shadow-[0_0_18px_rgba(244,201,93,0.7)]' : 'opacity-70 ring-1 ring-white/10 hover:opacity-100'}`}
          >
            <span aria-hidden>{info.emoji}</span>
          </motion.button>
        );
      })}
    </div>
  );
}
