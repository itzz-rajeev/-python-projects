import { motion } from 'framer-motion';
import { Gavel, Hand, Minus, Plus } from 'lucide-react';
import { useState } from 'react';
import { Button } from '../ui/Button';
import { CoinIcon } from '../ui/Coin';

interface BidFormProps {
  balance: number;
  min: number;
  passLabel?: string;
  confirmLabel?: string;
  loading?: boolean;
  onBid: (amount: number) => void;
  onPass: () => void;
}

const QUICK = [50, 100, 200, 500];

/** Slider, number input, quick bids and all-in. Purely presentational: the server validates every bid. */
export function BidForm({ balance, min, passLabel = 'Pass', confirmLabel = 'Confirm Bid', loading, onBid, onPass }: BidFormProps) {
  const [amount, setAmount] = useState(() => Math.min(balance, Math.max(min, 100)));
  const clamp = (v: number) => Math.max(min, Math.min(balance, Math.round(v)));
  const valid = Number.isFinite(amount) && amount >= min && amount <= balance;
  const fill = balance > min ? ((amount - min) / (balance - min)) * 100 : 100;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-center justify-center gap-3">
        <button type="button" aria-label="Decrease bid" onClick={() => setAmount((a) => clamp(a - 10))} className="grid h-12 w-12 place-items-center rounded-2xl bg-white/5 ring-1 ring-line hover:bg-white/10">
          <Minus />
        </button>
        <label className="flex items-center gap-2 rounded-2xl bg-night/70 px-4 py-2 ring-2 ring-gold/60">
          <CoinIcon className="h-8 w-8 text-lg" />
          <input
            type="number"
            inputMode="numeric"
            aria-label="Bid amount"
            value={Number.isFinite(amount) ? amount : ''}
            min={min}
            max={balance}
            onChange={(e) => setAmount(e.target.value === '' ? NaN : Number(e.target.value))}
            onBlur={() => setAmount((a) => (Number.isFinite(a) ? clamp(a) : min))}
            className="w-32 bg-transparent text-center font-display text-4xl text-gold outline-none"
          />
        </label>
        <button type="button" aria-label="Increase bid" onClick={() => setAmount((a) => clamp((Number.isFinite(a) ? a : min) + 10))} className="grid h-12 w-12 place-items-center rounded-2xl bg-white/5 ring-1 ring-line hover:bg-white/10">
          <Plus />
        </button>
      </div>

      <input
        type="range"
        className="bid-slider w-full"
        aria-label="Bid slider"
        min={min}
        max={balance}
        step={10}
        value={Number.isFinite(amount) ? amount : min}
        onChange={(e) => setAmount(Number(e.target.value))}
        style={{ ['--fill' as string]: `${fill}%` }}
      />

      <div className="grid grid-cols-5 gap-2">
        {QUICK.map((q) => (
          <button
            key={q}
            type="button"
            disabled={q > balance || q < min}
            onClick={() => setAmount(q)}
            className={`rounded-xl py-2 font-extrabold ring-1 transition ${amount === q ? 'bg-gold text-[#3b2a07] ring-gold' : 'bg-white/5 ring-line hover:ring-gold'} disabled:cursor-not-allowed disabled:opacity-30`}
          >
            {q}
          </button>
        ))}
        <motion.button
          type="button"
          whileTap={{ scale: 0.9 }}
          onClick={() => setAmount(balance)}
          className={`rounded-xl py-2 font-display text-sm ring-1 ${amount === balance ? 'bg-danger text-white ring-danger' : 'bg-danger/15 text-danger ring-danger/50 hover:bg-danger/25'}`}
        >
          ALL-IN
        </motion.button>
      </div>

      <div className="flex gap-3">
        <Button type="button" variant="ghost" size="lg" className="flex-1" icon={<Hand className="h-5 w-5" />} onClick={onPass} disabled={loading}>
          {passLabel}
        </Button>
        <Button type="button" size="lg" className="flex-[2]" disabled={!valid} loading={loading} icon={<Gavel className="h-5 w-5" />} onClick={() => valid && onBid(amount)}>
          {confirmLabel}
        </Button>
      </div>
    </div>
  );
}
