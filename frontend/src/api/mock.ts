// Fake backend for frontend work before the real API is ready.
// Only used when VITE_USE_MOCKS=true (see .env.example). It follows the
// contract in docs/decisions.md, so switching to the real backend needs no
// code changes. Data is kept in localStorage so a refresh keeps it.
//
// Demo accounts (all with password Password123!), same as decisions section 12:
//   mia@quitters.test    complete profile, sees Jonas and Sara as recommendations
//   jonas, sara, lena, tom, erik @quitters.test   the showcase users from section 5.5
//   karl@quitters.test   has already sent Mia a connection request
//   anna@quitters.test   is already connected with Mia

interface MockBio {
  city: string | null
  struggles: string[]
  beaten: string[]
  instead: string[]
  chronotype: string | null
  checkInStyles: string[]
  tone: string | null
}

interface MockUser {
  id: number
  email: string
  password: string
  name: string | null
  pictureUrl: string | null
  aboutMe: string | null
  myGoal: string | null
  bio: MockBio
}

// One row per pair, like the connections table: a request (PENDING) or a connection (ACCEPTED)
interface MockConnection {
  requesterId: number
  addresseeId: number
  status: 'PENDING' | 'ACCEPTED'
}

// [userId, dismissedUserId], like the dismissals table
type MockDismissal = [number, number]

interface MockDb {
  version: number
  nextId: number
  users: MockUser[]
  connections: MockConnection[] // oldest first, so "newest first" = reversed
  dismissals: MockDismissal[]
}

export interface MockResult {
  status: number
  body?: unknown
}

const STORAGE_KEY = 'quitters.mock'
// Bump this when the shape of MockDb or the seed changes: old saved data is thrown away.
const VERSION = 2
const PASSWORD = 'Password123!'

const MIN_SCORE = 40 // decisions 5.3
const MAX_RECOMMENDATIONS = 10 // decisions 5.4

const CITIES = [
  'Tallinn', 'Tartu', 'Narva', 'Pärnu', 'Kohtla-Järve',
  'Jõhvi', 'Viljandi', 'Rakvere', 'Haapsalu', 'Kuressaare',
].map((name, i) => ({ id: i + 1, name }))

// ---------- Seed data ----------

function person(
  id: number,
  name: string,
  aboutMe: string,
  myGoal: string,
  bio: MockBio,
): MockUser {
  return {
    id,
    email: `${name.toLowerCase()}@quitters.test`,
    password: PASSWORD,
    name,
    pictureUrl: null, // no pictures in seed data, so the 👤 placeholder shows
    aboutMe,
    myGoal,
    bio,
  }
}

function seed(): MockDb {
  // Bios from decisions 5.5, so the mock gives the same results as the real engine.
  const users = [
    person(1, 'Mia', 'Trying to get my mornings back.', 'Phone out of the bedroom by 23:00', {
      city: 'Tallinn',
      struggles: ['DOOMSCROLLING', 'SNOOZE_BUTTON'],
      beaten: [],
      instead: ['READING', 'RUNNING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS'],
      tone: 'GENTLE_CHEERLEADER',
    }),
    person(2, 'Jonas', 'Quit doomscrolling two years ago, happy to help.', 'Finish my thesis', {
      city: 'Tallinn',
      struggles: ['PROCRASTINATION'],
      beaten: ['DOOMSCROLLING', 'SNOOZE_BUTTON'],
      instead: ['READING', 'CO_WORKING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS', 'WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(3, 'Sara', 'Night snacks and endless feeds, we can do this.', 'No phone at dinner', {
      city: 'Tallinn',
      struggles: ['DOOMSCROLLING', 'SUGAR_SNACKING'],
      beaten: [],
      instead: ['READING', 'RUNNING', 'COOKING'],
      chronotype: 'FLEXIBLE',
      checkInStyles: ['DAILY_TEXTS'],
      tone: 'GENTLE_CHEERLEADER',
    }),
    person(4, 'Lena', 'Overthinker, recovering snoozer.', 'Up at 7 every weekday', {
      city: 'Tallinn',
      struggles: ['SNOOZE_BUTTON', 'PROCRASTINATION', 'OVERTHINKING'],
      beaten: [],
      instead: ['GYM'],
      chronotype: 'NIGHT_OWL',
      checkInStyles: ['WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(5, 'Tom', 'One more game, every night.', 'Bed before 1am', {
      city: 'Tallinn',
      struggles: ['GAMING_MARATHONS'],
      beaten: ['TAKEOUT_EVERY_NIGHT'],
      instead: ['GYM'],
      chronotype: 'NIGHT_OWL',
      checkInStyles: ['WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(6, 'Erik', 'Beat my phone habit, now fighting deadlines.', 'Submit things on time', {
      city: 'Tartu', // same bio as Jonas, but too far from Mia
      struggles: ['PROCRASTINATION'],
      beaten: ['DOOMSCROLLING', 'SNOOZE_BUTTON'],
      instead: ['READING', 'CO_WORKING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS', 'WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(7, 'Karl', 'Phone in hand from wake-up to bedtime.', 'One hour screen-free a day', {
      city: 'Tallinn',
      struggles: ['DOOMSCROLLING', 'PHONE_CHECKING'],
      beaten: [],
      instead: ['RUNNING', 'HIKING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS'],
      tone: 'EITHER_WORKS',
    }),
    person(8, 'Anna', 'Used to hit snooze five times. Not anymore.', 'Keep the streak going', {
      city: 'Tallinn',
      struggles: ['REVENGE_BEDTIME'],
      beaten: ['SNOOZE_BUTTON'],
      instead: ['READING', 'JOURNALING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS'],
      tone: 'GENTLE_CHEERLEADER',
    }),
  ]
  return {
    version: VERSION,
    nextId: users.length + 1,
    users,
    connections: [
      { requesterId: 8, addresseeId: 1, status: 'ACCEPTED' }, // Anna and Mia are connected
      { requesterId: 7, addresseeId: 1, status: 'PENDING' }, // Karl asked Mia
    ],
    dismissals: [],
  }
}

let db: MockDb = load()

function load(): MockDb {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const saved = JSON.parse(raw) as MockDb
      if (saved.version === VERSION) return saved
    }
  } catch {
    // fall through to a fresh seed
  }
  return seed()
}

function save(): void {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(db))
  } catch {
    // ignore
  }
}

// ---------- Helpers ----------

const ok = (body?: unknown, status = 200): MockResult => ({ status, body })
const noContent = (): MockResult => ({ status: 204 })
const fail = (status: number, error: string, message: string): MockResult => ({
  status,
  body: { error, message },
})
// Same answer for "does not exist" and "not allowed to see" (decisions section 6)
const notFound = () => fail(404, 'NOT_FOUND', 'Not found')
const incomplete = () => fail(403, 'PROFILE_INCOMPLETE', 'Complete your profile first.')

function isComplete(u: MockUser): boolean {
  const b = u.bio
  return Boolean(
    u.name &&
      b.city &&
      b.struggles.length >= 1 &&
      b.struggles.length <= 3 &&
      b.instead.length >= 1 &&
      b.instead.length <= 5 &&
      b.chronotype &&
      b.checkInStyles.length >= 1 &&
      b.tone,
  )
}

function userFromToken(token: string | null): MockUser | undefined {
  const match = token?.match(/^mock-token-(\d+)$/)
  if (!match) return undefined
  return findUser(Number(match[1]))
}

const findUser = (id: number) => db.users.find((u) => u.id === id)

const summary = (u: MockUser) => ({ id: u.id, name: u.name, pictureUrl: u.pictureUrl })
const profile = (u: MockUser) => ({ id: u.id, aboutMe: u.aboutMe, myGoal: u.myGoal })
const bio = (u: MockUser) => ({ id: u.id, ...u.bio })

// ---------- Recommendations (decisions section 5) ----------

const shared = (a: string[], b: string[]) => a.filter((x) => b.includes(x)).length

// "shared / min size": all my items inside yours = perfect match for me
function overlap(a: string[], b: string[]): number {
  const smaller = Math.min(a.length, b.length)
  return smaller === 0 ? 0 : shared(a, b) / smaller
}

// Fraction of A's struggles that B has already beaten
function mentorFor(a: MockBio, b: MockBio): number {
  return a.struggles.length === 0 ? 0 : shared(a.struggles, b.beaten) / a.struggles.length
}

function score(a: MockBio, b: MockBio): number {
  const mentor = Math.max(mentorFor(a, b), mentorFor(b, a))
  const chronotype =
    a.chronotype === b.chronotype || a.chronotype === 'FLEXIBLE' || b.chronotype === 'FLEXIBLE'
      ? 1
      : 0
  const tone =
    a.tone === b.tone || a.tone === 'EITHER_WORKS' || b.tone === 'EITHER_WORKS' ? 1 : 0
  const total =
    35 * mentor +
    25 * overlap(a.struggles, b.struggles) +
    25 * overlap(a.instead, b.instead) +
    6 * chronotype +
    5 * overlap(a.checkInStyles, b.checkInStyles) +
    4 * tone
  return Math.round(total * 10) / 10
}

// Mentor link or peer link (decisions section 3)
function hasHabitLink(a: MockBio, b: MockBio): boolean {
  return mentorFor(a, b) > 0 || mentorFor(b, a) > 0 || shared(a.struggles, b.struggles) > 0
}

const connectionBetween = (a: number, b: number) =>
  db.connections.find(
    (c) =>
      (c.requesterId === a && c.addresseeId === b) || (c.requesterId === b && c.addresseeId === a),
  )

const dismissedEitherWay = (a: number, b: number) =>
  db.dismissals.some(([x, y]) => (x === a && y === b) || (x === b && y === a))

// Computed live on every call, so dismissing someone makes room for the next one.
function recommendationsFor(me: MockUser): number[] {
  if (!isComplete(me)) return []
  return db.users
    .filter(
      (other) =>
        other.id !== me.id &&
        isComplete(other) &&
        other.bio.city === me.bio.city && // decisions 4.1: same city
        hasHabitLink(me.bio, other.bio) &&
        !dismissedEitherWay(me.id, other.id) &&
        !connectionBetween(me.id, other.id), // already in Requests or Connections
    )
    .map((other) => ({ id: other.id, score: score(me.bio, other.bio) }))
    .filter((r) => r.score >= MIN_SCORE)
    .sort((a, b) => b.score - a.score || a.id - b.id) // tie: lower id first
    .slice(0, MAX_RECOMMENDATIONS)
    .map((r) => r.id)
}

// Visibility rule (decisions section 6)
function canView(me: MockUser, otherId: number): boolean {
  return (
    me.id === otherId ||
    recommendationsFor(me).includes(otherId) ||
    connectionBetween(me.id, otherId) !== undefined
  )
}

function dismiss(me: number, other: number): void {
  if (!db.dismissals.some(([x, y]) => x === me && y === other)) {
    db.dismissals.push([me, other])
  }
}

function removeConnection(c: MockConnection): void {
  db.connections = db.connections.filter((x) => x !== c)
}

const otherIn = (c: MockConnection, me: number) =>
  c.requesterId === me ? c.addresseeId : c.requesterId

// ---------- Routes ----------

export function mockRequest(
  method: string,
  path: string,
  body: unknown,
  token: string | null,
): MockResult {
  const route = `${method} ${path.split('?')[0]}`
  const data = (body ?? {}) as Record<string, unknown>

  // ---- Public ----
  if (route === 'POST /auth/register') {
    const email = String(data.email ?? '').trim().toLowerCase()
    const password = String(data.password ?? '')
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      return fail(400, 'VALIDATION_FAILED', 'Enter a valid email address.')
    }
    if (password.length < 8 || password.length > 72) {
      return fail(400, 'VALIDATION_FAILED', 'Password must be 8 to 72 characters.')
    }
    if (new TextEncoder().encode(password).length > 72) {
      return fail(400, 'PASSWORD_TOO_LONG', 'Password must be at most 72 bytes')
    }
    if (db.users.some((u) => u.email === email)) {
      return fail(409, 'EMAIL_TAKEN', 'An account with this email already exists.')
    }
    const user: MockUser = {
      id: db.nextId++,
      email,
      password,
      name: null,
      pictureUrl: null,
      aboutMe: null,
      myGoal: null,
      bio: { city: null, struggles: [], beaten: [], instead: [], chronotype: null, checkInStyles: [], tone: null },
    }
    db.users.push(user)
    save()
    return ok({ token: `mock-token-${user.id}` }, 201)
  }

  if (route === 'POST /auth/login') {
    const email = String(data.email ?? '').trim().toLowerCase()
    const user = db.users.find((u) => u.email === email && u.password === data.password)
    if (!user) return fail(401, 'UNAUTHORIZED', 'Wrong email or password')
    return ok({ token: `mock-token-${user.id}` })
  }

  // ---- Logged in ----
  const me = userFromToken(token)
  if (!me) return fail(401, 'UNAUTHORIZED', 'Login required')

  switch (route) {
    case 'GET /me/account':
      return ok({ id: me.id, email: me.email, profileComplete: isComplete(me) })
    case 'GET /me':
      return ok(summary(me))
    case 'GET /me/profile':
      return ok(profile(me))
    case 'GET /me/bio':
      return ok(bio(me))
    case 'PUT /me': {
      const name = String(data.name ?? '').trim()
      if (name.length < 2 || name.length > 30) {
        return fail(400, 'VALIDATION_FAILED', 'Name must be 2 to 30 characters.')
      }
      me.name = name
      save()
      return ok(summary(me))
    }
    case 'PUT /me/profile':
      me.aboutMe = (data.aboutMe as string | null) || null
      me.myGoal = (data.myGoal as string | null) || null
      save()
      return ok(profile(me))
    case 'PUT /me/bio':
      me.bio = {
        city: (data.city as string | null) ?? null,
        struggles: (data.struggles as string[]) ?? [],
        beaten: (data.beaten as string[]) ?? [],
        instead: (data.instead as string[]) ?? [],
        chronotype: (data.chronotype as string | null) ?? null,
        checkInStyles: (data.checkInStyles as string[]) ?? [],
        tone: (data.tone as string | null) ?? null,
      }
      save()
      return ok(bio(me))
    case 'POST /me/picture': {
      const file = body instanceof FormData ? body.get('file') : null
      if (!(file instanceof File)) return fail(400, 'VALIDATION_FAILED', 'No file uploaded.')
      // Blob URLs only live until the page reloads; good enough for a mock.
      me.pictureUrl = URL.createObjectURL(file)
      save()
      return ok(summary(me))
    }
    case 'DELETE /me/picture':
      me.pictureUrl = null
      save()
      return noContent()
    case 'GET /cities':
      return ok(CITIES)

    case 'GET /recommendations':
      if (!isComplete(me)) return incomplete()
      return ok(recommendationsFor(me).map((id) => ({ id })))

    case 'GET /connection-requests': // requests sent to me, newest first
      return ok(
        db.connections
          .filter((c) => c.addresseeId === me.id && c.status === 'PENDING')
          .reverse()
          .map((c) => ({ id: c.requesterId })),
      )

    case 'GET /connections': // everyone I'm connected to, newest first
      return ok(
        db.connections
          .filter((c) => c.status === 'ACCEPTED' && (c.requesterId === me.id || c.addresseeId === me.id))
          .reverse()
          .map((c) => ({ id: otherIn(c, me.id) })),
      )
  }

  // ---- Routes with an id in the path ----

  // GET /users/{id}, /users/{id}/profile, /users/{id}/bio
  let match = path.match(/^\/users\/(\d+)(\/profile|\/bio)?$/)
  if (method === 'GET' && match) {
    const other = findUser(Number(match[1]))
    if (!other || !canView(me, other.id)) return notFound()
    if (match[2] === '/profile') return ok(profile(other))
    if (match[2] === '/bio') return ok(bio(other))
    return ok(summary(other))
  }

  // POST /recommendations/{id}/dismiss
  match = path.match(/^\/recommendations\/(\d+)\/dismiss$/)
  if (method === 'POST' && match) {
    const otherId = Number(match[1])
    if (!recommendationsFor(me).includes(otherId)) return notFound()
    dismiss(me.id, otherId)
    save()
    return noContent()
  }

  // POST /connection-requests/{id}, .../accept, .../dismiss
  match = path.match(/^\/connection-requests\/(\d+)(\/accept|\/dismiss)?$/)
  if (method === 'POST' && match) {
    if (!isComplete(me)) return incomplete()
    const otherId = Number(match[1])
    const existing = connectionBetween(me.id, otherId)
    const theyAskedMe =
      existing?.status === 'PENDING' && existing.requesterId === otherId ? existing : undefined

    if (match[2] === '/accept') {
      if (!theyAskedMe) return notFound()
      theyAskedMe.status = 'ACCEPTED'
    } else if (match[2] === '/dismiss') {
      if (!theyAskedMe) return notFound()
      removeConnection(theyAskedMe)
      dismiss(me.id, otherId)
    } else if (theyAskedMe) {
      theyAskedMe.status = 'ACCEPTED' // both asked each other: auto-accept (decisions 7)
    } else if (!existing) {
      // Sending again, or to someone already connected, is a harmless 204
      if (!recommendationsFor(me).includes(otherId)) return notFound()
      db.connections.push({ requesterId: me.id, addresseeId: otherId, status: 'PENDING' })
    }
    save()
    return noContent()
  }

  // DELETE /connections/{id}: disconnect
  match = path.match(/^\/connections\/(\d+)$/)
  if (method === 'DELETE' && match) {
    const otherId = Number(match[1])
    const connection = connectionBetween(me.id, otherId)
    if (connection?.status !== 'ACCEPTED') return notFound()
    removeConnection(connection)
    dismiss(me.id, otherId)
    save()
    return noContent()
  }

  return fail(404, 'NOT_FOUND', `Mock has no route for ${route}.`)
}
