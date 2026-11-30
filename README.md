# Football Club

A Scala / Play REST API with **real-time match simulation** — manages football clubs, players, and matches, with a live scoreboard that pushes updates over WebSocket.

Built as a hands-on exercise in production-grade Scala: typed actors, Pekko Streams, Quill, and everything that makes Play apps feel like a real service.

---

## What it does

- **Clubs, Players, Matches CRUD** with validation, duplicate protection, and structured error responses
- **Live match simulation** — each match runs as its own Pekko actor, ticks every second, generates goals, ends at minute 90
- **WebSocket live feed** — browser (or any client) subscribes to a match and receives state updates every second
- **Persistence on finish** — when the simulated match ends, the score is written back to MySQL

![live scoreboard demo](docs/demo.gif)  <!-- add a GIF later -->

---

## Tech stack

| Layer | Choice |
|---|---|
| Language | **Scala 2.13** |
| Framework | **Play Framework 3.0** (Pekko-based) |
| Concurrency | **Pekko Typed actors** + **Pekko Streams** |
| Database | **MySQL 8** via HikariCP |
| ORM | **Quill 4** (compile-time SQL) |
| DI | **Guice** |
| Tests | **ScalaTest** + Play test helpers |

---

## Architecture

```
                   HTTP / WebSocket
                         │
                         ▼
                 ┌─────────────────┐
                 │  Controllers    │
                 │  (Play)         │
                 └───────┬─────────┘
                         │
         ┌───────────────┼──────────────────┐
         ▼               ▼                  ▼
  ┌─────────────┐  ┌────────────┐   ┌───────────────────┐
  │ Repositories│  │ Services   │   │ MatchSimulator    │
  │ (Quill)     │  │ (actor     │   │ Service           │
  └──────┬──────┘  │  wrappers) │   │ (one actor per    │
         │        └────┬───────┘   │  active match)    │
         ▼             │           └─────────┬─────────┘
       MySQL           │                     │
                       ▼                     ▼
              ┌─────────────┐        ┌───────────────────┐
              │ Actors      │        │ MatchSimulator    │
              │ (Pekko      │        │ Actor             │
              │  Typed)     │        │ scheduled →       │
              └─────────────┘        │ inProgress →      │
                                     │ finished          │
                                     └───────────────────┘
```

**Actors used:**
- `NotificationActor` — fire-and-forget event log for match creation
- `CounterActor` — in-memory count of matches created, queried via ask pattern
- `TickerActor` — background heartbeat demo (`Behaviors.withTimers`)
- `MatchSimulatorActor` — stateful 3-phase state machine, one spawned per match

---

## Running

### Option A — Docker (one command, zero setup)

```bash
sbt docker:publishLocal   # builds the app image (once)
docker-compose up         # starts MySQL + the app
```

That's it. MySQL is seeded automatically, migrations run on the first HTTP request, app listens on port 9000.

### Option B — Local (sbt + a running MySQL)

**Prerequisites:** Java 17, sbt 1.x, MySQL 8.

```sql
CREATE DATABASE football_club;
CREATE USER 'tdp_user'@'localhost' IDENTIFIED BY 'tdp_passwd';
GRANT ALL PRIVILEGES ON football_club.* TO 'tdp_user'@'localhost';
```

```bash
sbt run
```

### Open

- API root: http://localhost:9000
- Live scoreboard demo: http://localhost:9000/assets/live.html?id=1

---

## API overview

### Clubs

```bash
# Create
curl -X POST http://localhost:9000/api/clubs/create \
  -H "Content-Type: application/json" \
  -d '{"name":"Chelsea","city":"London","foundedYear":1905,"stadium":"Stamford Bridge"}'

# List
curl http://localhost:9000/api/clubs

# Get
curl http://localhost:9000/api/clubs/1

# With all its players
curl http://localhost:9000/api/clubs/getWithPlayers/1
```

### Players

```bash
curl -X POST http://localhost:9000/api/players/create \
  -H "Content-Type: application/json" \
  -d '{"name":"Palmer","position":"Forward","nationality":"England","age":22,"clubId":1}'

curl http://localhost:9000/api/players/clubs/1
```

### Matches + simulation

```bash
# 1. Create a match (status Scheduled, no score)
curl -X POST http://localhost:9000/api/matches/create \
  -H "Content-Type: application/json" \
  -d '{
    "homeClubId":1,
    "awayClubId":2,
    "scheduledAt":"2027-02-01T15:00:00Z",
    "venue":"Wembley",
    "status":"Scheduled",
    "homeScore":null,"awayScore":null
  }'

# 2. Start the simulation (spawns a MatchSimulatorActor)
curl -X POST http://localhost:9000/api/matches/1/start

# 3. Poll the current state
curl http://localhost:9000/api/matches/1/live
# → {"minute":23,"homeScore":1,"awayScore":0,"status":"InProgress"}

# 4. Count all matches created (asks CounterActor)
curl http://localhost:9000/api/matches/count
# → {"count":5}
```

### WebSocket — live feed

```
ws://localhost:9000/api/matches/:id/live-ws
```

- Client receives one JSON `LiveState` per second
- Stream auto-closes when match status becomes `Finished`

**Browser demo:** open `http://localhost:9000/assets/live.html?id=1` after starting a match.

---

## Validation and errors

All controllers use a common pattern:

- **Sealed trait errors** per entity (`PlayerError`, `ClubError`, `MatchError`) — compiler-enforced exhaustive handling
- **`Either[Error, T]` validation** for pure sync checks
- **`Future[Option[T]]`** for DB-dependent checks (club exists, duplicate)
- **JSON error responses** always have the shape `{"error":"..."}`

Two-layer duplicate defense — DB-level `UNIQUE` constraints **plus** app-level checks for clean `400 Bad Request` messages instead of `500` stack traces.

---

## Project layout

```
app/
├── actors/
│   ├── NotificationActor.scala         fire-and-forget notifications
│   ├── CounterActor.scala              stateful counter, ask pattern
│   ├── TickerActor.scala               timer demo
│   └── MatchSimulatorActor.scala       live match state machine
├── controllers/
│   ├── ClubController.scala
│   ├── PlayerController.scala
│   └── MatchController.scala           CRUD + /start + /live + WebSocket
├── models/                             case classes + JSON formats
├── repositories/                       Quill repositories
├── services/                           plain-method wrappers around actors
└── Module.scala                        Guice bindings (eager singletons)
conf/
├── routes
├── application.conf
├── logback.xml
└── evolutions/default/                 schema migrations
public/
└── live.html                           WebSocket scoreboard demo
test/
├── controllers/
│   ├── ClubRepositorySpec.scala
│   └── HomeControllerSpec.scala
└── services/
    └── MatchSimulatorServiceSpec.scala GuiceOneAppPerSuite spec
```

---

## Running tests

```bash
sbt test
```

Runs the full suite. Tests use `GuiceOneAppPerSuite` and don't need network access beyond MySQL.

---

## Design notes

### Why actors here?

Most of the CRUD is plain Play + Quill — no actor needed. But a **live match** is naturally stateful and long-lived:

- Match state (minute, scores) lives in memory while simulating
- One actor per match keeps state isolated
- Timer-driven ticks via `Behaviors.withTimers`
- Transitions via the "return a new behavior" pattern (immutable state)

### Why Pekko Streams for the WebSocket?

The WebSocket endpoint produces a stream of JSON strings using `Source.tick` → `mapAsync` → `collect` → `takeWhile` → `map`. The `takeWhileInclusive` closes the stream cleanly when the match hits `Finished`. Each connected client gets its own stream; they all query the same actor.

### Persistence trade-off

The actor holds `LiveState` in memory. If the JVM restarts mid-match, in-flight state is lost (acceptable for a simulator). When a match reaches minute 90, the actor calls `matchRepo.updateScore(...)` — fire-and-forget — to persist the final score.

---

## Possible next steps

- **JWT auth** on destructive endpoints
- **Docker Compose** bundling MySQL + app
- **Pekko Streams CSV import** for players
- **Kafka publisher** for `MatchFinished` events
- **Pekko Persistence** so actor state survives restarts

---

## License

Personal learning project — no license attached.
