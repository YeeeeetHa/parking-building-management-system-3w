import { useTheme, type ThemePreference } from '../../hooks/useTheme'

export interface ThemeSwitcherProps {
  /** Use 'dark-bar' when placed on an always-dark header (such as the hero navbar). */
  tone?: 'auto' | 'dark-bar'
  /** Hides text labels and renders compact icon buttons with accessible titles. */
  compact?: boolean
  className?: string
}

const OPTIONS: Array<{
  value: ThemePreference
  label: string
  icon: string
}> = [
  { value: 'light', label: 'Light', icon: 'bi-sun-fill' },
  { value: 'dark', label: 'Dark', icon: 'bi-moon-stars-fill' },
  { value: 'system', label: 'System', icon: 'bi-circle-half' },
]

/**
 * 3-way Light / Dark / System theme switcher styled with Tailwind CSS utilities.
 */
export default function ThemeSwitcher({
  tone = 'auto',
  compact = false,
  className = '',
}: ThemeSwitcherProps) {
  const { preference, setPreference } = useTheme()

  const shellClass =
    tone === 'dark-bar'
      ? 'border-emerald-300/30 bg-[#0d2418]/85 text-emerald-50 shadow-sm backdrop-blur-md'
      : 'border-[#d4e8dc] bg-white/95 text-[#10231b] shadow-sm backdrop-blur-md dark:border-[#223a2e] dark:bg-[#122019]/95 dark:text-[#ecfdf5]'

  const inactiveBtnClass =
    tone === 'dark-bar'
      ? 'text-emerald-100/80 hover:bg-emerald-400/15 hover:text-white'
      : 'text-[#52685e] hover:bg-[#dcfce7]/70 hover:text-[#10231b] dark:text-[#94b2a3] dark:hover:bg-[#192c23] dark:hover:text-[#ecfdf5]'

  return (
    <div
      role="radiogroup"
      aria-label="Color theme"
      className={`inline-flex items-center gap-0.5 rounded-full border p-0.5 transition-colors ${shellClass} ${className}`.trim()}
    >
      {OPTIONS.map((option) => {
        const active = preference === option.value
        return (
          <button
            key={option.value}
            type="button"
            role="radio"
            aria-checked={active}
            aria-label={`${option.label} theme`}
            title={`${option.label} theme`}
            onClick={() => setPreference(option.value)}
            className={`inline-flex items-center justify-center gap-1.5 rounded-full border-0 font-semibold transition-all duration-150 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-[#4ade80] ${
              compact ? 'h-7 w-7 p-0 text-xs' : 'px-2.5 py-1 text-xs'
            } ${
              active
                ? 'bg-[#4ade80] text-[#072114] shadow-xs'
                : `bg-transparent ${inactiveBtnClass}`
            }`}
          >
            <i className={`bi ${option.icon} leading-none`} aria-hidden="true" />
            {!compact && <span className="leading-none">{option.label}</span>}
          </button>
        )
      })}
    </div>
  )
}
