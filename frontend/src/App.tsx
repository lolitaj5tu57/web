import { BrowserRouter, Route, Routes } from 'react-router-dom'

function Home() {
  return (
    <main className="container">
      <h1>Quitters</h1>
      <p>Find someone to quit with.</p>
    </main>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
      </Routes>
    </BrowserRouter>
  )
}
