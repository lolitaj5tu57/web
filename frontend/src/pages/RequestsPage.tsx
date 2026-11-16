import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import { connectionsApi, meApi } from '../api/endpoints'
import { loadUserCards, type UserCard } from '../api/users'
import { PersonCard } from '../components/PersonCard'
import { Spinner } from '../components/Spinner'
import type { Bio, UserId } from '../types/api'
import { errorMessage } from '../utils/errors'

interface Loaded {
  cards: UserCard[]
  me: Bio
}

/** People who sent ME a connection request, newest first (decisions section 7). */
async function loadRequests(): Promise<Loaded> {
  const [ids, me] = await Promise.all([connectionsApi.incomingRequests(), meApi.bio()])
  return { cards: await loadUserCards(ids), me }
}

export function RequestsPage() {
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [reloadKey, setReloadKey] = useState(0)
  const [busyId, setBusyId] = useState<UserId | null>(null)
  // The last answered request, so the message can link to the new connection.
  const [message, setMessage] = useState<{ text: string; error: boolean; userId?: UserId } | null>(null)

  useEffect(() => {
    let cancelled = false
    loadRequests().then(
      (data) => {
        if (!cancelled) setLoaded(data)
      },
      (error) => {
        if (!cancelled) setLoadError(errorMessage(error, 'Could not load your requests.'))
      },
    )
    return () => {
      cancelled = true
    }
  }, [reloadKey])

  async function handle(user: UserCard, action: 'accept' | 'decline') {
    const name = user.name ?? 'This person'
    setBusyId(user.id)
    setMessage(null)
    try {
      if (action === 'accept') {
        await connectionsApi.acceptRequest(user.id)
        setMessage({ text: `You and ${name} are now connected.`, error: false, userId: user.id })
      } else {
        await connectionsApi.dismissRequest(user.id)
        setMessage({ text: `Request from ${name} declined.`, error: false })
      }
      setLoaded((current) => current && { ...current, cards: current.cards.filter((c) => c.id !== user.id) })
    } catch (error) {
      const gone = error instanceof ApiError && error.status === 404
      setMessage({
        text: gone ? `The request from ${name} is no longer there.` : errorMessage(error, 'Something went wrong.'),
        error: true,
      })
    } finally {
      setBusyId(null)
      setReloadKey((key) => key + 1)
    }
  }

  if (loadError) {
    return (
      <section className="card empty-state">
        <h1>Requests</h1>
        <p className="form-error">{loadError}</p>
      </section>
    )
  }
  if (!loaded) return <Spinner />

  return (
    <div className="list-page">
      <header className="page-header">
        <h1>Requests</h1>
        <p className="muted">People who want to connect with you. Newest first.</p>
      </header>

      {message ? (
        <p className={message.error ? 'form-error' : 'form-success'} role="status">
          {message.text}{' '}
          {message.userId ? <Link to={`/users/${message.userId}`}>View profile</Link> : null}
        </p>
      ) : null}

      {loaded.cards.length === 0 ? (
        <section className="card empty-state">
          <h2>No requests right now</h2>
          <p className="muted">When someone wants to connect with you, they show up here.</p>
          <Link to="/recommendations" className="btn btn-ghost">
            Find people on Discover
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
                onClick={() => handle(user, 'accept')}
              >
                Accept
              </button>
              <button
                type="button"
                className="btn btn-ghost"
                disabled={busyId !== null}
                onClick={() => handle(user, 'decline')}
              >
                Decline
              </button>
            </PersonCard>
          ))}
        </div>
      )}
    </div>
  )
}
