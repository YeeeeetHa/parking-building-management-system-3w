import type { ReactNode } from 'react'

export function AnalyticsCard({
  action,
  children,
  className = '',
  subtitle,
  title,
}: {
  action?: ReactNode
  children: ReactNode
  className?: string
  subtitle?: string
  title: string
}) {
  return (
    <section className={`sp-card sp-analytics-card ${className}`.trim()}>
      <header className="sp-chart-header">
        <div>
          <h2>{title}</h2>
          {subtitle && <p>{subtitle}</p>}
        </div>
        {action}
      </header>
      {children}
    </section>
  )
}
