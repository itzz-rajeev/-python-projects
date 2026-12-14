import { render, screen } from '@testing-library/react';
import { beforeEach, describe, expect, it } from 'vitest';
import { useGameStore } from '../../store/gameStore';
import { biddingRound, gameState, privateState } from '../../test/fixtures';
import { BiddingPanel } from './BiddingPanel';

const seat = { roomCode: 'B7K92X', playerId: 'p1', username: 'Rajeev', token: 't' };

describe('BiddingPanel', () => {
  beforeEach(() => {
    useGameStore.setState({ seat, pending: {}, game: gameState({ phase: 'BIDDING', roundNumber: 1, round: biddingRound() }) });
  });

  it('shows the bidding controls with the server balance', () => {
    useGameStore.setState({ me: privateState({ coins: 640 }) });
    render(<BiddingPanel />);
    expect(screen.getByText('How much will you risk?')).toBeInTheDocument();
    expect(screen.getByText('640')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /confirm bid/i })).toBeEnabled();
  });

  it('after submitting shows only your own sealed bid', () => {
    useGameStore.setState({
      me: privateState({ myBid: 250, myBidSubmitted: true }),
      game: gameState({ phase: 'BIDDING', roundNumber: 1, round: biddingRound(['p1']) }),
    });
    render(<BiddingPanel />);
    expect(screen.getByTestId('my-sealed-bid')).toHaveTextContent('250 coins');
    expect(screen.getByText(/1 of 2 bids are in/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /confirm bid/i })).not.toBeInTheDocument();
  });

  it('shows PASS for a passed bid', () => {
    useGameStore.setState({ me: privateState({ myBid: 0, myBidSubmitted: true }) });
    render(<BiddingPanel />);
    expect(screen.getByTestId('my-sealed-bid')).toHaveTextContent('PASS');
  });
});
