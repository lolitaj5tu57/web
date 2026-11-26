// Mirrors the API contract in docs/decisions.md (section 9).
// If the backend changes a field, change it here in the same PR.
import type {
  CHECK_IN_STYLES,
  CHRONOTYPES,
  HABITS,
  INSTEAD_ACTIVITIES,
  TONES,
} from '../constants/options'

export type Habit = (typeof HABITS)[number]
export type InsteadActivity = (typeof INSTEAD_ACTIVITIES)[number]
export type Chronotype = (typeof CHRONOTYPES)[number]
export type CheckInStyle = (typeof CHECK_IN_STYLES)[number]
export type Tone = (typeof TONES)[number]

export type UserId = number

// ---- Auth ----
export interface Credentials {
  email: string
  password: string
}

export interface TokenResponse {
  token: string
}

/** GET /me/account. The only response that contains an email. */
export interface Account {
  id: UserId
  email: string
  profileComplete: boolean
}

// ---- Users (/users/{id} and /me) ----
export interface UserSummary {
  id: UserId
  name: string | null
  /** null when the user has no picture: show the 👤 placeholder. */
  pictureUrl: string | null
}

export interface Profile {
  id: UserId
  aboutMe: string | null
  myGoal: string | null
}

export interface Bio {
  id: UserId
  /** City name, one of GET /cities. */
  city: string | null
  struggles: Habit[]
  beaten: Habit[]
  instead: InsteadActivity[]
  chronotype: Chronotype | null
  checkInStyles: CheckInStyle[]
  tone: Tone | null
}

// Request bodies for the PUT endpoints (no id: the server knows who "me" is).
export interface UpdateNameRequest {
  name: string
}

export type UpdateProfileRequest = Omit<Profile, 'id'>
export type UpdateBioRequest = Omit<Bio, 'id'>

export interface City {
  id: number
  name: string
}

/** Editable GPS preferences; null coordinates mean use the current city's centre. */
export interface LocationPreferences {
  latitude: number | null
  longitude: number | null
  maxRadiusKm: number
}

export interface IdOnly {
  id: UserId
}

// ---- Chat ----
export interface ChatSummary {
  chatId: number
  otherUserId: UserId
  lastMessageAt: string | null
  preview: string | null
  unreadCount: number
}

export interface Message {
  id: number
  chatId: number
  senderId: UserId
  content: string
  /** ISO 8601 UTC. */
  createdAt: string
}

export interface MessagePage {
  /** Newest first. */
  messages: Message[]
  /** There are older messages: load them with ?before=(id of the last one here). */
  hasMore: boolean
}

export interface OpenChatResponse {
  chatId: number
}

export interface UnreadTotal {
  total: number
}

// ---- Typing indicator (extra) ----
/** Pushed to /user/queue/typing. The client sends {chatId} to /app/typing while typing. */
export interface TypingEvent {
  chatId: number
  userId: UserId
  typing: boolean
}

// ---- Online status (extra, off unless the backend runs with ONLINE_STATUS=true) ----
export interface Presence {
  id: UserId
  online: boolean
}

// ---- Errors ----
export interface ApiErrorBody {
  error: string
  message?: string
}
