// Placeholder so the navigation works before each page is built.
export function ComingSoonPage({ title }: { title: string }) {
  return (
    <section className="card empty-state">
      <h1>{title}</h1>
      <p className="muted">This page is not built yet.</p>
    </section>
  )
}
