import { useId, useState, type ReactNode } from 'react'

export type ChartDatum = {
  label: string
  value: number
  meta?: string
  color?: string
}

export type ChartSeries = {
  label: string
  color: string
  data: ChartDatum[]
}

const CHART_COLORS = ['#0f766e', '#14b8a6', '#2dd4bf', '#f59e0b', '#6366f1', '#ef4444', '#0ea5e9']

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

export function VisualStat({
  icon,
  label,
  progress,
  sub,
  tone = 'teal',
  value,
}: {
  icon: string
  label: string
  progress?: number
  sub?: ReactNode
  tone?: 'teal' | 'blue' | 'amber' | 'violet' | 'rose'
  value: number | string
}) {
  const safeProgress = Math.max(0, Math.min(100, progress ?? 0))
  return (
    <article className={`sp-visual-stat sp-tone-${tone}`}>
      <div className="sp-visual-stat-icon"><i className={`bi ${icon}`} /></div>
      <div className="sp-visual-stat-copy">
        <span>{label}</span>
        <strong>{value}</strong>
        {sub && <small>{sub}</small>}
        {progress !== undefined && (
          <div className="sp-mini-progress" aria-label={`${label}: ${safeProgress}%`}>
            <span style={{ width: `${safeProgress}%` }} />
          </div>
        )}
      </div>
    </article>
  )
}

export function DonutChart({
  centerLabel,
  centerValue,
  data,
}: {
  centerLabel: string
  centerValue: string
  data: ChartDatum[]
}) {
  const normalized = data.map((item, index) => ({
    ...item,
    color: item.color || CHART_COLORS[index % CHART_COLORS.length],
    value: Math.max(0, item.value),
  }))
  const total = normalized.reduce((sum, item) => sum + item.value, 0)
  let cursor = 0
  const stops = normalized.map((item) => {
    const start = cursor
    cursor += total ? (item.value / total) * 100 : 0
    return `${item.color} ${start}% ${cursor}%`
  })
  const background = total ? `conic-gradient(${stops.join(', ')})` : '#e2e8f0'

  return (
    <div className="sp-donut-layout">
      <div
        className="sp-donut"
        style={{ background }}
        role="img"
        aria-label={normalized.map((item) => `${item.label}: ${item.value}`).join(', ')}
      >
        <div className="sp-donut-center">
          <strong>{centerValue}</strong>
          <span>{centerLabel}</span>
        </div>
      </div>
      <div className="sp-chart-legend">
        {normalized.map((item) => (
          <div key={item.label}>
            <span className="sp-legend-dot" style={{ background: item.color }} />
            <span>{item.label}</span>
            <strong>{item.meta || item.value}</strong>
          </div>
        ))}
      </div>
    </div>
  )
}

export function HorizontalBarChart({
  data,
  emptyMessage = 'No data for the selected filters.',
  formatValue = (value) => String(value),
  maxValue,
}: {
  data: ChartDatum[]
  emptyMessage?: string
  formatValue?: (value: number) => string
  maxValue?: number
}) {
  if (!data.length) return <div className="sp-chart-empty"><i className="bi bi-bar-chart" />{emptyMessage}</div>
  const max = maxValue ?? Math.max(...data.map((item) => item.value), 1)
  return (
    <div className="sp-horizontal-chart">
      {data.map((item, index) => (
        <div className="sp-horizontal-row" key={item.label}>
          <div className="sp-horizontal-row-head">
            <span>{item.label}</span>
            <strong>{item.meta || formatValue(item.value)}</strong>
          </div>
          <div className="sp-horizontal-track">
            <span
              style={{
                background: item.color || CHART_COLORS[index % CHART_COLORS.length],
                width: `${Math.max(item.value > 0 ? 3 : 0, (item.value / max) * 100)}%`,
              }}
            />
          </div>
        </div>
      ))}
    </div>
  )
}

export function LineChart({
  data,
  formatValue = (value) => String(Math.round(value)),
}: {
  data: ChartDatum[]
  formatValue?: (value: number) => string
}) {
  const gradientId = useId().replace(/:/g, '')
  if (!data.length) return <div className="sp-chart-empty sp-chart-empty-lg"><i className="bi bi-graph-up" />No trend data for this period.</div>

  const width = 760
  const height = 220
  const left = 54
  const right = 18
  const top = 14
  const bottom = 38
  const plotWidth = width - left - right
  const plotHeight = height - top - bottom
  const max = Math.max(...data.map((point) => point.value), 1)
  const x = (index: number) => left + (data.length === 1 ? plotWidth / 2 : (index / (data.length - 1)) * plotWidth)
  const y = (value: number) => top + plotHeight - (value / max) * plotHeight
  const points = data.map((point, index) => `${x(index)},${y(point.value)}`).join(' ')
  const area = `${left},${top + plotHeight} ${points} ${left + plotWidth},${top + plotHeight}`
  const labelStep = Math.max(1, Math.ceil(data.length / 6))

  return (
    <div className="sp-line-chart">
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label="Revenue trend chart">
        <defs>
          <linearGradient id={gradientId} x1="0" x2="0" y1="0" y2="1">
            <stop offset="0%" stopColor="#14b8a6" stopOpacity="0.34" />
            <stop offset="100%" stopColor="#14b8a6" stopOpacity="0.02" />
          </linearGradient>
        </defs>
        {[0, 0.25, 0.5, 0.75, 1].map((ratio) => {
          const gridY = top + plotHeight - ratio * plotHeight
          return (
            <g key={ratio}>
              <line x1={left} x2={left + plotWidth} y1={gridY} y2={gridY} className="sp-chart-grid" />
              <text x={left - 9} y={gridY + 4} textAnchor="end" className="sp-chart-axis-label">
                {compactNumber(max * ratio)}
              </text>
            </g>
          )
        })}
        <polygon points={area} fill={`url(#${gradientId})`} />
        <polyline points={points} className="sp-chart-line" />
        {data.map((point, index) => (
          <g key={`${point.label}-${index}`}>
            <circle cx={x(index)} cy={y(point.value)} r="5" className="sp-chart-point">
              <title>{point.label}: {formatValue(point.value)}</title>
            </circle>
            {(index % labelStep === 0 || index === data.length - 1) && (
              <text x={x(index)} y={height - 10} textAnchor="middle" className="sp-chart-axis-label">
                {shortLabel(point.label)}
              </text>
            )}
          </g>
        ))}
      </svg>
      <div className="sp-chart-highlight">
        <i className="bi bi-arrow-up-right" /> Peak <strong>{formatValue(max)}</strong>
      </div>
    </div>
  )
}

export function MultiLineChart({
  formatValue = (value) => String(Math.round(value)),
  series,
}: {
  formatValue?: (value: number) => string
  series: ChartSeries[]
}) {
  const [hoveredPoint, setHoveredPoint] = useState<{
    color: string
    label: string
    seriesLabel: string
    value: number
    x: number
    y: number
  } | null>(null)
  const labels = Array.from(new Set(series.flatMap((item) => item.data.map((point) => point.label)))).sort()
  if (!labels.length) return <div className="sp-chart-empty sp-chart-empty-lg"><i className="bi bi-graph-up" />No trend data for this period.</div>

  const width = 760
  const height = 220
  const left = 54
  const right = 18
  const top = 14
  const bottom = 38
  const plotWidth = width - left - right
  const plotHeight = height - top - bottom
  const values = series.flatMap((item) => item.data.map((point) => point.value))
  const max = Math.max(...values, 1)
  const x = (index: number) => left + (labels.length === 1 ? plotWidth / 2 : (index / (labels.length - 1)) * plotWidth)
  const y = (value: number) => top + plotHeight - (value / max) * plotHeight
  const labelStep = Math.max(1, Math.ceil(labels.length / 6))
  const normalized = series.map((item) => {
    const valuesByLabel = new Map(item.data.map((point) => [point.label, point]))
    return {
      ...item,
      points: labels.map((label) => valuesByLabel.get(label) || { label, value: 0 }),
    }
  })

  return (
    <div className="sp-line-chart sp-multi-line-chart">
      <div className="sp-trend-series-legend" aria-label="Revenue trend series">
        {normalized.map((item) => (
          <div key={item.label}>
            <span style={{ background: item.color }} />
            <span>{item.label}</span>
          </div>
        ))}
      </div>
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label="Parking and monthly-pass revenue trend chart">
        {[0, 0.25, 0.5, 0.75, 1].map((ratio) => {
          const gridY = top + plotHeight - ratio * plotHeight
          return (
            <g key={ratio}>
              <line x1={left} x2={left + plotWidth} y1={gridY} y2={gridY} className="sp-chart-grid" />
              <text x={left - 9} y={gridY + 4} textAnchor="end" className="sp-chart-axis-label">
                {compactNumber(max * ratio)}
              </text>
            </g>
          )
        })}
        {normalized.map((item) => {
          const points = item.points.map((point, index) => `${x(index)},${y(point.value)}`).join(' ')
          return (
            <g key={item.label}>
              <polyline points={points} className="sp-chart-series-line" style={{ stroke: item.color }} />
              {item.points.map((point, index) => {
                const pointX = x(index)
                const pointY = y(point.value)
                const showTooltip = () => setHoveredPoint({
                  color: item.color,
                  label: point.label,
                  seriesLabel: item.label,
                  value: point.value,
                  x: pointX,
                  y: pointY,
                })
                return (
                  <g key={`${item.label}-${point.label}`}>
                    <circle
                      cx={pointX}
                      cy={pointY}
                      r="12"
                      className="sp-chart-point-hit-area"
                      role="button"
                      tabIndex={0}
                      aria-label={`${item.label} ${point.label}: ${formatValue(point.value)}`}
                      onBlur={() => setHoveredPoint(null)}
                      onFocus={showTooltip}
                      onMouseEnter={showTooltip}
                      onMouseLeave={() => setHoveredPoint(null)}
                    />
                    <circle
                      cx={pointX}
                      cy={pointY}
                      r="4.5"
                      className="sp-chart-series-point"
                      pointerEvents="none"
                      style={{ stroke: item.color }}
                    />
                  </g>
                )
              })}
            </g>
          )
        })}
        {labels.map((label, index) => (index % labelStep === 0 || index === labels.length - 1) && (
          <text key={label} x={x(index)} y={height - 10} textAnchor="middle" className="sp-chart-axis-label">
            {shortLabel(label)}
          </text>
        ))}
        {hoveredPoint && (() => {
          const tooltipX = Math.max(left + 110, Math.min(width - right - 110, hoveredPoint.x))
          const tooltipY = hoveredPoint.y < top + 58 ? hoveredPoint.y + 12 : hoveredPoint.y - 58
          return (
            <g className="sp-chart-tooltip" transform={`translate(${tooltipX} ${tooltipY})`}>
              <rect x="-110" y="0" width="220" height="48" rx="9" />
              <circle cx="-96" cy="15" r="4" style={{ fill: hoveredPoint.color }} />
              <text x="-86" y="18" className="sp-chart-tooltip-title">{hoveredPoint.seriesLabel}</text>
              <text x="0" y="37" textAnchor="middle" className="sp-chart-tooltip-value">
                {hoveredPoint.label} · {formatValue(hoveredPoint.value)}
              </text>
            </g>
          )
        })()}
      </svg>
    </div>
  )
}

function compactNumber(value: number) {
  return new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 }).format(value)
}

function shortLabel(label: string) {
  if (/^\d{4}-\d{2}-\d{2}$/.test(label)) return label.slice(5)
  if (/^\d{4}-\d{2}$/.test(label)) return label.slice(2)
  return label.length > 10 ? `${label.slice(0, 9)}…` : label
}
