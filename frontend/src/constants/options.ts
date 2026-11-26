// Fixed option lists from docs/decisions.md (section 2.3).
// The values are what the API sends and expects; the labels are only for display.

export const HABITS = [
  'DOOMSCROLLING',
  'BINGE_WATCHING',
  'IMPULSE_SHOPPING',
  'SUGAR_SNACKING',
  'GAMING_MARATHONS',
  'PROCRASTINATION',
  'COFFEE_OVERLOAD',
  'TAB_HOARDING',
  'FRIDGE_STARING',
  'SINK_JENGA',
  'COUCH_POTATOING',
  'NAIL_BITING',
] as const

export const INSTEAD_ACTIVITIES = [
  'SCUBA_DIVING',
  'HOT_YOGA',
  'ORIGAMI',
  'AIR_GUITAR',
  'GYM',
  'ICE_SWIMMING',
  'BEEKEEPING',
  'KARAOKE',
  'SMOKE_SAUNA',
  'BONSAI',
  'MEDITATION',
  'JIGSAW_PUZZLES',
  'KNITTING',
  'LEGO_BUILDING',
] as const

export const CHRONOTYPES = ['EARLY_BIRD', 'NIGHT_OWL', 'FLEXIBLE'] as const

export const CHECK_IN_STYLES = ['DAILY_TEXTS', 'WEEKLY_CALL', 'CO_WORKING_SESSIONS'] as const

export const TONES = ['GENTLE_CHEERLEADER', 'STRICT_DRILL_SERGEANT', 'EITHER_WORKS'] as const

export const LABELS: Record<string, string> = {
  DOOMSCROLLING: 'Doomscrolling',
  BINGE_WATCHING: 'Binge-watching',
  IMPULSE_SHOPPING: 'Impulse shopping',
  SUGAR_SNACKING: 'Sugar snacking',
  GAMING_MARATHONS: 'Gaming marathons',
  PROCRASTINATION: 'Procrastination',
  COFFEE_OVERLOAD: 'Coffee overload',
  TAB_HOARDING: 'Tab hoarding',
  FRIDGE_STARING: 'Fridge staring',
  SINK_JENGA: 'Sink Jenga',
  COUCH_POTATOING: 'Couch potatoing',
  NAIL_BITING: 'Nail biting',

  SCUBA_DIVING: 'Scuba diving',
  HOT_YOGA: 'Hot yoga',
  ORIGAMI: 'Origami',
  AIR_GUITAR: 'Air guitar',
  GYM: 'Gym',
  ICE_SWIMMING: 'Ice swimming',
  BEEKEEPING: 'Beekeeping',
  KARAOKE: 'Karaoke',
  SMOKE_SAUNA: 'Smoke sauna',
  BONSAI: 'Bonsai',
  MEDITATION: 'Meditation',
  JIGSAW_PUZZLES: 'Jigsaw puzzles',
  KNITTING: 'Knitting',
  LEGO_BUILDING: 'Lego building',

  EARLY_BIRD: 'Early bird',
  NIGHT_OWL: 'Night owl',
  FLEXIBLE: 'Flexible',

  DAILY_TEXTS: 'Daily texts',
  WEEKLY_CALL: 'Weekly call',
  CO_WORKING_SESSIONS: 'Co-working sessions',

  GENTLE_CHEERLEADER: 'Gentle cheerleader',
  STRICT_DRILL_SERGEANT: 'Strict drill sergeant',
  EITHER_WORKS: 'Either works',
}

export function label(value: string): string {
  return LABELS[value] ?? value
}

// Validation limits shared by forms (decisions sections 2.1 to 2.3, 9.2).
export const LIMITS = {
  passwordMin: 8,
  passwordMax: 72,
  nameMin: 2,
  nameMax: 30,
  aboutMeMax: 500,
  myGoalMax: 200,
  strugglesMin: 1,
  strugglesMax: 3,
  insteadMin: 1,
  insteadMax: 5,
} as const
