import { useEffect, useState } from 'react'
import { Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiError } from '../api/client'
import { connectionsApi, meApi, recommendationsApi } from '../api/endpoints'
import { loadUserDetails, type UserDetails } from '../api/users'
import { Avatar } from '../components/Avatar'
import { BioDetails } from '../components/BioDetails'
import { OnlineStatus } from '../components/OnlineStatus'
import { Spinner } from '../components/Spinner'
import { useAuth } from '../context/useAuth'
import { useOpenChat } from '../hooks/useOpenChat'
import type { Bio, IdOnly, UserId } from '../types/api'
import { errorMessage } from '../utils/errors'
import { matchReasons } from '../utils/matchReasons'
import { NotFoundPage } from './NotFoundPage'

/**
 * How I am related to this person. It decides which buttons the page shows.
 * The API has no "relation" endpoint, so it comes from the three id lists.
 */
type Relation = 'recommended' | 'theyAsked' | 'iAsked' | 'connected'

interface Loaded {
  user: UserDetails
  me: Bio
  relation: Relation
}

async function loadPage(id: UserId): Promise<Loaded> {
  const [user, me, recommendations, incoming, connections] = await Promise.all([
    loadUserDetails(id), // 404 if I am not allowed to see this person
    meApi.bio(),
    recommendationsApi.list(),
    connectionsApi.incomingRequests(),
    connectionsApi.list(),
  ])
  const has = (list: IdOnly[]) => list.some((item) => item.id === id)
  // If I can see them (no 404) and they are in none of the lists, the only case left
  // in decisions section 6 is a pending request from me to them.
  const relation: Relation = has(connections)
    ? 'connected'
    : has(incoming)
      ? 'theyAsked'
      : has(recommendations)
        ? 'recommended'
        : 'iAsked'
  return { user, me, relation }
}

export function UserProfilePage() {
  const { id: param } = useParams()
  const { account } = useAuth()
  const id = Number(param)
  const validId = Number.isInteger(id) && id > 0

  // My own profile has its own page, where I can edit it.
  if (validId && id === account?.id) return <Navigate to="/profile" replace />
  if (!validId) return <NotFoundPage />
  // key: a different id = a fresh page, so no data from the previous person stays on screen.
  return <UserProfile key={id} id={id} />
}

function UserProfile({ id }: { id: UserId }) {
  const navigate = useNavigate()
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [notFound, setNotFound] = useState(false)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [reloadKey, setReloadKey] = useState(0)
  const [busy, setBusy] = useState(false)
  const [actionError, setActionError] = useState<string | null>(null)
  const [confirmDisconnect, setConfirmDisconnect] = useState(false)
  const { openChat, opening, error: chatError } = useOpenChat()

  useEffect(() => {
    let cancelled = false
    loadPage(id).then(
      (data) => {
        if (!cancelled) setLoaded(data)
      },
      (error) => {
        if (cancelled) return
        // Not visible and not existing get the same 404, and the same page here.
        if (error instanceof ApiError && error.status === 404) setNotFound(true)
        else setLoadError(errorMessage(error, 'Could not load this profile.'))
      },
    )
    return () => {
      cancelled = true
    }
  }, [id, reloadKey])

  /** Runs one action, then either reloads this page or leaves it. */
  async function run(action: () => Promise<void>, leaveTo?: string) {
    setBusy(true)
    setActionError(null)
    try {
      await action()
      // After dismissing, declining or disconnecting I can no longer see them (404),
      // so go back to the list the person came from.
      if (leaveTo) navigate(leaveTo)
      else setReloadKey((key) => key + 1)
    } catch (error) {
      setActionError(errorMessage(error, 'Something went wrong.'))
    } finally {
      setBusy(false)
      setConfirmDisconnect(false)
    }
  }

  if (notFound) return <NotFoundPage />
  if (loadError) {
    return (
      <section className="card empty-state">
        <h1>Profile</h1>
        <p className="form-error">{loadError}</p>
      </section>
    )
  }
  if (!loaded) return <Spinner />

  const { user, me, relation } = loaded
  const name = user.name ?? 'This person'
  const reasons = matchReasons(me, user.bio)

  return (
    <div className="profile-page">
      <section className="card profile-hero">
        <Avatar pictureUrl={user.pictureUrl} name={user.name} size={112} />
        <div className="profile-hero-text">
          <h1>{name}</h1>
          {user.bio.city ? <p className="person-city">{user.bio.city}</p> : null}
          <OnlineStatus userId={id} />
          {user.profile.myGoal ? (
            <p className="profile-goal">
              <span className="muted-label">Goal</span> {user.profile.myGoal}
            </p>
          ) : null}
        </div>
      </section>

      <section className="card profile-actions" aria-label="Actions">
        <RelationText relation={relation} name={name} />
        <div className="person-actions">
          {relation === 'recommended' ? (
            <>
              <button
                type="button"
                className="btn btn-primary"
                disabled={busy}
                onClick={() => run(() => connectionsApi.sendRequest(id))}
              >
                Connect
              </button>
              <button
                type="button"
                className="btn btn-ghost"
                disabled={busy}
                onClick={() => run(() => recommendationsApi.dismiss(id), '/recommendations')}
              >
                Not for me
              </button>
            </>
          ) : null}

          {relation === 'theyAsked' ? (
            <>
              <button
                type="button"
                className="btn btn-primary"
                disabled={busy}
                onClick={() => run(() => connectionsApi.acceptRequest(id))}
              >
                Accept
              </button>
              <button
                type="button"
                className="btn btn-ghost"
                disabled={busy}
                onClick={() => run(() => connectionsApi.dismissRequest(id), '/requests')}
              >
                Decline
              </button>
            </>
          ) : null}

          {relation === 'connected' ? (
            <>
              <button type="button" className="btn btn-primary" disabled={opening} onClick={() => openChat(id)}>
                Chat
              </button>
              {confirmDisconnect ? (
                <>
                  <button
                    type="button"
                    className="btn btn-ghost btn-danger"
                    disabled={busy}
                    onClick={() => run(() => connectionsApi.disconnect(id), '/connections')}
                  >
                    Yes, disconnect
                  </button>
                  <button type="button" className="btn btn-ghost" onClick={() => setConfirmDisconnect(false)}>
                    Cancel
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  className="btn btn-ghost btn-danger"
                  disabled={busy}
                  onClick={() => setConfirmDisconnect(true)}
                >
                  Disconnect
                </button>
              )}
            </>
          ) : null}
        </div>
        {confirmDisconnect ? (
          <p className="field-hint">
            You won't see each other again, and the chat will close. This can't be undone.
          </p>
        ) : null}
        {actionError ? <p className="form-error">{actionError}</p> : null}
        {chatError ? <p className="form-error">{chatError}</p> : null}
      </section>

      {reasons.length ? (
        <section className="card">
          <h2>Why you match</h2>
          <ul className="match-reasons">
            {reasons.map((reason) => (
              <li key={reason}>{reason}</li>
            ))}
          </ul>
        </section>
      ) : null}

      {user.profile.aboutMe ? (
        <section className="card">
          <h2>About {name}</h2>
          <p className="about-text">{user.profile.aboutMe}</p>
        </section>
      ) : null}

      <section className="card">
        <h2>Bio</h2>
        <BioDetails bio={user.bio} mine={me} />
      </section>
    </div>
  )
}

function RelationText({ relation, name }: { relation: Relation; name: string }) {
  const text = {
    recommended: `${name} is one of your recommendations.`,
    theyAsked: `${name} wants to connect with you.`,
    iAsked: `Request sent. You'll be connected when ${name} accepts.`,
    connected: `You and ${name} are connected.`,
  }[relation]
  return <p className="relation-text">{text}</p>
}
