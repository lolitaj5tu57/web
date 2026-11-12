/** Text to show for an error from the API (or anything else that was thrown). */
export function errorMessage(error: unknown, fallback: string): string {
  return error instanceof Error && error.message ? error.message : fallback
}
