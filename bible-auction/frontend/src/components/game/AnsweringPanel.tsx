import { motion } from 'framer-motion';
import { Lightbulb, Send, Swords, XCircle } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { useGameStore } from '../../store/gameStore';
import { Avatar } from '../ui/Avatar';
import { Button } from '../ui/Button';
import { CoinIcon } from '../ui/Coin';

export function AnsweringPanel() {
  const game = useGameStore((s) => s.game)!;
  const me = useGameStore((s) => s.me);
  const myId = useGameStore((s) => s.seat?.playerId);
  const answer = useGameStore((s) => s.answer);
  const pending = useGameStore((s) => s.pending.answer);
  const [text, setText] = useState('');
  const round = game.round!;
  const answerer = game.players.find((p) => p.id === round.currentAnswererId);
  const isMe = round.currentAnswererId === myId;
  const byId = new Map(game.players.map((p) => [p.id, p]));

  const submit = (e: FormEvent) => {
    e.preventDefault();
    if (text.trim()) answer(text.trim());
  };

  return (
    <section className="card p-5 sm:p-6" aria-label="Answering">
      {round.attempts.length > 0 && (
        <ul className="mb-4 flex flex-col gap-1.5">
          {round.attempts.map((a) => (
            <li key={a.playerId} className="flex items-center gap-2 rounded-xl bg-danger/10 px-3 py-1.5 text-sm">
              <XCircle className="h-4 w-4 text-danger" />
              <span className="font-extrabold">{byId.get(a.playerId)?.username}</span>
              <span className="flex-1 truncate text-muted line-through">{a.timedOut ? "time's up" : `"${a.answer}"`}</span>
              <span className="font-black text-danger">{a.coinDelta}</span>
            </li>
          ))}
        </ul>
      )}

      {answerer && (
        <div className="flex items-center justify-center gap-3">
          <Avatar avatar={answerer.avatar} size="lg" glow="gold" bounce />
          <div>
            <p className="font-display text-xl">
              {isMe ? 'Your turn!' : <><span className="text-gold">{answerer.username}</span> is answering</>}
            </p>
            <p className="flex items-center gap-1 font-bold text-muted">
              {round.currentIsSteal && <Swords className="h-4 w-4 text-purple" />}
              {round.currentIsSteal ? 'Steal attempt · ' : ''}
              <CoinIcon className="h-4 w-4 text-[10px]" /> {round.currentStake?.toLocaleString()} at risk
            </p>
          </div>
        </div>
      )}

      {isMe ? (
        <form onSubmit={submit} className="mt-5 flex flex-col gap-3">
          {me?.hint && (
            <p className="flex items-center gap-2 rounded-xl bg-purple/20 px-3 py-2 text-sm font-bold"><Lightbulb className="h-4 w-4 text-gold" /> {me.hint}</p>
          )}
          <motion.input
            initial={{ scale: 0.95 }}
            animate={{ scale: 1 }}
            autoFocus
            value={text}
            onChange={(e) => setText(e.target.value)}
            maxLength={100}
            placeholder="Type your answer..."
            aria-label="Your answer"
            className="w-full rounded-2xl border-2 border-gold bg-night/80 px-5 py-4 text-2xl font-black outline-none focus:shadow-[0_0_24px_rgba(244,201,93,0.5)]"
          />
          <Button type="submit" size="xl" disabled={!text.trim()} loading={pending} icon={<Send className="h-6 w-6" />}>
            Submit Answer
          </Button>
        </form>
      ) : (
        <p className="mt-4 text-center text-sm font-bold text-muted">
          {round.stealUsed || round.currentIsSteal ? 'No more steals this round.' : 'Think you know it? A Steal lets you jump in first.'}
        </p>
      )}
    </section>
  );
}
