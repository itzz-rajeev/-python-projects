import { motion } from 'framer-motion';
import { Link } from 'react-router-dom';
import { CoinIcon } from './Coin';

export function Logo({ size = 'md' }: { size?: 'md' | 'xl' }) {
  if (size === 'xl') {
    return (
      <div className="flex flex-col items-center">
        <motion.div
          initial={{ rotateY: 0 }}
          animate={{ rotateY: 360 }}
          transition={{ repeat: Infinity, duration: 4, ease: 'linear' }}
        >
          <CoinIcon className="h-20 w-20 text-5xl" />
        </motion.div>
        <h1 className="mt-4 text-center font-display text-5xl leading-none sm:text-7xl">
          <span className="text-gold-gradient drop-shadow-[0_4px_0_rgba(0,0,0,0.4)]">BIBLE</span>
          <br />
          <span className="text-white drop-shadow-[0_4px_0_rgba(91,52,201,0.9)]">AUCTION</span>
        </h1>
      </div>
    );
  }
  return (
    <Link to="/" className="flex items-center gap-2" aria-label="Bible Auction home">
      <CoinIcon className="h-8 w-8 text-xl" />
      <span className="font-display text-lg leading-none">
        <span className="text-gold">BIBLE</span> AUCTION
      </span>
    </Link>
  );
}
