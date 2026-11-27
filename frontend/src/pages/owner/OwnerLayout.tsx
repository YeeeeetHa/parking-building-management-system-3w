import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import NotificationBell from '../../components/NotificationBell'
import { ThemeSwitcher } from '../../components/reusable'
import { ENDPOINTS } from '../../api/endpoints'
import { clearAuth, useAuth } from '../../hooks/useAuth'
import { apiUrl, requestJson } from '../admin/adminApi'
import styles from './OwnerPortal.module.css'

export default function OwnerLayout() {
  const navigate = useNavigate()
  const { account, profileCompleted } = useAuth()

  const handleLogout = async () => {
    try {
      await requestJson(ENDPOINTS.auth.logout, { method: 'POST' })
    } catch {
      // Clear local session regardless
    }
    clearAuth()
    navigate('/login', { replace: true })
  }

  const avatarSrc = account?.profilePicture ? apiUrl(account.profilePicture) : null

  return (
    <div className={styles.ownerShell}>
      <header className={styles.ownerHeader}>
        <div className="d-flex align-items-center gap-3">
          <Link to="/owner/dashboard" className="d-flex align-items-center gap-2 text-decoration-none fw-bold text-dark">
            <span
              className="d-inline-flex align-items-center justify-content-center rounded-3"
              style={{
                width: 36,
                height: 36,
                background: 'var(--sp-primary)',
                color: 'var(--sp-on-primary)',
              }}
            >
              <i className="bi bi-p-square-fill" />
            </span>
            <span>SmartParking Owner</span>
          </Link>
          {account?.businessName && (
            <span className="badge text-bg-light border text-success d-none d-md-inline-flex">
              {account.businessName}
            </span>
          )}
        </div>

        <div className="d-flex align-items-center gap-2">
          <Link to="/map" className="btn btn-sm btn-outline-success fw-semibold">
            <i className="bi bi-map me-1" />
            Public Map
          </Link>
          <NotificationBell />
          <ThemeSwitcher compact />
          <div className="d-none d-sm-flex align-items-center gap-2 ms-1 px-2 py-1 rounded-pill border bg-light-subtle">
            {avatarSrc ? (
              <img
                src={avatarSrc}
                alt={account?.name || 'Owner'}
                style={{ width: 26, height: 26, borderRadius: '50%', objectFit: 'cover' }}
              />
            ) : (
              <span
                className="d-inline-flex align-items-center justify-content-center rounded-circle bg-success text-white fw-bold"
                style={{ width: 26, height: 26, fontSize: '0.75rem' }}
              >
                {(account?.name || 'O').charAt(0).toUpperCase()}
              </span>
            )}
            <span className="small fw-semibold">{account?.name || 'Owner'}</span>
          </div>
          <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => void handleLogout()}>
            <i className="bi bi-box-arrow-right me-1" />
            Sign out
          </button>
        </div>
      </header>

      <div className={styles.ownerBody}>
        <nav className={styles.ownerSidebar} aria-label="Owner Portal Navigation">
          <NavLink
            to="/owner/dashboard"
            className={({ isActive }) => `${styles.navItem} ${isActive ? styles.navItemActive : ''}`}
          >
            <i className="bi bi-grid-1x2-fill" />
            <span>My Parking Plots</span>
          </NavLink>
          <NavLink
            to="/owner/parking-plots/new"
            className={({ isActive }) => `${styles.navItem} ${isActive ? styles.navItemActive : ''}`}
          >
            <i className="bi bi-plus-circle-fill" />
            <span>Add Parking Plot</span>
          </NavLink>
          <NavLink
            to="/owner/account-setup"
            className={({ isActive }) => `${styles.navItem} ${isActive ? styles.navItemActive : ''}`}
          >
            <i className="bi bi-building-gear" />
            <span>Business Setup</span>
            {!profileCompleted && (
              <span className="badge bg-warning text-dark ms-auto" style={{ fontSize: '0.68rem' }}>
                Required
              </span>
            )}
          </NavLink>
        </nav>

        <main className={styles.ownerMain}>
          {!profileCompleted && (
            <div className="alert alert-warning d-flex align-items-center justify-content-between gap-3 mb-4" role="alert">
              <div>
                <i className="bi bi-exclamation-triangle-fill me-2" />
                <strong>Action Required:</strong> Complete your parking owner business profile before creating or publishing parking plots.
              </div>
              <Link to="/owner/account-setup" className="btn btn-sm btn-warning fw-semibold text-nowrap">
                Complete Setup
              </Link>
            </div>
          )}
          <Outlet />
        </main>
      </div>
    </div>
  )
}
