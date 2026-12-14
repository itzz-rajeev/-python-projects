import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import { websocketUrl } from '../lib/config';
import type { ApiError, ChatEvent, GameEvent, PrivateEvent } from './types';

export interface SocketHandlers {
  onStatus: (status: 'connecting' | 'connected' | 'reconnecting') => void;
  onGameEvent: (event: GameEvent) => void;
  onPrivate: (event: PrivateEvent) => void;
  onChat: (event: ChatEvent) => void;
  onChatHistory: (events: ChatEvent[]) => void;
  onError: (error: ApiError) => void;
  /** The server refused the session for good (room closed, seat gone, token invalid). */
  onFatal: (message: string) => void;
}

/** One authenticated STOMP connection for one seat. Reconnects automatically and re-syncs state. */
export class GameSocket {
  private client: Client;
  private subscriptions: StompSubscription[] = [];
  private connectedOnce = false;
  private readonly roomCode: string;

  constructor(roomCode: string, token: string, handlers: SocketHandlers) {
    this.roomCode = roomCode;
    this.client = new Client({
      brokerURL: websocketUrl(),
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 2000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        this.connectedOnce = true;
        handlers.onStatus('connected');
        const json = <T,>(cb: (value: T) => void) => (msg: IMessage) => cb(JSON.parse(msg.body) as T);
        this.subscriptions = [
          this.client.subscribe(`/topic/rooms/${roomCode}`, json(handlers.onGameEvent)),
          this.client.subscribe(`/topic/rooms/${roomCode}/chat`, json(handlers.onChat)),
          this.client.subscribe('/user/queue/sync', json(handlers.onGameEvent)),
          this.client.subscribe('/user/queue/private', json(handlers.onPrivate)),
          this.client.subscribe('/user/queue/errors', json(handlers.onError)),
          this.client.subscribe('/user/queue/chat-history', json(handlers.onChatHistory)),
        ];
        this.send('sync');
      },
      onStompError: (frame) => {
        const message = frame.headers.message ?? 'Connection refused';
        if (/ROOM_GONE|UNAUTHORIZED/.test(message)) {
          void this.client.deactivate();
          handlers.onFatal(message.includes('ROOM_GONE') ? 'This room no longer exists.' : 'Your session expired.');
        }
      },
      onWebSocketClose: () => {
        if (this.client.active) handlers.onStatus(this.connectedOnce ? 'reconnecting' : 'connecting');
      },
    });
    handlers.onStatus('connecting');
    this.client.activate();
  }

  send(action: string, body: object = {}) {
    if (!this.client.connected) return false;
    this.client.publish({ destination: `/app/rooms/${this.roomCode}/${action}`, body: JSON.stringify(body) });
    return true;
  }

  get connected() {
    return this.client.connected;
  }

  disconnect() {
    for (const sub of this.subscriptions) {
      try {
        sub.unsubscribe();
      } catch {
        /* already closed */
      }
    }
    this.subscriptions = [];
    void this.client.deactivate();
  }
}
