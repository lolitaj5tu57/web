// One function per endpoint in docs/decisions.md (section 9).
// Pages import from here, never call fetch directly.
import type {
  Account,
  Bio,
  ChatSummary,
  City,
  Credentials,
  IdOnly,
  Message,
  MessagePage,
  OpenChatResponse,
  Presence,
  LocationPreferences,
  Profile,
  TokenResponse,
  UnreadTotal,
  UpdateBioRequest,
  UpdateNameRequest,
  UpdateProfileRequest,
  UserId,
  UserSummary,
} from '../types/api'
import { request } from './client'

export const authApi = {
  register: (body: Credentials) => request<TokenResponse>('POST', '/auth/register', body),
  login: (body: Credentials) => request<TokenResponse>('POST', '/auth/login', body),
}

export const meApi = {
  account: () => request<Account>('GET', '/me/account'),
  summary: () => request<UserSummary>('GET', '/me'),
  profile: () => request<Profile>('GET', '/me/profile'),
  bio: () => request<Bio>('GET', '/me/bio'),
  location: () => request<LocationPreferences>('GET', '/me/location?gpsOnly=true'),
  updateLocation: (body: LocationPreferences) => request<LocationPreferences>('PUT', '/me/location', body),
  updateName: (body: UpdateNameRequest) => request<UserSummary>('PUT', '/me', body),
  updateProfile: (body: UpdateProfileRequest) => request<Profile>('PUT', '/me/profile', body),
  updateBio: (body: UpdateBioRequest) => request<Bio>('PUT', '/me/bio', body),
  uploadPicture: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return request<UserSummary>('POST', '/me/picture', form)
  },
  deletePicture: () => request<void>('DELETE', '/me/picture'),
}

export const usersApi = {
  summary: (id: UserId) => request<UserSummary>('GET', `/users/${id}`),
  profile: (id: UserId) => request<Profile>('GET', `/users/${id}/profile`),
  bio: (id: UserId) => request<Bio>('GET', `/users/${id}/bio`),
  /** Extra: 404 when the backend runs without ONLINE_STATUS=true. */
  presence: (id: UserId) => request<Presence>('GET', `/users/${id}/presence`),
}

export const citiesApi = {
  list: () => request<City[]>('GET', '/cities'),
}

export const recommendationsApi = {
  list: () => request<IdOnly[]>('GET', '/recommendations'),
  dismiss: (id: UserId) => request<void>('POST', `/recommendations/${id}/dismiss`),
}

export const connectionsApi = {
  list: () => request<IdOnly[]>('GET', '/connections'),
  disconnect: (id: UserId) => request<void>('DELETE', `/connections/${id}`),
  incomingRequests: () => request<IdOnly[]>('GET', '/connection-requests'),
  sendRequest: (id: UserId) => request<void>('POST', `/connection-requests/${id}`),
  acceptRequest: (id: UserId) => request<void>('POST', `/connection-requests/${id}/accept`),
  dismissRequest: (id: UserId) => request<void>('POST', `/connection-requests/${id}/dismiss`),
}

export const chatsApi = {
  list: () => request<ChatSummary[]>('GET', '/chats'),
  /** Start the chat with this user, or get the one that already exists. */
  open: (userId: UserId) => request<OpenChatResponse>('POST', `/chats/with/${userId}`),
  unread: () => request<UnreadTotal>('GET', '/chats/unread'),
  /** One page, newest first. before = id of the oldest message already on screen. */
  messages: (chatId: number, before?: number) =>
    request<MessagePage>('GET', `/chats/${chatId}/messages${before ? `?before=${before}` : ''}`),
  send: (chatId: number, content: string) =>
    request<Message>('POST', `/chats/${chatId}/messages`, { content }),
  markRead: (chatId: number) => request<void>('POST', `/chats/${chatId}/read`),
}
