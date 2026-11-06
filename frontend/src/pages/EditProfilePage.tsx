import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { citiesApi, meApi } from '../api/endpoints'
import { MultiChoice, SingleChoice } from '../components/ChoiceGroup'
import { FormField } from '../components/FormField'
import { ProfilePictureField } from '../components/ProfilePictureField'
import { Spinner } from '../components/Spinner'
import {
  CHECK_IN_STYLES,
  CHRONOTYPES,
  HABITS,
  INSTEAD_ACTIVITIES,
  LIMITS,
  TONES,
} from '../constants/options'
import { useAuth } from '../context/useAuth'
import type { City } from '../types/api'
import {
  FIELD_NAMES,
  toBioRequest,
  toForm,
  toProfileRequest,
  validateProfile,
  type ProfileErrors,
  type ProfileForm,
} from '../utils/profileForm'

interface Loaded {
  form: ProfileForm
  pictureUrl: string | null
  cities: City[]
}

export function EditProfilePage() {
  const { account, refreshAccount } = useAuth()
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)

  // Load everything the page edits, in parallel.
  useEffect(() => {
    let cancelled = false
    Promise.all([meApi.summary(), meApi.profile(), meApi.bio(), citiesApi.list()])
      .then(([me, profile, bio, cities]) => {
        if (!cancelled) setLoaded({ form: toForm(me, profile, bio), pictureUrl: me.pictureUrl, cities })
      })
      .catch((error) => {
        if (!cancelled) setLoadError(error instanceof Error ? error.message : 'Could not load your profile.')
      })
    return () => {
      cancelled = true
    }
  }, [])

  if (loadError) {
    return (
      <section className="card empty-state">
        <h1>My profile</h1>
        <p className="form-error">{loadError}</p>
      </section>
    )
  }
  if (!loaded) return <Spinner />

  return (
    <ProfileEditor
      initial={loaded}
      profileComplete={account?.profileComplete ?? false}
      onSaved={refreshAccount}
    />
  )
}

function ProfileEditor({
  initial,
  profileComplete,
  onSaved,
}: {
  initial: Loaded
  profileComplete: boolean
  onSaved: () => Promise<void>
}) {
  const [form, setForm] = useState<ProfileForm>(initial.form)
  const [pictureUrl, setPictureUrl] = useState(initial.pictureUrl)
  const [errors, setErrors] = useState<ProfileErrors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(false)

  const missing = Object.keys(validateProfile(form)) as (keyof ProfileForm)[]

  function update<K extends keyof ProfileForm>(key: K, value: ProfileForm[K]) {
    setForm((current) => {
      const next = { ...current, [key]: value }
      // A habit you struggle with cannot also be one you have beaten.
      if (key === 'struggles') next.beaten = current.beaten.filter((h) => !next.struggles.includes(h))
      return next
    })
    // The field was just changed, so its old error no longer applies.
    setErrors((current) => {
      if (!current[key]) return current
      const rest = { ...current }
      delete rest[key]
      return rest
    })
    setSaved(false)
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const nextErrors = validateProfile(form)
    setErrors(nextErrors)
    setFormError(null)
    setSaved(false)

    const firstInvalid = Object.keys(nextErrors)[0]
    if (firstInvalid) {
      document.getElementById(firstInvalid)?.scrollIntoView({ behavior: 'smooth', block: 'center' })
      return
    }

    setSaving(true)
    try {
      await Promise.all([
        meApi.updateName({ name: form.name.trim() }),
        meApi.updateProfile(toProfileRequest(form)),
        meApi.updateBio(toBioRequest(form)),
      ])
      await onSaved() // profileComplete may have changed
      setSaved(true)
    } catch (error) {
      setFormError(error instanceof Error ? error.message : 'Could not save your profile.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="profile-page">
      <header className="page-header">
        <h1>My profile</h1>
        <p className="muted">Your bio is what we use to find your matches. You can change it any time.</p>
      </header>

      {!profileComplete ? (
        <div className="notice" role="status">
          <strong>Complete your profile to see recommendations.</strong>
          {missing.length > 0 ? (
            <span> Still missing: {missing.map((key) => FIELD_NAMES[key]).join(', ')}.</span>
          ) : (
            <span> Everything is filled in. Save to finish.</span>
          )}
        </div>
      ) : null}

      <form onSubmit={handleSubmit} noValidate className="profile-form">
        <section className="card form-section">
          <h2>Basics</h2>
          <ProfilePictureField name={form.name || null} pictureUrl={pictureUrl} onChange={setPictureUrl} />
          <FormField
            id="name"
            label="Name *"
            autoComplete="nickname"
            maxLength={LIMITS.nameMax}
            value={form.name}
            onChange={(e) => update('name', e.target.value)}
            error={errors.name}
          />
          <div className="field">
            <label htmlFor="city">City *</label>
            <select
              id="city"
              value={form.city}
              onChange={(e) => update('city', e.target.value)}
              aria-invalid={Boolean(errors.city)}
              aria-describedby={errors.city ? 'city-error' : undefined}
            >
              <option value="">Choose your city</option>
              {initial.cities.map((city) => (
                <option key={city.id} value={city.name}>
                  {city.name}
                </option>
              ))}
            </select>
            {errors.city ? (
              <p id="city-error" className="field-error">
                {errors.city}
              </p>
            ) : null}
          </div>
        </section>

        <section className="card form-section">
          <h2>About you</h2>
          <TextArea
            id="aboutMe"
            label="About me"
            max={LIMITS.aboutMeMax}
            value={form.aboutMe}
            onChange={(v) => update('aboutMe', v)}
            error={errors.aboutMe}
            placeholder="A few words about you and why you're here."
          />
          <TextArea
            id="myGoal"
            label="My goal"
            max={LIMITS.myGoalMax}
            value={form.myGoal}
            onChange={(v) => update('myGoal', v)}
            error={errors.myGoal}
            placeholder="e.g. Phone out of the bedroom by 23:00"
          />
        </section>

        <section className="card form-section">
          <h2>Your habits</h2>
          <MultiChoice
            name="struggles"
            legend="What I'm struggling with"
            hint="Pick up to 3."
            required
            options={HABITS}
            max={LIMITS.strugglesMax}
            value={form.struggles}
            onChange={(v) => update('struggles', v)}
            error={errors.struggles}
          />
          <MultiChoice
            name="beaten"
            legend="Habits I've already beaten"
            hint="Optional. This is what makes you a mentor for others."
            options={HABITS}
            unavailable={form.struggles}
            value={form.beaten}
            onChange={(v) => update('beaten', v)}
            error={errors.beaten}
          />
          <MultiChoice
            name="instead"
            legend="What I'd like to do instead"
            hint="Pick up to 5."
            required
            options={INSTEAD_ACTIVITIES}
            max={LIMITS.insteadMax}
            value={form.instead}
            onChange={(v) => update('instead', v)}
            error={errors.instead}
          />
        </section>

        <section className="card form-section">
          <h2>How you like to work</h2>
          <SingleChoice
            name="chronotype"
            legend="Morning or night person?"
            required
            options={CHRONOTYPES}
            value={form.chronotype}
            onChange={(v) => update('chronotype', v)}
            error={errors.chronotype}
          />
          <MultiChoice
            name="checkInStyles"
            legend="How I like to check in"
            required
            options={CHECK_IN_STYLES}
            value={form.checkInStyles}
            onChange={(v) => update('checkInStyles', v)}
            error={errors.checkInStyles}
          />
          <SingleChoice
            name="tone"
            legend="Accountability tone"
            required
            options={TONES}
            value={form.tone}
            onChange={(v) => update('tone', v)}
            error={errors.tone}
          />
        </section>

        <div className="form-footer">
          {formError ? (
            <p className="form-error" role="alert">
              {formError}
            </p>
          ) : null}
          {Object.keys(errors).length > 0 ? (
            <p className="form-error" role="alert">
              Some fields need your attention.
            </p>
          ) : null}
          {saved ? (
            <p className="form-success" role="status">
              Profile saved.{' '}
              {profileComplete ? <Link to="/recommendations">See your matches</Link> : null}
            </p>
          ) : null}
          <button type="submit" className="btn btn-primary" disabled={saving}>
            {saving ? 'Saving…' : 'Save profile'}
          </button>
        </div>
      </form>
    </div>
  )
}

function TextArea({
  id,
  label,
  max,
  value,
  onChange,
  error,
  placeholder,
}: {
  id: string
  label: string
  max: number
  value: string
  onChange: (value: string) => void
  error?: string
  placeholder?: string
}) {
  const errorId = error ? `${id}-error` : undefined
  return (
    <div className="field">
      <label htmlFor={id}>
        {label}
        <span className="char-count">
          {value.length}/{max}
        </span>
      </label>
      <textarea
        id={id}
        rows={3}
        maxLength={max}
        value={value}
        placeholder={placeholder}
        onChange={(e) => onChange(e.target.value)}
        aria-invalid={Boolean(error)}
        aria-describedby={errorId}
      />
      {error ? (
        <p id={errorId} className="field-error">
          {error}
        </p>
      ) : null}
    </div>
  )
}
