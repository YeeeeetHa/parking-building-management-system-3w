import { useState, useEffect, useLayoutEffect, useRef, useCallback, type MouseEvent } from 'react'
import { Link } from 'react-router-dom'
import { useSlotSummary } from '../../hooks/useSlotSummary'
import { usePricingRules } from '../../hooks/usePricingRules'
import { useVehicleTypes } from '../../hooks/useVehicleTypes'
import { useCustomerAuth, clearCustomerAuth } from '../../hooks/useCustomerAuth'
import { useAuth, clearAuth } from '../../hooks/useAuth'
import type { AiSlotResponse, SlotSummary } from '../../types/slot'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { SUPPORT_PHONE } from '../../utils/contactInfo'
import styles from './HomePage.module.css'

/* ── Constants ──────────────────────────────────────────────────── */
const NAV_SECTIONS = [
  { id: '', label: 'Home' },
  { id: 'about', label: 'About' },
  { id: 'pricing', label: 'Pricing' },
  { id: 'parking-status', label: 'Status' },
  { id: 'features', label: 'Features' },
  { id: 'contact', label: 'Contact' },
] as const

const FEATURES = [
  {
    icon: 'bi-car-front-fill',
    bg: '#f0fdf4',
    color: '#16a34a',
    title: 'Hassle-Free Check-In',
    desc: 'Drive in and get your QR out to check in.',
  },
  {
    icon: 'bi-broadcast-pin',
    bg: '#eff6ff',
    color: '#3b82f6',
    title: 'Real-Time Slot Monitoring',
    desc: 'Current availability across all parking zones updates every 15 seconds directly from the database - no manual refresh needed.',
  },
  {
    icon: 'bi-calendar-check-fill',
    bg: '#fff7ed',
    color: '#ea580c',
    title: 'Advance Booking',
    desc: 'Allow customers to reserve a parking slot ahead of time via the customer portal, reducing wait times and improving turnover.',
  },
  {
    icon: 'bi-cash-stack',
    bg: '#fdf4ff',
    color: '#9333ea',
    title: 'Automated Billing',
    desc: 'Multi-tier pricing rules per vehicle type. Payments processed via Cash, Momo, or Card - receipts generated instantly on checkout.',
  },
  {
    icon: 'bi-qr-code-scan',
    bg: '#f0fdf4',
    color: '#16a34a',
    title: 'QR Code Entry',
    desc: 'Scan your booking QR code at the gate for instant access - no need to queue at the booth or interact with staff on arrival.',
  },

] as const

/* ── Helpers ────────────────────────────────────────────────────── */
function formatTime(date: Date): string {
  return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })
}

const numberFormatter = new Intl.NumberFormat('en-US')
function formatPrice(price: number): string {
  return numberFormatter.format(price)
}

/* ===================================================================
   PUBLIC HOME PAGE
   =================================================================== */

export default function HomePage() {
  // Always enter the landing page at the hero instead of restoring an old anchor or scroll position.
  useLayoutEffect(() => {
    const previousScrollRestoration = window.history.scrollRestoration
    window.history.scrollRestoration = 'manual'

    if (window.location.hash) {
      window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}`)
    }

    const resetScroll = () => window.scrollTo(0, 0)
    resetScroll()
    const animationFrameId = window.requestAnimationFrame(resetScroll)
    window.addEventListener('load', resetScroll, { once: true })

    return () => {
      window.cancelAnimationFrame(animationFrameId)
      window.removeEventListener('load', resetScroll)
      window.history.scrollRestoration = previousScrollRestoration
    }
  }, [])

  /* ── API hooks ──────────────────────────────────────────────── */
  // Fetches customer authentication state, real-time parking slot summary, and dynamic vehicle pricing data.
  const { customer, isAuthenticated: isCustomerAuthenticated } = useCustomerAuth()
  const { role: staffRole, isAuthenticated: isStaffAuthenticated } = useAuth()
  const dashboardPath = staffRole === 'staff' || staffRole === 'attendant'
    ? '/staff/dashboard'
    : staffRole === 'admin'
      ? '/admin/staff-management'
      : '/admin/dashboard'
  const { data: slotData, error: slotError, loading: slotLoading, lastUpdated } = useSlotSummary()
  const { data: pricingData, error: pricingError, loading: pricingLoading } = usePricingRules()
  const { data: vehicleTypes } = useVehicleTypes()

  /* ── AI slot modal state ────────────────────────────────────── */
  // Manages the visibility and loading states for the AI slot recommendation modal interface.
  const [showAiModal, setShowAiModal] = useState(false)
  const [aiVehicleType, setAiVehicleType] = useState('')
  const [aiLoading, setAiLoading] = useState(false)
  const [aiError, setAiError] = useState('')

  /* ── Scroll spy ─────────────────────────────────────────────── */
  // Tracks the current scroll position to highlight the active navigation section.
  const [activeNav, setActiveNav] = useState('')
  const [avatarOpen, setAvatarOpen] = useState(false)
  const avatarMenuRef = useRef<HTMLDivElement>(null)
  const avatarCloseTimerRef = useRef<number | null>(null)

  const handleAvatarMouseEnter = () => {
    if (avatarCloseTimerRef.current) {
      window.clearTimeout(avatarCloseTimerRef.current)
      avatarCloseTimerRef.current = null
    }
    setAvatarOpen(true)
  }

  const handleAvatarMouseLeave = () => {
    avatarCloseTimerRef.current = window.setTimeout(() => {
      setAvatarOpen(false)
    }, 180)
  }

  useEffect(() => {
    if (!avatarOpen) return
    const closeOnOutside = (e: PointerEvent) => {
      if (!avatarMenuRef.current?.contains(e.target as Node)) {
        setAvatarOpen(false)
      }
    }
    const closeOnEsc = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setAvatarOpen(false)
    }
    document.addEventListener('pointerdown', closeOnOutside)
    document.addEventListener('keydown', closeOnEsc)
    return () => {
      document.removeEventListener('pointerdown', closeOnOutside)
      document.removeEventListener('keydown', closeOnEsc)
    }
  }, [avatarOpen])

  // The brand link performs a full reset, including local component state and scroll position.
  const handleBrandReset = useCallback((event: MouseEvent<HTMLAnchorElement>) => {
    event.preventDefault()
    window.history.replaceState(null, '', '/')
    window.location.reload()
  }, [])

  // The Home navigation item returns to the hero without reloading the application.
  const handleHomeScroll = useCallback((event: MouseEvent<HTMLAnchorElement>) => {
    event.preventDefault()
    window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}`)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }, [])

  // Attaches a scroll listener to determine which section is currently in view and updates the navigation state accordingly.
  useEffect(() => {
    const sectionEls = NAV_SECTIONS.filter(s => s.id)
      .map(s => document.getElementById(s.id))
      .filter(Boolean) as HTMLElement[]

    function handleScroll() {
      const scrollPos = window.scrollY + 120
      let current = ''
      for (const el of sectionEls) {
        if (scrollPos >= el.offsetTop) current = el.id
      }
      if (window.scrollY < 100) current = ''
      if (window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - 50) {
        current = sectionEls[sectionEls.length - 1]?.id ?? ''
      }
      setActiveNav(current)
    }

    window.addEventListener('scroll', handleScroll, { passive: true })
    handleScroll()
    return () => window.removeEventListener('scroll', handleScroll)
  }, [])

  /* ── Scroll reveal (IntersectionObserver) ───────────────────── */
  // Initializes an Intersection Observer to trigger CSS animations when elements scroll into the viewport.
  // Disables animations if the user prefers reduced motion.
  const revealRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const container = revealRef.current
    if (!container) return

    if (
      typeof IntersectionObserver === 'undefined' ||
      window.matchMedia('(prefers-reduced-motion: reduce)').matches
    ) {
      container
        .querySelectorAll(`.${styles.frameReveal}`)
        .forEach(element => element.classList.add(styles.isVisible))
      return
    }

    const observer = new IntersectionObserver(
      entries => {
        entries.forEach(entry => {
          if (entry.isIntersecting) {
            entry.target.classList.add(styles.isVisible)
            observer.unobserve(entry.target)
          }
        })
      },
      { threshold: 0.12, rootMargin: '0px 0px -8% 0px' },
    )

    const targets = container.querySelectorAll(`.${styles.frameReveal}`)
    targets.forEach(el => observer.observe(el))

    const mo = new MutationObserver(mutations => {
      mutations.forEach(m => {
        m.addedNodes.forEach(node => {
          if (node instanceof HTMLElement) {
            if (node.classList.contains(styles.frameReveal)) observer.observe(node)
            node.querySelectorAll?.(`.${styles.frameReveal}`).forEach(c => observer.observe(c))
          }
        })
      })
    })
    mo.observe(container, { childList: true, subtree: true })

    return () => {
      observer.disconnect()
      mo.disconnect()
    }
  }, [slotData, pricingData])

  /* ── AI slot helpers ──────────────────────────────────────── */

  // Executes the AI recommendation endpoint with the selected vehicle type and redirects the user to the booking page upon success.
  const redirectWithAiSlot = useCallback(async (vehicleTypeName: string) => {
    const body = new URLSearchParams({ vehicleType: vehicleTypeName })
    const res = await fetch('/api/v1/slots/ai-pick', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
      body,
    })
    const data: AiSlotResponse = await res.json()
    if (!res.ok || !data.success) {
      throw new Error(data.message || 'Unable to find a suitable slot right now.')
    }
    const params = new URLSearchParams({
      ai: '1',
      vehicleType: data.vehicleType,
      vehicleTypeId: String(data.vehicleTypeId),
      slotId: String(data.slotId),
      slotCode: data.slotCode || '',
      areaCode: data.areaCode || '',
      strategy: data.strategy || 'heuristic',
    })
    window.location.href = `/customer/book?${params.toString()}`
  }, [])

  // Validates the vehicle type selection, toggles the loading state, and invokes the redirection helper.
  const handleAiRecommend = useCallback(async () => {
    setAiError('')
    if (!aiVehicleType) {
      setAiError('Please choose a vehicle type first.')
      return
    }
    setAiLoading(true)
    try {
      await redirectWithAiSlot(aiVehicleType)
    } catch (err) {
      setAiError(err instanceof Error ? err.message : 'Unable to recommend slot at the moment.')
    } finally {
      setAiLoading(false)
    }
  }, [aiVehicleType, redirectWithAiSlot])

  // Redirects the user to the booking interface with the selected vehicle type pre-populated.
  const handlePricingSelect = useCallback(async (_vtName: string, vtId: number) => {
    window.location.href = `/customer/book?vehicleTypeId=${vtId}`
  }, [])

  /* ── Animated counters ──────────────────────────────────────── */
  const animatedValues = useAnimatedCounts(slotData)

  /* =================================================================
     RENDER
     ================================================================= */
  return (
    <div ref={revealRef} className="sp-app-background">
      {/* ── NAVBAR ──────────────────────────────────────────────── */}
      <nav className={styles.navbarSm}>
        <Link to="/" className={styles.brand} onClick={handleBrandReset}>
          <div className={styles.brandIcon}>P</div>
          <div>
            <div className={styles.brandName}>SmartParking</div>
            <div className={styles.brandSub}>Convenience Parking</div>
          </div>
        </Link>

        <div className={`${styles.navLinks} d-none d-lg-flex`}>
          {NAV_SECTIONS.map(s => (
            <a
              key={s.id || 'home'}
              href={s.id ? `#${s.id}` : '/'}
              className={activeNav === s.id ? styles.active : ''}
              onClick={s.id ? undefined : handleHomeScroll}
            >
              {s.label}
            </a>
          ))}
        </div>

        <div className={styles.navRight}>
          {isCustomerAuthenticated && customer ? (
            <>
              <Link to="/customer/dashboard" className={`${styles.btnLogin} ${styles.btnSolid}`}>
                <i className="bi bi-speedometer2 me-1" />
                <span className={styles.navActionLabel}>Customer Dashboard</span>
              </Link>
              <div
                className={styles.indicatorContainer}
                ref={avatarMenuRef}
                onMouseEnter={handleAvatarMouseEnter}
                onMouseLeave={handleAvatarMouseLeave}
              >
                <button
                  type="button"
                  className={styles.profileAvatarBtn}
                  aria-label="Account options"
                  onClick={() => setAvatarOpen(prev => !prev)}
                >
                  {customer.name.charAt(0).toUpperCase() || 'C'}
                </button>
                {avatarOpen && (
                  <div className={styles.popover}>
                    <div className={styles.popoverHeader}>
                      <div className={styles.popoverAvatar}>
                        {customer.name.charAt(0).toUpperCase() || 'C'}
                      </div>
                      <div className={styles.popoverMeta}>
                        <strong>{customer.name}</strong>
                        <small>{customer.email || 'Registered Driver'}</small>
                      </div>
                    </div>
                    <div className={styles.popoverMenu}>
                      <Link
                        to="/customer/dashboard?tab=bookings"
                        className={styles.menuItem}
                        onClick={() => setAvatarOpen(false)}
                      >
                        <i className="bi bi-journal-check me-2 text-primary" />
                        My Dashboard
                      </Link>
                      <Link
                        to="/customer/dashboard?tab=settings"
                        className={styles.menuItem}
                        onClick={() => setAvatarOpen(false)}
                      >
                        <i className="bi bi-gear-fill me-2 text-secondary" />
                        Profile Settings
                      </Link>
                      <button
                        type="button"
                        className={styles.menuItemDanger}
                        onClick={() => {
                          setAvatarOpen(false)
                          clearCustomerAuth()
                          window.location.reload()
                        }}
                      >
                        <i className="bi bi-box-arrow-right me-2" />
                        Sign Out
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </>
          ) : isStaffAuthenticated ? (
            <>
              <Link
                to={dashboardPath}
                className={`${styles.btnLogin} ${styles.btnSolid}`}
              >
                <i className="bi bi-shield-lock-fill me-1" />
                <span className={styles.navActionLabel}>Return to Staff Dashboard</span>
              </Link>
              <div
                className={styles.indicatorContainer}
                ref={avatarMenuRef}
                onMouseEnter={handleAvatarMouseEnter}
                onMouseLeave={handleAvatarMouseLeave}
              >
                <button
                  type="button"
                  className={styles.profileAvatarBtn}
                  style={{ background: 'linear-gradient(145deg, #0f172a, #1e293b)', color: '#38bdf8', borderColor: 'rgba(56, 189, 248, 0.4)' }}
                  aria-label="Staff options"
                  onClick={() => setAvatarOpen(prev => !prev)}
                >
                  <i className="bi bi-shield-check" />
                </button>
                {avatarOpen && (
                  <div className={styles.popover}>
                    <div className={styles.popoverHeader}>
                      <div className={styles.popoverAvatar} style={{ background: 'linear-gradient(145deg, #0f172a, #0369a1)' }}>
                        <i className="bi bi-shield-lock-fill" />
                      </div>
                      <div className={styles.popoverMeta}>
                        <strong>Staff Console</strong>
                        <small className="text-uppercase fw-bold" style={{ color: '#0f766e' }}>
                          Role: {staffRole}
                        </small>
                      </div>
                    </div>
                    <div className={styles.popoverMenu}>
                      <Link
                        to={dashboardPath}
                        className={styles.menuItem}
                        onClick={() => setAvatarOpen(false)}
                      >
                        <i className="bi bi-speedometer2 me-2 text-primary" />
                        Staff Dashboard
                      </Link>
                      <button
                        type="button"
                        className={styles.menuItemDanger}
                        onClick={() => {
                          setAvatarOpen(false)
                          clearAuth()
                          window.location.reload()
                        }}
                      >
                        <i className="bi bi-box-arrow-right me-2" />
                        Sign Out
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </>
          ) : (
            <>
              <Link to="/customer/login" className={`${styles.btnLogin} ${styles.btnSolid}`} aria-label="Customer Login">
                <i className="bi bi-person-fill" />
                <span className={styles.navActionLabel}>Customer Login</span>
              </Link>
              <Link to="/login" className={`${styles.btnLogin} ${styles.btnOutline}`} aria-label="Staff Login">
                <i className="bi bi-shield-lock-fill" />
                <span className={styles.navActionLabel}>Staff Login</span>
              </Link>
            </>
          )}
        </div>
      </nav>

      {/* ── HERO ────────────────────────────────────────────────── */}
      <section className={styles.hero}>
        <div className={styles.heroLeft}>
          <div className="container">
            <div className={`${styles.heroTag} ${styles.heroTagAnim}`}>
              <i className="bi bi-shield-check-fill" />
              Smart Parking Technology
            </div>
            <h1 className={styles.heroH1Anim}>
              Smart Parking <span>for Every Driver</span>
            </h1>
            <p className={styles.heroPAnim}>
              Real-time slot tracking, automated billing, and zone management - all in one unified
              platform built for modern parking facilities.
            </p>
            <div className={`${styles.heroCta} ${styles.heroCtaAnim}`}>
              {isStaffAuthenticated ? (
                <>
                  <Link to="/staff/walk-in" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                    <i className="bi bi-car-front-fill" /> Start Walk-In Check-In
                  </Link>
                  <Link to="/admin/bookings" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                    <i className="bi bi-journal-text" /> View Staff Booking Ledger
                  </Link>
                  <Link to={dashboardPath} className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                    <i className="bi bi-grid-3x3-gap-fill" /> Parking Area Slots & Map
                  </Link>
                  <Link to="/admin/customer-feedback" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                    <i className="bi bi-chat-left-text-fill" /> Incident Reports
                  </Link>
                </>
              ) : (
                <>
                  <Link to="/customer/book" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                    <i className="bi bi-calendar-check-fill" /> Book a Slot
                  </Link>
                  <button
                    type="button"
                    className={`${styles.ctaBtn} ${styles.ctaSky}`}
                    onClick={() => setShowAiModal(true)}
                  >
                    <i className="bi bi-stars" /> AI Auto Pick Slot
                  </button>
                  <Link to="/customer/track" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                    <i className="bi bi-eye-fill" /> Track Your Booking
                  </Link>
                  <Link to="/customer/feedback" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                    <i className="bi bi-chat-dots-fill" /> Report an Issue
                  </Link>
                </>
              )}
            </div>
          </div>
        </div>
      </section>

      {/* ── AI SLOT MODAL ───────────────────────────────────────── */}
      {showAiModal && (
        <div
          className="modal fade show d-block"
          tabIndex={-1}
          role="dialog"
          style={{ background: 'rgba(0,0,0,0.5)' }}
          onClick={e => {
            if (e.target === e.currentTarget) setShowAiModal(false)
          }}
          onKeyDown={e => {
            if (e.key === 'Escape') setShowAiModal(false)
          }}
        >
          <div className="modal-dialog modal-dialog-centered">
            <div className={`modal-content ${styles.modalContent}`}>
              <div className="modal-header border-0 pb-0">
                <h5 className="modal-title fw-bold">
                  <i className="bi bi-stars me-2" style={{ color: '#0ea5e9' }} />
                  AI Slot Recommendation
                </h5>
                <button type="button" className="btn-close" onClick={() => setShowAiModal(false)} />
              </div>
              <div className="modal-body pt-3">
                <p className="text-muted" style={{ fontSize: 14 }}>
                  Choose your vehicle type and SmartParking AI will auto-select an optimal available
                  slot for faster parking.
                </p>
                <div className="mb-3">
                  <label
                    htmlFor="aiVehicleType"
                    className="form-label fw-semibold"
                    style={{ fontSize: 13 }}
                  >
                    Vehicle Type
                  </label>
                  <select
                    id="aiVehicleType"
                    className="form-select"
                    value={aiVehicleType}
                    onChange={e => setAiVehicleType(e.target.value)}
                  >
                    <option value="" disabled>
                      Select vehicle type
                    </option>
                    {(vehicleTypes ?? []).map(vt => (
                      <option key={vt.typeId} value={vt.typeName}>{vt.typeName}</option>
                    ))}
                  </select>
                </div>
                {aiError && (
                  <div className="alert alert-danger" style={{ fontSize: 13 }}>
                    {aiError}
                  </div>
                )}
              </div>
              <div className="modal-footer border-0 pt-0">
                <button
                  type="button"
                  className="btn btn-outline-secondary"
                  onClick={() => setShowAiModal(false)}
                >
                  Cancel
                </button>
                <button
                  type="button"
                  className="btn text-white"
                  style={{ background: '#0ea5e9' }}
                  onClick={handleAiRecommend}
                  disabled={aiLoading}
                >
                  {aiLoading ? (
                    <span className="spinner-border spinner-border-sm" role="status" />
                  ) : (
                    <>
                      <i className="bi bi-cpu me-1" /> Recommend Slot
                    </>
                  )}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* ── ABOUT ───────────────────────────────────────────────── */}
      <section className={styles.introSection} id="about">
        <div className="container">
          <div className={`row align-items-center g-5 ${styles.frameReveal}`}>
            <div className="col-lg-7">
              <h2>Welcome to SmartParking</h2>
              <p>
                Welcome to the SmartParking Management Platform - a modern solution built for
                efficient, real-time parking lot control. Our system provides full visibility into
                slot availability, vehicle tracking, and automated payment processing across all
                zones.
              </p>
              <p>
                Whether you're a driver looking for available space or a staff member managing daily
                operations, SmartParking gives you the tools to do it faster and smarter.
              </p>
            </div>
            <div className="col-lg-5 text-center">
              <img
                src="/about-us-parking.png"
                alt="Modern SmartParking facility"
                className="img-fluid rounded-4"
                style={{
                  maxHeight: 300,
                  objectFit: 'cover',
                  filter: 'drop-shadow(0 8px 24px rgba(0,0,0,.15))',
                }}
              />
            </div>
          </div>
        </div>
      </section>

      {/* ── PRICING ──────────────────────────────────────────────── */}
      <section className={styles.pricingSection} id="pricing">
        <div className="container">
          <div className={`${styles.sectionHeading} text-center ${styles.frameReveal}`}>
            <h2>Transparent Pricing Tiers</h2>
            <p className="text-muted mt-2">
              Flexible configurations with first-hour, next-hour, and daily caps per time window.
            </p>
          </div>

          <div className="row g-4 justify-content-center">
            {pricingLoading && (
              <div className="col-12 text-center text-muted py-3">
                <span className="spinner-border spinner-border-sm text-success me-2" />
                Loading pricing...
              </div>
            )}
            {pricingError && (
              <div className="col-12 text-center text-danger py-3">Failed to load pricing.</div>
            )}
            {pricingData?.map((vt) => {
              const featured = vt.typeName === 'Sedan' || vt.typeName === 'Car'
              const label =
                vt.typeName === 'Motorbike'
                  ? 'Two-Wheelers'
                  : vt.typeName === 'Sedan'
                    ? 'Four-Wheeler'
                    : 'Standard'

              // Match backend findApplicableRule logic:
              // Weekday → highest ruleId wins (ORDER BY ruleId DESC, setMaxResults(1))
              // Weekend → the single Weekend rule
              const weekdayRules = vt.rules.filter(r => r.dayType === 'Weekday')
              const weekendRule = vt.rules.find(r => r.dayType === 'Weekend')
              const effectiveWeekday = weekdayRules.length > 0
                ? weekdayRules.reduce((a, b) => a.ruleId > b.ruleId ? a : b)
                : null
              const effectiveRules = [effectiveWeekday, weekendRule].filter(Boolean) as typeof vt.rules

              return (
                <div
                  key={vt.typeId}
                  className={`col-md-4 ${styles.frameReveal}`}
                >
                  <div
                    className={`${styles.pricingCard} ${featured ? styles.pricingCardFeatured : ''}`}
                  >
                    {featured && <span className={styles.popularBadge}>POPULAR</span>}
                    <span
                      className="d-block fw-semibold text-uppercase"
                      style={{
                        fontSize: '0.85rem',
                        color: featured ? 'var(--sp-primary)' : '#64748b',
                      }}
                    >
                      {label}
                    </span>
                    <h4 style={{ margin: '0.5rem 0 1rem', fontWeight: 700 }}>{vt.typeName}</h4>

                    {/* Pricing rules breakdown - only the rules the backend actually uses */}
                    <div className="mb-3" style={{ textAlign: 'left' }}>
                      {effectiveRules.map((rule) => {
                        const isWeekend = rule.dayType === 'Weekend'
                        const timeLabel = isWeekend
                          ? 'All day'
                          : `${rule.startTime} - ${rule.endTime}`
                        const dayLabel = isWeekend ? 'Weekend' : 'Weekday'

                        return (
                          <div
                            key={rule.ruleId}
                            className="mb-3 p-2 rounded"
                            style={{
                              background: '#f8fafc',
                              border: '1px solid #e2e8f0',
                              fontSize: '0.9rem',
                            }}
                          >
                            <div
                              className="fw-semibold mb-1"
                              style={{ color: '#0f172a', fontSize: '0.85rem' }}
                            >
                              {dayLabel}
                              <span style={{ fontWeight: 400, color: '#64748b' }}>
                                {' '}
                                · {timeLabel}
                              </span>
                            </div>
                            <div className="d-flex justify-content-between gap-2">
                              <span style={{ color: '#475569' }}>
                                1<sup>st</sup> hr:{' '}
                                <strong style={{ color: '#0f172a' }}>
                                  {formatPrice(rule.firstHourPrice)}
                                </strong>
                              </span>
                              <span style={{ color: '#475569' }}>
                                Next hr:{' '}
                                <strong style={{ color: '#0f172a' }}>
                                  {formatPrice(rule.nextHourPrice)}
                                </strong>
                              </span>
                            </div>
                            <div className="mt-1">
                              <span style={{ color: '#475569' }}>
                                Daily cap:{' '}
                                <strong style={{ color: '#0f766e' }}>
                                  {formatPrice(rule.maxDailyPrice)} VND
                                </strong>
                              </span>
                            </div>
                          </div>
                        )
                      })}
                    </div>

                    <button
                      type="button"
                      onClick={() => handlePricingSelect(vt.typeName, vt.typeId)}
                      className={`${styles.pricingSelectBtn} ${featured ? styles.pricingSelectBtnFeatured : ''}`}
                    >
                      {`Select ${vt.typeName}`}
                    </button>
                  </div>
                </div>
              )
            })}
            {!pricingLoading && !pricingError && (!pricingData || pricingData.length === 0) && (
              <div className="col-12 text-center text-muted">No pricing available.</div>
            )}
          </div>
        </div>
      </section>

      {/* ── PARKING STATUS ───────────────────────────────────────── */}
      <section className={styles.statsSection} id="parking-status">
        <div className="container">
          <div
            className={`d-flex justify-content-between align-items-end mb-4 flex-wrap gap-3 ${styles.frameReveal}`}
          >
            <div>
              <h2
                className="fw-bold m-0"
                style={{ fontSize: '1.6rem', fontFamily: 'var(--heading)' }}
              >
                System Capacity
              </h2>
            </div>
            <span className={styles.lastUpdated}>
              {slotLoading ? (
                <>
                  <span
                    className="spinner-grow spinner-grow-sm text-success"
                    style={{ width: 8, height: 8 }}
                  />
                  Loading metrics...
                </>
              ) : slotError ? (
                <span className="text-danger">
                  <i className="bi bi-exclamation-triangle-fill me-1" />
                  DB Sync Failed
                </span>
              ) : (
                <>
                  <i className="bi bi-clock-history" style={{ color: '#0f766e' }} />
                  Synced: {lastUpdated ? formatTime(lastUpdated) : '--:--:--'}
                </>
              )}
            </span>
          </div>

          {/* Stat cards */}
          <div className="row g-4 mb-4">
            <div className={`col-md-4 ${styles.frameReveal}`}>
              <div className={`${styles.statCard} ${styles.scGreen}`}>
                <div>
                  <span className="text-secondary fw-semibold small text-uppercase d-block mb-1">
                    Available Spaces
                  </span>
                  <h2 className="display-5 fw-bold text-dark my-1">{animatedValues.available}</h2>
                  <p className="text-success small mb-0">
                    <i className="bi bi-check-circle-fill me-1" />
                    Ready for parking
                  </p>
                </div>
                <div
                  className={styles.statIconBox}
                  style={{ background: '#f0fdf4', color: '#22c55e' }}
                >
                  <i className="bi bi-unlock-fill" />
                </div>
              </div>
            </div>
            <div className={`col-md-4 ${styles.frameReveal}`}>
              <div className={`${styles.statCard} ${styles.scRed}`}>
                <div>
                  <span className="text-secondary fw-semibold small text-uppercase d-block mb-1">
                    Occupied Spaces
                  </span>
                  <h2 className="display-5 fw-bold text-dark my-1">{animatedValues.occupied}</h2>
                  <p className="text-danger small mb-0">
                    <i className="bi bi-cone-striped me-1" />
                    Active vehicles inside
                  </p>
                </div>
                <div
                  className={styles.statIconBox}
                  style={{ background: '#fef2f2', color: '#ef4444' }}
                >
                  <i className="bi bi-car-front-fill" />
                </div>
              </div>
            </div>
            <div className={`col-md-4 ${styles.frameReveal}`}>
              <div className={`${styles.statCard} ${styles.scAmber}`}>
                <div>
                  <span className="text-secondary fw-semibold small text-uppercase d-block mb-1">
                    Reserved Count
                  </span>
                  <h2 className="display-5 fw-bold text-dark my-1">{animatedValues.reserved}</h2>
                  <p className="text-warning small mb-0">
                    <i className="bi bi-clock-history me-1" />
                    Incoming pre-bookings
                  </p>
                </div>
                <div
                  className={styles.statIconBox}
                  style={{ background: '#fffbeb', color: '#f59e0b' }}
                >
                  <i className="bi bi-bookmark-dash-fill" />
                </div>
              </div>
            </div>
          </div>

          {/* Zone breakdown */}
          <div className={`${styles.zonePanel} ${styles.frameReveal}`}>
            <h5
              className="fw-bold mb-4 d-flex align-items-center gap-2"
              style={{ color: '#1e293b' }}
            >
              <i className="bi bi-grid-3x3-gap" style={{ color: 'var(--sp-primary)' }} />
              Regional Zone Breakdown
            </h5>
            <div className={styles.zoneGrid}>
              {slotLoading && (
                <div className={styles.zoneGridMsg}>
                  <span className="spinner-border spinner-border-sm text-success me-2" />
                  Loading zone data...
                </div>
              )}
              {slotError && <div className={styles.zoneGridMsg}>Unable to load zone data.</div>}
              {!slotLoading &&
                !slotError &&
                slotData?.zones?.map(zone => {
                  const pct = zone.total > 0 ? Math.round((zone.occupied / zone.total) * 100) : 0
                  const full = pct >= 90
                  const busy = pct >= 60 && pct < 90
                  return (
                    <div key={zone.name} className={styles.frameReveal}>
                      <ZoneCard
                        name={zone.name}
                        occupied={zone.occupied}
                        total={zone.total}
                        pct={pct}
                        full={full}
                        busy={busy}
                      />
                    </div>
                  )
                })}
              {!slotLoading &&
                !slotError &&
                (!slotData?.zones || slotData.zones.length === 0) && (
                  <div className={styles.zoneGridMsg}>No zone data found.</div>
                )}
            </div>
          </div>
        </div>
      </section>

      {/* ── FEATURES / SOLUTIONS ─────────────────────────────────── */}
      <section className={styles.solutionsSection} id="features">
        <div className="container">
          <div className={styles.frameReveal}>
            <h2
              className="fw-bold mb-2"
              style={{ fontSize: '1.9rem', letterSpacing: '-.01em', fontFamily: 'var(--heading)' }}
            >
              What We Offer
            </h2>
            <p className="text-muted mb-5" style={{ maxWidth: 520, fontSize: 14 }}>
              A complete suite of parking management tools for facilities of any size.
            </p>
          </div>

          <div className="row g-4 justify-content-center">
            {FEATURES.map(f => (
              <div key={f.title} className={`col-md-4 ${styles.frameReveal}`}>
                <div className={styles.solutionCard}>
                  <div className={styles.solutionIcon} style={{ background: f.bg, color: f.color }}>
                    <i className={`bi ${f.icon}`} />
                  </div>
                  <h5>{f.title}</h5>
                  <p>{f.desc}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* ── CONTACT ──────────────────────────────────────────────── */}
      <section className={`${styles.contactSection} ${styles.frameReveal}`} id="contact">
        <div className="container">
          <div className="row align-items-center g-4">
            <div className="col-md-6">
              <h2
                className="fw-bold mb-3"
                style={{ fontSize: '1.6rem', fontFamily: 'var(--heading)' }}
              >
                Get in Touch
              </h2>
              <div className="d-flex flex-column gap-3">
                <div className="d-flex align-items-center gap-3">
                  <div
                    className={styles.contactIconBox}
                    style={{ background: '#f0fdf4', color: 'var(--sp-primary)' }}
                  >
                    <i className="bi bi-geo-alt-fill" />
                  </div>
                  <div>
                    <div className="fw-semibold" style={{ fontSize: 13 }}>
                      Address
                    </div>
                    <div className="text-muted" style={{ fontSize: 13 }}>
                      E2a-7 D1 Street, High-Tech Park, Thu Duc, Ho Chi Minh City
                    </div>
                  </div>
                </div>
                <div className="d-flex align-items-center gap-3">
                  <div
                    className={styles.contactIconBox}
                    style={{ background: '#eff6ff', color: '#3b82f6' }}
                  >
                    <i className="bi bi-telephone-fill" />
                  </div>
                  <div>
                    <div className="fw-semibold" style={{ fontSize: 13 }}>
                      Hotline
                    </div>
                    <div className="text-muted" style={{ fontSize: 13 }}>
                      <a href={`tel:${SUPPORT_PHONE}`} className="text-muted text-decoration-none">
                        {SUPPORT_PHONE}
                      </a>
                    </div>
                  </div>
                </div>
                <div className="d-flex align-items-center gap-3">
                  <div
                    className={styles.contactIconBox}
                    style={{ background: '#fff7ed', color: '#ea580c' }}
                  >
                    <i className="bi bi-clock-fill" />
                  </div>
                  <div>
                    <div className="fw-semibold" style={{ fontSize: 13 }}>
                      Operating Hours
                    </div>
                    <div className="text-muted" style={{ fontSize: 13 }}>
                      Mon - Fri: 06:00 - 22:00 &nbsp;|&nbsp; Sat - Sun: 07:00 - 21:00
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* ── FOOTER ───────────────────────────────────────────────── */}
      <footer className={`${styles.footer} ${styles.frameReveal}`}>
        <div className={`container ${styles.footerContent}`}>
          <p className="m-0">
            &copy; SmartParking - Built for people's convenience, time, and space.
          </p>
          <nav className={styles.footerLegal} aria-label="Legal information">
            <Link to="/privacy-policy">Privacy Policy</Link>
            <span className={styles.footerLegalSep} aria-hidden="true">
              &bull;
            </span>
            <Link to="/terms-of-service">Terms of Service</Link>
          </nav>
        </div>
      </footer>

      {/* Parking Assistant Chat */}
      <ParkingAssistantChat />
    </div>
  )
}

/* ===================================================================
   SUB-COMPONENT: ZoneCard
   =================================================================== */

function ZoneCard({
  name,
  occupied,
  total,
  pct,
  full,
  busy,
}: {
  name: string
  occupied: number
  total: number
  pct: number
  full: boolean
  busy: boolean
}) {
  const status = full ? 'Full' : busy ? 'Busy' : 'Open'
  const badgeCls = full
    ? 'bg-danger bg-opacity-10 text-danger'
    : busy
      ? 'bg-warning bg-opacity-10 text-warning'
      : 'bg-success bg-opacity-10 text-success'
  const barCls = full ? 'bg-danger' : busy ? 'bg-warning' : 'bg-success'

  return (
    <div className={styles.zoneCard}>
      <div className="d-flex justify-content-between align-items-start mb-2">
        <div>
          <h6 className="fw-bold text-dark m-0">Zone {name}</h6>
          <span className="text-muted" style={{ fontSize: 11 }}>
            Lot Operations
          </span>
        </div>
        <span
          className={`badge ${badgeCls} rounded-pill px-3 py-1 fw-semibold`}
          style={{ fontSize: 11 }}
        >
          {status}
        </span>
      </div>
      <div className="my-3">
        <div className="d-flex justify-content-between mb-1" style={{ fontSize: 12 }}>
          <span className="text-muted">Occupancy Rate</span>
          <span className="fw-semibold text-dark">{pct}%</span>
        </div>
        <div className="progress" style={{ height: 6, borderRadius: 10, background: '#f1f5f9' }}>
          <div className={`progress-bar ${barCls}`} style={{ width: `${pct}%` }} />
        </div>
      </div>
      <div
        className="d-flex justify-content-between align-items-center pt-2 border-top"
        style={{ fontSize: 12 }}
      >
        <span className="text-muted">Capacity</span>
        <span className="fw-semibold text-dark">
          {occupied} / {total} slots
        </span>
      </div>
    </div>
  )
}

/* ===================================================================
   CUSTOM HOOK: Animated counters
   =================================================================== */

function useAnimatedCounts(data: SlotSummary | null) {
  const [displayed, setDisplayed] = useState({ available: 0, occupied: 0, reserved: 0 })
  const target = useRef({ available: 0, occupied: 0, reserved: 0 })

  useEffect(() => {
    if (data) {
      target.current = { available: data.available, occupied: data.occupied, reserved: data.reserved }
    }
  }, [data])

  useEffect(() => {
    const id = setInterval(() => {
      setDisplayed(prev => {
        const tgt = target.current
        const step = (field: number, targetVal: number) => {
          const delta = targetVal - field
          if (delta === 0) return field
          const inc = Math.max(1, Math.ceil(Math.abs(delta) / 15))
          return delta > 0 ? Math.min(field + inc, targetVal) : Math.max(field - inc, targetVal)
        }
        return {
          available: step(prev.available, tgt.available),
          occupied: step(prev.occupied, tgt.occupied),
          reserved: step(prev.reserved, tgt.reserved),
        }
      })
    }, 30)
    return () => clearInterval(id)
  }, [])

  return displayed
}
