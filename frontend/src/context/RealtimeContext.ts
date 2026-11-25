import { createContext } from 'react'

/** The queues the backend pushes to (decisions section 8.3). */
export type Queue =
  | '/user/queue/messages'
  | '/user/queue/chats'
  | '/user/queue/unread'
  | '/user/queue/presence'
  | '/user/queue/typing'

/** Called with the parsed JSON of every event that arrives on a queue. */
export type QueueHandler = (payload: unknown) => void

export interface RealtimeContextValue {
  /** True while the WebSocket is open. Pages can show "reconnecting..." when false. */
  connected: boolean
  /**
   * Start listening to a queue. Returns a function that stops listening,
   * so a page can clean up when it closes.
   */
  subscribe: (queue: Queue, handler: QueueHandler) => () => void
  /** Send a small event to the server, like "I'm typing" (only /app/... destinations). */
  send: (destination: `/app/${string}`, body: unknown) => void
}

export const RealtimeContext = createContext<RealtimeContextValue | null>(null)
