# Recommendations

How QUITTERS decides who to recommend, why it works this way, and how to show that it works.
The rules themselves (filters, weights, worked examples) are in
[decisions.md section 5](decisions.md#5-recommendation-algorithm); this page is about the
implementation and the proof.

## In one paragraph

Every time Discover opens, the backend takes everyone within reach (inside both people's
distance limits), drops anyone who can't be a
match (hard filters), scores the rest from 0 to 100 on six bio fields, drops weak matches
(under 40), and returns the 10 best as ids. The same list is saved in the `recommendations`
table, because that table is what decides whose profile I may open and who I may send a
request to.

## Where the code is

| File | What it does |
|---|---|
| `recommendation/Scoring.java` | The score and the habit-link check. Pure functions, no database. |
| `recommendation/RecommendationService.java` | Filters, ranking, top 10, saving my list, dismiss. |
| `recommendation/RecommendationController.java` | `GET /recommendations` and `POST /recommendations/{id}/dismiss`. |
| `recommendation/RecommendationCheck.java` | "Is this stored recommendation still true right now?" (PR #27). |
| `recommendation/Dismissals.java` | One "never see each other again" step, shared by dismiss, decline and disconnect. |
| `access/AccessService.java` | The profile visibility rule; reads the stored list. |

All paths are under `backend/src/main/java/com/quitters/`.

## One request, step by step

`GET /recommendations` as Mia:

1. **Lock Mia's user row** (`SELECT … FOR UPDATE`), so two tabs refreshing at once take turns.
2. **Mia must be complete**, otherwise `403 PROFILE_INCOMPLETE` and the page sends her to Edit profile.
3. **Within reach**: one PostGIS query (`BioRepository.findWithinMutualRadius`) loads the bios
   of people whose distance to Mia is at most the smaller of their two radii. Each person's
   position is their shared GPS point, or else their city centre; the radius is 25 km unless
   they changed it. Nobody else is even looked at.
4. **Exclude** Mia herself, anyone with a dismissal with her (either direction), and anyone
   with a pending request or a connection with her (either direction). Those people are
   already in Requests or Connections.
5. **Complete profiles only**: name and every required bio field.
6. **Habit link**: Mia and the candidate share a struggle (peer), or one of them beat what
   the other struggles with (mentor). No link means nothing to help with, so no match.
7. **Score** each candidate, and **drop anything under 40** (`Scoring.MIN_SCORE`).
8. **Sort** best first; equal scores go to the lower user id. **Keep 10.**
9. **Replace** Mia's rows in `recommendations` with these 10 (with scores), and return the ids:
   `[{"id": 7}, {"id": 2}, …]`.

Names, pictures and bios are not in the response. The frontend asks `/users/{id}` and
`/users/{id}/bio` for each id, and those endpoints check visibility.

## The score

| Part | Points | 1.0 means |
|---|---|---|
| Mentor | 35 | they beat all of my struggles (or I beat all of theirs, whichever is higher) |
| Shared struggle | 25 | every struggle on the shorter list is on the other list too |
| Shared "instead" | 25 | the same, for what we'd like to do instead |
| Chronotype | 6 | same, or either is `FLEXIBLE` |
| Check-in style | 5 | shared styles / shorter list |
| Tone | 4 | same, or either is `EITHER_WORKS` |

Example from the seed data, **Mia + Jonas = 58.5**: Jonas beat both of Mia's struggles (35),
they share one of two "instead" activities (12.5), both are early birds (6), and Mia's only
check-in style is one of Jonas's (5). Different tones (0). The other worked examples
(Mia + Sara = 52.5, Mia + Lena = 12.5, Mia + Tom = no link) are in decisions.md 5.5.

## Why it works this way

**Why compute live instead of in a nightly job?**
The list is right the moment someone changes their bio, there is nothing to schedule, and with
the distance filter the candidate set is small (about 8 ms per request with 120 seeded users).

**Why save the list if it's computed live anyway?**
The brief only lets me see someone's profile if they were recommended to me. Saving my list
turns that rule into a simple table lookup for `AccessService` and for connection requests.

**Why is the score the same both ways?**
If Mia sees Jonas as a 58.5, Jonas should see Mia as a 58.5 too, so being recommended is
mutual. Taking the better mentor direction and dividing shared parts by the *shorter* list
both keep it symmetric; `ScoringTest.everyPairScoresTheSameBothWays` checks every pair.

**Why divide by the shorter list?**
If both my "instead" activities are among your three, that is a full match for me. Dividing
by the longer list would punish people for filling in more.

**Why a minimum of 40?**
Passing the filters only proves *some* habit link. Lena shares just couch potatoing with
Mia: linked, but 12.5 points, and showing her would fill Discover with poor matches. 40 needs
a real link, such as a mentor for most of my struggles or a shared struggle plus shared
activities. It is one constant, so it is easy to tune.

**Why is location a filter and not part of the score?**
The brief says a match that is impractically far away is not a suitable match at all, so no
score can make up for it. The first version used the same city; the proximity extra (PR #30)
replaced that with the mutual radius in the same step, so nothing else in the engine changed.

**Why leave out people I already asked or am connected to?**
They are already in Requests or Connections; showing them in Discover again would be a repeat
with a Connect button that does nothing.

**Why do ties go to the lower id?**
So the order is the same on every refresh and in tests.

## Keeping it correct

**Dismissed means gone, both ways.** Dismissing a recommendation, declining a request and
disconnecting all go through `Dismissals.record`. It saves the dismissal, deletes the stored
recommendations in both directions and any request still waiting, so the profile is a 404 at
once, not at the next refresh. The engine skips dismissed pairs from then on.

**Two things at the same moment.** A refresh locks its own user row; every change about a pair
(request, accept, decline, dismiss, disconnect) locks both users, always the lower id first,
so it cannot deadlock. Without this, a refresh or a request that had already read the old
state could save it after a dismissal and bring the person back. `RecommendationRaceTest` and
`DismissRaceTest` reproduce these races and fail without the locks.

**A stored row is not trusted on its own (PR #27).** My saved list only changes when I open
Discover. If Jonas moves to Tartu in the meantime, or changes his bio so we no longer match,
the old row must not keep his profile open. `RecommendationCheck` re-checks the pair on every
profile read and every request: both complete, still within the mutual radius, still linked,
score at least 40.
It uses the same `Scoring.matches` as the engine, so the two cannot drift apart. Only the
top-10 cut is not re-checked; that changes when I refresh.

## How to show it works

Load the demo users into an empty database (see the README). `down -v` deletes the local
database first:

```bash
docker compose down -v && docker compose up -d
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.arguments="--seed"
```

Log in on the frontend as `mia@quitters.test` (password `Password123!`) and open Discover:

| Showcase user | Shows that | Result for Mia (score in the database) |
|---|---|---|
| Jonas | mentor match | recommended, 58.5 |
| Sara | peer match | recommended, 52.5 |
| Lena | weak match is dropped | not shown (12.5 is under 40) |
| Tom | no habit link | not shown |
| Erik | location filter | not shown: same bio as Jonas, but in Tartu, about 160 km away |

Mia's full list after seeding (`user7` to `user12` are generated twins of the showcase users,
so `user7` has exactly Mia's bio):

| | user7 | Jonas | user8 | near | Sara | user9 | user37 | user38 |
|---|---|---|---|---|---|---|---|---|
| Score | 65 | 58.5 | 58.5 | 58.5 | 52.5 | 52.5 | 45 | 45 |

Jonas, `user8` and `near` tie at 58.5 and come in id order. `near` is a proximity demo
account: Jonas's bio and Tartu as city, but a GPS point 8 km from Tallinn centre, so it shows
that location beats the city name ([proximity-demo.md](proximity-demo.md)).

To show the stored scores in the database:

```bash
docker compose exec db psql -U quitters -d quitters -c "SELECT u.email AS viewer, r2.email AS recommended, r.score FROM recommendations r JOIN users u ON u.id = r.user_id JOIN users r2 ON r2.id = r.recommended_user_id WHERE u.email = 'mia@quitters.test' ORDER BY r.score DESC"
```

Then, still as Mia:

- **Dismiss Jonas**: he disappears, and opening his profile URL gives 404. Log in as Jonas: Mia is gone from his list too.
- **Connect with Sara**: Mia appears in Sara's Requests, and Sara leaves Mia's Discover.

## Numbers at seed size

With the default 120 users (57 of them in Tallinn), each user opening Discover once:

| | |
|---|---|
| Users with at least one recommendation | 120 of 120 |
| Users with a full list of 10 | 41 |
| Shortest list | 1 (29 users, mostly in the smaller towns, where fewer people live within 25 km) |
| `GET /recommendations` time | median 8 ms, 90% under 15 ms, slowest 19 ms |

`SeedRecommendationIntegrationTest` runs the real seed and the real engine and checks that
every seeded user gets at least one recommendation and never more than 10, and that Mia gets
Jonas and Sara but not Lena, Tom or Erik.

## Tests that prove it

| Test | What it shows |
|---|---|
| `ScoringTest` | The decisions.md 5.5 numbers exactly (58.5, 52.5, 12.5, no link); symmetry for every pair; `FLEXIBLE` and `EITHER_WORKS` match anything. No database. |
| `RecommendationControllerTest` | The real endpoint with the showcase users: Mia gets Jonas then Sara; every filter (incomplete, dismissed, requested, connected, too far away); at most 10 with ties by lower id; the stored list opens profiles and requests; dismiss works both ways. With PR #27: moving city, breaking the match or leaving a profile incomplete ends access at once. |
| `RecommendationRaceTest` | Two tabs refresh at once, 10 runs: no error, one stored list. |
| `DismissRaceTest` | A dismissal during the other user's refresh, during my own refresh, and while the other user sends a request: the person never comes back. |
| `SeedRecommendationIntegrationTest` | Every seeded user gets 1 to 10 recommendations; the showcase pairs behave as above. |

Run them all with `./mvnw test` in `backend/`.
