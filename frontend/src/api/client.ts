// Every API call goes through request(): it adds the JWT, parses JSON
// and turns error responses into ApiError.
import type { ApiErrorBody } from '../types/api'
import { readToken } from './tokenStorage'

export const BASE_URL = (import.meta.env.VITE_API_URL ?? 'http://localhost:8080').replace(/\/$/, '')

export class ApiError extends Error {
  readonly status: number
  readonly code: string

  constructor(status: number, code: string, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

type Method = 'GET' | 'POST' | 'PUT' | 'DELETE'

let unauthorizedHandler: (() => void) | null = null

/** Called on any 401 from a logged-in request (expired or invalid token). */
export function onUnauthorized(handler: (() => void) | null): void {
  unauthorizedHandler = handler
}

export async function request<T>(method: Method, path: string, body?: unknown): Promise<T> {
  const token = readToken()

  // Dev only: VITE_USE_MOCKS=true answers from an in-memory fake backend.
  // The mock is loaded only here, so normal builds do not include it.
  if (import.meta.env.VITE_USE_MOCKS === 'true') {
    const { mockRequest } = await import('./mock')
    const result = mockRequest(method, path, body, token)
    if (result.status >= 400) throw toApiError(result.status, result.body, token)
    return result.body as T
  }

  const headers: Record<string, string> = { Accept: 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`

  let payload: BodyInit | undefined
  if (body instanceof FormData) {
    payload = body // the browser sets the multipart boundary itself
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json'
    payload = JSON.stringify(body)
  }

  let response: Response
  try {
    response = await fetch(`${BASE_URL}${path}`, { method, headers, body: payload })
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', 'Could not reach the server. Is the backend running?')
  }

  const text = await response.text()
  let data: unknown = undefined
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      data = undefined
    }
  }

  if (!response.ok) throw toApiError(response.status, data, token)
  return data as T
}

function toApiError(status: number, data: unknown, token: string | null): ApiError {
  if (status === 401 && token && unauthorizedHandler) unauthorizedHandler()

  const body = (data ?? {}) as Partial<ApiErrorBody>
  const code = typeof body.error === 'string' ? body.error : `HTTP_${status}`
  const message = typeof body.message === 'string' && body.message ? body.message : defaultMessage(status)
  return new ApiError(status, code, message)
}

function defaultMessage(status: number): string {
  if (status === 401) return 'Your session has expired. Please log in again.'
  if (status === 403) return 'You are not allowed to do that.'
  if (status === 404) return 'Not found.'
  if (status >= 500) return 'Something went wrong on the server. Please try again.'
  return 'Request failed.'
}

/**
 * Loads an image that needs the JWT (profile pictures are private, so an
 * <img src> alone cannot load them). Returns a Blob the caller turns into an
 * object URL.
 */
export async function requestImage(url: string): Promise<Blob> {
  const fullUrl = /^https?:/.test(url) ? url : `${BASE_URL}${url}`
  const token = readToken()
  const headers: Record<string, string> = {}
  if (token) headers.Authorization = `Bearer ${token}`

  let response: Response
  try {
    response = await fetch(fullUrl, { headers })
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', 'Could not load the picture.')
  }
  if (!response.ok) throw toApiError(response.status, undefined, token)
  return response.blob()
}
