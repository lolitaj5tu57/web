import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { connectionsApi, meApi } from '../api/endpoints'
import { loadUserCards, type UserCard } from '../api/users'
import { PersonCard } from '../components/PersonCard'
import { Spinner } from '../components/Spinner'
import { useOpenChat } from '../hooks/useOpenChat'
import type { Bio } from '../types/api'
import { errorMessage } from '../utils/errors'

interface Loaded {
  cards: UserCard[]
  me: Bio
}

/** Everyone I am connected to, newest connection first. */
async function loadConnections(): Promise<Loaded> {
  const [ids, me] = await Promise.all([connectionsApi.list(), meApi.bio()])
  return { cards: await loadUserCards(ids), me }
}

export function ConnectionsPage() {
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const { openChat, opening, error: chatError } = useOpenChat()

  useEffect(() => {
    let cancelled = false
    loadConnections().then(
      (data) => {
        if (!cancelled) setLoaded(data)
      },
      (error) => {
        if (!cancelled) setLoadError(errorMessage(error, 'Could not load your connections.'))
      },
    )
    return () => {
      cancelled = true
    }
  }, [])

  if (loadError) {
    return (
      <section className="card empty-state">
        <h1>Connections</h1>
        <p className="form-error">{loadError}</p>
      </section>
    )
  }
  if (!loaded) return <Spinner />

  return (
    <div className="list-page">
      <header className="page-header">
        <h1>Connections</h1>
        <p className="muted">Your accountability buddies and mentors. Open a profile to disconnect.</p>
      </header>

      {chatError ? <p className="form-error">{chatError}</p> : null}

      {loaded.cards.length === 0 ? (
        <section className="card empty-state">
          <h2>No connections yet</h2>
          <p className="muted">Send a request from Discover, or accept one in Requests.</p>
          <Link to="/recommendations" className="btn btn-ghost">
            Go to Discover
          </Link>
        </section>
      ) : (
        <div className="person-grid">
          {loaded.cards.map((user) => (
            <PersonCard key={user.id} user={user} me={loaded.me}>
              <button
                type="button"
                className="btn btn-primary"
                disabled={opening}
                onClick={() => openChat(user.id)}
              >
                Chat
              </button>
              <Link to={`/users/${user.id}`} className="btn btn-ghost">
                Profile
              </Link>
            </PersonCard>
          ))}
        </div>
      )}
    </div>
  )
}
