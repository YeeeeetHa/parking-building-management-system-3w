import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { ENDPOINTS } from '../../api/endpoints'
import { setOwnerProfileCompleted, useAuth } from '../../hooks/useAuth'
import { apiUrl, requestJson } from '../admin/adminApi'
import type { AccountSummary } from '../../types/parkingPlot'
import styles from './OwnerPortal.module.css'

interface OwnerProfileResponse {
  success: boolean
  account: AccountSummary
  profileCompleted: boolean
  missingFields?: string[]
}

export default function OwnerAccountSetupPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const { refreshAuth } = useAuth()

  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [uploadingAvatar, setUploadingAvatar] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})

  const [name, setName] = useState('')
  const [phone, setPhone] = useState('')
  const [businessName, setBusinessName] = useState('')
  const [identityCard, setIdentityCard] = useState('')
  const [address, setAddress] = useState('')
  const [supportEmail, setSupportEmail] = useState('')
  const [description, setDescription] = useState('')
  const [profilePicture, setProfilePicture] = useState('')
  const [avatarHint, setAvatarHint] = useState('Allowed: jpg, jpeg, png, webp')

  useEffect(() => {
    let active = true
    async function load() {
      setLoading(true)
      try {
        const [profileRes, cfgRes] = await Promise.all([
          requestJson<OwnerProfileResponse>(ENDPOINTS.owner.profile),
          fetch(apiUrl(ENDPOINTS.public.config)).then((r) => r.json()).catch(() => ({})),
        ])
        if (!active) return
        const acc = profileRes.account
        if (acc) {
          setName(acc.name || '')
          setPhone(acc.phone || '')
          setBusinessName(acc.businessName || '')
          setIdentityCard(acc.identityCard || '')
          setAddress(acc.address || '')
          setSupportEmail(acc.supportEmail || '')
          setDescription(acc.description || '')
          setProfilePicture(acc.profilePicture || '')
        }
        if (cfgRes?.PROFILE_IMAGE_ALLOWED_TYPES && cfgRes?.PROFILE_IMAGE_MAX_SIZE_MB) {
          setAvatarHint(
            `Allowed: ${cfgRes.PROFILE_IMAGE_ALLOWED_TYPES} (max ${cfgRes.PROFILE_IMAGE_MAX_SIZE_MB} MB)`
          )
        }
      } catch (err: any) {
        if (active) setError(err?.message || 'Unable to load owner profile.')
      } finally {
        if (active) setLoading(false)
      }
    }
    void load()
    return () => {
      active = false
    }
  }, [])

  const handleAvatarChange = async (file: File | null) => {
    if (!file) return
    setError('')
    setSuccess('')
    setUploadingAvatar(true)
    try {
      const formData = new FormData()
      formData.append('file', file)
      const data = await requestJson<{ success: boolean; profilePicture: string; account?: AccountSummary }>(
        ENDPOINTS.me.profilePicture,
        {
          method: 'POST',
          body: formData,
        }
      )
      setProfilePicture(data.profilePicture || '')
      if (data.account) {
        setOwnerProfileCompleted(Boolean(data.account.profileCompleted), data.account)
        refreshAuth()
      }
      setSuccess('Profile picture updated.')
    } catch (err: any) {
      setError(err?.message || 'Failed to upload profile picture.')
    } finally {
      setUploadingAvatar(false)
    }
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    setError('')
    setSuccess('')
    setFieldErrors({})
    setSaving(true)

    try {
      const res = await fetch(apiUrl(ENDPOINTS.owner.profile), {
        method: 'PUT',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          name: name.trim(),
          phone: phone.trim(),
          businessName: businessName.trim(),
          identityCard: identityCard.trim(),
          address: address.trim(),
          supportEmail: supportEmail.trim() || null,
          description: description.trim() || null,
        }),
      })
      const data = await res.json().catch(() => ({}))
      if (!res.ok || !data.success) {
        if (data.fieldErrors && typeof data.fieldErrors === 'object') {
          setFieldErrors(data.fieldErrors as Record<string, string>)
        }
        throw new Error(data.message || 'Please check the highlighted profile fields.')
      }

      setOwnerProfileCompleted(true, data.account as AccountSummary)
      refreshAuth()
      setSuccess('Owner business profile saved! You can now create and publish parking plots.')

      const nextPath = searchParams.get('next')
      window.setTimeout(() => {
        navigate(nextPath && nextPath.startsWith('/owner') ? nextPath : '/owner/dashboard', {
          replace: true,
        })
      }, 650)
    } catch (err: any) {
      setError(err?.message || 'Could not update owner profile.')
    } finally {
      setSaving(false)
    }
  }

  if (loading) {
    return (
      <div className="text-center py-5">
        <div className="spinner-border text-success" role="status" />
        <p className="text-muted mt-2 mb-0">Loading owner profile setup...</p>
      </div>
    )
  }

  return (
    <div className={styles.surfaceCard}>
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4 pb-3 border-bottom">
        <div>
          <h2 className="fw-bold mb-1" style={{ fontSize: '1.35rem' }}>
            Parking Owner Business Setup
          </h2>
          <p className="text-muted small mb-0">
            Provide your verified operator and contact information so drivers can trust and reach your facilities.
          </p>
        </div>

        <div className="d-flex align-items-center gap-3">
          {profilePicture ? (
            <img
              src={apiUrl(profilePicture)}
              alt={name || 'Owner'}
              style={{ width: 54, height: 54, borderRadius: '50%', objectFit: 'cover', border: '2px solid var(--sp-line)' }}
            />
          ) : (
            <div
              className="d-inline-flex align-items-center justify-content-center rounded-circle bg-success-subtle text-success fw-bold"
              style={{ width: 54, height: 54, fontSize: '1.25rem' }}
            >
              {(name || 'O').charAt(0).toUpperCase()}
            </div>
          )}
          <div>
            <label className="btn btn-sm btn-outline-success fw-semibold mb-1" style={{ cursor: 'pointer' }}>
              <i className="bi bi-camera me-1" />
              {uploadingAvatar ? 'Uploading...' : 'Upload Photo'}
              <input
                type="file"
                accept="image/*"
                className="d-none"
                disabled={uploadingAvatar}
                onChange={(e) => void handleAvatarChange(e.target.files?.[0] || null)}
              />
            </label>
            <div className="text-muted" style={{ fontSize: '0.72rem' }}>
              {avatarHint}
            </div>
          </div>
        </div>
      </div>

      {error && (
        <div className="alert alert-danger py-2 small" role="alert">
          {error}
        </div>
      )}
      {success && (
        <div className="alert alert-success py-2 small" role="alert">
          {success}
        </div>
      )}

      <form onSubmit={handleSubmit}>
        <div className="row g-3">
          <div className="col-md-6">
            <label htmlFor="ownerName" className="form-label fw-semibold">
              Full Name <span className="text-danger">*</span>
            </label>
            <input
              id="ownerName"
              type="text"
              className={`form-control ${fieldErrors.name ? 'is-invalid' : ''}`}
              value={name}
              onChange={(e) => setName(e.target.value)}
              required
            />
            {fieldErrors.name && <div className="invalid-feedback">{fieldErrors.name}</div>}
          </div>

          <div className="col-md-6">
            <label htmlFor="ownerPhone" className="form-label fw-semibold">
              Phone Number <span className="text-danger">*</span>
            </label>
            <input
              id="ownerPhone"
              type="text"
              className={`form-control ${fieldErrors.phone ? 'is-invalid' : ''}`}
              placeholder="e.g. 0901234567"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              required
            />
            {fieldErrors.phone && <div className="invalid-feedback">{fieldErrors.phone}</div>}
          </div>

          <div className="col-md-6">
            <label htmlFor="ownerBusinessName" className="form-label fw-semibold">
              Business / Garage Brand Name <span className="text-danger">*</span>
            </label>
            <input
              id="ownerBusinessName"
              type="text"
              className={`form-control ${fieldErrors.businessName ? 'is-invalid' : ''}`}
              placeholder="e.g. Saigon Center Parking Co."
              value={businessName}
              onChange={(e) => setBusinessName(e.target.value)}
              required
            />
            {fieldErrors.businessName && <div className="invalid-feedback">{fieldErrors.businessName}</div>}
          </div>

          <div className="col-md-6">
            <label htmlFor="ownerIdentityCard" className="form-label fw-semibold">
              Citizen ID / Business Registration ID <span className="text-danger">*</span>
            </label>
            <input
              id="ownerIdentityCard"
              type="text"
              className={`form-control ${fieldErrors.identityCard ? 'is-invalid' : ''}`}
              placeholder="9-30 alphanumeric characters"
              value={identityCard}
              onChange={(e) => setIdentityCard(e.target.value)}
              required
            />
            {fieldErrors.identityCard && <div className="invalid-feedback">{fieldErrors.identityCard}</div>}
          </div>

          <div className="col-md-8">
            <label htmlFor="ownerAddress" className="form-label fw-semibold">
              Head Office / Primary Address <span className="text-danger">*</span>
            </label>
            <input
              id="ownerAddress"
              type="text"
              className={`form-control ${fieldErrors.address ? 'is-invalid' : ''}`}
              placeholder="Street, Ward/District, City"
              value={address}
              onChange={(e) => setAddress(e.target.value)}
              required
            />
            {fieldErrors.address && <div className="invalid-feedback">{fieldErrors.address}</div>}
          </div>

          <div className="col-md-4">
            <label htmlFor="ownerSupportEmail" className="form-label fw-semibold">
              Public Support Email
            </label>
            <input
              id="ownerSupportEmail"
              type="email"
              className={`form-control ${fieldErrors.supportEmail ? 'is-invalid' : ''}`}
              placeholder="support@company.vn"
              value={supportEmail}
              onChange={(e) => setSupportEmail(e.target.value)}
            />
            {fieldErrors.supportEmail && <div className="invalid-feedback">{fieldErrors.supportEmail}</div>}
          </div>

          <div className="col-12">
            <label htmlFor="ownerDescription" className="form-label fw-semibold">
              Business Overview (Optional)
            </label>
            <textarea
              id="ownerDescription"
              rows={3}
              maxLength={500}
              className={`form-control ${fieldErrors.description ? 'is-invalid' : ''}`}
              placeholder="Describe your parking network, security standards, or accepted payment methods..."
              value={description}
              onChange={(e) => setDescription(e.target.value)}
            />
            <div className="form-text">{description.length}/500 characters</div>
          </div>
        </div>

        <div className="d-flex justify-content-end gap-2 mt-4 pt-3 border-top">
          <button type="submit" className="btn btn-success fw-bold px-4" disabled={saving}>
            {saving ? 'Saving Setup...' : 'Save & Continue'}
          </button>
        </div>
      </form>
    </div>
  )
}
