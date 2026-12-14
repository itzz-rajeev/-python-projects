# Bible Auction

A real-time multiplayer Bible trivia party game. Every player starts with coins, bids **secretly** for the right to answer each question, and the richest player at the end wins. Bluffing and risk matter as much as knowledge.

> Coins are fictional game points. There is no real money, purchase, withdrawal or prize anywhere in the game.

- **Frontend**: React 19, TypeScript, Vite, Tailwind CSS 4, Framer Motion, Zustand, React Router, Lucide
- **Backend**: Java 21, Spring Boot 4.1, WebSocket + STOMP, Spring Security + JWT, Spring Data JPA, Flyway
- **Database**: PostgreSQL
- **Tests**: JUnit 5, Mockito, AssertJ, Vitest, React Testing Library, plus a two-player end-to-end script

```
bible-auction/
  backend/             Spring Boot game server (authoritative game engine)
  frontend/            React client
  scripts/             e2e-two-players.mjs, local-postgres.sh, create-test-db.sql
  docker-compose.yml   PostgreSQL (and optionally the whole stack)
```

---

## Quick start (local development)

### 1. Start PostgreSQL

Either with Docker:

```bash
docker compose up -d db          # bible_auction + bible_auction_test on localhost:5433
export DB_PASSWORD=bible-dev-password
```

or without Docker, using the PostgreSQL binaries on your PATH (creates a private cluster in `.local-pg/`, trust auth on localhost):

```bash
scripts/local-postgres.sh start  # stop | status
```

### 2. Run the backend (port 8080)

```bash
cd backend
./mvnw spring-boot:run           # Windows: mvnw.cmd spring-boot:run
```

Flyway creates the schema and the question bank is seeded from `src/main/resources/questions/questions.json` on every start.

### 3. Run the frontend (port 5173)

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. Vite proxies `/api` and `/ws` to the backend, so the browser only talks to its own origin. To play from phones on the same Wi-Fi, open the "Network" URL Vite prints and add it to `ALLOWED_ORIGINS` (for example `ALLOWED_ORIGINS=http://localhost:5173,http://192.168.*.*:5173`).

### Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5433/bible_auction` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `bible` / empty | Database credentials |
| `JWT_SECRET` | dev-only value (logs a warning) | HMAC key for tokens, **32+ bytes, required in production** |
| `ALLOWED_ORIGINS` | `http://localhost:5173,http://127.0.0.1:5173` | CORS and WebSocket origin patterns, comma-separated |
| `PORT` | `8080` | Backend HTTP port |
| `BACKEND_URL` (frontend) | `http://localhost:8080` | Where the Vite dev proxy forwards |
| `VITE_API_BASE_URL` (frontend) | empty (same origin) | Set at build time only if the API is on a different origin |

Phase timings that are not room settings (reveal pauses, result screen, host hand-over grace) live under `app.game` in `application.yml`.

---

## Tests

```bash
cd backend && ./mvnw test        # 97 tests; integration tests need the bible_auction_test database
cd frontend && npm test          # Vitest + React Testing Library
node scripts/e2e-two-players.mjs # with the backend running: two real STOMP clients play a full game
```

The end-to-end script creates a room, joins a second player, plays three rounds (correct answers, wrong answers, second chances, rejected cheating attempts), checks balances on both clients, plays a second game, and reconnects a dropped player. It prints `PASS`/`FAIL` per check. Pass `http://localhost:5173` as an argument to run it through the Vite proxy.

### Manual multiplayer test (multiple browser tabs)

Seats are stored per tab (`sessionStorage`), so each tab is a different player and refreshing a tab reconnects the same player.

1. Open http://localhost:5173 in tab A, click **Create Room**, enter a name and create. Note the room code.
2. Open a second tab, or better a different browser or a private window, and click **Join Room**. Enter the code and a different name.
3. Both tabs show both players in the lobby. In tab B click **I'm Ready!**. Tab A's **Start Game** becomes enabled.
4. Start. Both tabs show the same question; after a short reveal, bidding opens.
5. Bid different amounts. Each tab sees only its own amount, and the leaderboard shows a ✓ for whoever has bid.
6. When both have bid, all bids flip over together and the highest bidder is crowned.
7. The highest bidder types an answer. Try a wrong one to watch the next bidder get a turn.
8. Check that balances on the round-results screen match in both tabs. The host clicks **Next Round** (or wait 15 s).
9. After the last round the winner screen shows podium, leaderboard and awards. The host clicks **Play Again**: everyone returns to the lobby with fresh coins.

Extra things to try:
- Refresh a tab mid-game: it reconnects to the same seat and state.
- Close the host's tab: after about 6 seconds another player becomes host.
- Use powers. Bid, then **Double Down** or **Shield**; use **Hint** while bidding; **Steal** while someone else is answering.
- Bid the same amount in both tabs to trigger **Sudden Death**.
- Send chat messages and quick reactions.

---

## How the game works

| Phase | What happens | Ends when |
|---|---|---|
| `WAITING` | Lobby: join, ready up, chat | Host starts (all connected players ready, minimum player count met) |
| `QUESTION_REVEAL` | Question, category and difficulty shown | 4 s timer |
| `BIDDING` | Secret bids (min 10, max your balance) or pass | Everyone connected has bid, or the timer runs out (missing bids = pass) |
| `TIE_BREAK` | Tied top bidders secretly raise or hold | All tied players submit, or 10 s |
| `AUCTION_REVEAL` | All bids revealed at once, answer order shown | 5 s |
| `ANSWERING` | Current bidder answers; wrong or timeout → next bidder | Correct answer, or no eligible bidders left |
| `ROUND_RESULT` | Answer, explanation, reference, coin changes | Host clicks Next, or 15 s |
| `GAME_FINISHED` | Podium, leaderboard, awards | Host clicks Play Again → `WAITING` |

Allowed transitions are declared in one place (`GamePhase`), and `GameRoom.transitionTo` rejects anything else.

### Coin rules (`GameRules`, the only place coin math happens)

- A bid is **not deducted when placed**; it is settled only if you answer.
- Correct: you keep your bid and gain **50% of it** (+100 on a 200 bid).
- Wrong or timed out: you **lose your bid**.
- Players who never got to answer lose nothing.
- **Double Down** doubles the bonus; **Shield** halves the loss (rounded in your favour). They cannot be combined.
- **Steal** costs 100. Correct: fee back plus half the displaced player's bid (minimum 50). Wrong: lose the fee, and the displaced player resumes.
- **Hint** privately shows the question's clue.
- Each player gets one of each power per game.

### Design decisions (sensible defaults where the brief was open)

- **Player counts**: Classic and Speed allow 2–10 players, so two people can play. The host can raise the minimum to 4.
- **Tie-break**: a sudden-death sealed raise between the tied players. Higher raise wins; equal raises go to whoever locked in first; if nobody raises, the earlier sealed bid wins. Lower-ranked ties are ordered by submission time.
- **Difficulty curve**: early rounds draw Easy questions and the finale draws Expert ones, avoiding the previous round's category. Questions never repeat within a game.
- **Answer matching**: answers are normalised (case, accents, punctuation, spacing, leading "the/a/King/Mount/…") and compared exactly against the answer and its alternatives. A 1–2 letter typo is forgiven on answers of 6+ letters. Substring matching is never used.
- **Disconnects**: the game does not wait for disconnected players (missing bids become passes). A disconnected answerer's timer runs out normally. A player who explicitly leaves mid-game forfeits their seat. The host gets a 6-second grace period to reconnect before host passes on.
- **Team mode** is modelled (`GameMode.TEAM`) and shown as "coming soon". Modes carry their own player limits and timer rules, so adding Team means new scoring rules without changing the engine loop.

---

## Architecture

### Backend (`com.bibleauction`)

```
game/domain   GameRoom aggregate, Player, RoundState, GamePhase state machine, settings, records
game/engine   GameEngine (all gameplay), GameRules (coins), AnswerMatcher, AwardsCalculator,
              ports: GameNotifier, GameRecorder, GameScheduler, QuestionProvider
game/events   GameStateMapper (sanitising), public/private DTOs, StompGameNotifier
game/ws       STOMP controller, CONNECT/SUBSCRIBE auth interceptor, session listener
room          RoomService (create/join/ready/leave/presence/host hand-over), RoomRegistry, REST
question      QuestionService (JSON → DB seeding, cache, picking)
persistence   JPA entities, repositories, JpaGameRecorder (audit trail)
auth          JwtService, optional registered accounts (BCrypt)
chat          ChatService (rate-limited chat and reactions)
```

- **Authoritative, in-memory live state.** Each live room is a `GameRoom` held in memory and mutated only under its own lock, which keeps per-action latency to microseconds. Every action and timer callback is serialised per room.
- **Timers that cannot double-fire.** Each phase change increments `phaseSeq`. A scheduled timer remembers the value it was created for and does nothing if the phase has moved on (for example when everyone bid early).
- **Secrets are enforced in one class.** `GameStateMapper` builds the public snapshot: no bid amounts until bidding closes, no sudden-death raises until the reveal, no answer until resolution. Private data (your bid, your hint) goes only to `/user/queue/private` for the session authenticated as you.
- **Durable record.** `JpaGameRecorder` writes rooms, players, sessions, rounds, bids, answers, power usage, chat and leaderboards to PostgreSQL on a single ordered writer thread, one transaction per event. A database hiccup is logged and never stalls a live game.
- **Scaling note.** Live rooms live in one JVM. To run several backend instances, use sticky sessions by room code, or move the room registry and broker to Redis and a STOMP broker relay.

### Real-time protocol

- Connect to `/ws` (STOMP) with `Authorization: Bearer <player token>` in the CONNECT frame. The token from create/join is bound to one seat in one room.
- Subscribe to `/topic/rooms/{code}`, `/topic/rooms/{code}/chat`, `/user/queue/private`, `/user/queue/sync`, `/user/queue/errors`, `/user/queue/chat-history`. Subscribing to another room's topic is refused.
- Send to `/app/rooms/{code}/{sync|ready|start|bid|answer|power|next|play-again|leave|chat|reaction}`.
- Every broadcast is `{ type, payload, state }`. `type` is one of `PLAYER_JOINED, PLAYER_LEFT, PLAYER_READY, PLAYER_CONNECTION_CHANGED, HOST_CHANGED, GAME_STARTED, QUESTION_REVEALED, BIDDING_TIMER_UPDATED, BID_SUBMITTED, BIDDING_CLOSED, TIE_BREAK_STARTED, AUCTION_RESULTS, ANSWER_TURN, ANSWER_SUBMITTED, ANSWER_RESULT, PLAYER_BALANCE_UPDATED, POWER_USED, ROUND_COMPLETED, GAME_COMPLETED, RETURNED_TO_LOBBY`. `state` is the full sanitised snapshot with a monotonic `version`, so a client that misses or reorders messages always converges. Countdowns use `phaseEndsAt` plus `serverTime`, corrected for clock skew.

### REST

| Method | Path | |
|---|---|---|
| POST | `/api/rooms` | Create room → `{roomCode, playerId, token}` |
| POST | `/api/rooms/{code}/join` | Join lobby |
| GET | `/api/rooms/{code}` | Public preview (player count, joinable) |
| GET | `/api/meta` | Avatars and modes |
| POST | `/api/auth/register`, `/api/auth/login` | Optional accounts (BCrypt) |
| GET | `/api/auth/me` | Requires a user token |

### Security summary

- The server owns all balances, bids, answers, timers and phase changes. Clients send intentions only.
- Bids are validated against the server balance; duplicate bids and answers are rejected; only the current answerer may answer; host-only actions are checked.
- WebSocket sessions are authenticated at CONNECT; membership is re-checked on every action; subscriptions are restricted to your own room.
- Rate limits: room create/join per IP, auth attempts per IP, game actions, chat and reactions per player. Chat is length-limited and stripped of control characters; React escapes output.
- Passwords are BCrypt-hashed. Secrets come from environment variables. Entities are never serialised: only DTOs go over the wire.

---

## Question bank

`backend/src/main/resources/questions/questions.json` holds 111 original questions across 10 categories and 4 difficulties. Each has an id, text, answer, accepted alternatives, explanation, scripture reference and hint. Explanations paraphrase the text rather than quoting a modern copyrighted translation.

To add questions, append entries with a new unique `id` (for example `BC-012`) and restart. Startup validates categories, difficulties and required fields and upserts by id. Setting `"active": false` retires a question without deleting its history.

---

## Deployment

### Render (free tier, one click)

`render.yaml` at the repository root is a Render Blueprint. It creates one Docker web service (`bible-auction/Dockerfile` bundles the React app into the Spring Boot jar, so the game, API and WebSocket share one URL) and a free PostgreSQL database. Database credentials and a random `JWT_SECRET` are wired in automatically, and the service's public URL is allowed as a WebSocket origin via `RENDER_EXTERNAL_URL`.

1. Push this repository to GitHub.
2. Sign in at https://dashboard.render.com with GitHub, then choose **New → Blueprint**, pick the repository, and click **Apply**.
3. Wait for the first build (about 5–10 minutes), then open the `https://bible-auction-….onrender.com` URL and share it.

Pushes that change `bible-auction/**` redeploy automatically. Free-tier limits to know about:
- The service sleeps after about 15 minutes without traffic. The next visit wakes it in about a minute, and any rooms in progress are lost because live games are held in memory.
- Render's free PostgreSQL expires after 30 days unless upgraded.

### Elsewhere

1. Provision PostgreSQL and create a database.
2. Build and run the backend jar (`./mvnw package`, then `java -jar target/bible-auction-backend-1.0.0.jar`) or `backend/Dockerfile`, with `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, a strong random `JWT_SECRET` and `ALLOWED_ORIGINS` set to your site's origin.
3. Build the frontend (`npm run build`) and serve `dist/` behind a reverse proxy that forwards `/api` and `/ws` (with WebSocket upgrade) to the backend. `frontend/nginx.conf` is a working example. If the API lives on another origin instead, build with `VITE_API_BASE_URL=https://api.example.org` and list the site origin in `ALLOWED_ORIGINS`.
4. Run a single backend instance, or several with sticky sessions (see the scaling note).

`docker compose --profile app up --build` (with `JWT_SECRET` set) runs PostgreSQL, the backend and the nginx-served frontend at http://localhost:8081.
