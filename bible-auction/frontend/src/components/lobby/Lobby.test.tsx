import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import { useGameStore } from '../../store/gameStore';
import { gameState, player } from '../../test/fixtures';
import { Lobby } from './Lobby';

const renderLobby = (playerId: string, players = gameState().players) => {
  useGameStore.setState({
    seat: { roomCode: 'B7K92X', playerId, username: 'x', token: 't' },
    game: gameState({ players }),
    pending: {},
    chat: [],
  });
  return render(<MemoryRouter><Lobby /></MemoryRouter>);
};

describe('Lobby', () => {
  it('shows the room code and every player', () => {
    renderLobby('p1');
    expect(screen.getByTestId('room-code')).toHaveTextContent('B7K92X');
    expect(screen.getAllByTestId('lobby-player')).toHaveLength(2);
  });

  it('host cannot start until everyone is ready', () => {
    renderLobby('p1');
    expect(screen.getByRole('button', { name: /start game/i })).toBeDisabled();
    expect(screen.getByTestId('start-hint')).toHaveTextContent('Grace');
  });

  it('host can start when all connected players are ready', () => {
    renderLobby('p1', [player('p1', 'Rajeev', { host: true }), player('p2', 'Grace', { ready: true })]);
    expect(screen.getByRole('button', { name: /start game/i })).toBeEnabled();
  });

  it('non-hosts get a ready toggle instead of start', () => {
    renderLobby('p2');
    expect(screen.queryByRole('button', { name: /start game/i })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /i'm ready/i })).toBeInTheDocument();
  });

  it('needs the minimum number of connected players', () => {
    renderLobby('p1', [player('p1', 'Rajeev', { host: true }), player('p2', 'Grace', { ready: true, connected: false })]);
    expect(screen.getByRole('button', { name: /start game/i })).toBeDisabled();
    expect(screen.getByTestId('start-hint')).toHaveTextContent('Waiting for 1 more player');
  });
});
