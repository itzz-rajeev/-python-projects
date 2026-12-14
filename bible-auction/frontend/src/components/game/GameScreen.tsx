import { MessageCircle, X } from 'lucide-react';
import { AnimatePresence, motion } from 'framer-motion';
import { useState } from 'react';
import { useGameStore } from '../../store/gameStore';
import { ChatPanel } from '../chat/ChatPanel';
import { ReactionBar } from '../chat/ReactionBar';
import { StageErrorBoundary } from '../ui/ErrorBoundary';
import { Toasts } from '../ui/Toasts';
import { AnsweringPanel } from './AnsweringPanel';
import { AuctionReveal } from './AuctionReveal';
import { BiddingPanel } from './BiddingPanel';
import { PowerBar } from './PowerBar';
import { QuestionCard } from './QuestionCard';
import { ResultFlash } from './ResultFlash';
import { RoundResults } from './RoundResults';
import { Scoreboard } from './Scoreboard';
import { TieBreakPanel } from './TieBreakPanel';
import { TopBar } from './TopBar';

export function GameScreen() {
  const game = useGameStore((s) => s.game)!;
  const [chatOpen, setChatOpen] = useState(false);
  const phase = game.phase;
  const round = game.round;
  const reactionTarget = round?.currentAnswererId ?? null;
  const stageKey = `${round?.number ?? 0}:${phase}:${round?.currentAnswererId ?? ''}`;

  return (
    <div className="mx-auto max-w-6xl px-3 pb-28 sm:px-4">
      <Toasts />
      <ResultFlash />
      <TopBar />
      <div className="grid gap-4 lg:grid-cols-[1fr_300px]">
        <main className="flex flex-col gap-4">
          {round && phase !== 'ROUND_RESULT' && <QuestionCard question={round.question} roundNumber={round.number} totalRounds={game.settings.totalRounds} />}
          {/*
            No exit animation here on purpose: an exiting panel stays mounted and keeps reading live state
            that already belongs to the next phase (e.g. results with no resolution yet), which crashed the page.
            Each phase panel simply animates in; the error boundary resets on every phase change.
          */}
          <StageErrorBoundary resetKey={stageKey}>
            <motion.div key={stageKey} initial={{ opacity: 0, y: 16 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.25 }}>
              {phase === 'QUESTION_REVEAL' && <RevealCountdown />}
              {phase === 'BIDDING' && <BiddingPanel />}
              {phase === 'TIE_BREAK' && <TieBreakPanel />}
              {phase === 'AUCTION_REVEAL' && <AuctionReveal />}
              {phase === 'ANSWERING' && <AnsweringPanel />}
              {phase === 'ROUND_RESULT' && <RoundResults />}
            </motion.div>
          </StageErrorBoundary>
          {phase !== 'ROUND_RESULT' && <PowerBar />}
        </main>
        <aside className="flex flex-col gap-4">
          <Scoreboard />
          <div className="hidden lg:block"><ChatPanel /></div>
        </aside>
      </div>

      <div className="fixed inset-x-0 bottom-3 z-20 flex items-center justify-center gap-2 px-3">
        <ReactionBar targetPlayerId={reactionTarget} />
        {game.settings.chatEnabled && (
          <button onClick={() => setChatOpen(true)} className="grid h-12 w-12 place-items-center rounded-full bg-purple shadow-xl lg:hidden" aria-label="Open chat">
            <MessageCircle className="h-6 w-6" />
          </button>
        )}
      </div>

      <AnimatePresence>
        {chatOpen && (
          <motion.div className="fixed inset-0 z-40 flex items-end bg-black/50 lg:hidden" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onClick={() => setChatOpen(false)}>
            <motion.div className="w-full p-2" initial={{ y: 300 }} animate={{ y: 0 }} exit={{ y: 300 }} onClick={(e) => e.stopPropagation()}>
              <div className="mb-2 flex justify-end">
                <button onClick={() => setChatOpen(false)} className="rounded-full bg-surface p-2" aria-label="Close chat"><X className="h-5 w-5" /></button>
              </div>
              <ChatPanel />
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}

function RevealCountdown() {
  return (
    <div className="card flex items-center justify-center gap-3 p-6 text-center">
      <motion.span animate={{ scale: [1, 1.15, 1] }} transition={{ repeat: Infinity, duration: 1 }} className="font-display text-2xl text-gold">
        Get ready to bid...
      </motion.span>
    </div>
  );
}
