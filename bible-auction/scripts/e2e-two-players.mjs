// End-to-end multiplayer check: two real STOMP clients play a full 3-round game against a running server.
//
//   node scripts/e2e-two-players.mjs [baseUrl]
//
// Requires Node 22+ (global WebSocket) and the frontend's node_modules (@stomp/stompjs).
// Player B looks answers up in the public seed file to answer correctly; player A always answers wrong.
import { readFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const require = createRequire(join(root, 'frontend', 'package.json'));
const { Client } = require('@stomp/stompjs');

const BASE = process.argv[2] ?? 'http://localhost:8080';
const WS = BASE.replace(/^http/, 'ws') + '/ws';
const answers = new Map(
  JSON.parse(readFileSync(join(root, 'backend/src/main/resources/questions/questions.json'), 'utf8')).map((q) => [q.id, q.answer]),
);

let failures = 0;
const check = (cond, msg) => {
  console.log(`${cond ? 'PASS' : 'FAIL'}  ${msg}`);
  if (!cond) failures++;
};

async function post(path, body) {
  const res = await fetch(BASE + path, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
  const json = await res.json();
  if (!res.ok) throw new Error(`${path}: ${json.message}`);
  return json;
}

function connect(seat, name) {
  const player = { seat, name, state: null, me: null, errors: [], events: [] };
  return new Promise((resolve) => {
    const client = new Client({
      brokerURL: WS,
      connectHeaders: { Authorization: `Bearer ${seat.token}` },
      reconnectDelay: 0,
      onConnect: () => {
        client.subscribe(`/topic/rooms/${seat.roomCode}`, (m) => onState(JSON.parse(m.body)));
        client.subscribe('/user/queue/sync', (m) => onState(JSON.parse(m.body)));
        client.subscribe('/user/queue/private', (m) => { player.me = JSON.parse(m.body).state; });
        client.subscribe('/user/queue/errors', (m) => player.errors.push(JSON.parse(m.body)));
        player.send('sync');
        resolve(player);
      },
    });
    const onState = (ev) => {
      if (!player.state || ev.state.version >= player.state.version) player.state = ev.state;
      player.events.push(ev);
      player.onEvent?.(ev);
    };
    player.send = (action, body = {}) => client.publish({ destination: `/app/rooms/${seat.roomCode}/${action}`, body: JSON.stringify(body) });
    player.close = () => client.deactivate();
    client.activate();
  });
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
async function waitFor(fn, label, timeout = 30000) {
  const start = Date.now();
  while (Date.now() - start < timeout) {
    const v = fn();
    if (v) return v;
    await sleep(50);
  }
  throw new Error('Timed out waiting for ' + label);
}

const hostSeat = await post('/api/rooms', { username: 'Rajeev', avatar: 'lion', totalRounds: 3, startingCoins: 1000 });
const guestSeat = await post(`/api/rooms/${hostSeat.roomCode}/join`, { username: 'Grace', avatar: 'dove' });
check(/^[A-HJ-NP-Z2-9]{6}$/.test(hostSeat.roomCode), `room code ${hostSeat.roomCode} has the expected format`);

const A = await connect(hostSeat, 'Rajeev');
const B = await connect(guestSeat, 'Grace');
await waitFor(() => A.state?.players.length === 2 && A.state.players.every((p) => p.connected), 'both players in lobby');
check(true, 'both players see each other in the lobby');

A.send('start');
await waitFor(() => A.errors.length, 'start rejected while guest not ready');
check(A.errors[0].code === 'PLAYERS_NOT_READY', 'host cannot start before everyone is ready');

B.send('start');
await waitFor(() => B.errors.length, 'guest start rejected');
check(B.errors[0].code === 'HOST_ONLY', 'non-host cannot start the game');

B.send('ready', { ready: true });
await waitFor(() => A.state.players.find((p) => p.id === guestSeat.playerId)?.ready, 'guest ready');
A.send('start');

for (let round = 1; round <= 3; round++) {
  await waitFor(() => A.state.phase === 'BIDDING' && A.state.roundNumber === round, `round ${round} bidding`);
  check(A.state.round.question.text === B.state.round.question.text, `round ${round}: both players see the same question`);
  check(!('answer' in A.state.round.question) && A.state.round.resolution === null, `round ${round}: answer not exposed during bidding`);
  const before = Object.fromEntries(A.state.players.map((p) => [p.id, p.coins]));

  A.send('bid', { amount: 100, pass: false });
  await waitFor(() => B.state.round.submittedPlayerIds.includes(hostSeat.playerId), 'A bid visible as submitted');
  check(B.state.round.bids.length === 0, `round ${round}: B sees A has bid but not the amount`);
  check(A.me.myBid === 100 && B.me.myBid === null, `round ${round}: private state shows only your own bid`);

  A.send('bid', { amount: 50, pass: false });
  await waitFor(() => A.errors.some((e) => e.code === 'DUPLICATE_BID'), 'duplicate bid rejected');
  check(true, `round ${round}: duplicate bid rejected`);
  A.errors.length = 0;

  B.send('bid', { amount: 5000, pass: false });
  await waitFor(() => B.errors.some((e) => e.code === 'BID_TOO_HIGH'), 'over-balance bid rejected');
  check(true, `round ${round}: bid above balance rejected by the server`);
  B.errors.length = 0;

  B.send('bid', { amount: 200, pass: false });
  await waitFor(() => A.state.phase === 'AUCTION_REVEAL', 'auction reveal');
  const bids = Object.fromEntries(A.state.round.bids.map((b) => [b.playerId, b]));
  check(bids[hostSeat.playerId].amount === 100 && bids[guestSeat.playerId].amount === 200, `round ${round}: both bids revealed together`);
  check(bids[guestSeat.playerId].rank === 1, `round ${round}: highest bidder (Grace) ranked first`);

  await waitFor(() => A.state.phase === 'ANSWERING', 'answering');
  check(A.state.round.currentAnswererId === guestSeat.playerId, `round ${round}: highest bidder answers first`);
  A.send('answer', { answer: 'not my turn' });
  await waitFor(() => A.errors.some((e) => e.code === 'NOT_YOUR_TURN'), 'out-of-turn answer rejected');
  check(true, `round ${round}: answering out of turn rejected`);
  A.errors.length = 0;

  const qid = A.state.round.question.id;
  if (round === 2) {
    // Grace answers wrong this time, so Rajeev gets the second chance and also answers wrong.
    B.send('answer', { answer: 'Zzyzx' });
    await waitFor(() => A.state.phase === 'ANSWERING' && A.state.round.currentAnswererId === hostSeat.playerId, 'second chance');
    check(true, `round ${round}: next-highest bidder gets a chance after a wrong answer`);
    A.send('answer', { answer: 'Qwerty' });
  } else {
    B.send('answer', { answer: '  ' + answers.get(qid).toUpperCase() + '!! ' });
  }
  await waitFor(() => A.state.phase === 'ROUND_RESULT', 'round result');
  const after = Object.fromEntries(A.state.players.map((p) => [p.id, p.coins]));
  if (round === 2) {
    check(after[guestSeat.playerId] === before[guestSeat.playerId] - 200 && after[hostSeat.playerId] === before[hostSeat.playerId] - 100,
      `round ${round}: wrong answers lose their bids (Grace -200, Rajeev -100)`);
  } else {
    check(after[guestSeat.playerId] === before[guestSeat.playerId] + 100 && after[hostSeat.playerId] === before[hostSeat.playerId],
      `round ${round}: correct answer (normalised) pays +50% (Grace +100), Rajeev unchanged`);
  }
  check(A.state.round.resolution.correctAnswer === answers.get(qid), `round ${round}: correct answer revealed after resolution`);
  const bBalance = B.state.players.find((p) => p.id === guestSeat.playerId).coins;
  check(bBalance === after[guestSeat.playerId], `round ${round}: both screens agree on balances`);

  B.send('next');
  await waitFor(() => B.errors.some((e) => e.code === 'HOST_ONLY'), 'guest cannot advance');
  B.errors.length = 0;
  A.send('next');
}

await waitFor(() => A.state.phase === 'GAME_FINISHED', 'game finished');
const standings = A.state.finalResults.standings;
check(standings[0].username === 'Grace' && standings[0].coins === 1000, 'final leaderboard: Grace wins with 1,000 (1000+100-200+100)');
check(standings[1].coins === 900, 'final leaderboard: Rajeev 900');
check(A.state.finalResults.awards.some((a) => a.key === 'CHAMPION'), 'awards calculated');

A.send('play-again');
await waitFor(() => A.state.phase === 'WAITING' && B.state.phase === 'WAITING', 'back to lobby');
check(A.state.players.every((p) => p.coins === 1000), 'play again: everyone back in the lobby with fresh coins');
B.send('ready', { ready: true });
await waitFor(() => A.state.players.find((p) => p.id === guestSeat.playerId)?.ready, 'guest ready again');
A.send('start');
await waitFor(() => A.state.phase === 'QUESTION_REVEAL' || A.state.phase === 'BIDDING', 'second game started');
check(true, 'a second game starts without restarting the server');

// Reconnection: B drops and comes back with the same token.
B.close();
await waitFor(() => A.state.players.find((p) => p.id === guestSeat.playerId)?.connected === false, 'B shown offline');
check(true, 'disconnect is visible to other players');
const B2 = await connect(guestSeat, 'Grace');
await waitFor(() => B2.state && A.state.players.find((p) => p.id === guestSeat.playerId)?.connected, 'B reconnected');
check(B2.state.phase !== 'WAITING' && B2.me?.playerId === guestSeat.playerId, 'reconnected player gets the live game state and private state');

A.close();
B2.close();
console.log(failures === 0 ? '\nALL CHECKS PASSED' : `\n${failures} CHECK(S) FAILED`);
process.exit(failures === 0 ? 0 : 1);
