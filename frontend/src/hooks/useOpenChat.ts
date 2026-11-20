import { useCallback, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { chatsApi } from '../api/endpoints'
import type { UserId } from '../types/api'
import { errorMessage } from '../utils/errors'

/**
 * For the "Chat" buttons: opens the chat with a user (creating it the first time,
 * decisions 8) and goes to it. Used by the profile page and the connections list.
 */
export function useOpenChat() {
  const navigate = useNavigate()
  const [opening, setOpening] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const openChat = useCallback(
    async (userId: UserId) => {
      setOpening(true)
      setError(null)
      try {
        const { chatId } = await chatsApi.open(userId)
        navigate(`/chats/${chatId}`)
      } catch (e) {
        setError(errorMessage(e, 'Could not open the chat.'))
        setOpening(false)
      }
    },
    [navigate],
  )

  return { openChat, opening, error }
}
