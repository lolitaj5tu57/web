// Dates come from the backend as ISO 8601 in UTC ("2026-11-20T09:05:00Z").
// new Date() turns them into the user's own time zone, so everyone sees local time.

const time = (date: Date) => date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })

function dayLabel(date: Date): string {
  const today = new Date()
  const yesterday = new Date()
  yesterday.setDate(today.getDate() - 1)
  if (date.toDateString() === today.toDateString()) return 'Today'
  if (date.toDateString() === yesterday.toDateString()) return 'Yesterday'
  return date.toLocaleDateString([], {
    day: 'numeric',
    month: 'short',
    // Only show the year when it isn't this year
    year: date.getFullYear() === today.getFullYear() ? undefined : 'numeric',
  })
}

/** Under every message (the brief wants date and time on each): "Today 14:05", "12 Nov 09:30". */
export function formatMessageTime(iso: string): string {
  const date = new Date(iso)
  return `${dayLabel(date)} ${time(date)}`
}

/** In the chat list: just the time for today, otherwise the day. */
export function formatListTime(iso: string): string {
  const date = new Date(iso)
  const label = dayLabel(date)
  return label === 'Today' ? time(date) : label
}

/** Full date and time, for the tooltip. */
export function formatFullDate(iso: string): string {
  return new Date(iso).toLocaleString([], { dateStyle: 'full', timeStyle: 'short' })
}
