import { BOOKING_STATUS_TABS } from '../../../utils/bookingAdminUtils'

interface BookingStatusTabsProps {
  active: string
  count: number
  onChange: (status: string) => void
}

/**
 * BookingStatusTabs — Horizontal pill buttons for filtering the ledger by
 * booking status, mirroring the /admin/customer-feedback status tabs.
 */
export default function BookingStatusTabs({ active, count, onChange }: BookingStatusTabsProps) {
  return (
    <div className="d-flex flex-wrap align-items-center justify-content-between gap-2">
      <div className="d-flex flex-wrap align-items-center" style={{ gap: '0.4rem' }}>
        {BOOKING_STATUS_TABS.map(tab => {
          const isActive = active === tab.value
          return (
            <button
              key={tab.value || 'all'}
              type="button"
              className={`btn btn-sm fw-semibold rounded-pill px-3 py-1 ${isActive ? 'text-white shadow-sm' : 'btn-outline-secondary border-0 bg-white shadow-sm'}`}
              style={isActive ? { background: 'var(--sp-primary)', borderColor: 'var(--sp-primary)', fontSize: '0.78rem' } : { color: '#475569', fontSize: '0.78rem' }}
              onClick={() => onChange(tab.value)}
            >
              {tab.label}
            </button>
          )
        })}
      </div>
      <span className="fw-semibold text-muted" style={{ fontSize: '13px' }}>
        {count} result{count !== 1 ? 's' : ''}
      </span>
    </div>
  )
}
