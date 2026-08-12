import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import NavBar from '../../components/NavBar'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { useSlotSummary } from '../../hooks/useSlotSummary'
import { useVehicleTypes } from '../../hooks/useVehicleTypes'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import { useAuth } from '../../hooks/useAuth'
import type { AiSlotResponse } from '../../types/slot'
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
    description: 'Purchase a 30-day unlimited parking pass using Cash or MockVNPay for fast entry.',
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

  // Fetches available vehicle categories and hourly rates.
  const { data: vehicleTypes, loading: pricingLoading } = useVehicleTypes()

  // Controls the visibility of the automated slot recommendation modal. Changes on user click.
  const [showAi, setShowAi] = useState(false)

  // Holds the selected vehicle category for the automated slot recommendation request. Changes on dropdown selection.
  const [vehicleType, setVehicleType] = useState('')

  // Tracks the loading state during the automated recommendation API request. Changes during the request cycle.
  const [aiLoading, setAiLoading] = useState(false)

  // Holds error messages for invalid selection or API failures. Changes when validation or requests fail.
  const [aiError, setAiError] = useState('')

  /* ── Handlers ──────────────────────────────────────────────────── */

  /**
   * Requests an automated parking slot assignment based on the selected vehicle type.
   * Validates input, calls the recommendation API, and navigates to the booking page with query parameters.
   */
  const recommendSlot = async () => {
    if (!vehicleType || aiLoading) {
      if (!vehicleType) setAiError('Please choose a vehicle type first.')
      return
    }

    setAiLoading(true)
    setAiError('')

    try {
      const response = await fetch('/api/v1/payment/ai-slot', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body: new URLSearchParams({ vehicleType }),
      })

      const data = (await response.json()) as AiSlotResponse
      if (!response.ok || !data.success) {
        throw new Error(data.message || 'Unable to find a suitable slot right now.')
      }

      // Constructs query string with recommended slot attributes and redirects to booking
      const query = new URLSearchParams({
        ai: '1',
        vehicleType: data.vehicleType,
        vehicleTypeId: String(data.vehicleTypeId),
        slotId: String(data.slotId),
        slotCode: data.slotCode || '',
        areaCode: data.areaCode || '',
        strategy: data.strategy || 'heuristic',
      })

      navigate(`/customer/book?${query.toString()}`)
    } catch (error) {
      setAiError(error instanceof Error ? error.message : 'Unable to recommend a slot.')
      setAiLoading(false)
    }
  }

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
            <div className="alert alert-success d-inline-flex align-items-center gap-2 mt-3 px-4 py-2 rounded-pill shadow-sm" style={{ background: '#e6fffa', border: '1px solid #99f6e4', color: '#0f766e' }}>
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

          {/* Renders the trigger card for the automated booking modal */}
          <button type="button" className={styles.actionCard} onClick={() => setShowAi(true)}>
            <span className={`${styles.actionIcon} ${styles.iconPurple}`}>
              <i className="bi bi-robot" />
            </span>
            <h2>AI Auto Slot</h2>
            <p>Let SmartParking automatically select a compatible available space for your vehicle.</p>
            <span className={styles.actionLink}>
              Try AI booking <i className="bi bi-arrow-right" />
            </span>
          </button>
        </section>

        {/* Renders the table of parking rates based on fetched vehicle types */}
        <section className={styles.ratesCard}>
          <h2>
            <i className="bi bi-info-circle" /> Parking Rates
          </h2>
          <div className={styles.rateGrid}>
            {pricingLoading && <div className={styles.rateMessage}>Loading rates...</div>}
            {!pricingLoading &&
              vehicleTypes?.map((type) => (
                <div className={styles.rateItem} key={type.typeId}>
                  <strong>{new Intl.NumberFormat('vi-VN').format(type.pricePerHour)} VND</strong>
                  <span>{type.typeName} / hour</span>
                </div>
              ))}
            {!pricingLoading && !vehicleTypes?.length && (
              <div className={styles.rateMessage}>No rates available.</div>
            )}
          </div>
        </section>
      </main>

      {/* Renders the modal dialog for automated slot recommendation */}
      {showAi && (
        <div
          className={styles.modalBackdrop}
          role="presentation"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setShowAi(false)
          }}
        >
          <section
            className={styles.modalCard}
            role="dialog"
            aria-modal="true"
            aria-labelledby="ai-slot-title"
          >
            <div className={styles.modalHeader}>
              <h2 id="ai-slot-title">
                <i className="bi bi-stars" /> AI Slot Recommendation
              </h2>
              <button
                type="button"
                className="btn-close"
                aria-label="Close"
                onClick={() => setShowAi(false)}
              />
            </div>
            <p>Choose your vehicle type and SmartParking will select an optimal available slot.</p>

            <label htmlFor="entryVehicleType" className="form-label fw-semibold">
              Vehicle Type
            </label>
            <select
              id="entryVehicleType"
              className="form-select"
              value={vehicleType}
              onChange={(event) => setVehicleType(event.target.value)}
            >
              <option value="">Select vehicle type</option>
              {(vehicleTypes || []).map((type) => (
                <option key={type.typeId} value={type.typeName}>
                  {type.typeName}
                </option>
              ))}
            </select>

            {aiError && <div className="alert alert-danger mt-3 mb-0">{aiError}</div>}

            <div className={styles.modalActions}>
              <button
                type="button"
                className="btn btn-outline-secondary"
                onClick={() => setShowAi(false)}
              >
                Cancel
              </button>
              <button
                type="button"
                className="btn text-white fw-semibold"
                style={{ background: '#0f766e' }}
                disabled={aiLoading}
                onClick={() => void recommendSlot()}
              >
                {aiLoading ? 'Finding slot...' : 'Recommend Slot'}
              </button>
            </div>
          </section>
        </div>
      )}

      {/* Renders the floating parking assistant chat widget */}
      <ParkingAssistantChat />
    </div>
  )
}

