import { NavLink, Outlet } from 'react-router-dom'
import { ChatsIcon, ConnectionsIcon, DiscoverIcon, ProfileIcon, RequestsIcon } from './Icons'
import { LogoutButton } from './LogoutButton'

// TODO (task "Show unread messages icon"): replace with the live unread total
// from GET /chats/unread and the /user/queue/unread event.
const unreadTotal = 0

const NAV_ITEMS = [
  { to: '/recommendations', label: 'Discover', Icon: DiscoverIcon },
  { to: '/requests', label: 'Requests', Icon: RequestsIcon },
  { to: '/connections', label: 'Connections', Icon: ConnectionsIcon },
  { to: '/chats', label: 'Chats', Icon: ChatsIcon, badge: unreadTotal },
  { to: '/profile', label: 'Profile', Icon: ProfileIcon },
]

/**
 * Shell for every logged-in page. Desktop: one top bar with the menu.
 * Mobile: brand + logout on top, the menu as a bottom tab bar.
 */
export function Layout() {
  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-inner">
          <NavLink to="/" className="brand">
            QUITTERS
          </NavLink>
          <nav className="nav" aria-label="Main">
            {NAV_ITEMS.map(({ to, label, Icon, badge }) => (
              <NavLink key={to} to={to} className="nav-link">
                <span className="nav-icon">
                  <Icon />
                  {badge ? <span className="badge">{badge > 99 ? '99+' : badge}</span> : null}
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

