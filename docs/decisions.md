# QUITTERS (match-me web): project decisions

Everything below is a decision the whole team builds on before starting the task sheet, so nobody has to wait for a meeting. If something here is wrong, change it in this file first and tell the others, then change the code.

---

## 0. Quick summary

| Topic | Decision |
|---|---|
| Product | **QUITTERS**: find an accountability buddy to break a bad habit, or a mentor who already beat it (idea: Joosep) |
| Backend | Java 25, Spring Boot 4, Maven wrapper (`./mvnw`) (brief: Coding Fundamentals language) |
| Frontend | React + TypeScript + Vite |
| Database | PostgreSQL 16 with PostGIS extension, run with Docker Compose |
| Schema | Flyway migrations (SQL files), not Hibernate auto-create |
| Auth | BCrypt (salted) + stateless JWT |
| Real-time | Spring WebSocket + STOMP, **no SockJS** (SockJS can fall back to polling) |
| Bio data points | 6 scored fields, all from fixed option lists (no free text matching) |
| Looking for | What I'm struggling with (need) vs habits I've already beaten (offer) |
| Location | City list (required) + browser GPS and max radius (extra) |
| Matching | Hard filters, then symmetric score 0 to 100, minimum 40, max 10 results |
| Seed | Separate command, choose how many users, 120 by default |

---

## 1. Product

**QUITTERS** connects people who want to break a bad habit (doomscrolling, couch potatoing, fridge staring...). You match with:
- a **peer** who fights the same habit (accountability buddy), or
- a **mentor** who already beat the habit you are struggling with,
- and ideally someone who wants to do the same thing **instead** (jigsaw puzzles, ice swimming, karaoke...).

Why this theme:
- Every data point is a fixed list, so matching is easy to explain and defend.
- "Looking for" has a natural Mars/Venus pair: what I **need** (my struggles) meets what someone else **offers** (habits they beat).
- Chat is the heart of the app (check-ins), so the chat requirement fits naturally.
- Location has a real reason: meet up for karaoke or hit the gym together.

**Scope:** the brief asks for matching, connections and chat. No habit tracker, streaks or reminders. If we want one, it is a bonus behind a flag (section 13).

**Keep habits light:** bios are visible to recommended users, so the lists contain everyday habits only. No health, addiction or very personal items.

---

## 2. Profile and bio fields

The brief separates **profile** ("about me" info, `/users/{id}/profile`) from **bio** (data used for recommendations, `/users/{id}/bio`). We follow that split exactly.

### 2.1 Basic user data (`/users/{id}`)

| Field | Type | Rules |
|---|---|---|
| `name` | text | Display name, 2 to 30 chars, required, **editable any time** |
| picture | image | Optional. JPG or PNG, max 5 MB. No picture → frontend shows **👤** |

### 2.2 Profile (`/users/{id}/profile`), shown but not scored

| Field | Type | Rules |
|---|---|---|
| `aboutMe` | text | Optional, max 500 chars |
| `myGoal` | text | Optional, max 200 chars, in your own words (e.g. "Phone out of the bedroom by 23:00") |

### 2.3 Bio (`/users/{id}/bio`), used for recommendations

All values come from **fixed lists** shown as chips or dropdowns. This avoids the "rock" vs "rock music" problem that free text matching has.

**Habit list** (used by `struggles` and `beaten`):
`DOOMSCROLLING`, `BINGE_WATCHING`, `IMPULSE_SHOPPING`, `SUGAR_SNACKING`, `GAMING_MARATHONS`, `PROCRASTINATION`, `COFFEE_OVERLOAD`, `TAB_HOARDING`, `FRIDGE_STARING`, `SINK_JENGA`, `COUCH_POTATOING`, `NAIL_BITING`

**Instead list:**
`SCUBA_DIVING`, `HOT_YOGA`, `ORIGAMI`, `AIR_GUITAR`, `GYM`, `ICE_SWIMMING`, `BEEKEEPING`, `KARAOKE`, `SMOKE_SAUNA`, `BONSAI`, `MEDITATION`, `JIGSAW_PUZZLES`, `KNITTING`, `LEGO_BUILDING`

| # | Field | UI label | Type | Options |
|---|---|---|---|---|
| 1 | `struggles` | What I'm struggling with | multi, **1 to 3**, required | habit list |
| 2 | `beaten` | Habits I've already beaten | multi, **0 to 12**, optional | habit list, cannot repeat a habit from `struggles` |
| 3 | `instead` | What I'd like to do instead | multi, **1 to 5**, required | instead list |
| 4 | `chronotype` | Morning or night person? | single, required | `EARLY_BIRD`, `NIGHT_OWL`, `FLEXIBLE` |
| 5 | `checkInStyles` | How I like to check in | multi, 1+, required | `DAILY_TEXTS`, `WEEKLY_CALL`, `CO_WORKING_SESSIONS` |
| 6 | `tone` | Accountability tone | single, required | `GENTLE_CHEERLEADER`, `STRICT_DRILL_SERGEANT`, `EITHER_WORKS` |
| + | `city` | City | single, required | see section 4 |

That is **6 biographical data points** (brief minimum is 5) plus location.

`beaten` is optional so newcomers are not forced to claim something. It is what makes someone a mentor.

Display labels (e.g. `COUCH_POTATOING` → "Couch potatoing") live only in the frontend, in one shared file.

### 2.4 When is a profile "complete"?

Complete = `name`, `city`, 1 to 3 `struggles`, 1 to 5 `instead`, `chronotype`, at least 1 `checkInStyles`, `tone`.

`aboutMe`, `myGoal`, `beaten` and picture are optional.

Until complete:
- the user cannot get recommendations or send/accept connection requests (backend returns **403** with `{"error":"PROFILE_INCOMPLETE"}`, frontend sends the user to the profile page),
- the user is **never** recommended to anyone.

---

## 3. "Looking for" compatibility

The brief's Mars/Venus example, in QUITTERS terms:

| Brief idea | QUITTERS |
|---|---|
| What I offer | **Habits I've already beaten** (what I can help with) |
| What I'm looking for | **What I'm struggling with** |
| Shared interests | **What I'd like to do instead** |

Two people are compatible if **at least one** is true:

- **Mentor link:** something I struggle with is something they beat, **or the other way around**.
- **Peer link:** we struggle with at least one same habit.

If neither is true they have nothing to help each other with, so they are never matched (hard filter 4 in section 5).

---

## 4. Location

### 4.1 Base requirement: city list

Every user picks one city. This was the first location rule: matches only within the **same city**. Since the proximity extra (4.2, PR #30) the city centre is the default location and matching uses the radius instead; the city is still required and shown.

Cities (each stored with its centre coordinates, needed for 4.2):

| City | Lat | Lng |
|---|---|---|
| Tallinn | 59.4370 | 24.7536 |
| Tartu | 58.3776 | 26.7290 |
| Narva | 59.3797 | 28.1791 |
| Pärnu | 58.3859 | 24.4971 |
| Kohtla-Järve | 59.3986 | 27.2731 |
| Jõhvi | 59.3592 | 27.4211 |
| Viljandi | 58.3639 | 25.5900 |
| Rakvere | 59.3464 | 26.3558 |
| Haapsalu | 58.9431 | 23.5414 |
| Kuressaare | 58.2481 | 22.5039 |

### 4.2 Extra: proximity

- Profile page has **"Use my current location"** (browser Geolocation API). Coordinates are stored on the user.
- If the user never shares GPS, their coordinates are the **centre of their city**.
- Profile has **max radius** in km: 5 to 200, default 25.
- Filter: `distance(A, B) <= min(radiusA, radiusB)`. Using the smaller radius keeps the match mutual: nobody is recommended to someone who lives further than they want to travel.
- Implementation: PostGIS `geography(Point, 4326)` column with a **GiST index**, filter with `ST_DWithin`. This is the "specialized geospatial" approach the brief suggests, and it is still PostgreSQL.
- When proximity is active, it **replaces** the same-city rule (brief: "instead of a simple list"). City is still required and still shown.
- Coordinates and radius are **private**: never returned for other users.

Build order: 4.1 first (same city), then 4.2. **Done in PR #30: 4.2 is live and has replaced the same-city rule.**

---

## 5. Recommendation algorithm

### 5.1 Step 1: candidates (hard filters)

A candidate must pass **all** of these:

1. Not me.
2. Profile complete.
3. Location: within the mutual radius (4.2). Before the extra this was same city (4.1).
4. Mentor link or peer link (section 3).
5. No dismissal **in either direction** (if either user dismissed the other, neither sees the other again).
6. No pending request and no connection **in either direction** (they already appear in Requests / Connections).

### 5.2 Step 2: score from 0 to 100

Based on Joosep's weights (mentor 35, shared struggle 25, shared "instead" 25, practical fit 15).

| Part | Weight | Similarity (0 to 1) |
|---|---|---|
| Mentor match | 35 | `max(|A.struggles ∩ B.beaten| / |A.struggles|, |B.struggles ∩ A.beaten| / |B.struggles|)` |
| Shared struggle | 25 | `|A.struggles ∩ B.struggles| / min(|A.struggles|, |B.struggles|)` |
| Shared "instead" | 25 | `|A.instead ∩ B.instead| / min(|A.instead|, |B.instead|)` |
| Chronotype | 6 | same, or either is `FLEXIBLE` = 1; early bird + night owl = 0 |
| Check-in style | 5 | `shared / min(sizeA, sizeB)` |
| Tone | 4 | same, or either is `EITHER_WORKS` = 1; otherwise 0 |

`score = sum(weight × similarity)`, rounded to 1 decimal.

- **Mentor match** is the strongest part: they have been where I am. It is the fraction of my struggles they already beat, taken in whichever direction is higher.
- **"shared / min size"** for lists: if all my items are inside yours, that is a perfect match for me, even if you picked more.
- **Distance** is part of Joosep's practical fit, but we use it as a hard filter instead (step 1), because the brief says an impractically far match is not suitable at all.

**Every part is symmetric**, so `score(A, B) == score(B, A)`. If A is recommended to B, B is also eligible for A. (The reviewed project listed one-sided matching as a known limitation; we avoid it.)

Weights are the same for everybody.

### 5.3 Step 3: avoid weak matches

- Keep only `score >= 40`.
- Meaning: passing the hard filters only proves there is *some* habit link. 40 points needs a real link (e.g. a mentor for most of my struggles, or a shared struggle plus shared "instead" activities).
- The threshold is one constant (`MIN_SCORE`) in one place, so we can tune it after seeding if needed.

### 5.4 Step 4: order and cap

- Sort by score, highest first. Tie → lower user id first (stable order, easy to test).
- Return at most **10**.
- Recomputed live on every request, so dismissing one person makes room for the next.

### 5.5 Worked examples (use these in the review)

All in Tallinn.

| | Struggles | Beaten | Instead | Chronotype | Check-in | Tone |
|---|---|---|---|---|---|---|
| **Mia** | Doomscrolling, Couch potatoing | | Jigsaw puzzles, Ice swimming | Early bird | Daily texts | Gentle |
| **Jonas** | Procrastination | Doomscrolling, Couch potatoing | Jigsaw puzzles, Lego building | Early bird | Daily texts, Weekly call | Strict |
| **Sara** | Doomscrolling, Sugar snacking | | Jigsaw puzzles, Ice swimming, Knitting | Flexible | Daily texts | Gentle |
| **Lena** | Couch potatoing, Procrastination, Coffee overload | | Gym | Night owl | Weekly call | Strict |
| **Tom** | Gaming marathons | Fridge staring | Gym | Night owl | Weekly call | Strict |

**Mentor match: Mia + Jonas = 58.5 → recommended**

| Part | Calculation | Points |
|---|---|---|
| Mentor | Mia's 2 struggles are both beaten by Jonas: 2/2 = 1 | 35 |
| Shared struggle | none | 0 |
| Instead | Jigsaw puzzles: 1 / min(2,2) = 0.5 | 12.5 |
| Chronotype | both early birds | 6 |
| Check-in | Daily texts: 1 / min(1,2) = 1 | 5 |
| Tone | gentle vs strict | 0 |

**Peer match: Mia + Sara = 52.5 → recommended**

| Part | Calculation | Points |
|---|---|---|
| Mentor | nobody has beaten anything | 0 |
| Shared struggle | Doomscrolling: 1 / min(2,2) = 0.5 | 12.5 |
| Instead | Jigsaw puzzles, Ice swimming: 2 / min(2,3) = 1 | 25 |
| Chronotype | Sara is flexible | 6 |
| Check-in | Daily texts | 5 |
| Tone | both gentle | 4 |

**Weak match: Mia + Lena = 12.5 → not recommended.** They pass the hard filters (both struggle with Couch potatoing), but share nothing else: different "instead", early bird vs night owl, different check-in and tone. Shows that `MIN_SCORE` works.

**No link: Mia + Tom → removed by hard filter 4.** No shared struggle, and neither beat what the other struggles with.

**Too far: Erik** has the same bio as Jonas but lives in Tartu, about 160 km away → not recommended to Mia (location filter, default radius 25 km).

---

## 6. Profile visibility and privacy

User X can see Y's `/users/{id}`, `/profile`, `/bio`, picture and online status **only if**:

1. Y is in X's **current top 10** recommendations (computed live), or
2. there is a **pending request** between them, in either direction, or
3. they are **connected**.

Otherwise: **404**, exactly the same response as a user that does not exist. Implemented in **one** service method (`AccessService.canView(viewerId, targetId)`) used by every endpoint.

Other rules:
- **Email** is only returned to its owner, by `GET /me/account`. No other response contains it.
- No endpoint returns password hashes or tokens, except login/register returning the user's own JWT.
- Profiles are not searchable: there is no search or "list all users" endpoint.
- Coordinates and max radius are never returned for other users.
- Ids are numeric, but guessing them gives nothing: every non-visible id is a 404.

---

## 7. Connections

| Action | Result |
|---|---|
| A sends request to B | Only if B is currently recommended to A. Creates `PENDING` (A → B). |
| B already sent a request to A, then A sends one to B | Auto-accept → `ACCEPTED`. |
| B accepts | `ACCEPTED`. They can chat. |
| A sends again (or is already connected) | Nothing changes, still `204`. |
| B dismisses (declines) | Request deleted + dismissal (B → A). They never see each other again. |
| A or B disconnects | Connection deleted + dismissal by the one who disconnected. They are not recommended to each other again, and the chat is no longer accessible (404) because they are not connected. Messages stay in the database. |

Dismissing a request and disconnecting also delete any stored recommendation between the two, so from that moment neither can open the other's profile (404).

Requests list (`GET /connection-requests`) returns ids of users who sent **me** a pending request, newest first. Each id can be opened as a profile (visibility rule 2).

---

## 8. Chat and real-time

### 8.1 Rules

- One chat per pair (unique on the pair). Created the first time someone opens "Chat" on a connected user's profile; later opens resume it.
- Only connected users can open, read or send.
- Messages: 1 to 1000 chars, stored with `createdAt`. Each message shows date and time in the chat view.
- History is **cursor-paginated**: newest first, 30 per page (max 50). `before=<messageId>` loads older messages.
- Unread = messages sent to me with `readAt` null. Opening a chat marks its messages as read.
- Chat list is sorted by last message time, newest first.

### 8.2 Transport

- Spring WebSocket with STOMP, endpoint `/ws`, **plain WebSocket only, no SockJS**.
- JWT is sent in the STOMP `CONNECT` frame header `Authorization: Bearer <token>` (not in the URL), checked by a channel interceptor.
- Sending a message is a REST call (`POST /chats/{chatId}/messages`), easy to test. The server saves it, then pushes events.

### 8.3 Server → client events

| Destination | Payload | Used for |
|---|---|---|
| `/user/queue/messages` | message | Append to the open chat instantly |
| `/user/queue/chats` | `{chatId, lastMessageAt, preview, unreadCount}` | Reorder chat list + update badge |
| `/user/queue/unread` | `{total}` | Unread icon in the navbar |
| `/user/queue/typing` | `{chatId, userId, typing}` | Extra: 💬 indicator |
| `/user/queue/presence` | `{id, online}` (same shape as `GET /users/{id}/presence`) | Extra: online dot |

### 8.4 Extras

- **Online:** count open WebSocket sessions per user (several tabs = still online, closing one tab doesn't flicker). Online status is visible to anyone who can see the profile (section 6): the page loads it from `GET /users/{id}/presence`, and live changes are pushed to everyone who can see that user (recommended, pending request or connected, same rule as section 6). On by default, switched off with `app.online-status` (env `ONLINE_STATUS=false`).
- **Typing:** client sends to `/app/typing` `{chatId}` at most once every 2 s while typing, and `{chatId, typing: false}` when the input is cleared or the message is sent. The other user in the chat gets `{chatId, userId, typing}` on `/user/queue/typing`; someone outside the chat, or no longer connected, pushes nothing. Recipient hides 💬 after 3 s without a new event, or immediately when the message arrives. On by default, switched off with `app.typing-indicator` (env `TYPING_INDICATOR=false`).

---

## 9. API contract

All endpoints except `/auth/**` need `Authorization: Bearer <jwt>`. Errors are JSON: `{"error": "CODE", "message": "human text"}`.

| Status | `error` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | `@Valid` failed (wrong format, too short, too long) |
| 400 | `PASSWORD_TOO_LONG` | password over 72 bytes (bcrypt limit; accents use 2 bytes) |
| 401 | `UNAUTHORIZED` | no or invalid token, or wrong email/password on login |
| 403 | `PROFILE_INCOMPLETE` | section 2.4 |
| 404 | `NOT_FOUND` | missing, or not visible to you (section 6) |
| 409 | `EMAIL_TAKEN` | register with an email that already exists |

### 9.1 Required by the brief (do not add or rename fields without telling the team)

| Method | Path | Response |
|---|---|---|
| GET | `/users/{id}` | `{id, name, pictureUrl}`; `pictureUrl` is `null` when no picture |
| GET | `/users/{id}/profile` | `{id, aboutMe, myGoal}` |
| GET | `/users/{id}/bio` | `{id, city, struggles, beaten, instead, chronotype, checkInStyles, tone}` |
| GET | `/me` | same as `/users/{id}` for me |
| GET | `/me/profile` | same as `/users/{id}/profile` for me |
| GET | `/me/bio` | same as `/users/{id}/bio` for me |
| GET | `/recommendations` | `[{id}]`, max 10, best first |
| GET | `/connections` | `[{id}]` |

### 9.2 Application endpoints (our choice)

| Method | Path | Notes |
|---|---|---|
| POST | `/auth/register` | `{email, password}` → `201 {token}`. Email unique (case-insensitive), password 8 to 72 chars |
| POST | `/auth/login` | `{email, password}` → `{token}`. Wrong email or password → same `401` |
| GET | `/me/account` | `{id, email, profileComplete}` (only place with the email) |
| PUT | `/me` | `{name}` |
| PUT | `/me/profile` | `{aboutMe, myGoal}` |
| PUT | `/me/bio` | full bio object |
| GET/PUT | `/me/location` | `{latitude, longitude, maxRadiusKm}` (extra). GET resolves city-centre fallback; `?gpsOnly=true` returns saved GPS preferences (null coordinates if absent). PUT null coordinates clears GPS. |
| POST | `/me/picture` | multipart `file`. Replaces the old one |
| DELETE | `/me/picture` | back to 👤 |
| GET | `/users/{id}/picture` | image bytes, same visibility rule. Frontend loads it with fetch + blob URL (an `<img>` can't send the JWT) |
| GET | `/users/{id}/presence` | `{id, online}` (extra) |
| GET | `/cities` | city list for the dropdown |
| POST | `/recommendations/{id}/dismiss` | `204` |
| POST | `/connection-requests/{id}` | send request to user `id` → `204` |
| GET | `/connection-requests` | `[{id}]` incoming |
| POST | `/connection-requests/{id}/accept` | `204` |
| POST | `/connection-requests/{id}/dismiss` | `204` |
| DELETE | `/connections/{id}` | disconnect → `204` |
| GET | `/chats` | `[{chatId, otherUserId, lastMessageAt, preview, unreadCount}]` newest first |
| POST | `/chats/with/{userId}` | get or create → `{chatId}` |
| GET | `/chats/{chatId}/messages?before=&limit=` | `{messages: [...], hasMore}` |
| POST | `/chats/{chatId}/messages` | `{content}` |
| POST | `/chats/{chatId}/read` | mark as read |
| GET | `/chats/unread` | `{total}` |

Message object: `{id, chatId, senderId, content, createdAt}` (`createdAt` ISO 8601 UTC, frontend shows local time).

---

## 10. Data model (Flyway migrations)

| Table | Columns |
|---|---|
| `users` | `id` bigserial, `email` unique (stored lowercase), `password_hash`, `name`, `created_at` |
| `profiles` | `user_id` PK/FK, `about_me`, `my_goal`, `picture_file` (null = 👤) |
| `bios` | `user_id` PK/FK, `city_id` FK, `struggles` text[], `beaten` text[], `instead` text[], `chronotype`, `check_in_styles` text[], `tone` |
| `cities` | `id`, `name`, `location` geography(Point) |
| `user_locations` | `user_id` PK/FK, `location` geography(Point) + GiST index, `max_radius_km` (extra) |
| `connections` | `id`, `requester_id`, `addressee_id`, `status` (`PENDING`/`ACCEPTED`), `created_at`, unique on the unordered pair |
| `dismissals` | `user_id`, `dismissed_user_id`, `created_at`, PK on both |
| `chats` | `id`, `user_a_id` < `user_b_id` (unique pair), `last_message_at` |
| `messages` | `id`, `chat_id`, `sender_id`, `content`, `created_at`, `read_at`; index on (`chat_id`, `id` desc) |

Migrations in `backend/src/main/resources/db/migration/`:
- `V1__init.sql` (already in the repo): only `CREATE EXTENSION IF NOT EXISTS postgis;`.
- `V2__schema.sql`: all the tables above.
- Later changes go in `V3__...`, `V4__...`. **Never edit a migration after anyone has run it**, or Flyway fails on start (checksum mismatch).

Enums are stored as text and validated in Java enums. Arrays use Postgres `text[]` (mapped in Hibernate 6 with `@JdbcTypeCode(SqlTypes.ARRAY)`, and easy to query with `&&` for "has overlap").

Profile completeness is computed from `bios` (row exists with all required fields), not stored as a flag, so it can never be out of sync.

---

## 11. Architecture and folders

```
web/                          (repo: gitea.kood.tech/matheuspaulocosta/web)
  docker-compose.yml          postgis/postgis:16-3.4 image, port 5433
  README.md
  docs/                       decisions.md (this file), recommendations.md, review.md
  backend/
    pom.xml
    src/main/resources/
      application.yml
      db/migration/V1__init.sql, V2__schema.sql
    src/main/java/com/quitters/
      QuittersApplication.java
      config/                 SecurityConfig, CorsConfig, AppProperties
      exception/              ApiException, ErrorHandler, ErrorResponse
      auth/                   AuthController, AuthService, JwtService, JwtFilter, DTOs
      user/                   UserController (/users), MeController (/me), entities, DTOs
      bio/                    enums, Bio entity, ProfileCompleteness
      picture/                PictureService, PictureController
      location/               City, CityController, LocationService (extra)
      access/                 AccessService (the visibility rule)
      recommendation/         RecommendationService, Scoring, RecommendationController, Dismissal
      connection/             ConnectionService, ConnectionController
      chat/                   ChatService, ChatController, Message, events
      realtime/               WebSocketConfig, StompAuthenticationInterceptor, StompPrincipal,
                              PresenceTracker, PresenceController (extra)
      seed/                   SeedRunner, SeedProfiles
    src/test/java/com/quitters/      tests per package
  frontend/
    src/
      api/                    client.ts (fetch + JWT + 401 → logout)
      context/                AuthContext, RealtimeContext
      realtime/               stomp client
      pages/                  Login, Register, EditProfile, Recommendations, UserProfile,
                              Requests, Connections, Chats, ChatView, NotFound
      components/             Layout (navbar, logout, unread icon), Avatar (👤), UserCard, OnlineDot
      types/                  api.ts (mirrors section 9)
      constants/              labels.ts (enum → display text)
      styles/
```

Backend libs (Spring Boot 4 starters): WebMVC, Security, Data JPA, Validation, WebSocket, Flyway (+ `flyway-database-postgresql`), PostgreSQL driver, jjwt 0.12.6. PostGIS queries as native SQL.

Note: Spring Boot 4 uses Jackson 3, while `jjwt-jackson` uses Jackson 2. Test JWT creation and parsing early in the auth task; if it causes trouble, switch to `jjwt-gson`.
Frontend libs (already installed): React Router, `@stomp/stompjs`. Plain CSS, mobile first, one breakpoint at 768 px (bottom nav on mobile, sidebar on desktop).

Config through `application.yml` with env overrides (defaults work without any env file): `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (32+ bytes) → `app.jwt.secret`, `JWT_EXPIRATION_MINUTES` (1440) → `app.jwt.expiration-minutes`, `UPLOADS_DIR` (`./uploads`) → `app.uploads-dir`, `CORS_ORIGIN` (`http://localhost:5173`) → `app.cors-origin`, `ONLINE_STATUS` (true) → `app.online-status`, `TYPING_INDICATOR` (true) → `app.typing-indicator`, `PORT` (8080).

The root `.env.example` is only a reference: Spring Boot does not read a `.env` file by itself. The frontend `.env` (copied from `frontend/.env.example`) is read by Vite.

The `contextLoads` test starts the whole app, so run `docker compose up -d` before `./mvnw test` or `./mvnw package` (or add `-DskipTests`).

Pictures: validated by actually decoding the image (not by file extension), resized to max 512 px, saved as `<uuid>.png` in `uploads/`.

---

## 12. Seed data and reset

| Command | Result |
|---|---|
| `docker compose down -v && docker compose up -d` | Drop everything (empty database) |
| `./mvnw spring-boot:run` | Start the app. Flyway creates the schema. **No users** |
| `./mvnw spring-boot:run -Dspring-boot.run.arguments="--seed=10"` | Load **10** users, then start |
| `./mvnw spring-boot:run -Dspring-boot.run.arguments="--seed"` | Load **120** users (default), then start |

- Seeding only runs when the `users` table is empty (no duplicates on restart).
- N is the **total**, showcase users included (`--seed=10` = 6 showcase + 4 random).
- Seeded users are always **complete** profiles, spread over the cities (about half in Tallinn so demos have enough matches).
- Accounts: the showcase users by name (below), then `user7@quitters.test` ... `user12@quitters.test`, the proximity demo accounts `near@`, `mutual@`, `far@` and `farbuddy@quitters.test` (with 16 or more users, see proximity-demo.md), then `user17@quitters.test` onward. All use password `Password123!` (documented in README).
- A fixed set of **showcase users** is always created first, so the reviewer can see each rule:
  - `mia@quitters.test` + `jonas@quitters.test`: mentor match (example in 5.5)
  - `sara@quitters.test`: peer match with Mia
  - `lena@quitters.test`: passes the filters but scores too low with Mia
  - `tom@quitters.test`: no habit link with Mia → never recommended to her
  - `erik@quitters.test`: same bio as Jonas but lives in Tartu → not recommended to Mia (until her radius is large enough, extra)
- The seed uses a fixed random seed, so the same command always gives the same users (easy to prepare the review).
- No pictures in seed data (shows 👤).

After seeding, run the "every user gets at least 1 recommendation" check from the tests; if not, adjust the seed mix or `MIN_SCORE`.

---

## 13. Team conventions

- Branch per task: `feature/<short-name>`, PR into `main`, one teammate reviews before merge.
- When you take a task: put your name in **Executor** and set **In Progress** in the sheet. Set **Completed** after merge.
- Keep the API exactly like section 9. If you need to change it, update this file in the same PR.
- Java: one package per feature, controllers thin, logic in services. DTOs for every response (never return entities, so no field leaks by accident).
- Frontend: all API calls go through `api/client.ts`; all types in `types/api.ts`.
- Bonus features go behind a flag (`app.<name>`, e.g. `app.online-status` / `ONLINE_STATUS`) and must not change how the required features work. Online status and typing are on by default so reviewers see them; with the flag false the app behaves as if they were never added.

---

## 14. One-week plan

| Day | Backend | Frontend | Real-time / data |
|---|---|---|---|
| 1 | Project setup, Docker, Flyway schema, auth | Vite app, routing, API client, auth pages | Seed skeleton + showcase users |
| 2 | `/me`, profile, bio, pictures, completeness | Edit profile page, Avatar 👤 | Cities, seed all fields |
| 3 | AccessService, `/users/*`, recommendations | Recommendations page, user profile page | Scoring tests with showcase users |
| 4 | Connections + dismissals | Requests + connections pages | WebSocket + STOMP auth |
| 5 | Chat REST + pagination | Chat list + chat view | Live messages, unread, reorder |
| 6 | Proximity (PostGIS) | Location + radius UI, online dot, 💬 | Presence + typing |
| 7 | Security audit, README | Responsive pass on phone + desktop | Full end-to-end run from a clean database, rehearse review |

Suggested split (pick in the sheet): one person backend core (phases 2 to 8), one person frontend (10, 11), one person real-time + seed + extras (9, 12, 15 to 17). Everyone joins testing and README on day 7.
