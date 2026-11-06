import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { ApiError } from '../api/client'
import { AuthCard } from '../components/AuthCard'
import { FormField } from '../components/FormField'
import { LIMITS } from '../constants/options'
import { useAuth } from '../context/useAuth'
import { validateEmail, validateNewPassword } from '../utils/validation'

interface Errors {
  email?: string
  password?: string
  confirm?: string
}

export function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [errors, setErrors] = useState<Errors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    const nextErrors: Errors = {
      email: validateEmail(email),
      password: validateNewPassword(password),
      confirm: confirm === password ? undefined : 'Passwords do not match.',
    }
    setErrors(nextErrors)
    setFormError(null)
    if (nextErrors.email || nextErrors.password || nextErrors.confirm) return

    setSubmitting(true)
    try {
      await register({ email: email.trim(), password })
      // A new account has an empty profile, and the profile must be complete
      // before recommendations (decisions 2.4).
      navigate('/profile', { replace: true, state: { needsProfile: true } })
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        setErrors({ email: 'An account with this email already exists.' })
      } else {
        setFormError(error instanceof Error ? error.message : 'Could not create the account.')
      }
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <AuthCard title="Create an account" subtitle="Quit a bad habit with someone who gets it.">
      <form onSubmit={handleSubmit} noValidate className="form">
        <FormField
          id="email"
          label="Email"
          type="email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={errors.email}
        />
        <FormField
          id="password"
          label={`Password (${LIMITS.passwordMin} to ${LIMITS.passwordMax} characters)`}
          type="password"
          autoComplete="new-password"
          maxLength={LIMITS.passwordMax}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={errors.password}
        />
        <FormField
          id="confirm"
          label="Repeat password"
          type="password"
          autoComplete="new-password"
          maxLength={LIMITS.passwordMax}
          value={confirm}
          onChange={(e) => setConfirm(e.target.value)}
          error={errors.confirm}
        />
        {formError ? (
          <p className="form-error" role="alert">
            {formError}
          </p>
        ) : null}
        <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
          {submitting ? 'Creating account…' : 'Create account'}
        </button>
      </form>
      <p className="auth-switch">
        Already have an account? <Link to="/login">Log in</Link>
      </p>
    </AuthCard>
  )
}
