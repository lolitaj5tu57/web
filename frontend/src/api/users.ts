// Turns user ids into what the pages show.
// The brief makes list endpoints (/recommendations, /connections, ...) return only
// ids, so every name, picture and bio is a separate request. Every page that lists
// people goes through here, instead of repeating these requests in each page.
import type { Bio, IdOnly, Profile, UserId, UserSummary } from '../types/api'
import { ApiError } from './client'
import { usersApi } from './endpoints'

/** What a card shows: name, picture and bio. */
export interface UserCard extends UserSummary {
  bio: Bio
}

/** What the full profile page shows: the card plus "about me" and "my goal". */
export interface UserDetails extends UserCard {
  profile: Profile
}

/** Name + picture and bio of one user, both requests at the same time. */
export async function loadUserCard(id: UserId): Promise<UserCard> {
  const [summary, bio] = await Promise.all([usersApi.summary(id), usersApi.bio(id)])
  return { ...summary, bio }
}

/** Everything about one user, for the profile page. */
export async function loadUserDetails(id: UserId): Promise<UserDetails> {
  const [summary, profile, bio] = await Promise.all([
    usersApi.summary(id),
    usersApi.profile(id),
    usersApi.bio(id),
  ])
  return { ...summary, profile, bio }
}

/**
 * A card for every id, loaded in parallel, in the same order as the ids
 * (for recommendations that is best match first).
 *
 * A 404 means that person stopped being visible between getting the list and
 * loading the card (for example they dismissed us). That card is skipped instead
 * of breaking the whole list. Any other error still fails, so the page can show it.
 */
export async function loadUserCards(ids: IdOnly[]): Promise<UserCard[]> {
  const results = await Promise.allSettled(ids.map(({ id }) => loadUserCard(id)))
  const cards: UserCard[] = []
  for (const result of results) {
    if (result.status === 'fulfilled') {
      cards.push(result.value)
    } else if (!(result.reason instanceof ApiError && result.reason.status === 404)) {
      throw result.reason
    }
  }
  return cards
}
