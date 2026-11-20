import { useEffect, useState } from 'react'
import { usersApi } from '../api/endpoints'
import { useQueue } from '../context/useRealtime'
import type { Presence, UserId } from '../types/api'

/**
 * Extra feature: a green dot when the user is online.
 * Starts from GET /users/{id}/presence, then follows /user/queue/presence live.
 * When the backend runs without ONLINE_STATUS=true that endpoint is a 404,
 * so this shows nothing and the rest of the app works the same.
 */
export function OnlineStatus({ userId }: { userId: UserId }) {
  // null = unknown (feature off, or not loaded yet): show nothing
  const [online, setOnline] = useState<boolean | null>(null)

  useEffect(() => {
    let cancelled = false
    usersApi.presence(userId).then(
      (presence) => {
        if (!cancelled) setOnline(presence.online)
      },
      () => {
        // 404 = feature off (or not visible): keep showing nothing
      },
    )
    return () => {
      cancelled = true
    }
  }, [userId])

  useQueue<Presence>('/user/queue/presence', (presence) => {
    if (presence.id === userId) setOnline(presence.online)
  })

  if (online === null) return null
  return (
    <span className={online ? 'online-status is-online' : 'online-status'}>
      <span className="online-dot" aria-hidden="true" />
      {online ? 'Online' : 'Offline'}
    </span>
  )
}
