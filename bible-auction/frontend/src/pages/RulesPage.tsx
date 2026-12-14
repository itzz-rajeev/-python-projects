import { motion } from 'framer-motion';
import { Coins, Eye, Gavel, HelpCircle, Shield, Swords, Trophy, Zap } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Button } from '../components/ui/Button';
import { PageShell } from '../components/ui/PageShell';

const STEPS = [
  { icon: Coins, title: 'Start rich', text: 'Everyone starts with the same pile of coins (1,000 by default). Richest player at the end wins.' },
  { icon: HelpCircle, title: 'A question appears', text: 'Each round reveals a Bible question, its category and difficulty. Questions get harder as the game goes on.' },
  { icon: Gavel, title: 'Bid in secret', text: 'Bid at least 10 coins (up to everything you have) or PASS. Bids are sealed: nobody sees amounts until bidding closes.' },
  { icon: Eye, title: 'The reveal', text: 'All bids are revealed at once. The highest bidder answers first. A tie at the top triggers a 10-second sudden-death raise between the tied players.' },
  { icon: Trophy, title: 'Answer', text: 'Correct: keep your bid and win a 50% bonus. Wrong or out of time: lose your bid, and the next-highest bidder gets a turn. Nobody answers twice.' },
];

const POWERS = [
  { icon: Zap, name: 'Double Down', text: 'After bidding, double your bonus (100% of your bid) if you get it right.' },
  { icon: Shield, name: 'Shield', text: 'After bidding, lose only half your bid if you get it wrong. Cannot combine with Double Down.' },
  { icon: Eye, name: 'Hint', text: 'Privately see a clue for the question.' },
  { icon: Swords, name: 'Steal', text: "While someone is answering, pay 100 coins to answer first. Correct: fee back plus half their bid (at least 50). Wrong: fee lost and they carry on. One steal per round." },
];

export function RulesPage() {
  const navigate = useNavigate();
  return (
    <PageShell wide>
      <h1 className="text-center font-display text-4xl text-gold">How to Play</h1>
      <div className="mx-auto mt-8 grid max-w-3xl gap-3">
        {STEPS.map(({ icon: Icon, title, text }, i) => (
          <motion.div key={title} initial={{ opacity: 0, x: -20 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: i * 0.08 }} className="card flex gap-4 p-5">
            <div className="grid h-12 w-12 shrink-0 place-items-center rounded-2xl bg-gold/15 text-gold"><Icon /></div>
            <div>
              <h2 className="font-display text-lg">{i + 1}. {title}</h2>
              <p className="text-muted">{text}</p>
            </div>
          </motion.div>
        ))}
      </div>
      <h2 className="mt-12 text-center font-display text-3xl text-purple">Special Powers</h2>
      <p className="text-center text-muted">You get one of each per game. Use them wisely.</p>
      <div className="mx-auto mt-6 grid max-w-3xl gap-3 sm:grid-cols-2">
        {POWERS.map(({ icon: Icon, name, text }) => (
          <div key={name} className="card p-5">
            <Icon className="h-7 w-7 text-purple" />
            <h3 className="mt-2 font-display">{name}</h3>
            <p className="text-sm text-muted">{text}</p>
          </div>
        ))}
      </div>
      <div className="mx-auto mt-10 max-w-3xl card p-5 text-sm text-muted">
        <p><strong className="text-ink">Worked example:</strong> you bid 200. Correct answer: +100 (you keep the 200 and earn half of it). With Double Down: +200. Wrong answer: -200. With Shield: -100.</p>
        <p className="mt-2">Typos are forgiven on longer answers, and capitals, punctuation and words like "the" or "King" do not matter.</p>
        <p className="mt-2">Coins are pretend game points. There is no real money, purchase or prize.</p>
      </div>
      <div className="mt-10 flex justify-center gap-3">
        <Button onClick={() => navigate('/create')}>Create Room</Button>
        <Button variant="purple" onClick={() => navigate('/join')}>Join Room</Button>
      </div>
    </PageShell>
  );
}
