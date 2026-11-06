// The profile page edits three API resources at once (/me, /me/profile and
// /me/bio). This file turns them into one form and back, and holds the rules
// for a complete profile (decisions section 2.4).
import { LIMITS } from '../constants/options'
import type {
  Bio,
  CheckInStyle,
  Chronotype,
  Habit,
  InsteadActivity,
  Profile,
  Tone,
  UpdateBioRequest,
  UpdateProfileRequest,
  UserSummary,
} from '../types/api'

export interface ProfileForm {
  name: string
  aboutMe: string
  myGoal: string
  city: string
  struggles: Habit[]
  beaten: Habit[]
  instead: InsteadActivity[]
  chronotype: Chronotype | ''
  checkInStyles: CheckInStyle[]
  tone: Tone | ''
}

export type ProfileErrors = Partial<Record<keyof ProfileForm, string>>

export function toForm(me: UserSummary, profile: Profile, bio: Bio): ProfileForm {
  return {
    name: me.name ?? '',
    aboutMe: profile.aboutMe ?? '',
    myGoal: profile.myGoal ?? '',
    city: bio.city ?? '',
    struggles: bio.struggles,
    beaten: bio.beaten,
    instead: bio.instead,
    chronotype: bio.chronotype ?? '',
    checkInStyles: bio.checkInStyles,
    tone: bio.tone ?? '',
  }
}

export function toProfileRequest(form: ProfileForm): UpdateProfileRequest {
  return { aboutMe: form.aboutMe.trim() || null, myGoal: form.myGoal.trim() || null }
}

export function toBioRequest(form: ProfileForm): UpdateBioRequest {
  return {
    city: form.city || null,
    struggles: form.struggles,
    beaten: form.beaten,
    instead: form.instead,
    chronotype: form.chronotype || null,
    checkInStyles: form.checkInStyles,
    tone: form.tone || null,
  }
}

/** Same rules as the backend's profile completeness check. Empty object = valid. */
export function validateProfile(form: ProfileForm): ProfileErrors {
  const errors: ProfileErrors = {}
  const name = form.name.trim()

  if (name.length < LIMITS.nameMin || name.length > LIMITS.nameMax) {
    errors.name = `Name must be ${LIMITS.nameMin} to ${LIMITS.nameMax} characters.`
  }
  if (form.aboutMe.length > LIMITS.aboutMeMax) {
    errors.aboutMe = `At most ${LIMITS.aboutMeMax} characters.`
  }
  if (form.myGoal.length > LIMITS.myGoalMax) {
    errors.myGoal = `At most ${LIMITS.myGoalMax} characters.`
  }
  if (!form.city) errors.city = 'Choose your city.'
  if (form.struggles.length < LIMITS.strugglesMin || form.struggles.length > LIMITS.strugglesMax) {
    errors.struggles = `Pick ${LIMITS.strugglesMin} to ${LIMITS.strugglesMax} habits.`
  }
  if (form.beaten.some((habit) => form.struggles.includes(habit))) {
    errors.beaten = 'A habit cannot be both a struggle and beaten.'
  }
  if (form.instead.length < LIMITS.insteadMin || form.instead.length > LIMITS.insteadMax) {
    errors.instead = `Pick ${LIMITS.insteadMin} to ${LIMITS.insteadMax} activities.`
  }
  if (!form.chronotype) errors.chronotype = 'Choose one.'
  if (form.checkInStyles.length === 0) errors.checkInStyles = 'Pick at least one.'
  if (!form.tone) errors.tone = 'Choose one.'

  return errors
}

/** Short names for the "still missing" list at the top of the page. */
export const FIELD_NAMES: Record<keyof ProfileForm, string> = {
  name: 'name',
  aboutMe: 'about me',
  myGoal: 'my goal',
  city: 'city',
  struggles: 'habits you are struggling with',
  beaten: 'habits you have beaten',
  instead: 'what you would like to do instead',
  chronotype: 'morning or night person',
  checkInStyles: 'check-in style',
  tone: 'accountability tone',
}
