export interface AvatarInfo {
  emoji: string;
  label: string;
  gradient: string;
}

export const AVATARS: Record<string, AvatarInfo> = {
  lion: { emoji: '🦁', label: 'Lion of Judah', gradient: 'from-amber-400 to-orange-600' },
  lamb: { emoji: '🐑', label: 'Lamb', gradient: 'from-slate-100 to-slate-400' },
  dove: { emoji: '🕊️', label: 'Dove', gradient: 'from-sky-200 to-sky-500' },
  fish: { emoji: '🐟', label: 'Fish', gradient: 'from-cyan-300 to-blue-600' },
  crown: { emoji: '👑', label: 'Crown', gradient: 'from-yellow-300 to-amber-600' },
  scroll: { emoji: '📜', label: 'Scroll', gradient: 'from-orange-200 to-amber-500' },
  harp: { emoji: '🎵', label: 'Harp', gradient: 'from-fuchsia-300 to-purple-600' },
  ark: { emoji: '🚢', label: 'Ark', gradient: 'from-amber-600 to-yellow-900' },
  star: { emoji: '⭐', label: 'Star of Bethlehem', gradient: 'from-yellow-200 to-yellow-500' },
  olive: { emoji: '🫒', label: 'Olive Branch', gradient: 'from-lime-300 to-green-700' },
  shepherd: { emoji: '🧔', label: 'Shepherd', gradient: 'from-stone-300 to-stone-600' },
  flame: { emoji: '🔥', label: 'Burning Bush', gradient: 'from-orange-400 to-red-600' },
  whale: { emoji: '🐋', label: 'Great Fish', gradient: 'from-blue-300 to-indigo-700' },
  sling: { emoji: '🪨', label: "David's Stone", gradient: 'from-zinc-300 to-zinc-600' },
  bread: { emoji: '🍞', label: 'Loaves', gradient: 'from-amber-200 to-amber-600' },
  trumpet: { emoji: '🎺', label: 'Trumpet', gradient: 'from-yellow-300 to-orange-500' },
};

export const AVATAR_IDS = Object.keys(AVATARS);

export function avatarInfo(id: string): AvatarInfo {
  return AVATARS[id] ?? AVATARS.lamb;
}
