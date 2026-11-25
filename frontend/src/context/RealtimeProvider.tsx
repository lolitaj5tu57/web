import { Client } from '@stomp/stompjs'
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { BASE_URL } from '../api/client'
import { readToken } from '../api/tokenStorage'
import { RealtimeContext, type Queue, type QueueHandler } from './RealtimeContext'
import { useAuth } from './useAuth'

const QUEUES: Queue[] = [
  '/user/queue/messages',
  '/user/queue/chats',
  '/user/queue/unread',
  '/user/queue/presence',
  '/user/queue/typing',
]

// http://localhost:8080 -> ws://localhost:8080/ws (and https -> wss)
const WS_URL = `${BASE_URL.replace(/^http/, 'ws')}/ws`

/**
 * Opens ONE WebSocket for the whole app while the user is logged in (decisions 8),
 * and hands every event to the pages that listen to its queue.
 */
export function RealtimeProvider({ children }: { children: ReactNode }) {
  const { status, account } = useAuth()
  const userId = account?.id ?? null
  const [connected, setConnected] = useState(false)
  // Who listens to which queue. A ref, not state: adding a listener must not re-render the app.
  const listeners = useRef(new Map<Queue, Set<QueueHandler>>())
  // How to send to the server right now (null while not connected). A ref, so send() never changes.
  const sender = useRef<((destination: string, body: unknown) => void) | null>(null)

  // Calls every listener of a queue with the event.
  const deliver = useCallback((queue: Queue, payload: unknown) => {
    listeners.current.get(queue)?.forEach((listener) => listener(payload))
  }, [])

  useEffect(() => {
    if (status !== 'authenticated' || userId === null) return // logged out: no connection

    // Dev mock: no WebSocket server, so listen to the mock's fake pushes instead.
    // Imported here (like in client.ts) so normal builds don't include the mock.
    if (import.meta.env.VITE_USE_MOCKS === 'true') {
      let stop = () => {}
      let cancelled = false
      void import('../api/mock').then(({ onMockPush, mockSend }) => {
        if (cancelled) return
        stop = onMockPush((target, queue, payload) => {
          if (target === userId) deliver(queue as Queue, payload) // only MY events
        })
        sender.current = (destination, body) => mockSend(userId, destination, body)
        setConnected(true)
      })
      return () => {
        cancelled = true
        stop()
        sender.current = null
        setConnected(false)
      }
    }

    const token = readToken()
    if (!token) return

    const client = new Client({
      brokerURL: WS_URL,
      // The browser can't send headers on a WebSocket, so the token goes in the STOMP CONNECT frame.
      connectHeaders: { Authorization: `Bearer ${token}` },
      reconnectDelay: 5000, // connection lost: try again every 5 seconds
      onConnect: () => {
        sender.current = (destination, body) => client.publish({ destination, body: JSON.stringify(body) })
        setConnected(true)
        // Subscribe to every queue once. Runs again after a reconnect, so it re-subscribes too.
        for (const queue of QUEUES) {
          client.subscribe(queue, (frame) => deliver(queue, JSON.parse(frame.body)))
        }
      },
      onWebSocketClose: () => {
        sender.current = null
        setConnected(false)
      },
    })
    client.activate()

    // Logout (status changes) or app closed: close the connection.
    return () => {
      sender.current = null
      void client.deactivate()
      setConnected(false)
    }
  }, [status, userId, deliver])

  // useCallback keeps the same function between renders, so pages don't re-subscribe for nothing.
  const subscribe = useCallback((queue: Queue, listener: QueueHandler) => {
    const forQueue = listeners.current.get(queue) ?? new Set<QueueHandler>()
    forQueue.add(listener)
    listeners.current.set(queue, forQueue)
    return () => {
      forQueue.delete(listener)
    }
  }, [])

  // Offline: the event is simply dropped (typing is "nice to have", never worth an error).
  const send = useCallback((destination: `/app/${string}`, body: unknown) => {
    sender.current?.(destination, body)
  }, [])

  const value = useMemo(() => ({ connected, subscribe, send }), [connected, subscribe, send])
  return <RealtimeContext.Provider value={value}>{children}</RealtimeContext.Provider>
}
