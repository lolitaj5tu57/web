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

```bash
# 1. Start the database
docker compose up -d

# 2. Start the backend (http://localhost:8080)
cd backend
./mvnw spring-boot:run

# 3. Start the frontend (http://localhost:5173)
cd frontend
cp .env.example .env
npm install
npm run dev
```

## Database reset

```bash
docker compose down -v   # drops all data
docker compose up -d     # empty database, schema is recreated on backend start
```

## Loading demo users

_TODO (Phase 12)._

## Usage guide

_TODO._

## Extra features

_TODO: online status, typing indicator, proximity location._
