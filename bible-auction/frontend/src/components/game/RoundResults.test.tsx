import { render } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { useGameStore } from '../../store/gameStore';
import { biddingRound, gameState } from '../../test/fixtures';
import { RoundResults } from './RoundResults';

// Regression: when the host started the next round, the outgoing results panel re-rendered with the
// new round (no resolution yet) and crashed the whole page until the player refreshed.
describe('RoundResults', () => {
  it('renders nothing instead of crashing once the next round has begun', () => {
    useGameStore.setState({
      seat: { roomCode: 'B7K92X', playerId: 'p1', username: 'Rajeev', token: 't' },
      pending: {},
      game: gameState({ phase: 'QUESTION_REVEAL', roundNumber: 2, round: { ...biddingRound(), resolution: null } }),
    });
    const { container } = render(<RoundResults />);
    expect(container).toBeEmptyDOMElement();
  });
});
