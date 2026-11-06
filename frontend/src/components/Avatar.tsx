import { useEffect, useState } from 'react'
import { requestImage } from '../api/client'

interface AvatarProps {
  /** pictureUrl from /users/{id} or /me. null = no picture. */
  pictureUrl: string | null
  name: string | null
  size?: number
}

/** Profile picture, or the 👤 placeholder when there is none (or it fails to load). */
export function Avatar({ pictureUrl, name, size = 96 }: AvatarProps) {
  const src = usePictureSrc(pictureUrl)
  const style = { width: size, height: size, fontSize: size * 0.5 }
  const label = name ? `${name}'s picture` : 'Profile picture'

  if (!src) {
    return (
      <span className="avatar avatar-placeholder" style={style} role="img" aria-label={label}>
        👤
      </span>
    )
  }
  return <img className="avatar" style={style} src={src} alt={label} />
}

/**
 * Pictures are private, so they are fetched with the JWT and shown through a
 * temporary object URL. blob: and data: URLs (used by the mock) work as they are.
 */
function usePictureSrc(pictureUrl: string | null): string | null {
  const [loaded, setLoaded] = useState<{ url: string; src: string | null } | null>(null)
  const isDirect = pictureUrl !== null && /^(blob|data):/.test(pictureUrl)

  useEffect(() => {
    if (!pictureUrl || isDirect) return
    let cancelled = false
    let objectUrl: string | null = null

    requestImage(pictureUrl)
      .then((blob) => {
        if (cancelled) return
        objectUrl = URL.createObjectURL(blob)
        setLoaded({ url: pictureUrl, src: objectUrl })
      })
      .catch(() => {
        // Missing or not allowed: show the placeholder.
        if (!cancelled) setLoaded({ url: pictureUrl, src: null })
      })

    return () => {
      cancelled = true
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [pictureUrl, isDirect])

  if (!pictureUrl) return null
  if (isDirect) return pictureUrl
  return loaded?.url === pictureUrl ? loaded.src : null
}
