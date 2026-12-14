import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { BidForm } from './BidForm';

describe('BidForm', () => {
  it('quick bid buttons set the amount and confirm sends it', async () => {
    const onBid = vi.fn();
    render(<BidForm balance={1000} min={10} onBid={onBid} onPass={vi.fn()} />);
    await userEvent.click(screen.getByRole('button', { name: '200' }));
    expect(screen.getByLabelText('Bid amount')).toHaveValue(200);
    await userEvent.click(screen.getByRole('button', { name: /confirm bid/i }));
    expect(onBid).toHaveBeenCalledWith(200);
  });

  it('all-in bids the whole balance', async () => {
    const onBid = vi.fn();
    render(<BidForm balance={730} min={10} onBid={onBid} onPass={vi.fn()} />);
    await userEvent.click(screen.getByRole('button', { name: 'ALL-IN' }));
    await userEvent.click(screen.getByRole('button', { name: /confirm bid/i }));
    expect(onBid).toHaveBeenCalledWith(730);
  });

  it('disables quick bids the player cannot afford', () => {
    render(<BidForm balance={150} min={10} onBid={vi.fn()} onPass={vi.fn()} />);
    expect(screen.getByRole('button', { name: '500' })).toBeDisabled();
    expect(screen.getByRole('button', { name: '200' })).toBeDisabled();
    expect(screen.getByRole('button', { name: '100' })).toBeEnabled();
  });

  it('will not submit an amount above the balance', async () => {
    const onBid = vi.fn();
    render(<BidForm balance={300} min={10} onBid={onBid} onPass={vi.fn()} />);
    const input = screen.getByLabelText('Bid amount');
    await userEvent.clear(input);
    await userEvent.type(input, '999');
    expect(screen.getByRole('button', { name: /confirm bid/i })).toBeDisabled();
    expect(onBid).not.toHaveBeenCalled();
  });

  it('pass calls onPass', async () => {
    const onPass = vi.fn();
    render(<BidForm balance={1000} min={10} onBid={vi.fn()} onPass={onPass} />);
    await userEvent.click(screen.getByRole('button', { name: /pass/i }));
    expect(onPass).toHaveBeenCalledOnce();
  });
});
