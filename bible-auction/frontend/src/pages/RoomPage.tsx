import { Home, WifiOff } from 'lucide-react';
import { useEffect } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { FinalResults } from '../components/game/FinalResults';
import { GameScreen } from '../components/game/GameScreen';
import { Lobby } from '../components/lobby/Lobby';
import { ReactionOverlay } from '../components/chat/ReactionOverlay';
import { Button } from '../components/ui/Button';
import { seatStore } from '../lib/session';
import { useGameStore } from '../store/gameStore';

export function RoomPage() {
  const { code = '' } = useParams();
  const navigate = useNavigate();
  const seat = seatStore.get();
  const connect = useGameStore((s) => s.connect);
  const game = useGameStore((s) => s.game);
  const status = useGameStore((s) => s.status);
  const fatal = useGameStore((s) => s.fatal);
  const storeSeat = useGameStore((s) => s.seat);
  const seatValid = !!seat && seat.roomCode === code.toUpperCase();

  useEffect(() => {
    if (seatValid && seat) connect(seat);
  }, [seatValid, seat?.playerId]); // eslint-disable-line react-hooks/exhaustive-deps

  // Left the room (seat cleared by leave()).
  useEffect(() => {
    if (!storeSeat && !seatStore.get() && !fatal) navigate('/');
  }, [storeSeat, fatal, navigate]);

  if (!seatValid) return <Navigate to={`/join?code=${code.toUpperCase()}`} replace />;

  if (fatal) {
    return (
      <div className="bg-stage grid min-h-screen place-items-center p-6 text-center">
        <div className="card max-w-sm p-8">
          <WifiOff className="mx-auto h-12 w-12 text-danger" />
          <h1 className="mt-4 font-display text-2xl">Room unavailable</h1>
          <p className="mt-2 text-muted">{fatal}</p>
          <Button className="mt-6" icon={<Home className="h-5 w-5" />} onClick={() => { useGameStore.getState().disconnect(); navigate('/'); }}>
            Back home
          </Button>
        </div>
      </div>
    );
  }

  if (!game) {
    return (
      <div className="bg-stage grid min-h-screen place-items-center">
        <div className="flex flex-col items-center gap-4">
          <div className="h-14 w-14 animate-spin rounded-full border-4 border-gold border-t-transparent" />
          <p className="font-bold text-muted">{status === 'reconnecting' ? 'Reconnecting...' : 'Entering the auction house...'}</p>
        </div>
      </div>
    );
  }

  return (
    <div className="bg-stage min-h-screen">
      {status !== 'connected' && (
        <div className="fixed inset-x-0 top-0 z-40 bg-danger/90 py-1.5 text-center text-sm font-bold">
          Connection lost. Reconnecting...
        </div>
      )}
      {game.phase === 'WAITING' ? <Lobby /> : game.phase === 'GAME_FINISHED' ? <FinalResults /> : <GameScreen />}
      <ReactionOverlay />
    </div>
  );
}
