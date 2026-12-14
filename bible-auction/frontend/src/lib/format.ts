export const coins = (n: number) => n.toLocaleString('en-US');

export const signed = (n: number) => (n > 0 ? `+${coins(n)}` : n < 0 ? `-${coins(Math.abs(n))}` : '0');

export const POWER_INFO = {
  DOUBLE_DOWN: {
    name: 'Double Down',
    short: '2x bonus',
    description: 'Doubles your bonus if you answer correctly this round. Use after bidding.',
    when: 'While bidding',
  },
  SHIELD: {
    name: 'Shield',
    short: 'Halve loss',
    description: 'If you answer wrong this round you lose only half your bid. Use after bidding.',
    when: 'While bidding',
  },
  HINT: {
    name: 'Hint',
    short: 'See a clue',
    description: 'Privately reveals a clue for this question.',
    when: 'Bidding or answering',
  },
  STEAL: {
    name: 'Steal',
    short: 'Jump the queue',
    description:
      'Pay 100 coins to answer before the current player. Correct: get the fee back plus half their bid (min 50). Wrong: lose the fee and they continue.',
    when: 'While someone answers',
  },
} as const;
