import { useEffect, useLayoutEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { ApiError } from '../api/client'
import { chatsApi, usersApi } from '../api/endpoints'
import { Avatar } from '../components/Avatar'
import { OnlineStatus } from '../components/OnlineStatus'
import { Spinner } from '../components/Spinner'
import { useAuth } from '../context/useAuth'
import { useQueue, useRealtime } from '../context/useRealtime'
import type { Message, UserSummary } from '../types/api'
import { formatFullDate, formatMessageTime } from '../utils/dates'
import { errorMessage } from '../utils/errors'
import { NotFoundPage } from './NotFoundPage'

const MAX_LENGTH = 1000 // same limit as the backend
const NEAR_BOTTOM_PX = 120

/** Adds messages to a list without duplicates, oldest first. */
function merge(current: Message[], incoming: Message[]): Message[] {
  const byId = new Map(current.map((m) => [m.id, m]))
  for (const message of incoming) byId.set(message.id, message)
  return [...byId.values()].sort((a, b) => a.id - b.id)
}

export function ChatViewPage() {
  const { chatId: param } = useParams()
  const chatId = Number(param)
  if (!Number.isInteger(chatId) || chatId <= 0) return <NotFoundPage />
  // key: another chat = a fresh page, so nothing from the previous chat stays on screen
  return <ChatView key={chatId} chatId={chatId} />
}

interface Loaded {
  other: UserSummary
  hadUnread: boolean
}

async function loadChat(chatId: number) {
  // GET /chats tells us who the other person is; the first page of messages comes at the same time.
  const [chats, page] = await Promise.all([chatsApi.list(), chatsApi.messages(chatId)])
  const row = chats.find((chat) => chat.chatId === chatId)
  if (!row) throw new ApiError(404, 'NOT_FOUND', 'Not found')
  const other = await usersApi.summary(row.otherUserId)
  return { other, hadUnread: row.unreadCount > 0, page }
}

function ChatView({ chatId }: { chatId: number }) {
  const { account } = useAuth()
  const { connected } = useRealtime()
  const myId = account?.id

  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [notFound, setNotFound] = useState(false)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [messages, setMessages] = useState<Message[]>([]) // oldest first, like on screen
  const [hasMore, setHasMore] = useState(false)
  const [loadingOlder, setLoadingOlder] = useState(false)
  const [draft, setDraft] = useState('')
  const [sending, setSending] = useState(false)
  const [sendError, setSendError] = useState<string | null>(null)
  // After a disconnect the chat answers 404: no more sending
  const [closed, setClosed] = useState(false)

  const listRef = useRef<HTMLDivElement>(null)
  const inputRef = useRef<HTMLTextAreaElement>(null)
  // What to do with the scroll after the next render (see the useLayoutEffect below)
  const scrollPlan = useRef<'bottom' | 'keep' | { fromBottom: number } | null>(null)

  // ---- Load: who the other person is + the newest 30 messages ----
  useEffect(() => {
    let cancelled = false
    loadChat(chatId).then(
      ({ other, hadUnread, page }) => {
        if (cancelled) return
        scrollPlan.current = 'bottom'
        setMessages([...page.messages].reverse()) // the API sends newest first
        setHasMore(page.hasMore)
        setLoaded({ other, hadUnread })
        // I'm looking at the chat now, so its messages are read
        if (hadUnread) chatsApi.markRead(chatId).catch(() => {})
      },
      (error) => {
        if (cancelled) return
        if (error instanceof ApiError && error.status === 404) setNotFound(true)
        else setLoadError(errorMessage(error, 'Could not load this chat.'))
      },
    )
    return () => {
      cancelled = true
    }
  }, [chatId])

  // ---- After a reconnect: fetch the newest page again (messages sent while offline never arrived) ----
  const wasConnected = useRef(connected)
  useEffect(() => {
    const reconnected = connected && !wasConnected.current
    wasConnected.current = connected
    if (!reconnected || !loaded) return
    chatsApi.messages(chatId).then(
      (page) => {
        scrollPlan.current = 'keep'
        setMessages((current) => merge(current, page.messages))
      },
      () => {},
    )
  }, [connected, loaded, chatId])

  // ---- Live: new messages appear while the chat is open (no polling) ----
  useQueue<Message>('/user/queue/messages', (message) => {
    if (message.chatId !== chatId) return // a message from another chat
    const list = listRef.current
    const nearBottom = !list || list.scrollHeight - list.scrollTop - list.clientHeight < NEAR_BOTTOM_PX
    // Follow the conversation, unless I scrolled up to read older messages
    scrollPlan.current = nearBottom || message.senderId === myId ? 'bottom' : 'keep'
    setMessages((current) => merge(current, [message]))
    // I'm looking at it, so it's read right away (keeps the badge at 0)
    if (message.senderId !== myId) chatsApi.markRead(chatId).catch(() => {})
  })

  // ---- Scroll, right after React updates the list and before the browser paints ----
  useLayoutEffect(() => {
    const list = listRef.current
    const plan = scrollPlan.current
    scrollPlan.current = null
    if (!list || !plan || plan === 'keep') return
    if (plan === 'bottom') list.scrollTop = list.scrollHeight
    // Older messages were added on top: stay on the same message instead of jumping
    else list.scrollTop = list.scrollHeight - plan.fromBottom
  }, [messages])

  async function loadOlder() {
    const list = listRef.current
    const oldest = messages[0]
    if (!oldest || loadingOlder) return
    setLoadingOlder(true)
    try {
      const page = await chatsApi.messages(chatId, oldest.id)
      if (list) scrollPlan.current = { fromBottom: list.scrollHeight - list.scrollTop }
      setMessages((current) => merge(current, page.messages))
      setHasMore(page.hasMore)
    } catch {
      // keep the button, the user can try again
    } finally {
      setLoadingOlder(false)
    }
  }

  async function send(event?: FormEvent) {
    event?.preventDefault()
    const content = draft.trim()
    if (!content || sending || closed) return
    setSending(true)
    setSendError(null)
    try {
      const message = await chatsApi.send(chatId, content)
      // The same message also comes back through the WebSocket; merge() keeps only one
      scrollPlan.current = 'bottom'
      setMessages((current) => merge(current, [message]))
      setDraft('')
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) setClosed(true)
      else setSendError(errorMessage(error, 'Could not send the message.'))
    } finally {
      setSending(false)
      inputRef.current?.focus()
    }
  }

  // Enter sends, Shift+Enter makes a new line
  function onKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault()
      void send()
    }
  }

  if (notFound) return <NotFoundPage />
  if (loadError) {
    return (
      <section className="card empty-state">
        <h1>Chat</h1>
        <p className="form-error">{loadError}</p>
      </section>
    )
  }
  if (!loaded) return <Spinner />

  const { other } = loaded
  const name = other.name ?? 'Someone'

  return (
    <div className="chat-page">
      <header className="card chat-header">
        <Link to="/chats" className="chat-back" aria-label="Back to chats">
          ←
        </Link>
        <Link to={`/users/${other.id}`} className="chat-person">
          <Avatar pictureUrl={other.pictureUrl} name={other.name} size={40} />
          <span className="chat-person-name">{name}</span>
        </Link>
        <OnlineStatus userId={other.id} />
      </header>

      {!connected ? (
        <p className="chat-notice" role="status">
          Reconnecting… new messages will show up when the connection is back.
        </p>
      ) : null}

      <div className="chat-messages" ref={listRef} aria-label={`Messages with ${name}`}>
        {hasMore ? (
          <button type="button" className="btn btn-ghost chat-older" onClick={loadOlder} disabled={loadingOlder}>
            {loadingOlder ? 'Loading…' : 'Load older messages'}
          </button>
        ) : null}
        {messages.length === 0 ? <p className="chat-empty muted">No messages yet. Say hi 👋</p> : null}
        {messages.map((message) => {
          const mine = message.senderId === myId
          return (
            <div key={message.id} className={mine ? 'message message-mine' : 'message'}>
              <p className="bubble">{message.content}</p>
              <time className="message-time" dateTime={message.createdAt} title={formatFullDate(message.createdAt)}>
                {formatMessageTime(message.createdAt)}
              </time>
            </div>
          )
        })}
      </div>

      {closed ? (
        <p className="chat-notice">You are no longer connected with {name}, so this chat is closed.</p>
      ) : (
        <form className="chat-composer" onSubmit={send}>
          <label htmlFor="message" className="visually-hidden">
            Message
          </label>
          <textarea
            id="message"
            ref={inputRef}
            rows={1}
            maxLength={MAX_LENGTH}
            placeholder={`Message ${name}`}
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            onKeyDown={onKeyDown}
          />
          <button type="submit" className="btn btn-primary" disabled={sending || !draft.trim()}>
            Send
          </button>
        </form>
      )}
      {sendError ? <p className="form-error chat-send-error">{sendError}</p> : null}
      {draft.length > MAX_LENGTH - 100 ? (
        <p className="char-count chat-count">
          {draft.length} / {MAX_LENGTH}
        </p>
      ) : null}
    </div>
  )
}
