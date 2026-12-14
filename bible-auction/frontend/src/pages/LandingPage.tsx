import { motion } from 'framer-motion';
import { BookOpen, Gavel, LogIn, Sparkles, Users, Zap } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Button } from '../components/ui/Button';
import { CoinIcon } from '../components/ui/Coin';
import { Logo } from '../components/ui/Logo';
import { PageShell } from '../components/ui/PageShell';

const FEATURES = [
  { icon: Gavel, title: 'Secret bids', text: 'Bid coins on how sure you are. Nobody sees your bid until the hammer falls.' },
  { icon: Sparkles, title: 'Bluff and steal', text: 'Double Down, Shield, Hint and Steal powers turn every round upside down.' },
  { icon: Users, title: 'Play together', text: 'Youth groups, small groups and families: 2 to 10 players, one room code.' },
];

export function LandingPage() {
  const navigate = useNavigate();
  return (
    <PageShell wide>
      <section className="flex flex-col items-center pt-6 text-center sm:pt-12">
        <Logo size="xl" />
        <motion.p
          initial={{ opacity: 0, y: 10 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ delay: 0.2 }}
          className="mt-6 max-w-xl text-lg font-bold text-muted sm:text-xl"
        >
          The live Bible trivia game where you <span className="text-gold">bid</span>, <span className="text-purple">bluff</span> and answer your way to the richest treasury.
        </motion.p>
        <motion.div
          initial={{ opacity: 0, scale: 0.9 }}
          animate={{ opacity: 1, scale: 1 }}
          transition={{ delay: 0.35, type: 'spring' }}
          className="mt-10 flex w-full max-w-md flex-col gap-4 sm:flex-row"
        >
          <Button size="xl" className="flex-1" icon={<Zap className="h-6 w-6" />} onClick={() => navigate('/create')}>
            Create Room
          </Button>
          <Button size="xl" variant="purple" className="flex-1" icon={<LogIn className="h-6 w-6" />} onClick={() => navigate('/join')}>
            Join Room
          </Button>
        </motion.div>
        <button onClick={() => navigate('/rules')} className="mt-6 flex items-center gap-2 font-bold text-muted underline-offset-4 hover:text-gold hover:underline">
          <BookOpen className="h-4 w-4" /> How to play
        </button>
      </section>

      <section className="mt-16 grid gap-4 sm:grid-cols-3">
        {FEATURES.map(({ icon: Icon, title, text }, i) => (
          <motion.div
            key={title}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: 0.5 + i * 0.1 }}
            className="card p-6"
          >
            <Icon className="h-8 w-8 text-gold" />
            <h2 className="mt-3 font-display text-lg">{title}</h2>
            <p className="mt-1 text-muted">{text}</p>
          </motion.div>
        ))}
      </section>

      <p className="mt-12 flex items-center justify-center gap-2 text-center text-sm text-muted">
        <CoinIcon className="h-4 w-4" /> Coins are pretend game points. No real money, purchases or prizes.
      </p>
    </PageShell>
  );
}
