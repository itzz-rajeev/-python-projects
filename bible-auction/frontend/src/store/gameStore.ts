import { create } from 'zustand';
import { GameSocket } from '../api/socket';
import type {
  ChatEvent,
  GameEvent,
  PowerType,
  PrivatePlayerState,
  PublicGameState,
} from '../api/types';
import { seatStore, type Seat } from '../lib/session';

export type ConnectionStatus = 'idle' | 'connecting' | 'connected' | 'reconnecting';

export interface Toast {
  id: number;
  kind: 'error' | 'info' | 'success';
  message: string;
}

export interface FloatingReaction {
  id: string;
  emoji: string;
  username: string;
  targetName: string | null;
}

interface GameStore {
  seat: Seat | null;
  status: ConnectionStatus;
  fatal: string | null;
  game: PublicGameState | null;
  me: PrivatePlayerState | null;
  /** The most recent event, for one-shot animations and sounds. */
  lastEvent: { type: string; payload: Record<string, unknown>; seq: number } | null;
  /** serverTime - Date.now(), so countdowns use the server clock. */
  clockOffset: number;
  chat: ChatEvent[];
  reactions: FloatingReaction[];
  toasts: Toast[];
  pending: Record<string, boolean>;

  connect: (seat: Seat) => void;
  disconnect: () => void;
  leave: () => void;
  setReady: (ready: boolean) => void;
  startGame: () => void;
  bid: (amount: number | null) => void;
  answer: (text: string) => void;
  usePower: (power: PowerType) => void;
  nextRound: () => void;
  playAgain: () => void;
  sendChat: (message: string) => void;
  react: (emoji: string, targetPlayerId?: string) => void;
  toast: (kind: Toast['kind'], message: string) => void;
  dismissToast: (id: number) => void;
  /** Applies a server event. Exposed for tests. */
  applyEvent: (event: GameEvent) => void;
}

let socket: GameSocket | null = null;
let toastId = 0;
let eventSeq = 0;

export const useGameStore = create<GameStore>((set, get) => {
  const send = (action: string, body: object = {}) => {
    if (!socket?.send(action, body)) {
      get().toast('error', 'Not connected. Reconnecting...');
      return false;
    }
    return true;
  };

  const withPending = (key: string, action: string, body: object = {}) => {
    if (get().pending[key]) return;
    if (send(action, body)) {
      set((s) => ({ pending: { ...s.pending, [key]: true } }));
      // The next state update clears it; this is only a safety net.
      setTimeout(() => set((s) => ({ pending: { ...s.pending, [key]: false } })), 3000);
    }
  };

  return {
    seat: null,
    status: 'idle',
    fatal: null,
    game: null,
    me: null,
    lastEvent: null,
    clockOffset: 0,
    chat: [],
    reactions: [],
    toasts: [],
    pending: {},

    connect: (seat) => {
      if (socket && get().seat?.playerId === seat.playerId) return;
      socket?.disconnect();
      set({ seat, fatal: null, game: null, me: null, chat: [], reactions: [], lastEvent: null, pending: {} });
      socket = new GameSocket(seat.roomCode, seat.token, {
        onStatus: (status) => set({ status }),
        onGameEvent: (event) => get().applyEvent(event),
        onPrivate: (event) => {
          const current = get().me;
          if (!current || event.state.version >= current.version) set({ me: event.state });
        },
        onChat: (event) => {
          if (event.type === 'CHAT_MESSAGE') {
            set((s) => ({ chat: [...s.chat.slice(-99), event] }));
          } else if (event.emoji) {
            const target = event.targetPlayerId
              ? get().game?.players.find((p) => p.id === event.targetPlayerId)?.username ?? null
              : null;
            const reaction = { id: event.id, emoji: event.emoji, username: event.username, targetName: target };
            set((s) => ({ reactions: [...s.reactions.slice(-15), reaction] }));
            setTimeout(() => set((s) => ({ reactions: s.reactions.filter((r) => r.id !== event.id) })), 3200);
          }
        },
        onChatHistory: (events) => set({ chat: events.filter((e) => e.type === 'CHAT_MESSAGE') }),
        onError: (error) => {
          set({ pending: {} });
          get().toast('error', error.message);
        },
        onFatal: (message) => {
          seatStore.clear();
          socket = null;
          set({ fatal: message, status: 'idle' });
        },
      });
    },

    disconnect: () => {
      socket?.disconnect();
      socket = null;
      set({ seat: null, status: 'idle', game: null, me: null, chat: [], reactions: [], pending: {} });
    },

    leave: () => {
      send('leave');
      seatStore.clear();
      // Give the frame a moment to flush before closing the socket.
      setTimeout(() => get().disconnect(), 150);
    },

    setReady: (ready) => withPending('ready', 'ready', { ready }),
    startGame: () => withPending('start', 'start'),
    bid: (amount) => withPending('bid', 'bid', amount === null ? { pass: true } : { amount, pass: false }),
    answer: (text) => withPending('answer', 'answer', { answer: text }),
    usePower: (power) => withPending('power:' + power, 'power', { power }),
    nextRound: () => withPending('next', 'next'),
    playAgain: () => withPending('playAgain', 'play-again'),
    sendChat: (message) => send('chat', { message }),
    react: (emoji, targetPlayerId) => send('reaction', { emoji, targetPlayerId }),

    toast: (kind, message) => {
      const id = ++toastId;
      set((s) => ({ toasts: [...s.toasts.slice(-3), { id, kind, message }] }));
      setTimeout(() => get().dismissToast(id), 4000);
    },
    dismissToast: (id) => set((s) => ({ toasts: s.toasts.filter((t) => t.id !== id) })),

    applyEvent: (event) => {
      const current = get().game;
      // Snapshots are versioned; ignore anything older than what we already show.
      if (current && event.state.version < current.version) return;
      set({
        game: event.state,
        clockOffset: event.state.serverTime - Date.now(),
        lastEvent: { type: event.type, payload: event.payload, seq: ++eventSeq },
        pending: {},
      });
    },
  };
});

/** Convenience selectors. */
export const selectMyPlayer = (s: GameStore) =>
  s.game?.players.find((p) => p.id === s.seat?.playerId) ?? null;
export const selectIsHost = (s: GameStore) => !!s.game && s.game.hostId === s.seat?.playerId;
