import { useState, useEffect, useLayoutEffect, useRef, useCallback, type MouseEvent } from 'react'
import { Link } from 'react-router-dom'
import { LayoutGroup, motion, useReducedMotion } from 'framer-motion'
import { useSlotSummary } from '../../hooks/useSlotSummary'
import { usePricingRules } from '../../hooks/usePricingRules'
import { useCustomerAuth, clearCustomerAuth } from '../../hooks/useCustomerAuth'
import { useAuth, clearAuth } from '../../hooks/useAuth'
import type { SlotSummary } from '../../types/slot'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import { SUPPORT_PHONE } from '../../utils/contactInfo'
import { pageEase } from '../../motion/presets'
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
    bg: 'var(--sp-primary-soft)',
    color: 'var(--sp-link)',
    title: 'Hassle-Free Check-In',
    desc: 'Drive in and get your QR out to check in.',
  },
  {
    icon: 'bi-broadcast-pin',
    bg: 'var(--sp-primary-soft)',
    color: 'var(--sp-link)',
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
    bg: 'var(--sp-primary-soft)',
    color: 'var(--sp-ink)',
    title: 'Automated Billing',
    desc: 'Multi-tier pricing rules per vehicle type. Payments processed via Cash, Momo, or Card - receipts generated instantly on checkout.',
  },
  {
    icon: 'bi-qr-code-scan',
    bg: 'var(--sp-primary-soft)',
    color: 'var(--sp-link)',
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
  const dashboardPath = staffRole === 'admin'
    ? '/admin/facility'
    : staffRole === 'staff' || staffRole === 'attendant'
      ? '/staff/dashboard'
      : '/admin/dashboard'
  const { data: slotData, error: slotError, loading: slotLoading, lastUpdated } = useSlotSummary()
  const { data: pricingData, error: pricingError, loading: pricingLoading } = usePricingRules()
  const reduceMotion = useReducedMotion() === true

  /* ── Scroll spy ─────────────────────────────────────────────── */
  // Tracks the current scroll position to highlight the active navigation section.
  const [activeNav, setActiveNav] = useState('')
  const [servicesOpen, setServicesOpen] = useState(false)
  const [avatarOpen, setAvatarOpen] = useState(false)
  const servicesMenuRef = useRef<HTMLDivElement>(null)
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

  useEffect(() => {
    if (!servicesOpen) return
    const closeOnOutside = (event: PointerEvent) => {
      if (!servicesMenuRef.current?.contains(event.target as Node)) {
        setServicesOpen(false)
      }
    }
    const closeOnEsc = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setServicesOpen(false)
    }
    document.addEventListener('pointerdown', closeOnOutside)
    document.addEventListener('keydown', closeOnEsc)
    return () => {
      document.removeEventListener('pointerdown', closeOnOutside)
      document.removeEventListener('keydown', closeOnEsc)
    }
  }, [servicesOpen])

  // The brand link performs a full reset, including local component state and scroll position.
  const handleBrandReset = useCallback((event: MouseEvent<HTMLAnchorElement>) => {
    event.preventDefault()
    window.history.replaceState(null, '', '/')
    window.location.reload()
  }, [])

  // The Home navigation item returns to the hero without reloading the application.
  const handleHomeScroll = useCallback((event: MouseEvent<HTMLAnchorElement>) => {
    event.preventDefault()
    setServicesOpen(false)
    window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}`)
    window.scrollTo({ top: 0, behavior: reduceMotion ? 'instant' : 'smooth' })
  }, [reduceMotion])

  const handleSectionScroll = useCallback((event: MouseEvent<HTMLAnchorElement>, sectionId: string) => {
    event.preventDefault()
    setServicesOpen(false)
    const target = document.getElementById(sectionId)
    if (!target) return
    target.scrollIntoView({ behavior: reduceMotion ? 'auto' : 'smooth', block: 'start' })
    window.history.replaceState(null, '', `#${sectionId}`)
    setActiveNav(sectionId)
  }, [reduceMotion])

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

  // Redirects the user to the booking interface with the selected vehicle type pre-populated.
  const handlePricingSelect = useCallback(async (_vtName: string, vtId: number) => {
    if (isStaffAuthenticated) {
      if (staffRole === 'admin') {
        window.location.href = '/admin/facility'
        return
      }
      window.location.href = `/staff/walk-in?vehicleTypeId=${vtId}`
      return
    }
    window.location.href = isCustomerAuthenticated
      ? `/customer/member-book?vehicleTypeId=${vtId}`
      : `/customer/book?vehicleTypeId=${vtId}`
  }, [isStaffAuthenticated, staffRole, isCustomerAuthenticated])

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

        <LayoutGroup id="home-nav">
        <div className={`${styles.navLinks} d-none d-lg-flex`}>
          {NAV_SECTIONS.map(s => {
            const isActive = activeNav === s.id
            return (
              <a
                key={s.id || 'home'}
                href={s.id ? `#${s.id}` : '/'}
                className={`${styles.navLink} ${isActive ? styles.active : ''}`}
                onClick={s.id ? (event) => handleSectionScroll(event, s.id) : handleHomeScroll}
              >
                {isActive ? (
                  <motion.span
                    layoutId={reduceMotion ? undefined : 'home-nav-pill'}
                    className={styles.navPill}
                    transition={reduceMotion ? { duration: 0 } : { duration: 0.38, ease: pageEase }}
                  />
                ) : null}
                <span className={styles.navLinkLabel}>{s.label}</span>
              </a>
            )
          })}
          <div className={styles.servicesNav} ref={servicesMenuRef}>
            <button
              type="button"
              className={`${styles.navLink} ${styles.servicesButton} ${servicesOpen ? styles.servicesOpen : ''}`}
              aria-expanded={servicesOpen}
              aria-haspopup="menu"
              aria-controls="home-services-menu"
              onClick={() => setServicesOpen((open) => !open)}
            >
              <span className={styles.navLinkLabel}>Services</span>
              <i className={`bi bi-chevron-down ${styles.servicesChevron}`} aria-hidden="true" />
            </button>
            {servicesOpen && (
              <div id="home-services-menu" className={styles.servicesMenu} role="menu">
                {isStaffAuthenticated ? (
                  <>
                    <Link to={dashboardPath} className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      <i className="bi bi-speedometer2 me-2 text-primary" />
                      {staffRole === 'admin' ? 'Facility Console' : 'Staff Dashboard'}
                    </Link>
                    <Link to="/admin/profile" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      <i className="bi bi-person-circle me-2 text-secondary" />
                      My Profile
                    </Link>
                    {staffRole !== 'admin' && (
                      <Link to="/staff/walk-in" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                        <i className="bi bi-car-front-fill me-2 text-success" />
                        Walk-In Gate
                      </Link>
                    )}
                    {staffRole === 'admin' && (
                      <Link to="/admin/staff-management" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                        <i className="bi bi-people-fill me-2 text-info" />
                        Staff Accounts
                      </Link>
                    )}
                    <Link to="/privacy-policy" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      <i className="bi bi-shield-check me-2" />
                      Privacy Policy
                    </Link>
                    <Link to="/terms-of-service" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      <i className="bi bi-file-earmark-text me-2" />
                      Terms of Service
                    </Link>
                  </>
                ) : (
                  <>
                    <Link
                      to={isCustomerAuthenticated ? '/customer/member-book' : '/customer/book'}
                      className={styles.serviceItem}
                      role="menuitem"
                      onClick={() => setServicesOpen(false)}
                    >
                      Book a Slot
                    </Link>
                    <Link to="/customer/track" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      Track Your Booking
                    </Link>
                    <Link to="/customer/feedback" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      Submit Feedback
                    </Link>
                    <Link to="/privacy-policy" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      Privacy Policy
                    </Link>
                    <Link to="/terms-of-service" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      Terms of Service
                    </Link>
                  </>
                )}
              </div>
            )}
          </div>
        </div>
        </LayoutGroup>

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
                <span className={styles.navActionLabel}>
                  {staffRole === 'admin'
                    ? 'Return to Admin Console'
                    : staffRole === 'manager'
                      ? 'Return to Manager Dashboard'
                      : 'Return to Staff Dashboard'}
                </span>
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
                  aria-label="Staff options"
                  onClick={() => setAvatarOpen(prev => !prev)}
                >
                  <i className="bi bi-shield-check" />
                </button>
                {avatarOpen && (
                  <div className={styles.popover}>
                    <div className={styles.popoverHeader}>
                      <div className={styles.popoverAvatar}>
                        <i className="bi bi-shield-lock-fill" />
                      </div>
                      <div className={styles.popoverMeta}>
                        <strong>Staff Console</strong>
                        <small className="text-uppercase fw-bold" style={{ color: 'var(--sp-link)' }}>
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
                        {staffRole === 'admin' ? 'Facility Console' : 'Staff Dashboard'}
                      </Link>
                      <Link
                        to="/admin/profile"
                        className={styles.menuItem}
                        onClick={() => setAvatarOpen(false)}
                      >
                        <i className="bi bi-person-circle me-2 text-secondary" />
                        My Profile
                      </Link>
                      {staffRole === 'admin' && (
                        <Link
                          to="/admin/staff-management"
                          className={styles.menuItem}
                          onClick={() => setAvatarOpen(false)}
                        >
                          <i className="bi bi-people-fill me-2 text-info" />
                          Staff Accounts
                        </Link>
                      )}
                      {staffRole === 'manager' && (
                        <Link
                          to="/admin/bookings"
                          className={styles.menuItem}
                          onClick={() => setAvatarOpen(false)}
                        >
                          <i className="bi bi-journal-text me-2 text-info" />
                          Booking Ledger
                        </Link>
                      )}
                      {staffRole !== 'admin' && (
                        <Link
                          to="/staff/walk-in"
                          className={styles.menuItem}
                          onClick={() => setAvatarOpen(false)}
                        >
                          <i className="bi bi-car-front-fill me-2 text-success" />
                          Walk-In Gate
                        </Link>
                      )}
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
                staffRole === 'admin' ? (
                  <>
                    <Link to="/admin/facility" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                      <i className="bi bi-grid-3x3-gap-fill" /> Facility & Slots
                    </Link>
                    <Link to="/admin/staff-management" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                      <i className="bi bi-people-fill" /> Staff Management
                    </Link>
                    <Link to="/admin/audit-logs" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-journal-text" /> System Audit Logs
                    </Link>
                    <Link to="/admin/system-config" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-gear-fill" /> System Config
                    </Link>
                  </>
                ) : staffRole === 'manager' ? (
                  <>
                    <Link to="/admin/dashboard" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                      <i className="bi bi-speedometer2" /> Management Dashboard
                    </Link>
                    <Link to="/admin/bookings" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                      <i className="bi bi-journal-text" /> Booking Ledger
                    </Link>
                    <Link to="/staff/walk-in" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-car-front-fill" /> Walk-In Check-In
                    </Link>
                    <Link to="/staff/issues" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-chat-left-text-fill" /> Customer Issues
                    </Link>
                  </>
                ) : (
                  <>
                    <Link to="/staff/dashboard" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                      <i className="bi bi-speedometer2" /> Staff Dashboard
                    </Link>
                    <Link to="/staff/walk-in" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                      <i className="bi bi-car-front-fill" /> Start Walk-In Check-In
                    </Link>
                    <Link to="/staff/qr-scanner" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-qr-code-scan" /> QR Gate Scanner
                    </Link>
                    <Link to="/staff/issues" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-chat-left-text-fill" /> Customer Issues
                    </Link>
                  </>
                )
              ) : isCustomerAuthenticated ? (
                <>
                  <Link to="/customer/member-book" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                    <i className="bi bi-calendar2-check-fill" /> Book a Parking Slot
                  </Link>
                  <Link to="/customer/dashboard" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                    <i className="bi bi-speedometer2" /> My Dashboard
                  </Link>
                  <Link to="/customer/track" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                    <i className="bi bi-search" /> Track Booking
                  </Link>
                  <Link to="/customer/my-passes" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                    <i className="bi bi-card-checklist" /> My Monthly Passes
                  </Link>
                </>
              ) : (
                <>
                  <Link to="/customer/book" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                    <i className="bi bi-calendar2-check-fill" /> Book a Slot Now
                  </Link>
                  <Link to="/customer/track" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                    <i className="bi bi-search" /> Track Your Booking
                  </Link>
                  <a
                    href="#parking-status"
                    className={`${styles.ctaBtn} ${styles.ctaGhost}`}
                    onClick={(e) => handleSectionScroll(e, 'parking-status')}
                  >
                    <i className="bi bi-broadcast-pin" /> View Live Availability
                  </a>
                  <a
                    href="#pricing"
                    className={`${styles.ctaBtn} ${styles.ctaGhost}`}
                    onClick={(e) => handleSectionScroll(e, 'pricing')}
                  >
                    <i className="bi bi-tags-fill" /> Transparent Rates
                  </a>
                </>
              )}
            </div>
          </div>
        </div>
      </section>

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
              First-hour, next-hour, and daily caps — one rate per vehicle type, all day, every day.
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
              const nameLower = vt.typeName.toLowerCase()
              const label =
                nameLower.includes('motor') || nameLower.includes('bike') || nameLower.includes('two')
                  ? 'Two-Wheelers'
                  : nameLower.includes('suv') || nameLower.includes('truck') || nameLower.includes('van')
                    ? 'Large Vehicles'
                    : vt.typeName === 'Sedan' || vt.typeName === 'Car'
                      ? 'Four-Wheeler'
                      : vt.typeName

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
                        color: featured ? 'var(--sp-link)' : 'var(--sp-muted)',
                      }}
                    >
                      {label}
                    </span>
                    <h4 style={{ margin: '0.5rem 0 1rem', fontWeight: 700 }}>{vt.typeName}</h4>

                    {/* Pricing rule breakdown — the single active rule per vehicle type */}
                    <div className="mb-3" style={{ textAlign: 'left' }}>
                      {vt.rules.map((rule) => (
                        <div
                          key={rule.ruleId}
                          className="p-3 rounded"
                          style={{
                            background: 'var(--sp-canvas)',
                            border: '1px solid var(--sp-line)',
                            fontSize: '0.9rem',
                          }}
                        >
                          <div
                            className="d-flex justify-content-between align-items-center py-1"
                            style={{ borderBottom: '1px solid var(--sp-line)' }}
                          >
                            <span style={{ color: 'var(--sp-muted)', fontWeight: 600 }}>1st Hour</span>
                            <strong style={{ color: 'var(--sp-ink)' }}>
                              {formatPrice(rule.firstHourPrice)}
                            </strong>
                          </div>
                          <div
                            className="d-flex justify-content-between align-items-center py-1"
                            style={{ borderBottom: '1px solid var(--sp-line)' }}
                          >
                            <span style={{ color: 'var(--sp-muted)', fontWeight: 600 }}>Next Hour</span>
                            <strong style={{ color: 'var(--sp-ink)' }}>
                              {formatPrice(rule.nextHourPrice)}
                            </strong>
                          </div>
                          <div
                            className="d-flex justify-content-between align-items-center py-1"
                            style={{ borderBottom: '1px solid var(--sp-line)' }}
                          >
                            <span style={{ color: 'var(--sp-muted)', fontWeight: 600 }}>All day</span>
                            <strong style={{ color: 'var(--sp-link)' }}>
                              {formatPrice(rule.maxDailyPrice)} VND
                            </strong>
                          </div>
                          <div className="d-flex justify-content-between align-items-center py-1 pt-2 mt-1">
                            <span style={{ color: 'var(--sp-link)', fontWeight: 600 }}>Min Parking Fee</span>
                            <strong style={{ color: 'var(--sp-link)' }}>
                              10,000 VND
                            </strong>
                          </div>
                        </div>
                      ))}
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
                  <i className="bi bi-clock-history" style={{ color: 'var(--sp-primary)' }} />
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
              style={{ color: 'var(--sp-ink)' }}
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
                    style={{ background: 'var(--sp-primary-soft)', color: 'var(--sp-link)' }}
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
                    style={{ background: 'var(--sp-primary-soft)', color: 'var(--sp-link)' }}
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
            <span className={styles.footerLegalSep} aria-hidden="true">
              &bull;
            </span>
            <Link to="/customer/feedback">Feedback</Link>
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
        <div className="progress" style={{ height: 6, borderRadius: 10, background: 'var(--sp-line)' }}>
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
