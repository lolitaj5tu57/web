import type { LocationPreferences } from '../types/api'

// Fake backend for frontend work before the real API is ready.
// Only used when VITE_USE_MOCKS=true (see .env.example). It follows the
// contract in docs/decisions.md, so switching to the real backend needs no
// code changes. Data is kept in localStorage so a refresh keeps it.
//
// Demo accounts (all with password Password123!), same as decisions section 12:
//   mia@quitters.test    complete profile, sees Jonas and Sara as recommendations
//   jonas, sara, lena, tom, erik @quitters.test   the showcase users from section 5.5
//   karl@quitters.test   has already sent Mia a connection request
//   anna@quitters.test   is already connected with Mia, and they already have a chat
//
// Real-time: there is no WebSocket server here, so the mock "pushes" events through
// onMockPush (RealtimeProvider listens to it). When you send a message, the other
// person answers a moment later, so live messages can be tested with one browser.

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
  location?: LocationPreferences
}

// One row per pair, like the connections table: a request (PENDING) or a connection (ACCEPTED)
interface MockConnection {
  requesterId: number
  addresseeId: number
  status: 'PENDING' | 'ACCEPTED'
}

// [userId, dismissedUserId], like the dismissals table
type MockDismissal = [number, number]

// Like the chats table: one per pair
interface MockChat {
  id: number
  userA: number
  userB: number
  lastMessageAt: string | null
}

// Like the messages table
interface MockMessage {
  id: number
  chatId: number
  senderId: number
  content: string
  createdAt: string
  readAt: string | null
}

interface MockDb {
  version: number
  nextId: number
  users: MockUser[]
  connections: MockConnection[] // oldest first, so "newest first" = reversed
  dismissals: MockDismissal[]
  chats: MockChat[]
  messages: MockMessage[] // oldest first
}

export interface MockResult {
  status: number
  body?: unknown
}

const STORAGE_KEY = 'quitters.mock'
// Bump this when the shape of MockDb or the seed changes: old saved data is thrown away.
const VERSION = 4
const PASSWORD = 'Password123!'

const MIN_SCORE = 40 // decisions 5.3
const PAGE_SIZE = 30 // decisions 8: 30 messages per page, max 50
const MAX_PAGE_SIZE = 50
const ONLINE = new Set([7, 8]) // Karl and Anna are "online" in the mock
const MAX_RECOMMENDATIONS = 10 // decisions 5.4

const CITIES = [
  'Tallinn', 'Tartu', 'Narva', 'Pärnu', 'Kohtla-Järve',
  'Jõhvi', 'Viljandi', 'Rakvere', 'Haapsalu', 'Kuressaare',
].map((name, i) => ({ id: i + 1, name }))

const CITY_CENTRES: Record<string, [number, number]> = {
  Tallinn: [59.4370, 24.7536], Tartu: [58.3776, 26.7290], Narva: [59.3797, 28.1791],
  Pärnu: [58.3859, 24.4971], 'Kohtla-Järve': [59.3986, 27.2731], Jõhvi: [59.3592, 27.4211],
  Viljandi: [58.3639, 25.5900], Rakvere: [59.3464, 26.3558], Haapsalu: [58.9431, 23.5414],
  Kuressaare: [58.2481, 22.5039],
}

function preferences(user: MockUser): LocationPreferences {
  return user.location ?? { latitude: null, longitude: null, maxRadiusKm: 25 }
}

function effectiveLocation(user: MockUser): LocationPreferences {
  const saved = preferences(user)
  const centre = CITY_CENTRES[user.bio.city ?? '']
  return saved.latitude !== null || !centre ? saved
    : { ...saved, latitude: centre[0], longitude: centre[1] }
}

function withinMutualRadius(first: MockUser, second: MockUser): boolean {
  const a = effectiveLocation(first)
  const b = effectiveLocation(second)
  if (a.latitude === null || a.longitude === null || b.latitude === null || b.longitude === null) return false
  const radians = (value: number) => value * Math.PI / 180
  const haversine = Math.sin(radians(b.latitude - a.latitude) / 2) ** 2
    + Math.cos(radians(a.latitude)) * Math.cos(radians(b.latitude))
    * Math.sin(radians(b.longitude - a.longitude) / 2) ** 2
  const distanceKm = 6371 * 2 * Math.asin(Math.sqrt(Math.min(1, haversine)))
  return distanceKm <= Math.min(a.maxRadiusKm, b.maxRadiusKm)
}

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
      struggles: ['DOOMSCROLLING', 'COUCH_POTATOING'],
      beaten: [],
      instead: ['JIGSAW_PUZZLES', 'ICE_SWIMMING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS'],
      tone: 'GENTLE_CHEERLEADER',
    }),
    person(2, 'Jonas', 'Quit doomscrolling two years ago, happy to help.', 'Finish my thesis', {
      city: 'Tallinn',
      struggles: ['PROCRASTINATION'],
      beaten: ['DOOMSCROLLING', 'COUCH_POTATOING'],
      instead: ['JIGSAW_PUZZLES', 'LEGO_BUILDING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS', 'WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(3, 'Sara', 'Night snacks and endless feeds, we can do this.', 'No phone at dinner', {
      city: 'Tallinn',
      struggles: ['DOOMSCROLLING', 'SUGAR_SNACKING'],
      beaten: [],
      instead: ['JIGSAW_PUZZLES', 'ICE_SWIMMING', 'KNITTING'],
      chronotype: 'FLEXIBLE',
      checkInStyles: ['DAILY_TEXTS'],
      tone: 'GENTLE_CHEERLEADER',
    }),
    person(4, 'Lena', 'Third coffee, still on the couch.', 'Up at 7 every weekday', {
      city: 'Tallinn',
      struggles: ['COUCH_POTATOING', 'PROCRASTINATION', 'COFFEE_OVERLOAD'],
      beaten: [],
      instead: ['GYM'],
      chronotype: 'NIGHT_OWL',
      checkInStyles: ['WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(5, 'Tom', 'One more game, every night.', 'Bed before 1am', {
      city: 'Tallinn',
      struggles: ['GAMING_MARATHONS'],
      beaten: ['FRIDGE_STARING'],
      instead: ['GYM'],
      chronotype: 'NIGHT_OWL',
      checkInStyles: ['WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(6, 'Erik', 'Beat my phone habit, now fighting deadlines.', 'Submit things on time', {
      city: 'Tartu', // same bio as Jonas, but too far from Mia
      struggles: ['PROCRASTINATION'],
      beaten: ['DOOMSCROLLING', 'COUCH_POTATOING'],
      instead: ['JIGSAW_PUZZLES', 'LEGO_BUILDING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS', 'WEEKLY_CALL'],
      tone: 'STRICT_DRILL_SERGEANT',
    }),
    person(7, 'Karl', 'Forty tabs open and a feed in the other hand.', 'One hour screen-free a day', {
      city: 'Tallinn',
      struggles: ['DOOMSCROLLING', 'TAB_HOARDING'],
      beaten: [],
      instead: ['ICE_SWIMMING', 'SCUBA_DIVING'],
      chronotype: 'EARLY_BIRD',
      checkInStyles: ['DAILY_TEXTS'],
      tone: 'EITHER_WORKS',
    }),
    person(8, 'Anna', 'Former couch potato. Now I just get up and go.', 'Keep the streak going', {
      city: 'Tallinn',
      struggles: ['NAIL_BITING'],
      beaten: ['COUCH_POTATOING'],
      instead: ['JIGSAW_PUZZLES', 'BEEKEEPING'],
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
    chats: [{ id: 1, userA: 1, userB: 8, lastMessageAt: null }],
    messages: seedMessages(),
  }
}

// 40 messages between Mia (1) and Anna (8) over the last 3 days, so "load older" has
// something to load. The last two are from Anna and unread, so Mia sees a badge.
function seedMessages(): MockMessage[] {
  const lines = [
    [8, 'Hey Mia! Saw you fight the couch too 😅'],
    [1, 'Haha yes. It wins most evenings.'],
    [8, 'I used to be the same. Shoes by the door fixed it for me.'],
    [1, 'Okay, trying that tonight.'],
    [8, 'Daily check-in tomorrow at 7?'],
    [1, 'Deal!'],
  ]
  const now = Date.now()
  const start = now - 3 * 24 * 60 * 60 * 1000
  const total = 40
  return Array.from({ length: total }, (_, i) => {
    const [senderId, content] = i >= total - 2
      ? [8, i === total - 1 ? 'How did this morning go?' : 'Out the door at 7 today 💪']
      : lines[i % lines.length]
    const createdAt = new Date(start + ((now - start - 60_000) * i) / (total - 1)).toISOString()
    return {
      id: i + 1,
      chatId: 1,
      senderId: senderId as number,
      content: content as string,
      createdAt,
      readAt: i >= total - 2 ? null : createdAt,
    }
  })
}

let db: MockDb = load()
syncLastMessageTimes()

function syncLastMessageTimes(): void {
  for (const chat of db.chats) {
    const last = db.messages.filter((m) => m.chatId === chat.id).at(-1)
    chat.lastMessageAt = last?.createdAt ?? chat.lastMessageAt
  }
}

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
          withinMutualRadius(me, other) &&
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

// ---------- Chat (decisions section 8) ----------

type MockPushListener = (userId: number, queue: string, payload: unknown) => void
const pushListeners = new Set<MockPushListener>()

/** What the WebSocket would deliver. RealtimeProvider keeps only the events for the logged-in user. */
export function onMockPush(listener: MockPushListener): () => void {
  pushListeners.add(listener)
  return () => {
    pushListeners.delete(listener)
  }
}

// Like the backend, events go out after the request has finished ("after commit").
function push(userId: number, queue: string, payload: unknown): void {
  setTimeout(() => pushListeners.forEach((listener) => listener(userId, queue, payload)), 0)
}

const isConnected = (a: number, b: number) => connectionBetween(a, b)?.status === 'ACCEPTED'
const otherInChat = (chat: MockChat, me: number) => (chat.userA === me ? chat.userB : chat.userA)

// Only the two users in the chat, and only while they are connected. Anything else: 404.
function accessibleChat(me: number, chatId: number): MockChat | undefined {
  const chat = db.chats.find((c) => c.id === chatId)
  if (!chat || (chat.userA !== me && chat.userB !== me)) return undefined
  return isConnected(me, otherInChat(chat, me)) ? chat : undefined
}

function chatRow(me: number, chat: MockChat) {
  const messages = db.messages.filter((m) => m.chatId === chat.id)
  return {
    chatId: chat.id,
    otherUserId: otherInChat(chat, me),
    lastMessageAt: chat.lastMessageAt,
    preview: messages.at(-1)?.content ?? null,
    unreadCount: messages.filter((m) => m.senderId !== me && m.readAt === null).length,
  }
}

// Latest message first; chats without messages last.
function chatList(me: number) {
  return db.chats
    .filter((chat) => accessibleChat(me, chat.id))
    .map((chat) => chatRow(me, chat))
    .sort((a, b) => (b.lastMessageAt ?? '').localeCompare(a.lastMessageAt ?? ''))
}

const unreadTotal = (me: number) => chatList(me).reduce((sum, row) => sum + row.unreadCount, 0)

const messageBody = (m: MockMessage) => ({
  id: m.id,
  chatId: m.chatId,
  senderId: m.senderId,
  content: m.content,
  createdAt: m.createdAt,
})

function addMessage(chat: MockChat, senderId: number, content: string): MockMessage {
  const message: MockMessage = {
    id: Math.max(0, ...db.messages.map((m) => m.id)) + 1,
    chatId: chat.id,
    senderId,
    content,
    createdAt: new Date().toISOString(),
    readAt: null,
  }
  db.messages.push(message)
  chat.lastMessageAt = message.createdAt
  save()
  // Same pushes as the backend's ChatEvents: the message and the chat row to both,
  // the unread total to the recipient.
  const recipient = otherInChat(chat, senderId)
  for (const user of [senderId, recipient]) {
    push(user, '/user/queue/messages', messageBody(message))
    push(user, '/user/queue/chats', chatRow(user, chat))
  }
  push(recipient, '/user/queue/unread', { total: unreadTotal(recipient) })
  return message
}

const REPLIES = [
  'Nice! Keep going 💪',
  'Proud of you. Same time tomorrow?',
  'Haha, I know that feeling.',
  'Small steps. You got this!',
]

// Mock only: the other person "types" for a moment, then answers, so the 💬 indicator and
// live messages can be seen with one browser.
function replyLater(chat: MockChat, from: number): void {
  const to = otherInChat(chat, from)
  setTimeout(() => push(to, '/user/queue/typing', { chatId: chat.id, userId: from, typing: true }), 400)
  setTimeout(() => {
    if (!accessibleChat(from, chat.id)) return // disconnected in the meantime
    addMessage(chat, from, REPLIES[Math.floor(Math.random() * REPLIES.length)])
  }, 2500)
}

/** What the browser sends over the WebSocket (/app/...). The mock's people can't see it, so it's ignored. */
export function mockSend(userId: number, destination: string, body: unknown): void {
  void userId
  void destination
  void body
}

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
      case 'GET /me/location':
        return ok(path.includes('gpsOnly=true') ? preferences(me) : effectiveLocation(me))
      case 'PUT /me/location': {
        const { latitude, longitude, maxRadiusKm } = data
        const validCoordinate = (value: unknown, min: number, max: number) =>
          typeof value === 'number' && Number.isFinite(value) && value >= min && value <= max
        if (typeof maxRadiusKm !== 'number' || !Number.isInteger(maxRadiusKm)
          || maxRadiusKm < 5 || maxRadiusKm > 200
          || !((latitude === null && longitude === null)
            || (validCoordinate(latitude, -90, 90) && validCoordinate(longitude, -180, 180)))) {
          return fail(400, 'VALIDATION_FAILED', 'Use valid coordinates and a radius from 5 to 200 km.')
        }
        if (latitude === null && !me.bio.city) return fail(400, 'CITY_REQUIRED', 'Select a city first.')
        me.location = { latitude, longitude, maxRadiusKm } as LocationPreferences
        save()
        return ok(effectiveLocation(me))
      }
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

    case 'GET /chats':
      return ok(chatList(me.id))

    case 'GET /chats/unread':
      return ok({ total: unreadTotal(me.id) })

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

  // GET /users/{id}/presence (extra)
  match = path.match(/^\/users\/(\d+)\/presence$/)
  if (method === 'GET' && match) {
    const otherId = Number(match[1])
    if (!findUser(otherId) || !canView(me, otherId)) return notFound()
    return ok({ id: otherId, online: ONLINE.has(otherId) })
  }

  // POST /chats/with/{userId}: start or resume
  match = path.match(/^\/chats\/with\/(\d+)$/)
  if (method === 'POST' && match) {
    const otherId = Number(match[1])
    if (!isConnected(me.id, otherId)) return notFound()
    const [userA, userB] = [Math.min(me.id, otherId), Math.max(me.id, otherId)]
    let chat = db.chats.find((c) => c.userA === userA && c.userB === userB)
    if (!chat) {
      chat = { id: Math.max(0, ...db.chats.map((c) => c.id)) + 1, userA, userB, lastMessageAt: null }
      db.chats.push(chat)
      save()
    }
    return ok({ chatId: chat.id })
  }

  // GET /chats/{id}/messages?before=&limit=, POST /chats/{id}/messages, POST /chats/{id}/read
  match = path.match(/^\/chats\/(\d+)\/(messages|read)(\?.*)?$/)
  if (match) {
    const chat = accessibleChat(me.id, Number(match[1]))
    if (!chat) return notFound()
    const inChat = db.messages.filter((m) => m.chatId === chat.id)

    if (method === 'GET' && match[2] === 'messages') {
      const query = new URLSearchParams(match[3]?.slice(1) ?? '')
      const before = query.get('before')
      const limit = Math.min(Math.max(Number(query.get('limit')) || PAGE_SIZE, 1), MAX_PAGE_SIZE)
      let older = inChat
      if (before) {
        const index = inChat.findIndex((m) => m.id === Number(before))
        if (index === -1) return notFound()
        older = inChat.slice(0, index)
      }
      const page = older.slice(-limit).reverse() // newest first, like the backend
      return ok({ messages: page.map(messageBody), hasMore: older.length > limit })
    }

    if (method === 'POST' && match[2] === 'messages') {
      const content = String(data.content ?? '')
      if (!content.trim() || content.length > 1000) {
        return fail(400, 'VALIDATION_FAILED', 'A message must be 1 to 1000 characters.')
      }
      const message = addMessage(chat, me.id, content)
      replyLater(chat, otherInChat(chat, me.id))
      return ok(messageBody(message), 201)
    }

    if (method === 'POST' && match[2] === 'read') {
      const unread = inChat.filter((m) => m.senderId !== me.id && m.readAt === null)
      if (unread.length) {
        const now = new Date().toISOString()
        unread.forEach((m) => (m.readAt = now))
        save()
        push(me.id, '/user/queue/chats', chatRow(me.id, chat))
        push(me.id, '/user/queue/unread', { total: unreadTotal(me.id) })
      }
      return noContent()
    }
  }

  return fail(404, 'NOT_FOUND', `Mock has no route for ${route}.`)
}
