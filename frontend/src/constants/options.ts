// Fixed option lists from docs/decisions.md (section 2.3).
// The values are what the API sends and expects; the labels are only for display.

export const HABITS = [
  'DOOMSCROLLING',
  'PROCRASTINATION',
  'REVENGE_BEDTIME',
  'BINGE_WATCHING',
  'GAMING_MARATHONS',
  'PHONE_CHECKING',
  'IMPULSE_SHOPPING',
  'SNOOZE_BUTTON',
  'SUGAR_SNACKING',
  'OVERTHINKING',
  'UNFINISHED_PROJECTS',
  'TAKEOUT_EVERY_NIGHT',
] as const

export const INSTEAD_ACTIVITIES = [
  'READING',
  'RUNNING',
  'GYM',
  'COOKING',
  'LEARNING_A_LANGUAGE',
  'DRAWING',
  'MUSIC',
  'BOARD_GAMES',
  'HIKING',
  'JOURNALING',
  'SIDE_PROJECT',
  'EARLY_MORNINGS',
  'MEDITATION',
  'CO_WORKING',
] as const

export const CHRONOTYPES = ['EARLY_BIRD', 'NIGHT_OWL', 'FLEXIBLE'] as const

export const CHECK_IN_STYLES = ['DAILY_TEXTS', 'WEEKLY_CALL', 'CO_WORKING_SESSIONS'] as const

export const TONES = ['GENTLE_CHEERLEADER', 'STRICT_DRILL_SERGEANT', 'EITHER_WORKS'] as const

export const LABELS: Record<string, string> = {
  DOOMSCROLLING: 'Doomscrolling',
  PROCRASTINATION: 'Procrastination',
  REVENGE_BEDTIME: 'Revenge bedtime',
  BINGE_WATCHING: 'Binge-watching',
  GAMING_MARATHONS: 'Gaming marathons',
  PHONE_CHECKING: 'Phone checking',
  IMPULSE_SHOPPING: 'Impulse shopping',
  SNOOZE_BUTTON: 'Snooze button',
  SUGAR_SNACKING: 'Sugar / snacking',
  OVERTHINKING: 'Overthinking',
  UNFINISHED_PROJECTS: 'Unfinished projects',
  TAKEOUT_EVERY_NIGHT: 'Takeout every night',

  READING: 'Reading',
  RUNNING: 'Running',
  GYM: 'Gym',
  COOKING: 'Cooking',
  LEARNING_A_LANGUAGE: 'Learning a language',
  DRAWING: 'Drawing',
  MUSIC: 'Music',
  BOARD_GAMES: 'Board games',
  HIKING: 'Hiking',
  JOURNALING: 'Journaling',
  SIDE_PROJECT: 'Side project',
  EARLY_MORNINGS: 'Early mornings',
  MEDITATION: 'Meditation',
  CO_WORKING: 'Co-working',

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
