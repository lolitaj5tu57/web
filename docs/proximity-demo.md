# Proximity recommendation demo

Use a fresh development database and start the backend from `backend/`:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--seed=16"
```

Use `./mvnw` on Linux/macOS. `--seed` loads 120 users by default; `--seed=N`
includes the proximity accounts when N is at least 16. The count includes all demo accounts.
The loader skips an existing user database. Use the README database-reset instructions only
if its data can be discarded. No migration inserts or changes demo user coordinates.

All accounts below use password `Password123!`. Extra generated accounts are named
`user7@quitters.test` through `user12@quitters.test`, then `user17@quitters.test` onward.
The original six showcase accounts remain available.

## Seeded locations

Distances are approximate PostGIS geography distances from Tallinn centre.
The four proximity accounts have Jonas's bio, so each scores **58.5 with Mia**.
This keeps habit compatibility and score constant while location preferences change.

| Account (@quitters.test) | Bio city | Latitude | Longitude | Distance from Mia | Radius | Visible in Mia's recommendations initially? |
|---|---|---|---|---|---|---|
| mia | Tallinn | 59.4370 | 24.7536 | 0 km | 25 km | Self excluded |
| near | Tartu | 59.5090 | 24.7536 | about 8 km | 25 km | Yes: GPS overrides different cities |
| mutual | Tallinn | 59.5720 | 24.7536 | about 15 km | 10 km | No: their smaller radius excludes Mia |
| far | Tallinn | 59.7970 | 24.7536 | about 40 km | 50 km | No: outside Mia's radius despite same city |
| farbuddy | Tallinn | 59.8060 | 24.7536 | about 41 km | 50 km | No: outside Mia's radius |

Mia has no stored GPS: her effective position comes from the current city centre and her
default radius is 25 km. The other four have saved GPS points. Far and Farbuddy are about
1 km apart, so they also have a match when Mia's radius excludes them. The 120-user seed
is checked through production recommendations so every seeded user has at least one match.

## Show the filter in the frontend

Run the frontend against the real backend (`VITE_USE_MOCKS=false`). Browser location is
not needed for this repeatable demo; clicking "Use my current location" would replace
the seeded GPS position with your real location.

1. Log in as **mia@quitters.test**, then open recommendations. **Near** appears even though
   their bio city is Tartu. **Mutual**, **Far**, and **Farbuddy** are absent.
2. On **My profile**, set maximum distance to **50 km**, leave city-centre mode selected,
   and save. Return to recommendations: **Far** and **Farbuddy** now appear. **Mutual**
   remains absent because their radius is still 10 km.
3. Log out, log in as **mutual@quitters.test**, and change maximum distance to **20 km**.
   Keep the shared GPS location; do not press either location-source button. Save.
4. Log in as Mia again and load recommendations. **Mutual** now appears: the distance is
   about 15 km, within `min(50, 20)` km.
5. Set Mia's radius back to **25 km**, save, and reopen recommendations. **Far** and
   **Farbuddy** disappear again; **Near** and **Mutual** remain.

Saving preferences affects the next `GET /recommendations`; reopen the recommendations
page after each change. The 16-user seed keeps the demo easy to scan. With the default
120-user seed, other matches can also appear; results remain capped at 10 and sorted by score.

## API equivalent

Authenticate each account with `POST /auth/login` and use its returned token in the
`Authorization: Bearer <token>` header. `GET /me` returns that account's id;
`GET /recommendations` returns ids, which can be compared between steps.

For Mia, set 50 km with `PUT /me/location`:

```json
{"latitude":null,"longitude":null,"maxRadiusKm":50}
```

For Mutual, preserve the seeded coordinates and change the radius:

```json
{"latitude":59.5720,"longitude":24.7536,"maxRadiusKm":20}
```

Only each owner can read their coordinates via `/me/location`; other users' public
responses do not expose coordinates or radius.

## Automated verification

With PostgreSQL/PostGIS running, from `backend/`:

```powershell
.\mvnw.cmd "-Dtest=SeedTest,SeedRecommendationIntegrationTest" test
```

The integration test measures the seeded distances with `ST_Distance` and checks each
radius-change scenario through the real recommendation service. Test data changes roll back.
