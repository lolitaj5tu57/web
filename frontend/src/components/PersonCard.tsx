import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import type { UserCard } from '../api/users'
import type { Bio } from '../types/api'
import { matchReasons } from '../utils/matchReasons'
import { Avatar } from './Avatar'
import { BioDetails } from './BioDetails'

interface PersonCardProps {
  user: UserCard
  /** My bio, to explain the match and highlight what we share. */
  me?: Bio
  /** Buttons at the bottom (connect, accept, ...), different on each page. */
  children?: ReactNode
}

/**
 * One person in a list. Used by Discover now, and later by Requests and Connections,
 * so each page only decides which buttons to show.
 */
export function PersonCard({ user, me, children }: PersonCardProps) {
  const reasons = me ? matchReasons(me, user.bio) : []
  const name = user.name ?? 'Someone'

  return (
    <article className="card person-card">
      <Link to={`/users/${user.id}`} className="person-head">
        <Avatar pictureUrl={user.pictureUrl} name={user.name} size={64} />
        <div>
          <h2>{name}</h2>
          {user.bio.city ? <p className="person-city">{user.bio.city}</p> : null}
        </div>
      </Link>

      {reasons.length ? (
        <ul className="match-reasons" aria-label={`Why you match with ${name}`}>
          {reasons.map((reason) => (
            <li key={reason}>{reason}</li>
          ))}
        </ul>
      ) : null}

      <BioDetails bio={user.bio} mine={me} compact />

      {children ? <div className="person-actions">{children}</div> : null}
    </article>
  )
}
