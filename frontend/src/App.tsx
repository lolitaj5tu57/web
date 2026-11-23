import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom'
import { Layout } from './components/Layout'
import { RedirectIfAuthenticated, RequireAuth, RequireCompleteProfile } from './components/RouteGuards'
import { AuthProvider } from './context/AuthProvider'
import { RealtimeProvider } from './context/RealtimeProvider'
import { ChatsPage } from './pages/ChatsPage'
import { ChatViewPage } from './pages/ChatViewPage'
import { ConnectionsPage } from './pages/ConnectionsPage'
import { EditProfilePage } from './pages/EditProfilePage'
import { LoginPage } from './pages/LoginPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { RecommendationsPage } from './pages/RecommendationsPage'
import { RegisterPage } from './pages/RegisterPage'
import { RequestsPage } from './pages/RequestsPage'
import { UserProfilePage } from './pages/UserProfilePage'

export default function App() {
  return (
    <AuthProvider>
      <RealtimeProvider>
        <BrowserRouter>
          <Routes>
            {/* Public: only for logged-out users */}
            <Route element={<RedirectIfAuthenticated />}>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />
            </Route>

            {/* Logged in */}
            <Route element={<RequireAuth />}>
              <Route element={<Layout />}>
                <Route path="/profile" element={<EditProfilePage />} />

                {/* Locked until the profile is complete (decisions 2.4) */}
                <Route element={<RequireCompleteProfile />}>
                  <Route index element={<Navigate to="/recommendations" replace />} />
                  <Route path="/recommendations" element={<RecommendationsPage />} />
                  <Route path="/requests" element={<RequestsPage />} />
                  <Route path="/connections" element={<ConnectionsPage />} />
                  <Route path="/chats" element={<ChatsPage />} />
                  <Route path="/chats/:chatId" element={<ChatViewPage />} />
                  <Route path="/users/:id" element={<UserProfilePage />} />
                </Route>

                <Route path="*" element={<NotFoundPage />} />
              </Route>
            </Route>
          </Routes>
        </BrowserRouter>
      </RealtimeProvider>
    </AuthProvider>
  )
}
