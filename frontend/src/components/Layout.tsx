import { useEffect, useState } from 'react'
import { NavLink, Outlet } from 'react-router-dom'
import { chatsApi } from '../api/endpoints'
import { useQueue, useRealtime } from '../context/useRealtime'
import type { UnreadTotal } from '../types/api'
import { ChatsIcon, ConnectionsIcon, DiscoverIcon, ProfileIcon, RequestsIcon } from './Icons'
import { LogoutButton } from './LogoutButton'

/**
 * Unread messages over all my chats, for the badge on "Chats" (on every page).
 * Loaded once, then kept up to date by /user/queue/unread: no polling.
 */
function useUnreadTotal(): number {
  const { connected } = useRealtime()
  const [total, setTotal] = useState(0)

  // Load when the page opens, and again after a reconnect (events sent while we were offline are lost).
  useEffect(() => {
    let cancelled = false
    chatsApi.unread().then(
      (result) => {
        if (!cancelled) setTotal(result.total)
      },
      () => {
        // Not critical: the badge just stays as it is
      },
    )
    return () => {
      cancelled = true
    }
  }, [connected])

  useQueue<UnreadTotal>('/user/queue/unread', (event) => setTotal(event.total))
  return total
}

/**
 * Shell for every logged-in page. Desktop: one top bar with the menu.
 * Mobile: brand + logout on top, the menu as a bottom tab bar.
 */
export function Layout() {
  const unreadTotal = useUnreadTotal()
  const navItems = [
    { to: '/recommendations', label: 'Discover', Icon: DiscoverIcon },
    { to: '/requests', label: 'Requests', Icon: RequestsIcon },
    { to: '/connections', label: 'Connections', Icon: ConnectionsIcon },
    { to: '/chats', label: 'Chats', Icon: ChatsIcon, badge: unreadTotal },
    { to: '/profile', label: 'Profile', Icon: ProfileIcon },
  ]

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-inner">
          <NavLink to="/" className="brand">
            QUITTERS
          </NavLink>
          <nav className="nav" aria-label="Main">
            {navItems.map(({ to, label, Icon, badge }) => (
              <NavLink key={to} to={to} className="nav-link">
                <span className="nav-icon">
                  <Icon />
                  {badge ? (
                    <span className="badge" aria-label={`${badge} unread`}>
                      {badge > 99 ? '99+' : badge}
                    </span>
                  ) : null}
                </span>
                <span className="nav-label">{label}</span>
              </NavLink>
            ))}
          </nav>
          <LogoutButton />
        </div>
      </header>

      <main className="page">
        <Outlet />
      </main>
    </div>
  )
}

