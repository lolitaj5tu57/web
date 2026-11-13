import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import { connectionsApi, meApi, recommendationsApi } from '../api/endpoints'
import { loadUserCards, type UserCard } from '../api/users'
import { PersonCard } from '../components/PersonCard'
import { Spinner } from '../components/Spinner'
import type { Bio, UserId } from '../types/api'
import { errorMessage } from '../utils/errors'

interface Loaded {
  cards: UserCard[]
  me: Bio
}

/** Ids from /recommendations (best first), each turned into a card, plus my bio for the "why". */
async function loadRecommendations(): Promise<Loaded> {
  const [ids, me] = await Promise.all([recommendationsApi.list(), meApi.bio()])
  return { cards: await loadUserCards(ids), me }
}

export function RecommendationsPage() {
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  // Changing this number loads the list again (see useEffect below).
  const [reloadKey, setReloadKey] = useState(0)
  const [busyId, setBusyId] = useState<UserId | null>(null)
  const [message, setMessage] = useState<{ text: string; error: boolean } | null>(null)

  useEffect(() => {
    let cancelled = false
    loadRecommendations().then(
      (data) => {
        if (!cancelled) setLoaded(data)
      },
      (error) => {
        if (!cancelled) setLoadError(errorMessage(error, 'Could not load your recommendations.'))
      },
    )
    return () => {
      cancelled = true
    }
  }, [reloadKey])

  async function handle(user: UserCard, action: 'connect' | 'dismiss') {
    const name = user.name ?? 'This person'
    setBusyId(user.id)
    setMessage(null)
    try {
      if (action === 'connect') {
        await connectionsApi.sendRequest(user.id)
        setMessage({ text: `Request sent to ${name}. They'll show up in your connections once they accept.`, error: false })
      } else {
        await recommendationsApi.dismiss(user.id)
        setMessage({ text: `${name} won't be recommended to you again.`, error: false })
      }
      // Take the card out right away, without waiting for the reload.
      setLoaded((current) => current && { ...current, cards: current.cards.filter((c) => c.id !== user.id) })
    } catch (error) {
      const gone = error instanceof ApiError && error.status === 404
      setMessage({ text: gone ? `${name} is no longer available.` : errorMessage(error, 'Something went wrong.'), error: true })
    } finally {
      setBusyId(null)
      // Recommendations are computed live: someone new may take the free spot.
      setReloadKey((key) => key + 1)
    }
  }

  if (loadError) {
    return (
      <section className="card empty-state">
        <h1>Discover</h1>
        <p className="form-error">{loadError}</p>
      </section>
    )
  }
  if (!loaded) return <Spinner />

  return (
    <div className="list-page">
      <header className="page-header">
        <h1>Discover</h1>
        <p className="muted">
          People in your city who fight the same habits, or already beat yours. Best match first.
        </p>
      </header>

      {message ? (
        <p className={message.error ? 'form-error' : 'form-success'} role="status">
          {message.text}
        </p>
      ) : null}

      {loaded.cards.length === 0 ? (
        <section className="card empty-state">
          <h2>No matches right now</h2>
          <p className="muted">
            We match you with people who share a struggle with you, or who already beat one of yours. Adding
            more habits or activities to your bio can bring new matches.
          </p>
          <Link to="/profile" className="btn btn-ghost">
            Edit my bio
          </Link>
        </section>
      ) : (
        <div className="person-grid">
          {loaded.cards.map((user) => (
            <PersonCard key={user.id} user={user} me={loaded.me}>
              <button
                type="button"
                className="btn btn-primary"
                disabled={busyId !== null}
                onClick={() => handle(user, 'connect')}
              >
                Connect
              </button>
              <button
                type="button"
                className="btn btn-ghost"
                disabled={busyId !== null}
                onClick={() => handle(user, 'dismiss')}
              >
                Not for me
              </button>
            </PersonCard>
          ))}
        </div>
      )}
    </div>
  )
}
