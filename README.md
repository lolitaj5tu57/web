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

_TODO (Phase 12)._

## Usage guide

_TODO._

## Extra features

_TODO: online status, typing indicator, proximity location._
