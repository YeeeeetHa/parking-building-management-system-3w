import { useState, useEffect } from 'react'
import { Link, useNavigate, useLocation, useSearchParams } from 'react-router-dom'
import { useCustomerAuth, updateCustomerProfile, clearCustomerAuth } from '../../hooks/useCustomerAuth'
import NavBar, { type CustomerNotification } from '../../components/NavBar'
import { apiUrl } from '../admin/adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { checkBlacklistIdentifiers } from '../../utils/blacklistCheck'
import { SUPPORT_PHONE } from '../../utils/contactInfo'
import styles from './CustomerDashboard.module.css'

interface FeedbackRecord {
  feedbackId: number;
  customerName: string;
  email: string;
  licensePlate: string;
  feedbackType: string;
  content: string;
  status: string;
  severity: string;
  createdAt: string;
  staffNote: string | null;
  handledBy: string | null;
}

type AccountBlacklistStatus = {
  emailBlacklisted: boolean;
  emailReason?: string;
  emailSupportPhone?: string;
}

async function fetchAccountBlacklistStatus(
  email: string,
): Promise<AccountBlacklistStatus> {
  const emailResult = await checkBlacklistIdentifiers({ email })
  return {
    emailBlacklisted: emailResult.emailBlacklisted,
    emailReason: emailResult.emailDetails?.reason,
    emailSupportPhone: emailResult.emailDetails?.supportPhone,
  }
}

/**
 * CustomerDashboardPage — main account hub displaying quick actions,
 * feedback history, and profile settings.
 */
export default function CustomerDashboardPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams, setSearchParams] = useSearchParams()
  const tabParam = searchParams.get('tab') as 'feedback' | 'settings' | null
  const VALID_CUSTOMER_DASHBOARD_TABS = ['feedback', 'settings'] as const
  type CustomerDashboardTab = typeof VALID_CUSTOMER_DASHBOARD_TABS[number]
  const { isAuthenticated, customer, token } = useCustomerAuth()

  const [activeTab, setActiveTabState] = useState<CustomerDashboardTab>(() => {
    if (tabParam && VALID_CUSTOMER_DASHBOARD_TABS.includes(tabParam)) {
      return tabParam
    }
    try {
      const saved = localStorage.getItem('customer_dashboard_tab') as CustomerDashboardTab | null
      if (saved && VALID_CUSTOMER_DASHBOARD_TABS.includes(saved)) {
        return saved
      }
    } catch { }
    return 'feedback'
  })

  const setActiveTab = (tab: CustomerDashboardTab) => {
    setActiveTabState(tab)
    try {
      localStorage.setItem('customer_dashboard_tab', tab)
    } catch { }
    setSearchParams(prev => {
      const next = new URLSearchParams(prev)
      next.set('tab', tab)
      return next
    }, { replace: true })
  }

  useEffect(() => {
    if (tabParam && VALID_CUSTOMER_DASHBOARD_TABS.includes(tabParam) && tabParam !== activeTab) {
      setActiveTabState(tabParam)
      try {
        localStorage.setItem('customer_dashboard_tab', tabParam)
      } catch { }
    }
  }, [tabParam])

  const [feedbacks, setFeedbacks] = useState<FeedbackRecord[]>([])
  const [loading, setLoading] = useState(true)
  const [blacklistStatus, setBlacklistStatus] = useState<AccountBlacklistStatus>(
    { emailBlacklisted: false },
  )

  // Profile Settings & Password form state
  const [profileForm, setProfileForm] = useState({
    name: customer?.name || '',
    email: customer?.email || '',
    identityCard: customer?.identityCard || '',
    address: customer?.address || '',
  })
  const [passwordForm, setPasswordForm] = useState({
    oldPassword: '',
    newPassword: '',
    confirmPassword: '',
  })
  const [savingProfile, setSavingProfile] = useState(false)
  const [savingPassword, setSavingPassword] = useState(false)
  const [toast, setToast] = useState<{ type: 'success' | 'danger' | 'warning'; message: string } | null>(null)

  // Email change OTP state
  const [changeEmailOtp, setChangeEmailOtp] = useState('')
  const [changeEmailOtpSent, setChangeEmailOtpSent] = useState(false)
  const [sendingChangeEmailOtp, setSendingChangeEmailOtp] = useState(false)
  const [changeEmailOtpTimer, setChangeEmailOtpTimer] = useState(0)
  const [changeEmailOtpSuccessMsg, setChangeEmailOtpSuccessMsg] = useState('')
  const [changeEmailOtpErr, setChangeEmailOtpErr] = useState('')

  // Countdown timer for email change OTP
  useEffect(() => {
    if (changeEmailOtpTimer > 0) {
      const timer = setTimeout(() => setChangeEmailOtpTimer(changeEmailOtpTimer - 1), 1000)
      return () => clearTimeout(timer)
    }
  }, [changeEmailOtpTimer])

  useEffect(() => {
    if (toast) {
      const timer = window.setTimeout(() => setToast(null), 3500)
      return () => window.clearTimeout(timer)
    }
  }, [toast])

  // Per-field validation errors for the profile form
  const [profileErrors, setProfileErrors] = useState<Record<string, string>>({})

  useEffect(() => {
    if (location.state && typeof location.state === 'object' && 'message' in location.state) {
      setToast({ type: 'danger', message: String((location.state as any).message) })
      window.history.replaceState({}, document.title)
    }
  }, [location])

  /* ── Profile field validators ─────────────────────────────── */

  const validateName = (v: string) => {
    if (!v.trim()) return 'Full name is required.'
    if (!/^[a-zA-ZÀ-ỹ\s]+$/.test(v.trim())) return 'Full name must contain only letters and spaces.'
    return ''
  }

  const validateEmail = (v: string) => {
    if (!v.trim()) return 'Email address is required.'
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v.trim())) return 'Enter a valid email address.'
    return ''
  }

  const validateIdentityCard = (v: string) => {
    if (!v.trim()) return '' // optional
    if (!/^\d+$/.test(v.trim())) return 'Citizen ID / Passport must contain numbers only.'
    return ''
  }

  const validateAddress = (v: string) => {
    if (!v.trim()) return '' // optional
    if (!/^[\w\s,À-ỹ]+$/.test(v.trim())) return 'Address may only contain letters, numbers, spaces, and commas.'
    return ''
  }

  useEffect(() => {
    if (customer) {
      setProfileForm({
        name: customer.name || '',
        email: customer.email || '',
        identityCard: customer.identityCard || '',
        address: customer.address || '',
      })
    }
  }, [customer])

  // Send OTP for email change
  const handleSendChangeEmailOtp = async () => {
    setProfileErrors({})
    setChangeEmailOtpSuccessMsg('')
    setChangeEmailOtpErr('')
    setToast(null)

    const emailErr = validateEmail(profileForm.email)
    if (emailErr) {
      setProfileErrors({ email: emailErr })
      return
    }

    if (profileForm.email.trim().toLowerCase() === customer?.email?.trim().toLowerCase()) {
      setProfileErrors({ email: 'Please enter a different email address.' })
      return
    }

    setSendingChangeEmailOtp(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.customer.profileEmailOtp), {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify({ email: profileForm.email.trim().toLowerCase() }),
      })
      const data = await res.json()
      if (res.ok && data.success) {
        setChangeEmailOtpSent(true)
        setChangeEmailOtpSuccessMsg('Verification code sent to your new email.')
        setChangeEmailOtpTimer(60)
      } else {
        setToast({ type: 'danger', message: data.message || 'Failed to send verification code.' })
      }
    } catch {
      setToast({ type: 'danger', message: 'Failed to send verification code. Check server connection.' })
    } finally {
      setSendingChangeEmailOtp(false)
    }
  }

  const handleSaveProfile = async (e: React.FormEvent) => {
    e.preventDefault()
    setToast(null)
    setProfileErrors({})
    setChangeEmailOtpErr('')

    const errors: Record<string, string> = {}
    const nameErr = validateName(profileForm.name)
    const emailErr = validateEmail(profileForm.email)
    const idErr = validateIdentityCard(profileForm.identityCard)
    const addrErr = validateAddress(profileForm.address)

    if (nameErr) errors.name = nameErr
    if (emailErr) errors.email = emailErr
    if (idErr) errors.identityCard = idErr
    if (addrErr) errors.address = addrErr

    if (Object.keys(errors).length > 0) {
      setProfileErrors(errors)
      return
    }

    const emailChanged = profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase()
    if (emailChanged) {
      if (!changeEmailOtpSent) {
        setToast({ type: 'danger', message: 'Please request a verification code and verify your new email first.' })
        return
      }
      if (!changeEmailOtp.trim()) {
        setChangeEmailOtpErr('Verification code is required.')
        return
      }
    }

    setSavingProfile(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.customer.profile), {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify({
          ...profileForm,
          otp: changeEmailOtp.trim()
        }),
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      const data = await res.json()
      if (res.ok && data.success && data.customer) {
        setToast({ type: 'success', message: 'Profile information updated successfully!' })
        updateCustomerProfile(data.customer)
      } else {
        throw new Error(data.message || 'Failed to update profile information.')
      }
    } catch (err) {
      setToast({
        type: 'danger',
        message: err instanceof Error ? err.message : 'Error updating profile.',
      })
    } finally {
      setSavingProfile(false)
    }
  }

  const handleChangePassword = async (e: React.FormEvent) => {
    e.preventDefault()
    setToast(null)
    const { oldPassword, newPassword, confirmPassword } = passwordForm
    if (!oldPassword || !newPassword || !confirmPassword) {
      setToast({ type: 'danger', message: 'Please fill out all password fields.' })
      return
    }
    if (newPassword !== confirmPassword) {
      setToast({ type: 'danger', message: 'New password and confirm password do not match.' })
      return
    }
    if (newPassword.length < 6) {
      setToast({ type: 'danger', message: 'New password must be at least 6 characters.' })
      return
    }
    setSavingPassword(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.customer.password), {
        method: 'PUT',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token || ''}`,
        },
        body: JSON.stringify({ oldPassword, newPassword, confirmPassword }),
      })
      if (res.status === 401) {
        clearCustomerAuth()
        return
      }
      const data = await res.json()
      if (res.ok && data.success) {
        setToast({ type: 'success', message: 'Your password has been changed successfully!' })
        setPasswordForm({ oldPassword: '', newPassword: '', confirmPassword: '' })
      } else {
        throw new Error(data.message || 'Failed to change password.')
      }
    } catch (err) {
      setToast({
        type: 'danger',
        message: err instanceof Error ? err.message : 'Error changing password.',
      })
    } finally {
      setSavingPassword(false)
    }
  }

  // Validate session integrity on initialization
  useEffect(() => {
    if (!isAuthenticated || !customer) {
      navigate('/customer/login', { replace: true, state: { from: location.pathname + location.search } })
    }
  }, [isAuthenticated, customer, navigate, location.pathname, location.search])

  // Fetch customer feedback history
  useEffect(() => {
    if (!customer) return
    let isMounted = true

    async function loadData(isInitial = false) {
      if (isInitial) {
        setLoading(true)
      }
      try {
        const headers = {
          'Authorization': `Bearer ${token || ''}`,
        }

        // Fetch customer feedback history
        const resFeedback = await fetch(apiUrl(ENDPOINTS.customer.feedback), { headers })
        if (resFeedback.status === 401) {
          clearCustomerAuth()
          if (isMounted) navigate('/customer/login', { replace: true, state: { from: location.pathname + location.search } })
          return
        }
        if (resFeedback.ok) {
          const fData = await resFeedback.json()
          if (Array.isArray(fData)) {
            if (isMounted) setFeedbacks(fData)
          }
        }
      } catch {
        // Silently preserve fallback arrays on network glitch
      } finally {
        if (isMounted && isInitial) {
          setLoading(false)
        }
      }
    }

    void loadData(true)
    const timer = setInterval(() => {
      void loadData(false)
    }, 5000)

    return () => {
      isMounted = false
      clearInterval(timer)
    }
  }, [customer, token, navigate])

  useEffect(() => {
    if (!customer) return
    let active = true

    async function loadBlacklistStatus() {
      try {
        const status = await fetchAccountBlacklistStatus(customer!.email)
        if (!active) return
        setBlacklistStatus(status)
      } catch {
        if (active) setBlacklistStatus({ emailBlacklisted: false })
      }
    }

    void loadBlacklistStatus()
    return () => { active = false }
  }, [customer])

  if (!customer) return null

  const notifications: CustomerNotification[] = []
  if (blacklistStatus.emailBlacklisted) {
    notifications.push({
      id: `blacklist-email-${customer.email.toLowerCase()}`,
      type: 'danger',
      title: 'Email address blacklisted',
      message: `Your email address ${customer.email} is currently blacklisted. Please contact parking staff for assistance.`,
      blacklistDetails: {
        identifierLabel: 'Email address',
        identifierValue: customer.email,
        reason: blacklistStatus.emailReason || 'No specific reason was provided by parking staff.',
        supportPhone: blacklistStatus.emailSupportPhone || SUPPORT_PHONE,
      },
    })
  }

  return (
    <div className={styles.dashboardContainer}>
      <NavBar notifications={notifications} />

      <header className={styles.dashboardHeader}>
        <div className="container">
          <div className={styles.heroContent}>
            <div className="d-flex align-items-center gap-4">
              <div className={styles.avatar}>
                {customer.name.charAt(0).toUpperCase()}
              </div>
              <div className={styles.userMeta}>
                <h1>Welcome, {customer.name}!</h1>
                <p>
                  <span><i className="bi bi-envelope me-1"></i> {customer.email}</span>
                </p>
              </div>
            </div>
          </div>
        </div>
      </header>

      <main className="container">
        <section className={styles.gridSection}>
          <div className={styles.statsRow}>
            <div className={styles.statCard}>
              <div className={styles.statInfo}>
                <h3>Feedback Submitted</h3>
                <p>{feedbacks.length}</p>
              </div>
              <div className={`${styles.statIcon} ${styles.iconPurple}`}>
                <i className="bi bi-chat-left-text"></i>
              </div>
            </div>
          </div>
        </section>

        <section aria-labelledby="quick-actions-heading">
          <h2 id="quick-actions-heading" className={styles.sectionTitle}>
            <i aria-hidden="true" className="bi bi-grid-fill text-primary"></i>
            Quick Actions
          </h2>
          <div className={styles.quickActionsGrid}>
            <Link to="/customer/feedback" className={styles.actionBtn}>
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-chat-heart-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Submit Feedback</h4>
                <p>Rate parking cleanliness, attendant service, and report issues.</p>
              </div>
            </Link>

            <button
              type="button"
              className={styles.actionBtn}
              onClick={() => setActiveTab('settings')}
            >
              <div className={styles.actionIcon}><i aria-hidden="true" className="bi bi-gear-fill"></i></div>
              <div className={styles.actionText}>
                <h4>Profile Settings</h4>
                <p>Update your personal details and password.</p>
              </div>
            </button>
          </div>
        </section>

        <section className="mb-4">
          <div className={styles.tabbedCard}>
            <div className={styles.tabNav} role="tablist" aria-label="Customer account sections">
              <button
                id="dashboard-tab-feedback"
                type="button"
                role="tab"
                aria-selected={activeTab === 'feedback'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'feedback' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('feedback')}
              >
                <i className="bi bi-chat-left-text me-2"></i>
                Feedback History
              </button>
              <button
                id="dashboard-tab-settings"
                type="button"
                role="tab"
                aria-selected={activeTab === 'settings'}
                aria-controls="dashboard-tab-panel"
                className={`${styles.tabBtn} ${activeTab === 'settings' ? styles.tabActive : ''}`}
                onClick={() => setActiveTab('settings')}
              >
                <i className="bi bi-gear-fill me-2"></i>
                Profile Settings
              </button>
            </div>

            <div className={styles.tabContent}>
              <div
                key={loading ? 'loading' : activeTab}
                id="dashboard-tab-panel"
                className={styles.tabPanel}
                role="tabpanel"
                aria-labelledby={`dashboard-tab-${activeTab}`}
                tabIndex={0}
              >
                {loading ? (
                  <div className="text-center py-5">
                    <div className="spinner-border text-teal" style={{ color: 'var(--sp-primary)' }} role="status"></div>
                    <p className="text-muted mt-2 mb-0">Loading account data…</p>
                  </div>
                ) : (
                  <>
                    {activeTab === 'feedback' && (
                      <>
                        {feedbacks.length > 0 ? (
                          <div className="table-responsive">
                            <table className="table table-hover align-middle mb-0">
                              <thead className="table-light text-uppercase small text-secondary">
                                <tr>
                                  <th className="ps-3 py-3">#</th>
                                  <th className="py-3">Type</th>
                                  <th className="py-3">Content</th>
                                  <th className="py-3">Status</th>
                                  <th className="py-3">Submitted</th>
                                  <th className="pe-3 py-3">Response</th>
                                </tr>
                              </thead>
                              <tbody>
                                {feedbacks.map((fb) => {
                                  const statusLower = (fb.status || '').toLowerCase()
                                  const statusClass =
                                    statusLower === 'open'
                                      ? 'badge bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25 rounded-pill px-3 py-1'
                                      : statusLower === 'processing'
                                        ? 'badge bg-info bg-opacity-10 text-info border border-info border-opacity-25 rounded-pill px-3 py-1'
                                        : statusLower === 'confirmed'
                                          ? 'badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 rounded-pill px-3 py-1'
                                          : statusLower === 'rejected'
                                            ? 'badge bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25 rounded-pill px-3 py-1'
                                            : 'badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25 rounded-pill px-3 py-1'
                                  return (
                                    <tr key={fb.feedbackId}>
                                      <td className="ps-3 fw-bold text-dark">{fb.feedbackId}</td>
                                      <td className="text-nowrap">
                                        <span className="badge bg-dark bg-opacity-10 text-dark border px-2 py-1">
                                          {fb.feedbackType}
                                        </span>
                                      </td>
                                      <td className="text-secondary" style={{ maxWidth: '280px' }}>
                                        <span className="d-inline-block text-truncate" style={{ maxWidth: '260px' }}>
                                          {fb.content}
                                        </span>
                                      </td>
                                      <td><span className={statusClass}>{fb.status}</span></td>
                                      <td className="small text-muted text-nowrap">
                                        {fb.createdAt ? fb.createdAt.split(' ')[0] : '-'}
                                      </td>
                                      <td className="pe-3 small text-muted" style={{ maxWidth: '180px' }}>
                                        {fb.staffNote ? (
                                          <span className="d-inline-block text-truncate" style={{ maxWidth: '160px' }}>
                                            {fb.staffNote}
                                          </span>
                                        ) : (
                                          <span className="text-muted">-</span>
                                        )}
                                      </td>
                                    </tr>
                                  )
                                })}
                              </tbody>
                            </table>
                          </div>
                        ) : (
                          <div className={styles.emptyState}>
                            <i className="bi bi-chat-left-text"></i>
                            <p>No feedback submitted yet.</p>
                            <Link to="/customer/feedback" className="btn btn-primary mt-2">Submit Feedback</Link>
                          </div>
                        )}
                      </>
                    )}

                    {activeTab === 'settings' && customer && (
                      <div className={styles.settingsForm}>
                        <h3 className={styles.sectionTitleSm}>
                          <i className="bi bi-person-lines-fill" style={{ color: 'var(--sp-primary)' }} />
                          Personal & Contact Details
                        </h3>
                        <p className={styles.sectionDescSm}>
                          Update your display name, contact email, and contact address.
                        </p>
                        <form onSubmit={handleSaveProfile}>
                          <div className="row g-3">
                            <div className="col-md-6">
                              <div className={styles.formGroup}>
                                <label htmlFor="profName">Full Name *</label>
                                <input
                                  id="profName"
                                  type="text"
                                  className={`${styles.inputDark} ${profileErrors.name ? styles.inputInvalid : ''}`}
                                  placeholder="Your Name"
                                  value={profileForm.name}
                                  onChange={(e) => { setProfileForm({ ...profileForm, name: e.target.value }); if (profileErrors.name) setProfileErrors(p => ({ ...p, name: '' })) }}
                                />
                                {profileErrors.name && <div className={styles.fieldError}>{profileErrors.name}</div>}
                              </div>
                            </div>
                            <div className="col-md-6">
                              <div className={styles.formGroup}>
                                <label htmlFor="profEmail">Email Address *</label>
                                <div className="d-flex gap-2">
                                  <input
                                    id="profEmail"
                                    type="email"
                                    className={`${styles.inputDark} ${profileErrors.email ? styles.inputInvalid : ''}`}
                                    placeholder="you@example.com"
                                    value={profileForm.email}
                                    onChange={(e) => {
                                      setProfileForm({ ...profileForm, email: e.target.value });
                                      if (profileErrors.email) setProfileErrors(p => ({ ...p, email: '' }));
                                      setChangeEmailOtpSent(false);
                                      setChangeEmailOtpSuccessMsg('');
                                      setChangeEmailOtpTimer(0);
                                    }}
                                    style={{ flex: 1 }}
                                  />
                                  {profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase() && (
                                    <button
                                      type="button"
                                      className="btn btn-outline-info"
                                      style={{
                                        borderColor: '#14b8a6',
                                        color: '#14b8a6',
                                        fontWeight: 600,
                                        minWidth: '110px',
                                      }}
                                      onClick={handleSendChangeEmailOtp}
                                      disabled={sendingChangeEmailOtp || changeEmailOtpTimer > 0}
                                    >
                                      {sendingChangeEmailOtp ? (
                                        <span className="spinner-border spinner-border-sm" role="status" aria-hidden="true"></span>
                                      ) : changeEmailOtpTimer > 0 ? (
                                        `Resend (${changeEmailOtpTimer}s)`
                                      ) : (
                                        'Send Code'
                                      )}
                                    </button>
                                  )}
                                </div>
                                {profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase() && (
                                  <div className="mt-1">
                                    <button
                                      type="button"
                                      className="btn btn-link btn-sm text-decoration-none p-0"
                                      style={{ color: '#ef4444', fontSize: '0.8rem', fontWeight: 500 }}
                                      onClick={() => {
                                        setProfileForm({ ...profileForm, email: customer.email });
                                        setChangeEmailOtpSent(false);
                                        setChangeEmailOtpSuccessMsg('');
                                        setChangeEmailOtpTimer(0);
                                      }}
                                    >
                                      <i className="bi bi-x-circle me-1"></i> Cancel Change
                                    </button>
                                  </div>
                                )}
                                {profileErrors.email && <div className={styles.fieldError}>{profileErrors.email}</div>}
                                {changeEmailOtpSuccessMsg && <div className="text-success small mt-1"><i aria-hidden="true" className="bi bi-check-circle-fill"></i> {changeEmailOtpSuccessMsg}</div>}
                              </div>
                            </div>

                            {profileForm.email.trim().toLowerCase() !== customer?.email?.trim().toLowerCase() && changeEmailOtpSent && (
                              <div className="col-md-6">
                                <div className={styles.formGroup}>
                                  <label htmlFor="changeEmailOtp">Verification Code (OTP)</label>
                                  <input
                                    id="changeEmailOtp"
                                    type="text"
                                    className={`${styles.inputDark} ${changeEmailOtpErr ? styles.inputInvalid : ''}`}
                                    placeholder="Enter 6-digit code"
                                    maxLength={6}
                                    value={changeEmailOtp}
                                    onChange={(e) => {
                                      setChangeEmailOtp(e.target.value);
                                      setChangeEmailOtpErr('');
                                    }}
                                  />
                                  {changeEmailOtpErr && <div className={styles.fieldError}>{changeEmailOtpErr}</div>}
                                </div>
                              </div>
                            )}
                            <div className="col-md-6">
                              <div className={styles.formGroup}>
                                <label htmlFor="profIdentity">Citizen ID / Passport</label>
                                <input
                                  id="profIdentity"
                                  type="text"
                                  className={`${styles.inputDark} ${profileErrors.identityCard ? styles.inputInvalid : ''}`}
                                  placeholder="Optional identification number"
                                  value={profileForm.identityCard}
                                  onChange={(e) => { setProfileForm({ ...profileForm, identityCard: e.target.value }); if (profileErrors.identityCard) setProfileErrors(p => ({ ...p, identityCard: '' })) }}
                                />
                                {profileErrors.identityCard && <div className={styles.fieldError}>{profileErrors.identityCard}</div>}
                              </div>
                            </div>
                            <div className="col-12">
                              <div className={styles.formGroup}>
                                <label htmlFor="profAddress">Contact Address</label>
                                <input
                                  id="profAddress"
                                  type="text"
                                  className={`${styles.inputDark} ${profileErrors.address ? styles.inputInvalid : ''}`}
                                  placeholder="Street address, city, district"
                                  value={profileForm.address}
                                  onChange={(e) => { setProfileForm({ ...profileForm, address: e.target.value }); if (profileErrors.address) setProfileErrors(p => ({ ...p, address: '' })) }}
                                />
                                {profileErrors.address && <div className={styles.fieldError}>{profileErrors.address}</div>}
                              </div>
                            </div>
                          </div>
                          <div className="mt-2">
                            <button type="submit" className={styles.btnSave} disabled={savingProfile}>
                              <i className="bi bi-floppy-fill me-1" />
                              {savingProfile ? 'Saving Changes...' : 'Save Profile Details'}
                            </button>
                          </div>
                        </form>

                        <div className={styles.divider} />

                        {/* Section 3: Password change */}
                        <h3 className={styles.sectionTitleSm}>
                          <i className="bi bi-key-fill text-warning" />
                          Change Account Password
                        </h3>
                        <p className={styles.sectionDescSm}>
                          To update your login credentials, provide your current password followed by your new password.
                        </p>
                        <form onSubmit={handleChangePassword}>
                          <div className="row g-3">
                            <div className="col-md-4">
                              <div className={styles.formGroup}>
                                <label htmlFor="oldPass">Current Password</label>
                                <input
                                  id="oldPass"
                                  type="password"
                                  autoComplete="current-password"
                                  className={styles.inputDark}
                                  placeholder="Current password"
                                  value={passwordForm.oldPassword}
                                  onChange={(e) => setPasswordForm({ ...passwordForm, oldPassword: e.target.value })}
                                />
                              </div>
                            </div>
                            <div className="col-md-4">
                              <div className={styles.formGroup}>
                                <label htmlFor="newPass">New Password</label>
                                <input
                                  id="newPass"
                                  type="password"
                                  autoComplete="new-password"
                                  className={styles.inputDark}
                                  placeholder="At least 6 characters"
                                  value={passwordForm.newPassword}
                                  onChange={(e) => setPasswordForm({ ...passwordForm, newPassword: e.target.value })}
                                />
                              </div>
                            </div>
                            <div className="col-md-4">
                              <div className={styles.formGroup}>
                                <label htmlFor="confirmPass">Confirm New Password</label>
                                <input
                                  id="confirmPass"
                                  type="password"
                                  autoComplete="new-password"
                                  className={styles.inputDark}
                                  placeholder="Repeat new password"
                                  value={passwordForm.confirmPassword}
                                  onChange={(e) => setPasswordForm({ ...passwordForm, confirmPassword: e.target.value })}
                                />
                              </div>
                            </div>
                          </div>
                          <div className="mt-2">
                            <button type="submit" className={styles.btnPassword} disabled={savingPassword}>
                              <i className="bi bi-check2-circle me-1" />
                              {savingPassword ? 'Updating Password...' : 'Change Password'}
                            </button>
                          </div>
                        </form>
                      </div>
                    )}
                  </>
                )}
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* Floating Toast Notification */}
      {toast && (
        <div className={`sp-toast sp-toast-${toast.type} show`} role="alert">
          <i className={`bi bi-${toast.type === 'success' ? 'check-circle-fill' : 'exclamation-triangle-fill'} me-2`} />
          {toast.message}
        </div>
      )}
    </div>
  )
}
