// Why two people were matched, in plain words, for the cards and the profile page.
// Same links the backend uses to recommend (decisions sections 3 and 5): someone who
// beat my struggle (mentor), a shared struggle (peer) and shared "instead" activities.
import { label } from '../constants/options'
import type { Bio } from '../types/api'

/** Strongest reason first, like the score weights (mentor 35, struggle 25, instead 25). */
export function matchReasons(me: Bio, them: Bio): string[] {
  const reasons: string[] = []
  const theyBeatMine = them.beaten.filter((habit) => me.struggles.includes(habit))
  const iBeatTheirs = me.beaten.filter((habit) => them.struggles.includes(habit))
  const sharedStruggles = me.struggles.filter((habit) => them.struggles.includes(habit))
  const sharedInstead = me.instead.filter((activity) => them.instead.includes(activity))

  if (theyBeatMine.length) reasons.push(`Has beaten ${joinLabels(theyBeatMine)}`)
  if (iBeatTheirs.length) reasons.push(`Struggles with ${joinLabels(iBeatTheirs)}, which you beat`)
  if (sharedStruggles.length) reasons.push(`Also fighting ${joinLabels(sharedStruggles)}`)
  if (sharedInstead.length) reasons.push(`Also into ${joinLabels(sharedInstead)}`)
  return reasons
}

/** ['JIGSAW_PUZZLES', 'ICE_SWIMMING', 'GYM'] → "jigsaw puzzles, ice swimming and gym" */
function joinLabels(values: string[]): string {
  const words = values.map((value) => label(value).toLowerCase())
  return words.length > 1 ? `${words.slice(0, -1).join(', ')} and ${words.at(-1)}` : words[0]
}
