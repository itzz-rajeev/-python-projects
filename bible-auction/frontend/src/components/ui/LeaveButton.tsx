import { DoorOpen } from 'lucide-react';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useGameStore } from '../../store/gameStore';
import { Button } from './Button';
import { ConfirmDialog } from './ConfirmDialog';

export function LeaveButton({ inGame = false, size = 'sm' as 'sm' | 'md' }) {
  const [open, setOpen] = useState(false);
  const leave = useGameStore((s) => s.leave);
  const navigate = useNavigate();
  return (
    <>
      <Button variant="ghost" size={size} icon={<DoorOpen className="h-4 w-4" />} onClick={() => setOpen(true)}>
        Leave
      </Button>
      <ConfirmDialog
        open={open}
        title="Leave room?"
        confirmLabel="Leave"
        variant="danger"
        onCancel={() => setOpen(false)}
        onConfirm={() => {
          setOpen(false);
          leave();
          navigate('/');
        }}
      >
        {inGame ? 'The game is in progress. If you leave you cannot rejoin this game.' : 'You can rejoin with the room code while the lobby is open.'}
      </ConfirmDialog>
    </>
  );
}
