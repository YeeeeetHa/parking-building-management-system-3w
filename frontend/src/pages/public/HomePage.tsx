import { useState, useEffect, useLayoutEffect, useRef, useCallback, type MouseEvent } from 'react'
import { Link } from 'react-router-dom'
import { LayoutGroup, motion, useReducedMotion } from 'framer-motion'
import { useAuth, clearAuth } from '../../hooks/useAuth'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { SUPPORT_PHONE } from '../../utils/contactInfo'
import { pageEase } from '../../motion/presets'
import { ThemeSwitcher } from '../../components/reusable'
import styles from './HomePage.module.css'

/* ── Constants ──────────────────────────────────────────────────── */
const NAV_SECTIONS = [
  { id: '', label: 'Home' },
  { id: 'about', label: 'About' },
  { id: 'features', label: 'Features' },
  { id: 'contact', label: 'Contact' },
] as const

const FEATURES = [
  {
    icon: 'bi-person-badge-fill',
    bg: 'var(--sp-primary-soft)',
    color: 'var(--sp-link)',
    title: 'Customer Portal',
    desc: 'Manage your customer profile, account security settings, and notifications in one place.',
  },
  {
    icon: 'bi-chat-dots-fill',
    bg: '#fff7ed',
    color: '#ea580c',
    title: 'Customer Support',
    desc: 'Submit structured feedback directly to our operations team with image and document attachments.',
  },
  {
    icon: 'bi-shield-check',
    bg: 'var(--sp-primary-soft)',
    color: 'var(--sp-link)',
    title: 'Access & Security',
    desc: 'Account controls, restriction monitoring, and audit logging keep facility access safe and accurate.',
  },
] as const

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
  const { accountType, account, isAuthenticated, refreshAuth } = useAuth()
  const dashboardPath = accountType === 'admin'
    ? '/admin/dashboard'
    : accountType === 'parking_owner'
      ? '/owner/dashboard'
      : '/customer/dashboard'

  const handleSignOut = async () => {
    setAvatarOpen(false)
    try {
      await fetch(apiUrl(ENDPOINTS.auth.logout), { method: 'POST', credentials: 'include' })
    } catch {
      // local session clears even if backend token already expired
    }
    clearAuth()
    refreshAuth()
  }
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
  }, [])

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
                <Link to="/map" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                  <i className="bi bi-map me-2 text-success" />
                  Parking Map
                </Link>
                {isAuthenticated ? (
                  <>
                    <Link to={dashboardPath} className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      <i className="bi bi-speedometer2 me-2 text-primary" />
                      {accountType === 'admin' ? 'Admin Console' : accountType === 'parking_owner' ? 'Owner Portal' : 'Customer Portal'}
                    </Link>
                    {accountType === 'customer' && (
                      <Link to="/customer/feedback" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                        <i className="bi bi-chat-dots me-2 text-secondary" />
                        Submit Feedback
                      </Link>
                    )}
                    {accountType === 'parking_owner' && (
                      <Link to="/owner/parking-plots/new" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                        <i className="bi bi-plus-circle me-2 text-success" />
                        Add Parking Plot
                      </Link>
                    )}
                    {accountType === 'admin' && (
                      <>
                        <Link to="/admin/accounts" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                          <i className="bi bi-people-fill me-2 text-info" />
                          Account Directory
                        </Link>
                        <Link to="/admin/parking-plots" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                          <i className="bi bi-geo-alt-fill me-2 text-warning" />
                          Moderate Plots
                        </Link>
                      </>
                    )}
                  </>
                ) : (
                  <>
                    <Link to="/login" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      Sign In
                    </Link>
                    <Link to="/register?type=customer" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      Register as Driver
                    </Link>
                    <Link to="/register?type=parking_owner" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                      Become a Parking Owner
                    </Link>
                  </>
                )}
                <Link to="/privacy-policy" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                  Privacy Policy
                </Link>
                <Link to="/terms-of-service" className={styles.serviceItem} role="menuitem" onClick={() => setServicesOpen(false)}>
                  Terms of Service
                </Link>
              </div>
            )}
          </div>
        </div>
        </LayoutGroup>

        <div className={styles.navRight}>
          <ThemeSwitcher tone="dark-bar" compact />
          <Link to="/map" className={`${styles.btnLogin} ${styles.btnOutline}`} aria-label="Parking Map">
            <i className="bi bi-map-fill" />
            <span className={styles.navActionLabel}>Parking Map</span>
          </Link>
          {isAuthenticated && account ? (
            <>
              <Link to={dashboardPath} className={`${styles.btnLogin} ${styles.btnSolid}`}>
                <i className="bi bi-speedometer2 me-1" />
                <span className={styles.navActionLabel}>
                  {accountType === 'admin'
                    ? 'Admin Console'
                    : accountType === 'parking_owner'
                      ? 'Owner Portal'
                      : 'My Dashboard'}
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
                  aria-label="Account options"
                  onClick={() => setAvatarOpen(prev => !prev)}
                >
                  {(account.name || 'U').charAt(0).toUpperCase()}
                </button>
                {avatarOpen && (
                  <div className={styles.popover}>
                    <div className={styles.popoverHeader}>
                      <div className={styles.popoverAvatar}>
                        {(account.name || 'U').charAt(0).toUpperCase()}
                      </div>
                      <div className={styles.popoverMeta}>
                        <strong>{account.name}</strong>
                        <small>{account.email}</small>
                      </div>
                    </div>
                    <div className={styles.popoverMenu}>
                      <Link
                        to={dashboardPath}
                        className={styles.menuItem}
                        onClick={() => setAvatarOpen(false)}
                      >
                        <i className="bi bi-speedometer2 me-2 text-primary" />
                        {accountType === 'admin' ? 'Admin Console' : accountType === 'parking_owner' ? 'Owner Portal' : 'My Dashboard'}
                      </Link>
                      {accountType === 'customer' && (
                        <Link
                          to="/customer/dashboard?tab=settings"
                          className={styles.menuItem}
                          onClick={() => setAvatarOpen(false)}
                        >
                          <i className="bi bi-gear-fill me-2 text-secondary" />
                          Profile Settings
                        </Link>
                      )}
                      {accountType === 'parking_owner' && (
                        <Link
                          to="/owner/setup-account"
                          className={styles.menuItem}
                          onClick={() => setAvatarOpen(false)}
                        >
                          <i className="bi bi-building-gear me-2 text-secondary" />
                          Business Setup
                        </Link>
                      )}
                      {accountType === 'admin' && (
                        <Link
                          to="/admin/profile"
                          className={styles.menuItem}
                          onClick={() => setAvatarOpen(false)}
                        >
                          <i className="bi bi-person-circle me-2 text-secondary" />
                          My Profile
                        </Link>
                      )}
                      <button
                        type="button"
                        className={styles.menuItemDanger}
                        onClick={() => void handleSignOut()}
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
              <Link to="/login" className={`${styles.btnLogin} ${styles.btnSolid}`} aria-label="Sign In">
                <i className="bi bi-person-fill" />
                <span className={styles.navActionLabel}>Sign In</span>
              </Link>
              <Link to="/register" className={`${styles.btnLogin} ${styles.btnOutline}`} aria-label="Register">
                <i className="bi bi-person-plus-fill" />
                <span className={styles.navActionLabel}>Register</span>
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
              Customer accounts, feedback support, and facility administration — all in one unified
              platform built for modern parking operations.
            </p>
            <div className={`${styles.heroCta} ${styles.heroCtaAnim}`}>
              <Link to="/map" className={`${styles.ctaBtn} ${styles.ctaPrimary}`}>
                <i className="bi bi-map-fill" /> Explore Parking Map
              </Link>
              {isAuthenticated ? (
                accountType === 'admin' ? (
                  <>
                    <Link to="/admin/accounts" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                      <i className="bi bi-people-fill" /> Account Directory
                    </Link>
                    <Link to="/admin/parking-plots" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-geo-alt-fill" /> Moderate Plots
                    </Link>
                  </>
                ) : accountType === 'parking_owner' ? (
                  <>
                    <Link to="/owner/dashboard" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                      <i className="bi bi-building" /> My Parking Plots
                    </Link>
                    <Link to="/owner/parking-plots/new" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-plus-circle" /> Add Parking Plot
                    </Link>
                  </>
                ) : (
                  <>
                    <Link to="/customer/dashboard" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                      <i className="bi bi-speedometer2" /> My Dashboard
                    </Link>
                    <Link to="/customer/feedback" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                      <i className="bi bi-chat-dots-fill" /> Submit Feedback
                    </Link>
                  </>
                )
              ) : (
                <>
                  <Link to="/register?type=customer" className={`${styles.ctaBtn} ${styles.ctaSky}`}>
                    <i className="bi bi-person-plus" /> Driver Sign Up
                  </Link>
                  <Link to="/register?type=parking_owner" className={`${styles.ctaBtn} ${styles.ctaGhost}`}>
                    <i className="bi bi-building-add" /> List Your Parking Plot
                  </Link>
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
                efficient, real-time parking operations. Our system streamlines customer account
                management, feedback handling, and operational oversight.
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

      {/* ── PARKING STATUS ───────────────────────────────────────── */}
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

    </div>
  )
}
