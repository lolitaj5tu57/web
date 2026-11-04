// Fake backend for frontend work before the real API is ready.
// Only used when VITE_USE_MOCKS=true (see .env.example). It follows the
// contract in docs/decisions.md, so switching to the real backend needs no
// code changes. Data is kept in localStorage so a refresh keeps it.
//
// Demo account: mia@quitters.test / Password123! (complete profile)

interface MockUser {
  id: number
  email: string
  password: string
  name: string | null
  pictureUrl: string | null
  aboutMe: string | null
  myGoal: string | null
  bio: {
    city: string | null
    struggles: string[]
    beaten: string[]
    instead: string[]
    chronotype: string | null
    checkInStyles: string[]
    tone: string | null
  }
}

interface MockDb {
  nextId: number
  users: MockUser[]
}

export interface MockResult {
  status: number
  body?: unknown
}

const STORAGE_KEY = 'quitters.mock'

const CITIES = [
  'Tallinn', 'Tartu', 'Narva', 'Pärnu', 'Kohtla-Järve',
  'Jõhvi', 'Viljandi', 'Rakvere', 'Haapsalu', 'Kuressaare',
].map((name, i) => ({ id: i + 1, name }))

function seed(): MockDb {
  return {
    nextId: 2,
    users: [
      {
        id: 1,
        email: 'mia@quitters.test',
        password: 'Password123!',
        name: 'Mia',
        pictureUrl: null,
        aboutMe: 'Trying to get my mornings back.',
        myGoal: 'Phone out of the bedroom by 23:00',
        bio: {
          city: 'Tallinn',
          struggles: ['DOOMSCROLLING', 'SNOOZE_BUTTON'],
          beaten: [],
          instead: ['READING', 'RUNNING'],
          chronotype: 'EARLY_BIRD',
          checkInStyles: ['DAILY_TEXTS'],
          tone: 'GENTLE_CHEERLEADER',
        },
      },
    ],
  }
}

let db: MockDb = load()

function load(): MockDb {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) return JSON.parse(raw) as MockDb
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

const ok = (body?: unknown, status = 200): MockResult => ({ status, body })
const fail = (status: number, error: string, message: string): MockResult => ({
  status,
  body: { error, message },
})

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
  return db.users.find((u) => u.id === Number(match[1]))
}

const summary = (u: MockUser) => ({ id: u.id, name: u.name, pictureUrl: u.pictureUrl })
const profile = (u: MockUser) => ({ id: u.id, aboutMe: u.aboutMe, myGoal: u.myGoal })
const bio = (u: MockUser) => ({ id: u.id, ...u.bio })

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
      return fail(400, 'VALIDATION_ERROR', 'Enter a valid email address.')
    }
    if (password.length < 8 || password.length > 72) {
      return fail(400, 'VALIDATION_ERROR', 'Password must be 8 to 72 characters.')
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
    if (!user) return fail(401, 'INVALID_CREDENTIALS', 'Wrong email or password.')
    return ok({ token: `mock-token-${user.id}` })
  }

  // ---- Logged in ----
  const me = userFromToken(token)
  if (!me) return fail(401, 'UNAUTHORIZED', 'Please log in.')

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
        return fail(400, 'VALIDATION_ERROR', 'Name must be 2 to 30 characters.')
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
      if (!(file instanceof File)) return fail(400, 'VALIDATION_ERROR', 'No file uploaded.')
      // Blob URLs only live until the page reloads; good enough for a mock.
      me.pictureUrl = URL.createObjectURL(file)
      save()
      return ok(summary(me))
    }
    case 'DELETE /me/picture':
      me.pictureUrl = null
      save()
      return ok(undefined, 204)
    case 'GET /cities':
      return ok(CITIES)
    case 'GET /recommendations':
    case 'GET /connections':
    case 'GET /connection-requests':
      if (route === 'GET /recommendations' && !isComplete(me)) {
        return fail(403, 'PROFILE_INCOMPLETE', 'Complete your profile first.')
      }
      return ok([])
  }

  return fail(404, 'NOT_FOUND', `Mock has no route for ${route}.`)
}
