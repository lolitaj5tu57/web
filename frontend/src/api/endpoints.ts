// One function per endpoint in docs/decisions.md (section 9).
// Pages import from here, never call fetch directly.
import type {
  Account,
  Bio,
  City,
  Credentials,
  IdOnly,
  Profile,
  TokenResponse,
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
