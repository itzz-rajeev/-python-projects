import { Send } from 'lucide-react';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { useGameStore } from '../../store/gameStore';
import { Avatar } from '../ui/Avatar';

export function ChatPanel({ className = '' }: { className?: string }) {
  const chat = useGameStore((s) => s.chat);
  const enabled = useGameStore((s) => s.game?.settings.chatEnabled ?? false);
  const myId = useGameStore((s) => s.seat?.playerId);
  const sendChat = useGameStore((s) => s.sendChat);
  const [text, setText] = useState('');
  const listRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const list = listRef.current;
    if (!list) return;
    if (typeof list.scrollTo === 'function') list.scrollTo({ top: list.scrollHeight, behavior: 'smooth' });
    else list.scrollTop = list.scrollHeight;
  }, [chat.length]);

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const message = text.trim();
    if (!message) return;
    sendChat(message);
    setText('');
  };

  if (!enabled) {
    return <div className={`card p-4 text-center text-sm text-muted ${className}`}>The host turned chat off. Quick reactions still work!</div>;
  }

  return (
    <div className={`card flex flex-col overflow-hidden ${className}`}>
      <div className="border-b border-line px-4 py-2 font-display text-sm text-gold">Room Chat</div>
      <div ref={listRef} className="flex-1 space-y-2 overflow-y-auto p-3" style={{ minHeight: 160, maxHeight: 320 }} aria-live="polite">
        {chat.length === 0 && <p className="text-center text-sm text-muted">Say hello and talk some trash (kindly)!</p>}
        {chat.map((m) => (
          <div key={m.id} className={`flex items-start gap-2 ${m.playerId === myId ? 'flex-row-reverse text-right' : ''}`}>
            <Avatar avatar={m.avatar} size="sm" />
            <div className={`max-w-[75%] rounded-2xl px-3 py-1.5 ${m.playerId === myId ? 'bg-purple/30' : 'bg-white/5'}`}>
              <div className="text-xs font-extrabold text-gold">{m.username}</div>
              <div className="break-words text-sm">{m.message}</div>
            </div>
          </div>
        ))}
      </div>
      <form onSubmit={submit} className="flex gap-2 border-t border-line p-2">
        <input
          value={text}
          onChange={(e) => setText(e.target.value)}
          maxLength={200}
          placeholder="Type a message..."
          aria-label="Chat message"
          className="flex-1 rounded-xl border border-line bg-night/70 px-3 py-2 text-sm outline-none focus:border-gold"
        />
        <button type="submit" aria-label="Send message" className="grid h-10 w-10 place-items-center rounded-xl bg-gold text-[#3b2a07] hover:brightness-110">
          <Send className="h-4 w-4" />
        </button>
      </form>
    </div>
  );
}
