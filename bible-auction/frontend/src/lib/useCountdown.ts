import { useEffect, useState } from 'react';

/** Milliseconds left until a server timestamp, corrected for client/server clock skew. */
export function useCountdown(endsAt: number | null | undefined, clockOffset: number): number {
  const compute = () => (endsAt ? Math.max(0, endsAt - (Date.now() + clockOffset)) : 0);
  const [left, setLeft] = useState(compute);
  useEffect(() => {
    setLeft(compute());
    if (!endsAt) return;
    const id = setInterval(() => setLeft(compute()), 100);
    return () => clearInterval(id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [endsAt, clockOffset]);
  return left;
}
