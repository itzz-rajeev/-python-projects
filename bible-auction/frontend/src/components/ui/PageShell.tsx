import { BookOpen, UserRound } from 'lucide-react';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { Logo } from './Logo';

export function PageShell({ children, wide = false }: { children: ReactNode; wide?: boolean }) {
  return (
    <div className="bg-stage min-h-screen">
      <header className="mx-auto flex max-w-6xl items-center justify-between px-4 py-4">
        <Logo />
        <nav className="flex items-center gap-1 text-sm font-bold text-muted">
          <Link to="/rules" className="flex items-center gap-1 rounded-xl px-3 py-2 hover:bg-white/5 hover:text-ink">
            <BookOpen className="h-4 w-4" /> How to play
          </Link>
          <Link to="/account" className="flex items-center gap-1 rounded-xl px-3 py-2 hover:bg-white/5 hover:text-ink">
            <UserRound className="h-4 w-4" /> Account
          </Link>
        </nav>
      </header>
      <main className={`mx-auto px-4 pb-16 ${wide ? 'max-w-6xl' : 'max-w-xl'}`}>{children}</main>
    </div>
  );
}
