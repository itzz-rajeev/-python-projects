import type { PrivatePlayerState, PublicGameState, PublicPlayer } from '../api/types';

export const powers = { DOUBLE_DOWN: 1, SHIELD: 1, HINT: 1, STEAL: 1 };

export function player(id: string, username: string, extra: Partial<PublicPlayer> = {}): PublicPlayer {
  return { id, username, avatar: 'lion', coins: 1000, ready: false, connected: true, host: false, left: false, powers, ...extra };
}

export function gameState(extra: Partial<PublicGameState> = {}): PublicGameState {
  return {
    roomCode: 'B7K92X',
    version: 1,
    phase: 'WAITING',
    phaseEndsAt: null,
    serverTime: Date.now(),
    hostId: 'p1',
    settings: {
      mode: 'CLASSIC', modeName: 'Classic Auction', totalRounds: 10, startingCoins: 1000, minPlayers: 2, maxPlayers: 10,
      chatEnabled: true, bidSeconds: 20, answerSeconds: 15, minBid: 10, stealFee: 100,
    },
    players: [player('p1', 'Rajeev', { host: true }), player('p2', 'Grace')],
    roundNumber: 0,
    round: null,
    finalResults: null,
    ...extra,
  };
}

export function privateState(extra: Partial<PrivatePlayerState> = {}): PrivatePlayerState {
  return {
    playerId: 'p1', roomCode: 'B7K92X', version: 1, coins: 1000, host: true, myBid: null, myBidSubmitted: false,
    myTieBreakBid: null, myTieBreakSubmitted: false, powers, activePowers: [], hint: null, ...extra,
  };
}

export function biddingRound(submitted: string[] = []) {
  return {
    number: 1,
    question: { id: 'BC-001', category: 'Bible Characters', difficulty: 'EASY', text: 'Who defeated Goliath?', hasHint: true },
    submittedPlayerIds: submitted, tiedPlayerIds: [], tiedAmount: null, tieBreakSubmittedIds: [], bids: [],
    answerOrder: [], currentAnswererId: null, currentStake: null, currentIsSteal: false, stealUsed: false,
    attempts: [], powersUsed: [], resolution: null,
  };
}
