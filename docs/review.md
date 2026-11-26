# Review guide

Everything we need on review day: how to prepare, a demo script that walks through every
item of the review checklist, how to explain the code, and the challenges we solved.
Setup details live in the [README](../README.md); the algorithm in
[recommendations.md](recommendations.md); all design decisions in [decisions.md](decisions.md).

## 1. Before the review (10 minutes)

1. Open Docker Desktop and wait for "Engine running".
2. Start with an **empty** database (Part A of the demo needs it). From the repo root:

   ```bash
   docker compose down -v
   docker compose up -d
   cd backend
   ./mvnw spring-boot:run
   ```

   On Windows PowerShell use `.\mvnw.cmd spring-boot:run`. Online status and the typing
   indicator are on by default, no flags needed.
3. In a second terminal: `cd frontend`, `npm install` (first time only), `npm run dev`,
   then open <http://localhost:5173>.
4. Use **two browser windows**: a normal one and a private one (Ctrl+Shift+N), so two
   users can be logged in at the same time.
5. Keep the browser DevTools **Network** tab ready: several checklist items are about what
   the API returns.

All seed accounts use the password `Password123!`.

## 2. Demo script

Every step lists the checklist items it covers. Part A runs on the empty database,
Part B on the seed data.

### Part A: empty system

Use these profiles. Tallinn and Tartu are about 160 km apart, so the two pairs never see
each other (default radius 25 km).

| User | City | Struggling with | Already beaten | Instead | Morning/night | Check-in | Tone |
|---|---|---|---|---|---|---|---|
| Ana | Tallinn | Doomscrolling | | Gym | Early bird | Daily texts | Gentle cheerleader |
| Ben | Tallinn | Nail biting | | Knitting | Night owl | Weekly call | Strict drill sergeant |
| Cara | Tartu | Doomscrolling, Couch potatoing | | Gym, Knitting | Early bird | Daily texts | Gentle cheerleader |
| Dan | Tartu | Procrastination | Doomscrolling, Couch potatoing | Gym, Knitting | Early bird | Daily texts | Gentle cheerleader |

| # | Do | Expect | Checklist |
|---|---|---|---|
| A1 | Register Ana with email and password | Lands on **My profile** with the "Complete your profile" notice. Discover sends you back to the profile | Register; no recommendations until complete |
| A2 | Fill in Ana's profile and save | Notice disappears. Point at the 6 bio fields + city | Minimum 5 bio points; preferences |
| A3 | Open Discover | "No matches right now", no errors | Works with a single user |
| A4 | Upload a photo, change it, remove it | New photo shows at once; Remove brings back 👤 | Picture set, changed, removed |
| A5 | Log out | Back on the login page; Discover now needs a login | Logout |
| A6 | Register Ben (private window), fill his profile | Neither Ana nor Ben sees the other in Discover | Refuses an obviously poor match |
| A7 | Register Cara and Dan, fill their profiles | Each sees the other. Dan has beaten both of Cara's struggles: a mentor match, score 75 | Recommends an obviously good match |
| A8 | As Ana, change her city to Tartu and save | Cara and Dan appear for Ana. Change back to Tallinn: they disappear | Location; only recommendations from their location; can change bio |
| A9 | As Ana, set Maximum distance to 300 | "Choose a whole number from 5 to 200 km", not saved | Preferred distance |

### Part B: seed data

Stop the backend (Ctrl+C), then:

```bash
docker compose down -v
docker compose up -d
cd backend
./mvnw spring-boot:run "-Dspring-boot.run.arguments=--seed"
```

The log says `Loaded 120 complete demo users`. `--seed=N` chooses another number.

| # | Do | Expect | Checklist |
|---|---|---|---|
| B1 | Show the log line, mention `--seed=N` | 120 users loaded, only into an empty database | Fictitious users (minimum 100) |
| B2 | Log in as **mia@quitters.test**, open Discover | 8 cards, best first. Jonas (mentor, 58.5) comes before Sara (peer, 52.5); Near is there although its city is Tartu (see B21); Lena, Tom and Erik are not | Best first; matching logic; poor match refused |
| B3 | Explain Lena, Tom, Erik using the README table | Lena 12.5 is under the minimum of 40; Tom has no habit link; Erik is in Tartu, outside the radius | Matching logic |
| B4 | DevTools → Network → `recommendations` | `[{"id": 2}, …]`: ids only | Recommendations endpoint only ids |
| B5 | Open a card | Profile, bio, "Why you match", Connect / Not for me. Network: `/users/{id}` has `id, name, pictureUrl`, `/profile` has about me, `/bio` has the bio. No email anywhere | Users, profile, bio endpoints; ids in payload; email not shown |
| B6 | In the private window log in as **user8@quitters.test** (Sam 8), open Discover, press **Not for me** on the last card, reload | Exactly 10 cards before and after: more than 10 people match Sam, so a new one fills the free spot. The dismissed person never comes back. Log out afterwards | Max 10; dismiss; not shown again |
| B7 | Connect to Jonas. In the private window log in as **jonas@quitters.test** → Requests | Mia is there. Accept | Requests sent and accepted |
| B8 | Mia connects to Sara; as Sara, **Dismiss** the request | Mia disappears from Sara's requests and they never see each other again | Requests rejected |
| B9 | Connections in both windows; Network → `connections` | Each sees the other; ids only | Connections endpoint only ids |
| B10 | From Jonas's profile press **Chat** | Same conversation from both sides | Chat reachable from profile; same history |
| B11 | Type in one window without sending | "💬 Mia is typing…" in the other; disappears after 3 s or on send | Typing indicator |
| B12 | Send messages both ways | They appear at once, with date and time. Network: one WebSocket (`ws`), no repeated requests | Real time; date and time; no polling |
| B13 | Jonas on another page, Mia sends a message | The unread number appears on **Chats** by itself; it goes away when he opens the chat | Unread icon in real time |
| B14 | Close Jonas's window | Mia sees Jonas go **Offline** (profile and chat header) | Online indicator |
| B15 | Start a second chat, write in the older one | The chat list puts the most recently active chat first | Chats ordered by activity |
| B16 | Paste 35+ messages, reopen the chat | 30 shown, **Load older messages** loads the rest. Network: `?before=` | Paginated history |
| B17 | As Mia, open <http://localhost:5173/users/5> (Tom, not a match) and <http://localhost:5173/users/999999> | Same "Page not found"; Network shows the same 404 body for both | 404 for missing and not allowed |
| B18 | Mia disconnects from Jonas (on his profile) | Confirmation, Jonas leaves Connections, the chat closes, his profile is a 404 | Disconnect; chat only when connected; profile visibility |
| B19 | Logged in as Mia, paste the console snippet from section 2.1 | `true` three times: `/me`, `/me/profile` and `/me/bio` equal `/users/1`, `/users/1/profile` and `/users/1/bio` | `/me` shortcuts |
| B20 | DevTools device toolbar (phone size) | Bottom navigation, nothing wider than the screen, chat input above the nav | Responsive |
| B21 | Proximity: follow [proximity-demo.md](proximity-demo.md) steps 1 to 5 | Near (Tartu bio, 8 km away) appears; Far appears at 50 km; Mutual needs both radii | Proximity extra |

### 2.1 API checks from the browser console

Logged in as Mia, open DevTools → Console on <http://localhost:5173> and paste:

```js
const h = { Authorization: 'Bearer ' + localStorage.getItem('quitters.token') }
const get = async (p) => (await fetch('http://localhost:8080' + p, { headers: h })).text()
for (const [a, b] of [['/me', '/users/1'], ['/me/profile', '/users/1/profile'], ['/me/bio', '/users/1/bio']])
  console.log(a, 'same as', b, (await get(a)) === (await get(b)))
console.log('recommendations', await get('/recommendations'))
console.log('connections', await get('/connections'))
console.log('Tom (not allowed)', await get('/users/5'), '| missing', await get('/users/999999'))
console.log('email anywhere about Jonas?', /@/.test((await get('/users/2')) + (await get('/users/2/profile')) + (await get('/users/2/bio'))))
console.log('my own email', await get('/me/account'))
```

Expected: `true` three times, lists with only `id`s, the same 404 body twice, `false` for the
email check, and Mia's own email only in `/me/account`.

Who can see a profile (B5, B7, B17, B18): someone in my current recommendations, someone
with a pending request in either direction, or a connection. Anyone else gets a 404 that
looks exactly like a missing user.

## 3. Explaining the code

### Stack

| Part | Choice | Why |
|---|---|---|
| Backend | Java 25, Spring Boot 4, Maven | Java is the Coding Fundamentals language |
| Database | PostgreSQL 16 + PostGIS, Flyway migrations | Required database; PostGIS for distances |
| Frontend | React 19, TypeScript, Vite, React Router, plain CSS | Required React + TypeScript |
| Real time | STOMP over a plain WebSocket at `/ws` (`@stomp/stompjs`) | Push, no polling |
| Auth | JWT (stateless), BCrypt passwords | Token in `Authorization: Bearer` and in the STOMP CONNECT frame |

### Where each requirement lives

Backend paths are under `backend/src/main/java/com/quitters/`, frontend under `frontend/src/`.

| Requirement | Backend | Frontend |
|---|---|---|
| Register, login, JWT | `auth/` | `context/AuthProvider.tsx`, `pages/LoginPage.tsx`, `pages/RegisterPage.tsx` |
| Profile, bio, picture | `user/`, `profile/`, `bio/`, `picture/` | `pages/EditProfilePage.tsx`, `components/ProfilePictureField.tsx` |
| Profile complete check | `bio/ProfileCompleteness.java` | `components/RouteGuards.tsx` |
| Who can see whom | `access/AccessService.java` | 404 → `pages/NotFoundPage` |
| Recommendations | `recommendation/` (`Scoring`, `RecommendationService`, `RecommendationCheck`, `Dismissals`) | `pages/RecommendationsPage.tsx`, `utils/matchReasons.ts` |
| Requests, connections | `connection/` | `pages/RequestsPage.tsx`, `pages/ConnectionsPage.tsx` |
| Chat | `chat/` | `pages/ChatsPage.tsx`, `pages/ChatViewPage.tsx` |
| Real time, online, typing | `realtime/`, `chat/ChatEvents.java`, `chat/TypingController.java` | `context/RealtimeProvider.tsx`, `components/OnlineStatus.tsx` |
| Location, proximity | `location/`, `bio/BioRepository.findWithinMutualRadius` | Location section of `EditProfilePage.tsx` |
| Seed | `seed/SeedRunner.java`, `seed/SeedProfiles.java` | |
| Errors | `exception/` (same `{error, message}` JSON everywhere) | `utils/errors.ts` |

### Design points worth saying out loud

- **The bio is fixed lists, not free text.** "Struggling with" is what I look for, "already
  beaten" is what I offer, "instead" is shared interests. Fixed lists avoid the "rock" vs
  "rock music" problem when matching.
- **Two kinds of match.** Mentor (they beat what I struggle with) and peer (we struggle with
  the same thing). No link means nothing to help with, so no match at all.
- **Score 0 to 100, symmetric.** Mentor 35, shared struggle 25, shared "instead" 25,
  chronotype 6, check-in 5, tone 4. Under 40 is dropped. Symmetric means if A sees B, B is
  eligible to see A.
- **Distance is a hard filter, not a score part.** A great match 160 km away is not useful.
- **The recommendations table is the access list.** The stored top 10 decides whose profile
  I may open and who I may send a request to, and `RecommendationCheck` re-checks that the
  pair still matches before trusting it.
- **404, never 403, for other users.** A bad actor cannot tell "does not exist" from "not
  allowed".
- **One chat per pair**, enforced by a unique constraint (`OpenChatRaceTest`).
- **Pushes go out after the database commit**, so nobody receives a message that could still
  be rolled back.
- **Online status counts sessions per user**, so closing one of two tabs does not flicker
  to offline.
- **Online status and typing are behind flags** (`ONLINE_STATUS`, `TYPING_INDICATOR`), on by
  default. With a flag off the controllers do not exist and the app works as if they were
  never added.

### Tests

225 backend tests (`./mvnw verify`, needs the database running), including the race
condition tests below. Frontend: `npm run lint` and `npm run build` (type check).

## 4. Challenges and how we solved them

| Challenge | What went wrong (or could) | Solution |
|---|---|---|
| A dismissed person coming back | A refresh that had already read the old state could save it after a dismissal | Every change about a pair locks both users, lower id first, so it cannot deadlock. `DismissRaceTest`, `RecommendationRaceTest` (PR #23) |
| Stale access | My stored list only refreshes when I open Discover; in between the other person may change city or bio | `RecommendationCheck` re-checks the pair before allowing a profile view or request (PR #27) |
| Proximity vs the access check | After adding the radius, a nearby user from another city showed in Discover but their profile was a 404 | The access check uses the same mutual-radius rule as Discover (PR #30), with a test for the cross-city case |
| Two requests at the same time | A→B and B→A sent at once could create two rows | Pair locking; a request in both directions connects automatically (`MutualRequestRaceTest`) |
| Real-time auth | Browsers cannot send headers on a WebSocket handshake | The JWT goes in the STOMP CONNECT frame; every user only gets their own `/user/queue/...` |
| Pictures and JWT | An `<img>` cannot send the Authorization header | The frontend fetches the picture and shows it as a blob URL; a `?v=` after a change makes the new picture load at once (PR #37) |
| Changing the habit lists after launch | Renaming options would break saved bios | Flyway migration V5 maps every old value to one new value (PR #34) |
| Flags and tests | With the extras on, the "disabled" tests failed | Those tests switch their flag off themselves (PR #35), then the default became on (PR #38) |
| Working in parallel | Frontend started before the backend endpoints existed | API contract in `decisions.md` section 9, and a mock backend (`VITE_USE_MOCKS=true`) for the frontend |

## 5. Questions the reviewer may ask

- **Why is Lena not recommended to Mia?** They share a habit link, but the score is 12.5,
  under the minimum of 40.
- **Why does Near appear for Mia even though Near's city is Tartu?** Near shared a GPS
  position 8 km from Tallinn centre; GPS beats the city centre, and 8 km is inside both radii.
- **What happens to the chat after a disconnect?** Access is denied immediately; the
  messages stay in the database. Both users dismiss each other, so they never meet again.
- **Can I search for users?** No. There is no endpoint that lists users; you only reach
  people through recommendations, requests and connections.
- **Where is the email shown?** Only to its owner (`GET /me/account`). It is never in any
  response about another user.
- **How do you know the realtime is not polling?** DevTools → Network shows one WebSocket
  and no repeating requests; the code subscribes to `/user/queue/messages`, `chats`,
  `unread`, `presence` and `typing`.
- **What if two tabs refresh Discover at once?** The user row is locked, so they take turns
  and one list is stored (`RecommendationRaceTest`).

## 6. Who built what

| Area | Owner |
|---|---|
| Project setup, server foundation (config, CORS, errors, security), auth and JWT, profile visibility rule, recommendation engine and its docs, connections, real-time chat server, socket security audit, backend tests, online status and typing backend, feature flags | Joosep |
| Database schema and migrations, profile, bio and picture endpoints, users endpoints and 404s, seed loader, security review (SQL, data leaks, uploads), proximity extra, README, final checks | Lolita |
| Frontend: foundation (API client, auth, routes, layout), all pages, chat UI, real-time client, online and typing UI, responsive layout, end-to-end test, this review guide | Matheus |
