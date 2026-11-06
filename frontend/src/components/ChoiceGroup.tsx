import type { ReactNode } from 'react'
import { label } from '../constants/options'

interface BaseProps<T extends string> {
  name: string
  legend: string
  hint?: string
  options: readonly T[]
  error?: string
  required?: boolean
}

interface MultiChoiceProps<T extends string> extends BaseProps<T> {
  value: T[]
  onChange: (value: T[]) => void
  /** Once this many are picked, the other options are disabled. */
  max?: number
  /** Options that cannot be picked right now (e.g. already chosen elsewhere). */
  unavailable?: readonly T[]
}

/** Pick several options, shown as chips. Real checkboxes underneath. */
export function MultiChoice<T extends string>(props: MultiChoiceProps<T>) {
  const { name, options, value, onChange, max, unavailable = [] } = props
  const full = max !== undefined && value.length >= max

  function toggle(option: T) {
    onChange(value.includes(option) ? value.filter((v) => v !== option) : [...value, option])
  }

  return (
    <ChoiceFieldset {...props} counter={max ? `${value.length}/${max}` : undefined}>
      {options.map((option) => {
        const checked = value.includes(option)
        const disabled = !checked && (full || unavailable.includes(option))
        return (
          <label key={option} className={`chip${checked ? ' chip-on' : ''}${disabled ? ' chip-off' : ''}`}>
            <input
              type="checkbox"
              name={name}
              value={option}
              checked={checked}
              disabled={disabled}
              onChange={() => toggle(option)}
            />
            {label(option)}
          </label>
        )
      })}
    </ChoiceFieldset>
  )
}

interface SingleChoiceProps<T extends string> extends BaseProps<T> {
  value: T | ''
  onChange: (value: T) => void
}

/** Pick exactly one option, shown as chips. Real radio buttons underneath. */
export function SingleChoice<T extends string>(props: SingleChoiceProps<T>) {
  const { name, options, value, onChange } = props
  return (
    <ChoiceFieldset {...props}>
      {options.map((option) => (
        <label key={option} className={`chip${value === option ? ' chip-on' : ''}`}>
          <input
            type="radio"
            name={name}
            value={option}
            checked={value === option}
            onChange={() => onChange(option)}
          />
          {label(option)}
        </label>
      ))}
    </ChoiceFieldset>
  )
}

function ChoiceFieldset({
  name,
  legend,
  hint,
  error,
  required,
  counter,
  children,
}: BaseProps<string> & { counter?: string; children: ReactNode }) {
  const hintId = hint ? `${name}-hint` : undefined
  const errorId = error ? `${name}-error` : undefined
  return (
    <fieldset
      className="choice"
      id={name}
      aria-invalid={Boolean(error)}
      aria-describedby={[hintId, errorId].filter(Boolean).join(' ') || undefined}
    >
      <legend>
        {legend}
        {required ? <span className="required"> *</span> : null}
        {counter ? <span className="choice-counter">{counter}</span> : null}
      </legend>
      {hint ? (
        <p id={hintId} className="field-hint">
          {hint}
        </p>
      ) : null}
      <div className="chips">{children}</div>
      {error ? (
        <p id={errorId} className="field-error">
          {error}
        </p>
      ) : null}
    </fieldset>
  )
}
