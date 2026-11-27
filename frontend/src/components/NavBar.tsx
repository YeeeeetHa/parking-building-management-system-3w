import { useState, useEffect, useRef, type ReactNode } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import BrandLogo from './BrandLogo'
import { ThemeSwitcher } from './reusable'
import BlacklistDetailsModal, { type BlacklistDetails } from './BlacklistDetailsModal'
import { useAuth, clearAuth } from '../hooks/useAuth'
import { apiUrl } from '../pages/admin/adminApi'
import { ENDPOINTS } from '../api/endpoints'
import styles from './NavBar.module.css'

interface NavBarProps {
  rightContent?: ReactNode
  layout?: 'standard' | 'wide' | 'compact'
  notifications?: CustomerNotification[]
}

export interface CustomerNotification {
  id: string
  type: 'danger' | 'warning' | 'success' | 'info'
  title: string
  message: string
  link?: string
  blacklistDetails?: BlacklistDetails
}

/**
 * Top navigation bar for SmartParking (No Guest Mode; public /map discovery + unified account actions).
 */
export default function NavBar({ rightContent, layout = 'standard', notifications = [] }: NavBarProps) {
  const { isAuthenticated, accountType, profileCompleted, account, token } = useAuth()
  const [open, setOpen] = useState(false)
  const [notificationsOpen, setNotificationsOpen] = useState(false)
  const [selectedNotification, setSelectedNotification] = useState<CustomerNotification | null>(null)
  const [readNotificationIds, setReadNotificationIds] = useState<string[]>([])
  const menuRef = useRef<HTMLDivElement>(null)
  const notificationsRef = useRef<HTMLDivElement>(null)
  const closeTimerRef = useRef<number | null>(null)
  const location = useLocation()
  const navigate = useNavigate()

  const handleMouseEnter = () => {
    if (closeTimerRef.current) {
      window.clearTimeout(closeTimerRef.current)
      closeTimerRef.current = null
    }
    setNotificationsOpen(false)
    setOpen(true)
  }

  const handleMouseLeave = () => {
    closeTimerRef.current = window.setTimeout(() => {
      setOpen(false)
    }, 180)
  }

  useEffect(() => {
    if (!open && !notificationsOpen && !selectedNotification) return
    const closeOnOutside = (e: PointerEvent) => {
      if (!menuRef.current?.contains(e.target as Node)
          && !notificationsRef.current?.contains(e.target as Node)) {
        setOpen(false)
        setNotificationsOpen(false)
      }
    }
    const closeOnEsc = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false)
        setNotificationsOpen(false)
        setSelectedNotification(null)
      }
    }
    document.addEventListener('pointerdown', closeOnOutside)
    document.addEventListener('keydown', closeOnEsc)
    return () => {
      document.removeEventListener('pointerdown', closeOnOutside)
      document.removeEventListener('keydown', closeOnEsc)
    }
  }, [open, notificationsOpen, selectedNotification])

  const notificationStorageKey = account?.accountId
    ? `smartparking:read-notifications:${account.accountId}`
    : ''

  useEffect(() => {
    if (!notificationStorageKey) {
      setReadNotificationIds([])
      return
    }
    try {
      const stored = JSON.parse(localStorage.getItem(notificationStorageKey) || '[]')
      setReadNotificationIds(Array.isArray(stored) ? stored : [])
    } catch {
      setReadNotificationIds([])
    }
  }, [notificationStorageKey])

  const [systemNotifs, setSystemNotifs] = useState<CustomerNotification[]>([])

  useEffect(() => {
    if (!isAuthenticated || !token) {
      setSystemNotifs([])
      return
    }
    async function loadSystemNotifications() {
      try {
        const res = await fetch(apiUrl(`${ENDPOINTS.me.notifications}?limit=15`), {
          headers: { Authorization: `Bearer ${token}` },
          credentials: 'same-origin',
        })
        if (!res.ok) return
        const data = await res.json()
        if (data?.success && Array.isArray(data.data)) {
          const mapped: CustomerNotification[] = data.data.map((item: any) => ({
            id: `sys-${item.notificationId}`,
            type: item.eventType === 'PLOT_MODERATED' ? 'warning' : 'info',
            title: item.title || 'System Notification',
            message: item.body || '',
            link: item.entityType === 'PARKING_PLOT' && item.entityId ? `/map?plotId=${item.entityId}` : undefined,
          }))
          setSystemNotifs(mapped)
        }
      } catch {
        // ignore transient network errors
      }
    }
    void loadSystemNotifications()
    const timer = setInterval(() => void loadSystemNotifications(), 30000)
    return () => clearInterval(timer)
  }, [isAuthenticated, token])

  const allNotifications = [...notifications, ...systemNotifs]
  const unreadCount = allNotifications.filter((n) => !readNotificationIds.includes(n.id)).length

  const markNotificationsRead = () => {
    if (!notificationStorageKey) return
    const ids = allNotifications.map((n) => n.id)
    setReadNotificationIds(ids)
    localStorage.setItem(notificationStorageKey, JSON.stringify(ids))
  }

  const toggleNotifications = () => {
    setOpen(false)
    setNotificationsOpen((previous) => {
      const next = !previous
      if (next) markNotificationsRead()
      return next
    })
  }

  const handleLogout = async () => {
    setOpen(false)
    setNotificationsOpen(false)
    setSelectedNotification(null)
    try {
      await fetch(apiUrl(ENDPOINTS.auth.logout), {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : undefined,
        credentials: 'same-origin',
      })
    } catch {
      // ignore logout network errors
    }
    clearAuth()
    navigate('/login')
  }

  const displayName = account?.name || 'Account'
  const initial = displayName.charAt(0).toUpperCase() || 'S'
  const primaryDashboardPath = accountType === 'admin'
    ? '/admin/dashboard'
    : accountType === 'parking_owner'
      ? (profileCompleted ? '/owner/dashboard' : '/owner/setup-account')
      : '/customer/dashboard'

  return (
    <nav className={styles.navbarBlur}>
      <div
        className={`${styles.navShell} ${
          layout === 'wide'
            ? styles.navShellWide
            : layout === 'compact'
              ? styles.navShellCompact
              : ''
        }`}
      >
        <div className={styles.navBrand}><BrandLogo /></div>
        <div className={styles.navActions}>
          {rightContent || (
            <div className={styles.navAccountCluster}>
              <ThemeSwitcher compact />
              <Link to="/" className={styles.homeBtn}>
                <i className="bi bi-house-door me-1" />
                <span className={styles.navActionLabel}>Home</span>
              </Link>
              {location.pathname !== '/map' && (
                <Link to="/map" className={styles.homeBtn}>
                  <i className="bi bi-geo-alt-fill me-1 text-primary" />
                  <span className={styles.navActionLabel}>Find Parking Map</span>
                </Link>
              )}

              {isAuthenticated && accountType ? (
                <>
                  {accountType === 'customer' && location.pathname !== '/customer/feedback' && (
                    <Link to="/customer/feedback" className={styles.homeBtn}>
                      <i className="bi bi-chat-dots me-1" />
                      <span className={styles.navActionLabel}>Feedback</span>
                    </Link>
                  )}

                  {accountType === 'parking_owner' && profileCompleted && location.pathname !== '/owner/plots/new' && (
                    <Link to="/owner/plots/new" className={styles.homeBtn}>
                      <i className="bi bi-plus-circle-fill me-1 text-primary" />
                      <span className={styles.navActionLabel}>Add Parking Plot</span>
                    </Link>
                  )}

                  <Link to={primaryDashboardPath} className={accountType === 'admin' ? styles.dashBtnStaff : styles.dashBtnSolid}>
                    <i className={`bi ${accountType === 'admin' ? 'bi-shield-lock-fill' : 'bi-speedometer2'} me-1`} />
                    <span className={styles.navActionLabel}>
                      {accountType === 'admin'
                        ? 'Admin Console'
                        : accountType === 'parking_owner'
                          ? (profileCompleted ? 'Owner Dashboard' : 'Account Setup')
                          : 'Customer Dashboard'}
                    </span>
                  </Link>

                  <div className={styles.notificationContainer} ref={notificationsRef}>
                    <button
                      type="button"
                      className={styles.notificationBellBtn}
                      aria-label={`Notifications${unreadCount ? ` (${unreadCount} unread)` : ''}`}
                      aria-expanded={notificationsOpen}
                      onClick={toggleNotifications}
                    >
                      <i className="bi bi-bell-fill" />
                      {unreadCount > 0 && (
                        <span className={styles.notificationBadge}>
                          {unreadCount > 9 ? '9+' : unreadCount}
                        </span>
                      )}
                    </button>
                    {notificationsOpen && (
                      <div className={styles.notificationPopover}>
                        <div className={styles.notificationHeader}>
                          <div>
                            <strong>Notifications</strong>
                            <small>{allNotifications.length} update{allNotifications.length === 1 ? '' : 's'}</small>
                          </div>
                          <i className="bi bi-bell text-primary" />
                        </div>
                        <div className={styles.notificationList}>
                          {allNotifications.length ? allNotifications.map((notification) => (
                            <div
                              key={notification.id}
                              className={`${styles.notificationItem} ${styles[`notification_${notification.type}`]}`}
                            >
                              <div className={styles.notificationIcon}>
                                <i className={`bi ${
                                  notification.type === 'danger' ? 'bi-shield-exclamation'
                                    : notification.type === 'warning' ? 'bi-clock-fill'
                                      : notification.type === 'success' ? 'bi-check-circle-fill'
                                        : 'bi-info-circle-fill'
                                }`} />
                              </div>
                              <div className={styles.notificationCopy}>
                                <strong>{notification.title}</strong>
                                <p>{notification.message}</p>
                                {notification.blacklistDetails ? (
                                  <button
                                    type="button"
                                    className={styles.notificationDetailsBtn}
                                    onClick={() => {
                                      setNotificationsOpen(false)
                                      setSelectedNotification(notification)
                                    }}
                                  >
                                    View details
                                  </button>
                                ) : notification.link && (
                                  <Link to={notification.link} onClick={() => setNotificationsOpen(false)}>
                                    View details
                                  </Link>
                                )}
                              </div>
                            </div>
                          )) : (
                            <div className={styles.notificationEmpty}>
                              <i className="bi bi-bell-slash" />
                              <strong>You're all caught up</strong>
                              <span>No account notifications right now.</span>
                            </div>
                          )}
                        </div>
                      </div>
                    )}
                  </div>

                  {selectedNotification?.blacklistDetails && (
                    <BlacklistDetailsModal
                      details={selectedNotification.blacklistDetails}
                      onClose={() => setSelectedNotification(null)}
                    />
                  )}

                  <div
                    className={styles.indicatorContainer}
                    ref={menuRef}
                    onMouseEnter={handleMouseEnter}
                    onMouseLeave={handleMouseLeave}
                  >
                    <button
                      type="button"
                      className={accountType === 'admin' ? styles.staffAvatarBtn : styles.profileAvatarBtn}
                      aria-label="Account options"
                      aria-expanded={open}
                      onClick={() => setOpen((prev) => !prev)}
                    >
                      {account?.profilePicture ? (
                        <img
                          src={apiUrl(account.profilePicture)}
                          alt={displayName}
                          style={{ width: '100%', height: '100%', objectFit: 'cover', borderRadius: '50%' }}
                        />
                      ) : (
                        initial
                      )}
                    </button>
                    {open && (
                      <div className={styles.popover}>
                        <div className={styles.popoverHeader}>
                          <div className={styles.popoverAvatar}>
                            {initial}
                          </div>
                          <div className={styles.popoverMeta}>
                            <strong>{displayName}</strong>
                            <small className="text-uppercase">{accountType.replace('_', ' ')}</small>
                          </div>
                        </div>
                        <div className={styles.popoverMenu}>
                          <Link to={primaryDashboardPath} className={styles.menuItem} onClick={() => setOpen(false)}>
                            <i className="bi bi-speedometer2 me-2 text-primary" />
                            Dashboard
                          </Link>
                          <Link to="/map" className={styles.menuItem} onClick={() => setOpen(false)}>
                            <i className="bi bi-map-fill me-2 text-success" />
                            Parking Map
                          </Link>
                          {accountType === 'parking_owner' && (
                            <Link to="/owner/setup-account" className={styles.menuItem} onClick={() => setOpen(false)}>
                              <i className="bi bi-building-gear me-2 text-secondary" />
                              Account Setup
                            </Link>
                          )}
                          <button type="button" className={styles.menuItemDanger} onClick={() => void handleLogout()}>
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
                  <Link to="/login" className={styles.homeBtn}>
                    <i className="bi bi-box-arrow-in-right me-1" />
                    <span className={styles.navActionLabel}>Sign In</span>
                  </Link>
                  <Link to="/register" className={styles.dashBtnSolid}>
                    <i className="bi bi-person-plus-fill me-1" />
                    <span className={styles.navActionLabel}>Create Account</span>
                  </Link>
                </>
              )}
            </div>
          )}
        </div>
      </div>
    </nav>
  )
}
