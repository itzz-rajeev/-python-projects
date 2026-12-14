import { motion } from 'framer-motion';
import { BookOpen } from 'lucide-react';
import type { PublicQuestion } from '../../api/types';

const DIFFICULTY_STYLE: Record<string, string> = {
  EASY: 'bg-success/20 text-success',
  MEDIUM: 'bg-sky-400/20 text-sky-300',
  HARD: 'bg-orange-400/20 text-orange-300',
  EXPERT: 'bg-danger/20 text-danger',
};

export function QuestionCard({ question, roundNumber, totalRounds }: { question: PublicQuestion; roundNumber: number; totalRounds: number }) {
  return (
    <motion.section
      key={question.id}
      initial={{ rotateX: -90, opacity: 0 }}
      animate={{ rotateX: 0, opacity: 1 }}
      transition={{ type: 'spring', stiffness: 120, damping: 14 }}
      className="card relative overflow-hidden p-6 sm:p-8 glow-gold"
      style={{ transformPerspective: 900 }}
      aria-label="Question"
    >
      <div className="pointer-events-none absolute -right-10 -top-10 h-40 w-40 rounded-full bg-gold/10 blur-2xl" />
      <div className="flex flex-wrap items-center gap-2 text-xs font-extrabold uppercase tracking-widest">
        <span className="flex items-center gap-1 rounded-full bg-purple/25 px-3 py-1 text-purple-200">
          <BookOpen className="h-3.5 w-3.5" /> {question.category}
        </span>
        <span className={`rounded-full px-3 py-1 ${DIFFICULTY_STYLE[question.difficulty] ?? ''}`}>{question.difficulty}</span>
        <span className="ml-auto text-muted">Q{roundNumber} of {totalRounds}</span>
      </div>
      <h2 className="mt-4 text-2xl font-black leading-snug sm:text-3xl" data-testid="question-text">{question.text}</h2>
    </motion.section>
  );
}
