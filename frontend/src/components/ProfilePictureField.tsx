import { useRef, useState, type ChangeEvent } from 'react'
import { meApi } from '../api/endpoints'
import { Avatar } from './Avatar'

const MAX_BYTES = 5 * 1024 * 1024
const ACCEPTED = ['image/jpeg', 'image/png']

interface Props {
  name: string | null
  pictureUrl: string | null
  onChange: (pictureUrl: string | null) => void
}

/** Shows the picture (or 👤) with buttons to upload, change and remove it. Saves right away. */
export function ProfilePictureField({ name, pictureUrl, onChange }: Props) {
  const inputRef = useRef<HTMLInputElement>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleFile(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = '' // lets the same file be picked again after an error
    if (!file) return

    if (!ACCEPTED.includes(file.type)) {
      setError('Use a JPG or PNG image.')
      return
    }
    if (file.size > MAX_BYTES) {
      setError('The image must be 5 MB or smaller.')
      return
    }

    setBusy(true)
    setError(null)
    try {
      const summary = await meApi.uploadPicture(file)
      onChange(withVersion(summary.pictureUrl))
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not upload the picture.')
    } finally {
      setBusy(false)
    }
  }

  async function handleRemove() {
    setBusy(true)
    setError(null)
    try {
      await meApi.deletePicture()
      onChange(null)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not remove the picture.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="picture-field">
      <Avatar pictureUrl={pictureUrl} name={name} size={96} />
      <div className="picture-actions">
        <input
          ref={inputRef}
          id="picture"
          type="file"
          accept={ACCEPTED.join(',')}
          className="visually-hidden"
          onChange={handleFile}
          disabled={busy}
        />
        <button type="button" className="btn btn-ghost" onClick={() => inputRef.current?.click()} disabled={busy}>
          {busy ? 'Saving…' : pictureUrl ? 'Change photo' : 'Upload photo'}
        </button>
        {pictureUrl ? (
          <button type="button" className="btn btn-ghost btn-danger" onClick={handleRemove} disabled={busy}>
            Remove
          </button>
        ) : null}
        <p className="field-hint">JPG or PNG, up to 5 MB. Optional.</p>
        {error ? (
          <p className="field-error" role="alert">
            {error}
          </p>
        ) : null}
      </div>
    </div>
  )
}

/**
 * The server link stays /users/{id}/picture after a change, so the Avatar would keep the old
 * image. A ?v= makes it a new link and the new picture loads at once. Not for blob:/data:
 * links (mock mode): those already change on every upload and break with anything added.
 */
function withVersion(pictureUrl: string | null): string | null {
  if (!pictureUrl || /^(blob|data):/.test(pictureUrl)) return pictureUrl
  return `${pictureUrl}?v=${Date.now()}`
}
