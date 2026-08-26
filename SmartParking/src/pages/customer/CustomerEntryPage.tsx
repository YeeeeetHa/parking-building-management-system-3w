import { useEffect } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import NavBar from '../../components/NavBar'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { useSlotSummary } from '../../hooks/useSlotSummary'
import { usePricingRules } from '../../hooks/usePricingRules'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import { useAuth } from '../../hooks/useAuth'
import styles from './CustomerEntryPage.module.css'

/* ── Constants ───────────────────────────────────────────────────── */

// Predefined quick-access navigation options displayed on the landing page
const actions = [
  {
    to: '/customer/dashboard',
    icon: 'bi-person-badge-fill',
    iconClass: styles.iconPurple,
    title: 'Customer Dashboard',
    description: 'Sign in to manage your account, active monthly subscriptions, and past booking logs.',
    action: 'Access portal',
  },
  {
    to: '/customer/my-passes',
    icon: 'bi-upc-scan',
    iconClass: styles.iconGreen,
    title: 'Monthly Passes',
    description: 'Purchase a 30-day unlimited parking pass through VNPay Sandbox for fast entry.',
    action: 'Explore passes',
  },
  {
    to: '/customer/book',
    icon: 'bi-calendar-plus-fill',
    iconClass: styles.iconGreen,
    title: 'Book a Space',
    description: 'Pick a parking slot, enter your vehicle details, and choose Cash or VNPay.',
    action: 'Start booking',
  },
  {
    to: '/customer/track',
    icon: 'bi-search',
    iconClass: styles.iconBlue,
    title: 'Track My Booking',
    description: 'Check reservation status, assigned slot, arrival time, and payment information.',
    action: 'Track booking',
  },
  {
    to: '/customer/feedback',
    icon: 'bi-chat-dots-fill',
    iconClass: styles.iconAmber,
    title: 'Submit Feedback',
    description: 'Report a parking issue or send feedback to the parking management team.',
    action: 'Send feedback',
  },
] as const

/* ── Component ───────────────────────────────────────────────────── */

export default function CustomerEntryPage() {
  /* ── Hooks & State ─────────────────────────────────────────────── */

  const navigate = useNavigate()
  const { customer, isAuthenticated } = useCustomerAuth()
  const { isAuthenticated: isStaffAuthenticated } = useAuth()

  useEffect(() => {
    if (isStaffAuthenticated) {
      navigate('/staff/dashboard', { replace: true })
    }
  }, [isStaffAuthenticated, navigate])

  // Fetches real-time slot availability counts and parking zone metrics.
  const { data: slotSummary, loading: summaryLoading } = useSlotSummary()

  // Fetches rule-based parking rates (first-hour / next-hour / daily cap).
  const { data: pricingTiers, loading: pricingLoading } = usePricingRules()

  /* ── Render ────────────────────────────────────────────────────── */

  return (
    <div className={styles.page}>
      {/* Renders the top navigation bar */}
      <NavBar />

      <main className={styles.shell}>
        {/* Renders the hero section with a brief introduction */}
        <header className={styles.hero}>
          <span className={styles.eyebrow}>Customer Portal</span>
          <h1>Park smarter, not harder</h1>
          <p>
            Book spaces instantly without an account, or sign in to unlock monthly subscriptions and smart tracking!
          </p>
          {isAuthenticated && customer && (
            <div className="alert alert-success d-inline-flex align-items-center gap-2 mt-3 px-4 py-2 rounded-pill shadow-sm" style={{ background: 'var(--sp-primary-soft)', border: '1px solid var(--sp-primary-soft)', color: 'var(--sp-primary)' }}>
              <i className="bi bi-person-check-fill fs-5" />
              <span>Welcome back, <strong>{customer.name}</strong>! You're signed in as <code>{customer.email}</code></span>
            </div>
          )}
        </header>

        {/* Renders real-time parking status and basic information */}
        <section className={styles.statusStrip} aria-label="Parking information">
          <div>
            <i className="bi bi-check-circle-fill text-success" />
            <strong>{summaryLoading ? '—' : (slotSummary?.available ?? '—')}</strong> spaces available
          </div>
          <div>
            <i className="bi bi-geo-alt-fill" />
            {slotSummary?.zones?.length ?? 3} parking zones
          </div>
          <div>
            <i className="bi bi-clock-fill" />
            Open 06:00–22:00
          </div>
          <div>
            <i className="bi bi-credit-card-fill text-warning" />
            Cash &amp; VNPay accepted
          </div>
        </section>

        {/* Renders the grid of portal action cards for navigation */}
        <section className={styles.actionGrid} aria-label="Customer actions">
          {actions.map((action) => (
            <Link key={action.to} to={action.to} className={styles.actionCard}>
              <span className={`${styles.actionIcon} ${action.iconClass}`}>
                <i className={`bi ${action.icon}`} />
              </span>
              <h2>{action.title}</h2>
              <p>{action.description}</p>
              <span className={styles.actionLink}>
                {action.action} <i className="bi bi-arrow-right" />
              </span>
            </Link>
          ))}

        </section>

        {/* Renders the table of parking rates based on active pricing rules */}
        <section className={styles.ratesCard}>
          <h2>
            <i className="bi bi-info-circle" /> Parking Rates
          </h2>
          <div className={styles.rateGrid}>
            {pricingLoading && <div className={styles.rateMessage}>Loading rates...</div>}
            {!pricingLoading &&
              pricingTiers?.map((type) => {
                const rule = type.rules[0]
                const hourly = rule?.firstHourPrice ?? 0
                const daily = rule?.maxDailyPrice ?? 0
                return (
                  <div className={styles.rateItem} key={type.typeId}>
                    <strong>{new Intl.NumberFormat('vi-VN').format(hourly)} VND</strong>
                    <span>{type.typeName} / hour · max {new Intl.NumberFormat('vi-VN').format(daily)} VND / day</span>
                  </div>
                )
              })}
            {!pricingLoading && !pricingTiers?.length && (
              <div className={styles.rateMessage}>No rates available.</div>
            )}
          </div>
        </section>
      </main>

      {/* Renders the floating parking assistant chat widget */}
      <ParkingAssistantChat />
    </div>
  )
}

