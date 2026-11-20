import { useContext, useEffect, useRef } from 'react'
import { RealtimeContext, type Queue, type RealtimeContextValue } from './RealtimeContext'

export function useRealtime(): RealtimeContextValue {
  const value = useContext(RealtimeContext)
  if (!value) throw new Error('useRealtime must be used inside <RealtimeProvider>')
  return value
}

/**
 * Runs `onEvent` for every event on `queue` while the component is on screen.
 * The latest `onEvent` is always used, so it can read fresh state without re-subscribing.
 */
export function useQueue<T>(queue: Queue, onEvent: (payload: T) => void): void {
  const { subscribe } = useRealtime()
  const latest = useRef(onEvent)
  useEffect(() => {
    latest.current = onEvent
  })
  useEffect(() => subscribe(queue, (payload) => latest.current(payload as T)), [subscribe, queue])
}
