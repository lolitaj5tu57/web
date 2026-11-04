import { Link } from 'react-router-dom'

export function NotFoundPage() {
  return (
    <section className="card empty-state">
      <h1>Page not found</h1>
      <p className="muted">This page does not exist, or you are not allowed to see it.</p>
      <Link to="/" className="btn btn-primary">
        Go home
      </Link>
    </section>
  )
}
