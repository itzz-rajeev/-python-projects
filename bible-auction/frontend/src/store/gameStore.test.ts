import { beforeEach, describe, expect, it } from 'vitest';
import { gameState } from '../test/fixtures';
import { useGameStore } from './gameStore';

describe('gameStore.applyEvent', () => {
  beforeEach(() => useGameStore.setState({ game: null, lastEvent: null }));

  it('stores the newest snapshot and remembers the event for animations', () => {
    useGameStore.getState().applyEvent({ type: 'PLAYER_JOINED', payload: { playerId: 'p2' }, state: gameState({ version: 3 }) });
    expect(useGameStore.getState().game?.version).toBe(3);
    expect(useGameStore.getState().lastEvent?.type).toBe('PLAYER_JOINED');
  });

  it('ignores snapshots older than the one on screen', () => {
    useGameStore.getState().applyEvent({ type: 'BID_SUBMITTED', payload: {}, state: gameState({ version: 5, phase: 'BIDDING' }) });
    useGameStore.getState().applyEvent({ type: 'QUESTION_REVEALED', payload: {}, state: gameState({ version: 4, phase: 'QUESTION_REVEAL' }) });
    expect(useGameStore.getState().game?.phase).toBe('BIDDING');
  });

  it('tracks server clock offset for countdowns', () => {
    const serverTime = Date.now() + 5000;
    useGameStore.getState().applyEvent({ type: 'STATE_SYNC', payload: {}, state: gameState({ version: 1, serverTime }) });
    expect(useGameStore.getState().clockOffset).toBeGreaterThan(4000);
  });
});
