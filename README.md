# Quitters

A match-me app that pairs people who want to break the same bad habits (doomscrolling,
procrastination, revenge bedtime...) with peers and mentors who have already beaten them.

> Work in progress. Sections below get filled in as the project grows.

## Stack

- **Backend:** Java 25, Spring Boot 4 (Web, Security, JPA, WebSocket/STOMP, Flyway), JWT
- **Frontend:** React + TypeScript (Vite)
- **Database:** PostgreSQL 16 + PostGIS

## Requirements

- Java 25+
- Node.js 20+
- Docker (for the database)

## Setup

### 1. Start Docker Desktop

Open Docker Desktop and wait until the Docker Engine is running.

### 2. Start the database

From the project root directory:

```bash
docker compose up -d
```

Verify that PostgreSQL is running:

```bash
docker compose ps
```

The database runs in a Docker container. Its data is persisted in a Docker volume and is preserved when containers are stopped or restarted.

### 3. Start the backend

Open a new terminal:

```bash
cd backend
```

**Windows (PowerShell):**

```powershell
.\mvnw.cmd spring-boot:run
```

**Linux/macOS:**

```bash
./mvnw spring-boot:run
```

Backend: http://localhost:8080

Flyway automatically applies pending database migrations when the backend starts.

### 4. Start the frontend

Open another terminal:

```bash
cd frontend
```

Create the environment file:

**Windows (PowerShell):**

```powershell
Copy-Item .env.example .env
```

**Linux/macOS:**

```bash
cp .env.example .env
```

Install dependencies and start the development server:

```bash
npm install
npm run dev
```

Frontend: http://localhost:5173

### 5. Stopping the application

Stop the frontend and backend using `Ctrl+C` in their respective terminals.

Stop the database containers:

```bash
docker compose stop
```

Database data is preserved.

To start the existing database containers again:

```bash
docker compose start
```

## Database reset

To completely remove the database data and recreate the database from scratch:

```bash
docker compose down -v
docker compose up -d
```

When the backend starts, Flyway recreates the database schema by applying the migrations.

**Warning:** This operation permanently deletes persisted database data.

## Loading demo users

From `backend/`, load 120 fictitious users with:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--seed"
```

Use `--seed=100` (or another count of at least 6) to choose the total, including the six
showcase accounts. On Windows, use `./mvnw.cmd`.
Normal startup without `--seed` creates no demo users. Loading is skipped when the users
table is not empty. All seed inserts run in one transaction.

Showcase logins: `mia@quitters.test`, `jonas@quitters.test`, `sara@quitters.test`,
`lena@quitters.test`, `tom@quitters.test`, `erik@quitters.test`.
Additional accounts are `user7@quitters.test` through `userN@quitters.test`.
Every demo account uses password `Password123!`.

Profiles are complete, have no pictures, and use repeatable data across the ten cities.
About half live in Tallinn. Mia/Jonas demonstrate a mentor match, Mia/Sara a peer match,
Mia/Lena a weak match, Mia/Tom no habit link, and Erik the city filter.

## Usage guide

_TODO._

## Extra features

### Private Location Storage and Proximity-Based Matching

Users can manage location preferences on the **My Profile** page:

- **Use my current location** – requests browser geolocation permission and saves GPS coordinates.
- **Use city centre instead** – clears GPS coordinates and uses the centre of the city selected in the user's bio.
- **Maximum distance** – sets the preferred search radius (5–200 km). Default: 25 km.

Browser geolocation requires HTTPS or localhost. Changes are applied when clicking **Save profile**.

#### API

| Endpoint | Description |
|---|---|
| `GET /me/location` | Returns effective coordinates and search radius. |
| `GET /me/location?gpsOnly=true` | Returns saved GPS preferences; coordinates are null if GPS is not shared. |
| `PUT /me/location` | Updates location preferences. |

Both coordinates must be provided together or set to `null` together. Clearing GPS restores the city-centre fallback. If neither GPS nor a city is available, the API returns `400 CITY_REQUIRED`.

#### Proximity Matching

Recommendations use PostGIS `ST_DWithin` to filter users by geographical distance. GPS coordinates take priority; otherwise, the city centre is used. A match must be within the smaller of both users' configured radii. This allows nearby users in different cities to match while excluding distant users in the same city.

#### Database and Privacy

Migration `V4` creates the `user_locations` table with an optional PostGIS `geography(Point, 4326)` location, a default 25 km radius, validation constraints and a GiST spatial index. Existing and new users receive default location preferences.

GPS coordinates and search radius are private and never included in public user, profile or bio responses.

#### Proximity Demo

A repeatable demo is provided in [`proximity-demo.md`](docs/proximity-demo.md). It uses seeded accounts with controlled GPS coordinates and matching profiles to demonstrate:

- Matching users in different cities based on GPS proximity.
- Excluding users outside the configured radius, even in the same city.
- Applying the smaller of both users' search radii.
- Updating recommendations after changing location preferences.

**How to test:**

Before running reset DB
```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--seed=16"
cd frontend
npm run dev
```
Use docs/proximity-demo.md

The demo includes step-by-step frontend instructions, equivalent API requests and automated verification using PostgreSQL/PostGIS.

_TODO: online status, typing indicator._
