// The JWT lives in localStorage so a page refresh keeps the user logged in.
// Storage can throw (private mode, blocked site data), so every access is guarded.
const KEY = 'quitters.token'

export function readToken(): string | null {
  try {
    return localStorage.getItem(KEY)
  } catch {
    return null
  }
}

export function writeToken(token: string | null): void {
  try {
    if (token) localStorage.setItem(KEY, token)
    else localStorage.removeItem(KEY)
  } catch {
    // Ignore: the session still works until the page is reloaded.
  }
}
