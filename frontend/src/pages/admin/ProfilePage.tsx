import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { apiUrl, clearAuth, requestJson } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { setOwnerProfileCompleted, useAuth } from '../../hooks/useAuth'
import { Button } from '../../components/reusable'

/* ── Types & Interfaces ─────────────────────────────────────────────────── */

interface ProfileData {
  email: string
  message?: string
  name: string
  phone: string
  role?: string
  accountType?: string
  accountId?: number
  staff_id?: string
  profilePicture?: string
  success: boolean
}

const normalizeRole = (role: string) => {
  const raw = String(role || '').trim().toLowerCase()
  if (!raw) return '-'
  if (raw === 'parking_owner') return 'Parking Owner'
  if (raw === 'customer') return 'Customer'
  if (raw === 'admin') return 'Admin'
  return raw.charAt(0).toUpperCase() + raw.slice(1)
}

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the ProfilePage component, managing its local state and rendering
export default function ProfilePage() {
  const navigate = useNavigate()
  const { refreshAuth } = useAuth()
  /* ── State Initialization ───────────────────────────────────────────────── */

  const [profile, setProfile] = useState<ProfileData>({
    success: true,
    staff_id: '',
    name: '',
    role: '',
    phone: '',
    email: '',
    profilePicture: '',
  })

  const [uploadingAvatar, setUploadingAvatar] = useState(false)

  // Separate form state for handling account password updates
  // Holds the state for passwords and tracks its changes
  const [passwords, setPasswords] = useState({
    oldPassword: '',
    newPassword: '',
    confirmPassword: '',
  })

  // Operation response notification alert state
  // Holds the state for alert and tracks its changes
  const [alert, setAlert] = useState<{ message: string; type: 'danger' | 'success' } | null>(null)

  // Loading flags for initial query and form save operations
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(false)
  // Holds the state for savingContact and tracks its changes
  const [savingContact, setSavingContact] = useState(false)
  // Holds the state for savingPassword and tracks its changes
  const [savingPassword, setSavingPassword] = useState(false)

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Fetches current staff user profile data upon initial component render
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    setLoading(true)
    requestJson<ProfileData>(ENDPOINTS.me.profile)
      .then((data) => {
        setProfile(data)
      })
      .catch((err) => {
        setAlert({
          message: err instanceof Error ? err.message : 'Cannot load account information.',
          type: 'danger',
        })
      })
      .finally(() => setLoading(false))
  }, [])

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  // Saves modified phone number and email address to profile API endpoint
  /* ── Event Handler ───────────────────────── */
  // Manages the handleSaveContact execution logic
  const handleSaveContact = async () => {
    // Validate email format
    if (!profile.email.trim()) {
      setAlert({ message: 'Email is required.', type: 'danger' })
      return
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(profile.email.trim())) {
      setAlert({ message: 'Please enter a valid email address.', type: 'danger' })
      return
    }

    // Validate phone format (10–11 digits, optional)
    const phone = profile.phone.trim()
    if (phone && !/^\d{10,11}$/.test(phone)) {
      setAlert({ message: 'Phone number must be 10–11 digits, numbers only.', type: 'danger' })
      return
    }

    setSavingContact(true)
    setAlert(null)
    try {
      const body = new URLSearchParams()
      body.append('phone', profile.phone)
      body.append('email', profile.email)

      const res = await requestJson<{ message?: string; success: boolean }>(
        ENDPOINTS.me.profile,
        {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: body.toString(),
        }
      )

      if (res.success) {
        setAlert({ message: 'Contact details updated successfully.', type: 'success' })
      } else {
        throw new Error(res.message || 'Failed to save contact information.')
      }
    } catch (err) {
      setAlert({
        message: err instanceof Error ? err.message : 'Failed to save changes.',
        type: 'danger',
      })
    } finally {
      setSavingContact(false)
    }
  }

  // Validates inputs and submits account password change request
  /* ── Event Handler ───────────────────────── */
  // Manages the handleChangePassword execution logic
  const handleChangePassword = async () => {
    const { confirmPassword, newPassword, oldPassword } = passwords

    if (!oldPassword || !newPassword || !confirmPassword) {
      setAlert({
        message: 'Please fill in old password, new password, and confirm password.',
        type: 'danger',
      })
      return
    }

    if (newPassword !== confirmPassword) {
      setAlert({ message: 'New password and confirm password do not match.', type: 'danger' })
      return
    }

    setSavingPassword(true)
    setAlert(null)
    try {
      const body = new URLSearchParams()
      body.append('oldPassword', oldPassword)
      body.append('newPassword', newPassword)
      body.append('confirmPassword', confirmPassword)

      const res = await requestJson<{ message?: string; success: boolean }>(
        ENDPOINTS.me.password,
        {
          method: 'PUT',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: body.toString(),
        }
      )

      if (res.success) {
        setAlert({ message: 'Password changed successfully.', type: 'success' })
        setPasswords({ oldPassword: '', newPassword: '', confirmPassword: '' })
      } else {
        throw new Error(res.message || 'Password change failed.')
      }
    } catch (err) {
      setAlert({
        message: err instanceof Error ? err.message : 'Could not change password.',
        type: 'danger',
      })
    } finally {
      setSavingPassword(false)
    }
  }

  const handleLogout = async () => {
    try {
      await requestJson(ENDPOINTS.auth.logout, { method: 'POST' })
    } catch {
      // A local sign-out must still complete if the server session already expired.
    }
    clearAuth()
    navigate('/login', { replace: true })
  }

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <>
      <header className="d-flex flex-wrap gap-3 justify-content-between align-items-center mb-4 sp-account-safe-header">
        <div>
          <h1 className="h3 fw-bold text-dark m-0">Account</h1>
          <p className="small text-muted-custom m-0">
            Manage your staff information and password settings.
          </p>
        </div>
      </header>

      {alert && (
        <div className={`alert alert-${alert.type} mb-3`} role="alert">
          {alert.message}
        </div>
      )}

      {loading ? (
        <div className="text-muted">Loading account information...</div>
      ) : (
        <section className="bg-white border rounded-4 p-4 shadow-sm">
          <div className="fw-bold mb-1">Profile Information</div>
          <p className="small text-muted mb-3">Read-only staff identity details from your account.</p>

          <div className="row g-3">
            <div className="col-md-4">
              <div className="text-uppercase small fw-bold text-muted mb-1">Account ID</div>
              <div className="bg-light border rounded px-3 py-2 fw-semibold">
                {profile.staff_id || (profile.accountId ? String(profile.accountId) : '-')}
              </div>
            </div>
            <div className="col-md-4">
              <div className="text-uppercase small fw-bold text-muted mb-1">Name</div>
              <div className="bg-light border rounded px-3 py-2 fw-semibold">
                {profile.name || '-'}
              </div>
            </div>
            <div className="col-md-4">
              <div className="text-uppercase small fw-bold text-muted mb-1">Role</div>
              <div className="bg-light border rounded px-3 py-2 fw-semibold">
                {normalizeRole(profile.role || profile.accountType || '')}
              </div>
            </div>
          </div>

          <hr className="my-4" style={{ borderStyle: 'dashed', borderColor: '#d5e2ea' }} />

          <div className="d-flex flex-wrap align-items-center gap-3 mb-3">
            {profile.profilePicture ? (
              <img
                src={apiUrl(profile.profilePicture)}
                alt={profile.name || 'Profile'}
                style={{ width: 56, height: 56, borderRadius: '50%', objectFit: 'cover', border: '2px solid var(--sp-line)' }}
              />
            ) : (
              <div
                className="d-inline-flex align-items-center justify-content-center rounded-circle bg-success-subtle text-success fw-bold"
                style={{ width: 56, height: 56, fontSize: '1.2rem' }}
              >
                {(profile.name || 'A').charAt(0).toUpperCase()}
              </div>
            )}
            <div>
              <div className="fw-bold mb-1">Profile Picture</div>
              <label className="btn btn-sm btn-outline-success fw-semibold" style={{ cursor: 'pointer' }}>
                <i className="bi bi-camera me-1" />
                {uploadingAvatar ? 'Uploading...' : 'Change Avatar'}
                <input
                  type="file"
                  accept="image/*"
                  className="d-none"
                  disabled={uploadingAvatar}
                  onChange={async (e) => {
                    const file = e.target.files?.[0]
                    if (!file) return
                    setUploadingAvatar(true)
                    setAlert(null)
                    try {
                      const fd = new FormData()
                      fd.append('file', file)
                      const res = await requestJson<{ success: boolean; profilePicture: string; account?: any }>(
                        ENDPOINTS.me.profilePicture,
                        { method: 'POST', body: fd }
                      )
                      setProfile((prev) => ({ ...prev, profilePicture: res.profilePicture || prev.profilePicture }))
                      if (res.account) {
                        setOwnerProfileCompleted(Boolean(res.account.profileCompleted), res.account)
                        refreshAuth()
                      }
                      setAlert({ message: 'Profile picture updated.', type: 'success' })
                    } catch (err) {
                      setAlert({
                        message: err instanceof Error ? err.message : 'Unable to upload profile picture.',
                        type: 'danger',
                      })
                    } finally {
                      setUploadingAvatar(false)
                    }
                  }}
                />
              </label>
            </div>
          </div>

          <hr className="my-4" style={{ borderStyle: 'dashed', borderColor: '#d5e2ea' }} />

          <div className="fw-bold mb-1">Contact Details</div>
          <p className="small text-muted mb-3">Phone number and email are editable.</p>

          <div className="row g-3 align-items-end">
            <div className="col-md-5">
              <label className="form-label fw-semibold" htmlFor="phoneInput">
                Phone Number
              </label>
              <input
                className="form-control"
                type="text"
                id="phoneInput"
                placeholder="Enter phone number"
                value={profile.phone}
                onChange={(e) => setProfile({ ...profile, phone: e.target.value })}
              />
            </div>
            <div className="col-md-5">
              <label className="form-label fw-semibold" htmlFor="emailInput">
                Email
              </label>
              <input
                className="form-control"
                type="email"
                id="emailInput"
                placeholder="you@company.com"
                value={profile.email}
                onChange={(e) => setProfile({ ...profile, email: e.target.value })}
              />
            </div>
            <div className="col-md-2 d-grid">
              <Button
                variant="primary"
                className="fw-bold"
                onClick={handleSaveContact}
                disabled={savingContact}
              >
                {savingContact ? 'Saving...' : 'Save Changes'}
              </Button>
            </div>
          </div>

          <hr className="my-4" style={{ borderStyle: 'dashed', borderColor: '#d5e2ea' }} />

          <div className="fw-bold mb-1">Password</div>
          <p className="small text-muted mb-3">Enter your current password, then your new password.</p>

          <div className="row g-3 align-items-end">
            <div className="col-md-4">
              <label className="form-label fw-semibold" htmlFor="oldPasswordInput">
                Old Password
              </label>
              <input
                className="form-control"
                type="password"
                id="oldPasswordInput"
                autoComplete="current-password"
                value={passwords.oldPassword}
                onChange={(e) => setPasswords({ ...passwords, oldPassword: e.target.value })}
              />
            </div>
            <div className="col-md-4">
              <label className="form-label fw-semibold" htmlFor="newPasswordInput">
                New Password
              </label>
              <input
                className="form-control"
                type="password"
                id="newPasswordInput"
                autoComplete="new-password"
                value={passwords.newPassword}
                onChange={(e) => setPasswords({ ...passwords, newPassword: e.target.value })}
              />
            </div>
            <div className="col-md-4">
              <label className="form-label fw-semibold" htmlFor="confirmPasswordInput">
                Confirm Password
              </label>
              <input
                className="form-control"
                type="password"
                id="confirmPasswordInput"
                autoComplete="new-password"
                value={passwords.confirmPassword}
                onChange={(e) => setPasswords({ ...passwords, confirmPassword: e.target.value })}
              />
            </div>
            <div className="col-12 col-md-3 d-grid gap-2 mt-3">
              <Button
                variant="primary"
                className="fw-bold"
                onClick={handleChangePassword}
                disabled={savingPassword}
              >
                {savingPassword ? 'Changing...' : 'Change Password'}
              </Button>
              <Button
                variant="outline-danger"
                className="fw-semibold"
                onClick={() => void handleLogout()}
                icon="bi-box-arrow-right"
                iconClassName="me-2"
              >
                Log out
              </Button>
            </div>
          </div>

          <hr className="my-4" style={{ borderStyle: 'dashed', borderColor: '#d5e2ea' }} />

          <div className="bg-light border rounded-3 p-3 d-flex flex-column flex-md-row justify-content-between align-items-md-center gap-2">
            <div>
              <div className="fw-semibold">Forgot your password?</div>
              <div className="small text-muted">
                Verify your account email with OTP on the dedicated account reset page.
              </div>
            </div>
            <a className="btn btn-outline-secondary fw-semibold" href="/admin/account-password-reset">
              Reset with OTP
            </a>
          </div>
        </section>
      )}
    </>
  )
}
