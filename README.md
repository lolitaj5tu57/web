# <img src="frontend/public/favicon.svg" width="36" height="36" alt="QUITTERS logo"> QUITTERS

![Java](https://img.shields.io/badge/Backend-Java%2025-orange) ![Spring
Boot](https://img.shields.io/badge/Framework-Spring%20Boot%204-brightgreen)
![React](https://img.shields.io/badge/Frontend-React%20%2B%20TypeScript-blue)
![PostgreSQL](https://img.shields.io/badge/Database-PostgreSQL%2016-blue)
![PostGIS](https://img.shields.io/badge/Geospatial-PostGIS-green)
![Status](https://img.shields.io/badge/Status-Completed-success)

**QUITTERS** is a match-me application that connects people who want to
break everyday bad habits --- such as doomscrolling, procrastination or
couch potatoing --- with peers who share the same struggle and mentors
who have already overcome it.

The app helps people find an accountability partner, build healthier
routines together and stay connected through private chat.

------------------------------------------------------------------------

## 🚀 Features

-   **Peer matching** --- find people who are working on the same habit.
-   **Mentor matching** --- connect with people who have already beaten
    a habit you are struggling with.
-   **Compatibility-based recommendations** --- rank candidates using
    six profile and bio attributes.
-   **Location-based matching** --- use GPS coordinates or a selected
    city's centre and configure a search radius.
-   **Profiles and pictures** --- create a personal profile with an
    optional profile picture.
-   **Connections** --- send, accept, dismiss and remove connection
    requests.
-   **Private chat** --- exchange messages with accepted connections,
    with message history and unread counts.
-   **Real-time messaging** --- receive new messages and chat-list
    updates through WebSocket/STOMP.
-   **Online presence** --- see whether a visible user is online.
-   **Typing indicators** --- see when the other participant is typing.
-   **Privacy controls** --- protect profile visibility and keep email,
    GPS coordinates and search radius private.
-   **Demo data** --- load repeatable showcase accounts to explore
    matching and proximity behaviour.

------------------------------------------------------------------------

## 🛠 Technologies

-   **Backend:** Java 25, Spring Boot 4, Maven
    -   Spring Web MVC, Spring Security, Spring Data JPA, Validation
    -   Spring WebSocket with STOMP
    -   Flyway database migrations
    -   JWT authentication and BCrypt password hashing
-   **Frontend:** React, TypeScript, Vite, React Router, STOMP client
-   **Database:** PostgreSQL 16 with PostGIS
-   **Infrastructure:** Docker Compose
-   **Testing:** JUnit and Spring Boot integration tests

------------------------------------------------------------------------

## 📋 Requirements

-   Java 25+
-   Node.js 20.19+ or 22.12+ (required by Vite 8)
-   npm
-   Docker Desktop (or Docker Engine with Compose)

------------------------------------------------------------------------

## ⚙️ Project Setup

### 1. Start Docker Desktop

Open Docker Desktop and wait until the Docker Engine is running.

### 2. Start the database

Run this command from the project root:

``` bash
docker compose up -d
```

Verify that PostgreSQL is running:

``` bash
docker compose ps
```

The database runs in a Docker container. Its data is stored in a Docker
volume and is preserved when containers are stopped or restarted.

### 3. Start the backend

Open a new terminal:

``` bash
cd backend
```

**Windows (PowerShell):**

``` powershell
.\mvnw.cmd spring-boot:run
```

**Linux/macOS:**

``` bash
./mvnw spring-boot:run
```

Backend: <http://localhost:8080>

**Optional: online status and typing indicators.** Both are off by
default. To switch them on, start the backend with:

**Windows (PowerShell):**

``` powershell
$env:ONLINE_STATUS="true"; $env:TYPING_INDICATOR="true"; .\mvnw.cmd spring-boot:run
```

**Linux/macOS:**

``` bash
ONLINE_STATUS=true TYPING_INDICATOR=true ./mvnw spring-boot:run
```

In PowerShell the variables stay set for that terminal; close it or run
`Remove-Item Env:ONLINE_STATUS, Env:TYPING_INDICATOR` to switch them off again.

Flyway automatically applies pending migrations when the backend starts.
Hibernate validates the mapped entities against the database schema;
Flyway owns schema creation and changes.

### 4. Start the frontend

Open another terminal:

``` bash
cd frontend
```

Create the frontend environment file:

**Windows (PowerShell):**

``` powershell
Copy-Item .env.example .env
```

**Linux/macOS:**

``` bash
cp .env.example .env
```

Install dependencies and start the development server:

``` bash
npm install
npm run dev
```

Frontend: <http://localhost:5173>

### 5. Stop the application

Stop the frontend and backend using `Ctrl+C` in their respective
terminals.

Stop the database containers:

``` bash
docker compose stop
```

Database data is preserved. Start the existing containers again with:

``` bash
docker compose start
```

------------------------------------------------------------------------

## 💾 Database Reset

To completely remove the database volume and recreate the database from
scratch:

``` bash
docker compose down -v
docker compose up -d
```

Start the backend afterwards. Flyway applies all migrations and
recreates the schema.

> **Warning:** `docker compose down -v` permanently deletes the database
> data in the Docker volume.

------------------------------------------------------------------------

## 🌱 Loading Demo Users

The seed loader creates repeatable demo profiles only when the `users`
table is empty. Normal application startup does not create demo users.

From `backend/`, load 120 users (the default):

**Windows (PowerShell):**

``` powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--seed"
```

**Linux/macOS:**

``` bash
./mvnw spring-boot:run "-Dspring-boot.run.arguments=--seed"
```

Choose a different total with `--seed=N`, where N is at least 6:

``` powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--seed=16"
```

The count includes the six showcase accounts. Seeding is skipped if the
database already contains users; reset the database first if you need to
reload the demo data. All seed inserts run in one transaction.

### Showcase accounts

All demo accounts use the password `Password123!`.

| Account | Demonstrates |
|---|---|
| `mia@quitters.test` | Main showcase account |
| `jonas@quitters.test` | Mentor match with Mia |
| `sara@quitters.test` | Peer match with Mia |
| `lena@quitters.test` | Linked but weak match, below the score threshold |
| `tom@quitters.test` | No mentor or peer habit link with Mia |
| `erik@quitters.test` | Location filtering: same bio as Jonas, but in Tartu, outside Mia's radius |

Additional generated accounts are `user7@quitters.test` to
`user12@quitters.test`, then `user17@quitters.test` onward. With 16 or
more users, accounts 13 to 16 are the proximity demo accounts
`near@quitters.test`, `mutual@quitters.test`, `far@quitters.test` and
`farbuddy@quitters.test` (see [`docs/proximity-demo.md`](docs/proximity-demo.md)).
Seed profiles are complete, have no pictures and use repeatable data
across ten cities.

------------------------------------------------------------------------

## 📖 User Guide

1. **Register and sign in** at <http://localhost:5173> using your email and password.
2. **Complete your profile** in **My Profile**. Add your city, habits, preferred activities, chronotype, check-in styles and accountability tone. A bio, goal and picture are optional. A complete profile is required to use recommendations and connection requests.
3. **Find accountability partners** in **Discover**. Browse up to ten compatible peers or mentors, view their profiles, then send a connection request or dismiss a recommendation.
4. **Manage requests and connections** in **Requests** and **Connections**. Accept or dismiss incoming requests; mutual requests are accepted automatically. You can disconnect at any time.
5. **Chat** with accepted connections. Messages update in real time, chat history is paginated, and opening a conversation marks messages as read. Online status and typing indicators are optional and disabled by default; see [Start the backend](#3-start-the-backend) to switch them on.

------------------------------------------------------------------------

## 🧠 Recommendation Algorithm

Recommendations are generated when a user opens **Discover**. The
backend applies eligibility filters, scores eligible candidates, removes
weak matches and saves the viewer's current recommendation list.

### Candidate filters

A candidate must:

1.  Be a different user.
2.  Have a complete profile.
3.  Meet the location-distance rule.
4.  Have a peer or mentor habit link with the viewer.
5.  Have no dismissal in either direction.
6.  Have no pending connection request or accepted connection with the
    viewer.

### Compatibility score

The score is symmetric and ranges from 0 to 100.

| Scoring factor | Weight |
|---|---:|
| Mentor compatibility | 35 |
| Shared struggles | 25 |
| Shared "instead" activities | 25 |
| Chronotype compatibility | 6 |
| Shared check-in styles | 5 |
| Accountability tone | 4 |
| **Total** | **100** |

Candidates scoring below 40 are excluded. The remaining candidates are
sorted by score in descending order; ties are resolved by the lower user
ID. A maximum of ten recommendations is returned.

The mentor score rewards users who have already overcome the other
person's struggles. Shared list values are compared relative to the
shorter list. `FLEXIBLE` chronotype and `EITHER_WORKS` tone are
compatible with either option.

### Example results

| Pair | Score / Result | Explanation |
|---|---:|---|
| Mia + Jonas | 58.5 | Mentor match |
| Mia + Sara | 52.5 | Peer match |
| Mia + Lena | 12.5 | Weak match; below the 40-point minimum |
| Mia + Tom | No match | No mentor or peer habit link |
| Mia + Erik | No match | Outside Mia's location radius (Tartu is about 160 km away) |

For the implementation details, scoring calculations, race-condition
handling and test evidence, see
[`docs/recommendations.md`](docs/recommendations.md) and
[`docs/decisions.md`](docs/decisions.md).

------------------------------------------------------------------------

## 📍 Extra Feature: Private Location and Proximity Matching

Users can manage location preferences on **My Profile**:

-   **Use my current location** --- requests browser geolocation
    permission and saves GPS coordinates.
-   **Use city centre instead** --- clears GPS coordinates and uses the
    centre of the city selected in the user's bio.
-   **Maximum distance** --- sets the preferred search radius from 5 to
    200 km. The default is 25 km.

Browser geolocation requires HTTPS or localhost. Changes are applied
when the user saves the profile.

### Location API

| Endpoint | Description |
|---|---|
| `GET /me/location` | Returns effective coordinates and search radius. |
| `GET /me/location?gpsOnly=true` | Returns saved GPS preferences; coordinates are null if GPS is not shared. |
| `PUT /me/location` | Updates location preferences. |

Both coordinates must be provided together or set to `null` together.
Clearing GPS restores the city-centre fallback. If neither GPS nor a
city is available, the API returns `400 CITY_REQUIRED`.

### Proximity filtering

PostGIS `ST_DWithin` filters candidates by geographical distance. The
effective location uses stored GPS coordinates when available;
otherwise, it uses the centre of the city selected in the user's bio.

A candidate must be within the smaller of the two users' configured
radii:

`distance(A, B) <= min(radiusA, radiusB)`

This respects both users' travel preferences. Nearby users in different
cities can match, while distant users in the same city can be excluded.

### Database and privacy

Migration `V4` creates the `user_locations` table with an optional
PostGIS `geography(Point, 4326)` location, a default 25 km radius,
validation constraints and a GiST spatial index. Existing and new users
receive default location preferences.

GPS coordinates and search radius are private and are never included in
public user, profile or bio responses.

### Proximity demo

A repeatable demonstration is documented in
[`docs/proximity-demo.md`](docs/proximity-demo.md). It uses seeded
accounts with controlled GPS coordinates and compatible bios to
demonstrate cross-city matching, radius filtering and the mutual-radius
rule.

To run it, reset the database first. In one terminal, start the backend
with 16 seeded users:

``` powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--seed=16"
```

In a separate terminal opened at the project root, start the frontend:

``` bash
cd frontend
npm run dev
```

Follow the full walkthrough, API examples and verification steps in
[`docs/proximity-demo.md`](docs/proximity-demo.md).

------------------------------------------------------------------------

## 🔐 Privacy and Security

-   Passwords are stored as BCrypt hashes; passwords are never returned
    by the API.
-   Authentication uses stateless JWTs. Protected endpoints require
    `Authorization: Bearer <token>`.
-   Email addresses are returned only to their owner through
    `GET /me/account`.
-   Public user responses do not expose email addresses, password
    hashes, JWTs, GPS coordinates or search radii.
-   User profiles are not publicly searchable. There is no endpoint to
    list all users.
-   A user can view another user's profile, bio, picture and online
    status only when the visibility rules allow it: the target is in the
    viewer's stored recommendation list and still passes the current
    eligibility check, there is a pending request between them, or they
    are connected.
-   Users who are not visible receive `404 NOT_FOUND`, the same response
    used for a nonexistent user.
-   Only connected users can access chat history or send messages. After
    disconnecting, chat access is denied; stored messages remain in the
    database.
-   Picture uploads are validated by decoding the image, resized to a
    maximum of 512 px and stored as PNG. JPG and PNG uploads are
    accepted, with a 5 MB limit.

Online presence and typing indicators are supported but disabled by
default. To enable them, set `ONLINE_STATUS=true` and
`TYPING_INDICATOR=true` in the backend environment (commands in
[Start the backend](#3-start-the-backend)).

------------------------------------------------------------------------

## 🔌 API Overview

All HTTP endpoints except `/auth/**` require a JWT in the
`Authorization: Bearer <token>` header. The `/ws` WebSocket handshake is
permitted without an HTTP JWT; the token is checked in the STOMP
`CONNECT` frame. Errors use a JSON response with an error code and
human-readable message.

### Authentication and current user

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/auth/register` | Register with email and password; returns a JWT |
| `POST` | `/auth/login` | Authenticate and receive a JWT |
| `GET` | `/me/account` | Get own account details and profile-completion status |
| `GET` | `/me` | Get own public user fields |
| `PUT` | `/me` | Update display name |
| `GET` / `PUT` | `/me/profile` | Read or update profile text |
| `GET` / `PUT` | `/me/bio` | Read or update matching bio |
| `GET` / `PUT` | `/me/location` | Read or update private location preferences |
| `POST` / `DELETE` | `/me/picture` | Upload or remove profile picture |

### Discovery and connections

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/recommendations` | Get up to ten recommendations |
| `POST` | `/recommendations/{id}/dismiss` | Dismiss a recommendation |
| `GET` | `/users/{id}` | View a visible user's public details |
| `GET` | `/users/{id}/profile` | View a visible user's profile |
| `GET` | `/users/{id}/bio` | View a visible user's matching bio |
| `GET` | `/users/{id}/picture` | Retrieve a visible user's picture |
| `GET` | `/users/{id}/presence` | Get a visible user's online status |
| `GET` | `/cities` | Get supported cities |
| `POST` | `/connection-requests/{id}` | Send a connection request |
| `GET` | `/connection-requests` | Get incoming requests |
| `POST` | `/connection-requests/{id}/accept` | Accept a request |
| `POST` | `/connection-requests/{id}/dismiss` | Decline a request |
| `GET` | `/connections` | Get accepted connections |
| `DELETE` | `/connections/{id}` | Disconnect from a user |

### Chat

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/chats` | Get chats, previews and unread counts |
| `POST` | `/chats/with/{userId}` | Get or create a chat with a connection |
| `GET` | `/chats/{chatId}/messages` | Get cursor-paginated messages |
| `POST` | `/chats/{chatId}/messages` | Send a message |
| `POST` | `/chats/{chatId}/read` | Mark chat messages as read |
| `GET` | `/chats/unread` | Get total unread message count |

The WebSocket/STOMP endpoint is `/ws`. JWT authentication is supplied in
the STOMP `CONNECT` frame header, not in the URL. The application uses
plain WebSocket without SockJS.

Real-time user destinations include:

| Destination | Purpose |
|---|---|
| `/user/queue/messages` | Deliver new messages |
| `/user/queue/chats` | Update chat previews and unread counts |
| `/user/queue/unread` | Update the total unread count |
| `/user/queue/typing` | Deliver typing state |
| `/user/queue/presence` | Deliver online/offline changes |

Clients send typing state to `/app/typing`: `{"chatId": 5}` while
typing and `{"chatId": 5, "typing": false}` when they stop. It is
delivered only to the other participant of that chat; the sender comes
from the socket's login, never from the message.

------------------------------------------------------------------------

## 🧱 Architecture and Project Structure

The backend is organized by feature, with thin controllers,
service-layer business logic and DTOs for API responses. Flyway manages
the database schema; Hibernate uses schema validation.

``` text
web/
├── docker-compose.yml
├── docs/
│   ├── decisions.md
│   ├── recommendations.md
│   └── proximity-demo.md
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/quitters/
│       │   │   ├── auth/
│       │   │   ├── user/
│       │   │   ├── profile/
│       │   │   ├── bio/
│       │   │   ├── picture/
│       │   │   ├── location/
│       │   │   ├── access/
│       │   │   ├── recommendation/
│       │   │   ├── connection/
│       │   │   ├── chat/
│       │   │   ├── realtime/
│       │   │   ├── seed/
│       │   │   ├── exception/
│       │   │   └── config/
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       └── test/java/com/quitters/
└── frontend/
    └── src/
        ├── api/
        ├── context/
        ├── hooks/
        ├── pages/
        ├── components/
        ├── types/
        ├── constants/
        └── utils/
```

### Main backend areas

-   `auth/` --- registration, login, JWT creation and authentication.
-   `user/`, `profile/`, `bio/`, `picture/` --- user details, profile
    and bio management, profile pictures.
-   `location/` --- city data and private location preferences.
-   `recommendation/` --- candidate filtering, compatibility scoring,
    recommendations and dismissals.
-   `access/` --- shared profile-visibility checks.
-   `connection/` --- connection requests, acceptance, dismissal and
    disconnection.
-   `chat/` --- chat creation, message history, pagination and unread
    state.
-   `realtime/` --- WebSocket/STOMP configuration, authentication,
    presence and typing events.
-   `seed/` --- repeatable demo-data generation.
-   `exception/` --- shared error handling: every error becomes the
    same JSON shape with an error code and message.
-   `config/` --- security rules (which routes are open, where the JWT
    filter from `auth/` runs), CORS and application settings.

------------------------------------------------------------------------

## 🧪 Tests

The backend tests are organized by feature, mirroring the main application
package structure.

### Test structure

```text
src/test/java/com/quitters/
├── access/
├── auth/
├── bio/
├── chat/
├── config/
├── connection/
├── exception/
├── location/
├── picture/
├── profile/
├── realtime/
├── recommendation/
├── seed/
├── user/
├── QuittersApplicationTests.java
└── TestUsers.java
```
The Spring application context tests connect to the configured
PostgreSQL database, so start Docker Compose before running the full
suite.

**Run the full backend test suite from `backend/` with PostgreSQL/PostGIS
running:**

Windows (PowerShell):
``` powershell
.\mvnw.cmd test
```

Linux/macOS:
``` bash
./mvnw test
```

**Run specific test classes:**

Run seed-related tests:
```powershell
.\mvnw.cmd "-Dtest=SeedTest,SeedRecommendationIntegrationTest" test
```
Run the scoring test:
```powershell
.\mvnw.cmd -Dtest=ScoringTest test
```
------------------------------------------------------------------------

## 📚 Project Documentation

-   [`docs/decisions.md`](docs/decisions.md) --- product scope, profile
    and bio rules, matching formula, privacy requirements, API contract,
    data model and team conventions.
-   [`docs/recommendations.md`](docs/recommendations.md) ---
    recommendation implementation, scoring, concurrency safeguards, seed
    results and test evidence.
-   [`docs/proximity-demo.md`](docs/proximity-demo.md) --- repeatable
    proximity demonstration with frontend steps, API examples and
    automated verification.
