import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ApiError } from '../api/client'
import { chatsApi, usersApi } from '../api/endpoints'
import { Avatar } from '../components/Avatar'
import { Spinner } from '../components/Spinner'
import { useQueue } from '../context/useRealtime'
import type { ChatSummary, UserId, UserSummary } from '../types/api'
import { formatFullDate, formatListTime } from '../utils/dates'
import { errorMessage } from '../utils/errors'

/** Latest message first; chats with no messages yet at the end (same order as the backend). */
function sortChats(chats: ChatSummary[]): ChatSummary[] {
  return [...chats].sort((a, b) => (b.lastMessageAt ?? '').localeCompare(a.lastMessageAt ?? ''))
}

/** Name and picture of one user, or null if they can't be loaded (for example, a 404). */
async function loadSummary(id: UserId): Promise<UserSummary | null> {
  try {
    return await usersApi.summary(id)
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) return null
    throw error
  }
}

export function ChatsPage() {
  const [chats, setChats] = useState<ChatSummary[] | null>(null)
  // The other person of each chat (GET /chats only gives their id).
  const [users, setUsers] = useState<Record<UserId, UserSummary | null>>({})
  const [loadError, setLoadError] = useState<string | null>(null)

  useEffect(() => {
    let cancelled = false
    chatsApi
      .list()
      .then(async (list) => {
        const ids = [...new Set(list.map((chat) => chat.otherUserId))]
        const summaries = await Promise.all(ids.map(loadSummary))
        if (cancelled) return
        setUsers(Object.fromEntries(ids.map((id, i) => [id, summaries[i]])))
        setChats(sortChats(list))
      })
      .catch((error) => {
        if (!cancelled) setLoadError(errorMessage(error, 'Could not load your chats.'))
      })
    return () => {
      cancelled = true
    }
  }, [])

  // Live: a new message (or a chat marked read) sends that chat's new row.
  // Replace the old row and sort again, so the chat with the newest message jumps to the top.
  useQueue<ChatSummary>('/user/queue/chats', (row) => {
    setChats((current) => current && sortChats([row, ...current.filter((c) => c.chatId !== row.chatId)]))
    if (!(row.otherUserId in users)) {
      // A chat we haven't seen yet (someone wrote to us for the first time): load who it is.
      loadSummary(row.otherUserId).then(
        (summary) => setUsers((current) => ({ ...current, [row.otherUserId]: summary })),
        () => {},
      )
    }
  })

  if (loadError) {
    return (
      <section className="card empty-state">
        <h1>Chats</h1>
        <p className="form-error">{loadError}</p>
      </section>
    )
  }
  if (!chats) return <Spinner />

  return (
    <div className="list-page chats-page">
      <header className="page-header">
        <h1>Chats</h1>
        <p className="muted">Newest messages first.</p>
      </header>

      {chats.length === 0 ? (
        <section className="card empty-state">
          <h2>No chats yet</h2>
          <p className="muted">Open a profile from your connections and press Chat to start one.</p>
          <Link to="/connections" className="btn btn-ghost">
            Go to Connections
          </Link>
        </section>
      ) : (
        <ul className="chat-list">
          {chats.map((chat) => {
            const user = users[chat.otherUserId]
            const name = user?.name ?? 'Someone'
            return (
              <li key={chat.chatId}>
                <Link
                  to={`/chats/${chat.chatId}`}
                  className={chat.unreadCount > 0 ? 'card chat-row is-unread' : 'card chat-row'}
                >
                  <Avatar pictureUrl={user?.pictureUrl ?? null} name={user?.name ?? null} size={48} />
                  <div className="chat-row-main">
                    <div className="chat-row-top">
                      <span className="chat-row-name">{name}</span>
                      {chat.lastMessageAt ? (
                        <time className="chat-row-time" dateTime={chat.lastMessageAt} title={formatFullDate(chat.lastMessageAt)}>
                          {formatListTime(chat.lastMessageAt)}
                        </time>
                      ) : null}
                    </div>
                    <div className="chat-row-bottom">
                      <span className="chat-preview">{chat.preview ?? 'No messages yet'}</span>
                      {chat.unreadCount > 0 ? (
                        <span className="unread-count" aria-label={`${chat.unreadCount} unread`}>
                          {chat.unreadCount > 99 ? '99+' : chat.unreadCount}
                        </span>
                      ) : null}
                    </div>
                  </div>
                </Link>
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}
