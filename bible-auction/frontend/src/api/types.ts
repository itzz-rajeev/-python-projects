// Mirrors the backend DTOs in com.bibleauction.game.events and com.bibleauction.room.

export type Phase =
  | 'WAITING'
  | 'QUESTION_REVEAL'
  | 'BIDDING'
  | 'TIE_BREAK'
  | 'AUCTION_REVEAL'
  | 'ANSWERING'
  | 'ROUND_RESULT'
  | 'GAME_FINISHED';

export type PowerType = 'DOUBLE_DOWN' | 'SHIELD' | 'HINT' | 'STEAL';
export type GameModeId = 'CLASSIC' | 'SPEED' | 'TEAM';

export interface Settings {
  mode: GameModeId;
  modeName: string;
  totalRounds: number;
  startingCoins: number;
  minPlayers: number;
  maxPlayers: number;
  chatEnabled: boolean;
  bidSeconds: number;
  answerSeconds: number;
  minBid: number;
  stealFee: number;
}

export interface PublicPlayer {
  id: string;
  username: string;
  avatar: string;
  coins: number;
  ready: boolean;
  connected: boolean;
  host: boolean;
  left: boolean;
  powers: Record<PowerType, number>;
}

export interface PublicQuestion {
  id: string;
  category: string;
  difficulty: string;
  text: string;
  hasHint: boolean;
}

export interface PublicBid {
  playerId: string;
  amount: number; // 0 = pass
  tieBreakAmount: number | null;
  rank: number; // 0 = not in answer order
}

export interface PublicAttempt {
  playerId: string;
  answer: string | null;
  correct: boolean;
  timedOut: boolean;
  steal: boolean;
  stake: number;
  coinDelta: number;
}

export interface Resolution {
  correctAnswer: string;
  explanation: string;
  reference: string;
  winnerId: string | null;
  coinChanges: Record<string, number>;
  message: string;
}

export interface PublicRound {
  number: number;
  question: PublicQuestion;
  submittedPlayerIds: string[];
  tiedPlayerIds: string[];
  tiedAmount: number | null;
  tieBreakSubmittedIds: string[];
  bids: PublicBid[];
  answerOrder: string[];
  currentAnswererId: string | null;
  currentStake: number | null;
  currentIsSteal: boolean;
  stealUsed: boolean;
  attempts: PublicAttempt[];
  powersUsed: { playerId: string; power: PowerType }[];
  resolution: Resolution | null;
}

export interface Standing {
  rank: number;
  playerId: string;
  username: string;
  avatar: string;
  coins: number;
  correct: number;
  attempts: number;
  coinsLost: number;
}

export interface Award {
  key: string;
  title: string;
  description: string;
  playerId: string;
  username: string;
  avatar: string;
  value: string;
}

export interface PublicGameState {
  roomCode: string;
  version: number;
  phase: Phase;
  phaseEndsAt: number | null;
  serverTime: number;
  hostId: string;
  settings: Settings;
  players: PublicPlayer[];
  roundNumber: number;
  round: PublicRound | null;
  finalResults: { standings: Standing[]; awards: Award[] } | null;
}

export interface PrivatePlayerState {
  playerId: string;
  roomCode: string;
  version: number;
  coins: number;
  host: boolean;
  myBid: number | null;
  myBidSubmitted: boolean;
  myTieBreakBid: number | null;
  myTieBreakSubmitted: boolean;
  powers: Record<PowerType, number>;
  activePowers: PowerType[];
  hint: string | null;
}

export interface GameEvent {
  type: string;
  payload: Record<string, unknown>;
  state: PublicGameState;
}

export interface PrivateEvent {
  type: string;
  state: PrivatePlayerState;
}

export interface ChatEvent {
  type: 'CHAT_MESSAGE' | 'REACTION';
  id: string;
  playerId: string;
  username: string;
  avatar: string;
  message: string | null;
  emoji: string | null;
  targetPlayerId: string | null;
  at: number;
}

export interface ApiError {
  code: string;
  message: string;
}

export interface JoinResponse {
  roomCode: string;
  playerId: string;
  username: string;
  token: string;
}

export interface RoomPreview {
  roomCode: string;
  mode: GameModeId;
  playerCount: number;
  maxPlayers: number;
  phase: Phase;
  joinable: boolean;
  hostName: string;
}

export interface CreateRoomRequest {
  username: string;
  avatar: string;
  mode: GameModeId;
  totalRounds: number;
  startingCoins: number;
  minPlayers: number;
  maxPlayers: number;
  chatEnabled: boolean;
  bidSeconds: number;
  answerSeconds: number;
}

export interface AuthResponse {
  token: string | null;
  userId: string;
  username: string;
  avatar: string;
}
