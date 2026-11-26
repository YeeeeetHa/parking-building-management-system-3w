import type { ButtonHTMLAttributes, ReactNode } from 'react'

export type ButtonVariant =
  | 'primary'
  | 'secondary'
  | 'danger'
  | 'success'
  | 'warning'
  | 'light'
  | 'link'
  | 'outline-primary'
  | 'outline-secondary'
  | 'outline-danger'
  | 'outline-success'
  | 'outline-info'
  | 'auth'
  | 'unstyled'

export type ButtonSize = 'sm' | 'md' | 'lg'

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  /** Visual variant mapping to SmartParking Bootstrap/theme classes. */
  variant?: ButtonVariant
  /** Button size preset (ignored for 'auth' and 'unstyled'). */
  size?: ButtonSize
  /** Expands button to 100% width via Bootstrap's w-100 utility. */
  fullWidth?: boolean
  /** Shows a loading spinner and disables interaction while true. */
  loading?: boolean
  /** Optional text shown beside the spinner while loading. */
  loadingText?: string
  /** Accessible label applied to the spinner when rendering spinner-only loading state. */
  loadingLabel?: string
  /** When true, hides children and shows only the spinner during loading. */
  spinnerOnlyWhileLoading?: boolean
  /** Optional Bootstrap Icons class (e.g. "bi-arrow-clockwise"). */
  icon?: string
  /** Optional extra classes for the icon element. */
  iconClassName?: string
  /** Placement of the icon relative to button children. */
  iconPosition?: 'start' | 'end'
  children?: ReactNode
}

const VARIANT_CLASSES: Record<ButtonVariant, string> = {
  primary: 'btn sp-btn-teal',
  secondary: 'btn btn-secondary',
  danger: 'btn btn-danger',
  success: 'btn btn-success',
  warning: 'btn btn-warning',
  light: 'btn btn-light border',
  link: 'btn btn-link',
  'outline-primary': 'btn btn-outline-primary',
  'outline-secondary': 'btn btn-outline-secondary',
  'outline-danger': 'btn btn-outline-danger',
  'outline-success': 'btn btn-outline-success',
  'outline-info': 'btn btn-outline-info',
  auth: 'auth-btn-primary',
  unstyled: '',
}

/**
 * Reusable action button standardizing SmartParking variants, sizes,
 * icons, and loading spinner states across all portals.
 */
export default function Button({
  variant = 'primary',
  size = 'md',
  fullWidth = false,
  loading = false,
  loadingText,
  loadingLabel,
  spinnerOnlyWhileLoading,
  icon,
  iconClassName = '',
  iconPosition = 'start',
  type = 'button',
  disabled,
  className = '',
  children,
  ...rest
}: ButtonProps) {
  const isCustomVariant = variant === 'auth' || variant === 'unstyled'
  const sizeClass =
    !isCustomVariant && size === 'sm'
      ? 'btn-sm'
      : !isCustomVariant && size === 'lg'
        ? 'btn-lg'
        : ''
  const widthClass = fullWidth && variant !== 'auth' ? 'w-100' : ''

  const classes = [VARIANT_CLASSES[variant], sizeClass, widthClass, className]
    .filter(Boolean)
    .join(' ')

  const isDisabled = Boolean(disabled || loading)
  const spinnerOnly = spinnerOnlyWhileLoading ?? (variant === 'auth' && loadingText === undefined)
  const hasGapClass = /\bgap-\d+/.test(classes)
  const labelContent = loadingText ?? children

  const spinnerClass =
    variant === 'auth'
      ? 'auth-spinner'
      : `spinner-border spinner-border-sm${!spinnerOnly && labelContent && !hasGapClass ? ' me-2' : ''}`

  const iconEl = icon ? (
    <i
      className={`bi ${icon}${iconClassName ? ` ${iconClassName}` : ''}`}
      aria-hidden="true"
    />
  ) : null

  return (
    <button
      type={type}
      disabled={isDisabled}
      aria-busy={loading || undefined}
      className={classes || undefined}
      {...rest}
    >
      {loading ? (
        spinnerOnly ? (
          <span
            className={spinnerClass}
            role={loadingLabel ? 'status' : undefined}
            aria-label={loadingLabel}
            aria-hidden={!loadingLabel}
          />
        ) : (
          <>
            <span
              className={spinnerClass}
              role="status"
              aria-hidden="true"
            />
            {labelContent}
          </>
        )
      ) : (
        <>
          {iconPosition === 'start' && iconEl}
          {children}
          {iconPosition === 'end' && iconEl}
        </>
      )}
    </button>
  )
}
