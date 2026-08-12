import { useState, useEffect, useCallback, useRef, type FormEvent, type DragEvent } from 'react'
import ParkingAssistantChat from '../../components/ParkingAssistantChat'
import NavBar from '../../components/NavBar'
import { useCustomerAuth } from '../../hooks/useCustomerAuth'
import styles from './FeedbackPage.module.css'

/* ── Types ─────────────────────────────────────────────────────────────── */

interface FeedbackResponse {
  success: boolean
  feedbackId?: number
  message?: string
}

interface AlertState {
  type: 'success' | 'danger' | 'warning'
  message: string
}

interface UploadLimits {
  maxSizeMb: number
  maxCount: number
}

/* ── Constants ─────────────────────────────────────────────────────────── */

const NAME_PATTERN = /^[\p{L}]+(?:[\s'.-]+[\p{L}]+)*$/u
const PHONE_PATTERN = /^0\d{8,10}$/
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

const FEEDBACK_TYPES = [
  { value: 'Lost Card', label: 'Lost Parking Card / Ticket' },
  { value: 'Wrong Fee', label: 'Wrong Fee Charged' },
  { value: 'Difficulty Finding Car', label: 'Difficulty Finding My Car' },
  { value: 'Occupied Slot', label: 'My Booked Slot Was Already Occupied' },
  { value: 'Wrong License Plate', label: 'Wrong License Plate on My Booking' },
  { value: 'Wrong Parking Area', label: 'Vehicle Parked in Wrong Zone' },
  { value: 'Expired Parking Time', label: 'Parking Time Expired' },
  { value: 'Damage to Vehicle', label: 'Damage Found on My Vehicle' },
  { value: 'Facility Condition', label: 'Poor Lighting / Cleanliness / Maintenance' },
  { value: 'Staff Conduct', label: 'Staff Behavior (Positive or Negative)' },
  { value: 'Security Issue', label: 'Suspicious Activity / Safety Concern' },
  { value: 'Other', label: 'Other' },
] as const

/* ── Component ─────────────────────────────────────────────────────────── */

export default function CustomerFeedbackPage() {
  const { customer, isAuthenticated, token } = useCustomerAuth()

  /* ── State ───────────────────────────────────────────────────────────── */
  const [customerName, setCustomerName] = useState('')
  const [phone, setPhone] = useState('')
  const [email, setEmail] = useState('')
  const [licensePlate, setLicensePlate] = useState('')
  const [feedbackType, setFeedbackType] = useState('')
  const [content, setContent] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [submitting, setSubmitting] = useState(false)
  const [alert, setAlert] = useState<AlertState | null>(null)
  const [nameError, setNameError] = useState(false)
  const [phoneError, setPhoneError] = useState(false)
  const [emailError, setEmailError] = useState(false)
  const [isDragging, setIsDragging] = useState(false)
  const [uploadLimits, setUploadLimits] = useState<UploadLimits>({ maxSizeMb: 10, maxCount: 5 })

  const fileInputRef = useRef<HTMLInputElement>(null)

  /* ── Fetch upload limits from public config ──────────────────────────── */
  useEffect(() => {
    fetch('/api/v1/config/public')
      .then((res) => res.json())
      .then((cfg: Record<string, string>) => {
        setUploadLimits({
          maxSizeMb: Number(cfg.FEEDBACK_ATTACHMENT_MAX_SIZE_MB) || 10,
          maxCount: Number(cfg.FEEDBACK_ATTACHMENT_MAX_COUNT) || 5,
        })
      })
      .catch(() => {
        // Use defaults if config endpoint fails
      })
  }, [])

  /* ── Autofill for authenticated users ────────────────────────────────── */
  useEffect(() => {
    if (isAuthenticated && customer) {
      setCustomerName(customer.name || '')
      setPhone(customer.phone || '')
      setEmail(customer.email || '')
    }
  }, [isAuthenticated, customer])

  /* ── File handlers ───────────────────────────────────────────────────── */

  const handleFileSelect = useCallback(
    (selected: FileList | null) => {
      if (!selected) return
      const incoming = Array.from(selected).filter(
        (f) => f.type.startsWith('image/') || f.type.startsWith('video/')
      )
      setFiles((prev) => {
        const combined = [...prev, ...incoming].slice(0, uploadLimits.maxCount)
        return combined
      })
    },
    [uploadLimits.maxCount],
  )

  const removeFile = useCallback((index: number) => {
    setFiles((prev) => prev.filter((_, i) => i !== index))
  }, [])

  const onDragOver = useCallback((e: DragEvent) => {
    e.preventDefault()
    setIsDragging(true)
  }, [])

  const onDragLeave = useCallback((e: DragEvent) => {
    e.preventDefault()
    setIsDragging(false)
  }, [])

  const onDrop = useCallback(
    (e: DragEvent) => {
      e.preventDefault()
      setIsDragging(false)
      handleFileSelect(e.dataTransfer.files)
    },
    [handleFileSelect],
  )

  /* ── Submit handler ──────────────────────────────────────────────────── */

  const handleSubmit = useCallback(
    async (e: FormEvent) => {
      e.preventDefault()
      setAlert(null)

      // Guest validation
      if (!isAuthenticated) {
        if (!customerName.trim() || !licensePlate.trim() || !feedbackType || !content.trim()) {
          setAlert({ type: 'warning', message: 'Please fill in all required fields before submitting.' })
          return
        }
        if (!NAME_PATTERN.test(customerName.trim())) {
          setNameError(true)
          setAlert({ type: 'warning', message: 'Full Name must contain only letters, spaces, apostrophes, dots, or hyphens.' })
          return
        }
        if (phone.trim() && !PHONE_PATTERN.test(phone.trim())) {
          setPhoneError(true)
          setAlert({ type: 'warning', message: 'Phone number must start with 0 and contain 9–11 digits.' })
          return
        }
        if (!email.trim()) {
          setAlert({ type: 'warning', message: 'Email is required for guest submissions.' })
          return
        }
        if (!EMAIL_PATTERN.test(email.trim())) {
          setEmailError(true)
          setAlert({ type: 'warning', message: 'Please enter a valid email address.' })
          return
        }
      } else {
        if (!feedbackType || !content.trim()) {
          setAlert({ type: 'warning', message: 'Please select an issue type and provide a description.' })
          return
        }
      }

      // File size validation
      const maxSizeBytes = uploadLimits.maxSizeMb * 1024 * 1024
      const oversized = files.find((f) => f.size > maxSizeBytes)
      if (oversized) {
        setAlert({
          type: 'warning',
          message: `File "${oversized.name}" exceeds the ${uploadLimits.maxSizeMb} MB limit.`,
        })
        return
      }

      setSubmitting(true)

      try {
        const formData = new FormData()

        if (isAuthenticated) {
          formData.append('feedbackType', feedbackType)
          formData.append('content', content.trim())
        } else {
          formData.append('customerName', customerName.trim())
          formData.append('phone', phone.trim())
          formData.append('email', email.trim())
          formData.append('licensePlate', licensePlate.trim())
          formData.append('feedbackType', feedbackType)
          formData.append('content', content.trim())
        }

        files.forEach((file) => formData.append('attachments', file))

        const headers: Record<string, string> = {}
        if (isAuthenticated && token) {
          headers['Authorization'] = `Bearer ${token}`
        }

        const res = await fetch('/api/feedback', {
          method: 'POST',
          headers,
          body: formData,
        })

        const data: FeedbackResponse = await res.json()

        if (res.ok && data.success) {
          setFeedbackType('')
          setContent('')
          setFiles([])
          if (!isAuthenticated) {
            setCustomerName('')
            setPhone('')
            setEmail('')
            setLicensePlate('')
          }
          setAlert({
            type: 'success',
            message: `✓ Your feedback has been submitted (ID #${data.feedbackId}). Our staff will review it shortly.`,
          })
        } else {
          setAlert({
            type: 'danger',
            message: data.message || 'Something went wrong. Please try again.',
          })
        }
      } catch {
        setAlert({
          type: 'danger',
          message: 'Could not connect to the server. Please check your connection and try again.',
        })
      } finally {
        setSubmitting(false)
      }
    },
    [customerName, phone, email, licensePlate, feedbackType, content, files, isAuthenticated, token, uploadLimits],
  )

  /* ── Render ──────────────────────────────────────────────────────────── */

  return (
    <div className={styles.page}>
      <NavBar />
      <ParkingAssistantChat />

      <div className={`sp-route-content ${styles.container}`}>
        {/* Header */}
        <div className="text-center mb-4">
          <div className={styles.headingIcon}>💬</div>
          <h1 className="fw-bold mb-1" style={{ fontSize: '1.7rem', letterSpacing: '-0.02em' }}>
            Submit Feedback
          </h1>
          <p className="text-muted mx-auto" style={{ maxWidth: 300, fontSize: '0.88rem' }}>
            Report a parking issue or share an incident. Our staff will follow up as soon as possible.
          </p>
        </div>

        {/* Alert */}
        {alert && (
          <div className={`alert alert-${alert.type} mb-4`} role="alert" style={{ borderRadius: 12, fontSize: '0.88rem' }}>
            {alert.message}
          </div>
        )}

        {/* Authenticated identity card */}
        {isAuthenticated && customer && (
          <div className={styles.authInfoCard}>
            <span className="fw-semibold">👤 Submitting as:</span>{' '}
            {customer.name || 'Account Holder'}
            {customer.phone && <> &nbsp;|&nbsp; {customer.phone}</>}
            <br />
            <small className="text-muted">{customer.email || ''}</small>
          </div>
        )}

        {/* Feedback form card */}
        <div className={styles.feedbackCard}>
          <form onSubmit={handleSubmit} noValidate>
            {/* Guest fields */}
            {!isAuthenticated && (
              <>
                <div className="row g-3 mb-3">
                  <div className="col-md-6">
                    <label className="form-label fw-semibold" htmlFor="customerName" style={{ fontSize: '0.8rem' }}>
                      Full Name <span className="text-danger">*</span>
                    </label>
                    <input
                      id="customerName"
                      type="text"
                      className={`form-control${nameError ? ' is-invalid' : ''}`}
                      placeholder="e.g. Nguyen Van A"
                      value={customerName}
                      onChange={(e) => { setCustomerName(e.target.value); if (nameError) setNameError(false) }}
                      onBlur={() => {
                        const v = customerName.trim()
                        if (v.length > 0 && !NAME_PATTERN.test(v)) setNameError(true)
                      }}
                      required
                    />
                    {nameError && <div className="invalid-feedback">Name must contain only letters, spaces, apostrophes, dots, or hyphens.</div>}
                  </div>
                  <div className="col-md-6">
                    <label className="form-label fw-semibold" htmlFor="phone" style={{ fontSize: '0.8rem' }}>
                      Phone <span className="text-muted fw-normal">(optional)</span>
                    </label>
                    <input
                      id="phone"
                      type="tel"
                      className={`form-control${phoneError ? ' is-invalid' : ''}`}
                      placeholder="e.g. 0901000001"
                      value={phone}
                      onChange={(e) => { setPhone(e.target.value); if (phoneError) setPhoneError(false) }}
                      onBlur={() => {
                        const v = phone.trim()
                        if (v.length > 0 && !PHONE_PATTERN.test(v)) setPhoneError(true)
                      }}
                    />
                    {phoneError && <div className="invalid-feedback">Phone must start with 0 and contain 9–11 digits.</div>}
                  </div>
                </div>
                <div className="row g-3 mb-3">
                  <div className="col-md-6">
                    <label className="form-label fw-semibold" htmlFor="email" style={{ fontSize: '0.8rem' }}>
                      Email <span className="text-danger">*</span>
                    </label>
                    <input
                      id="email"
                      type="email"
                      className={`form-control${emailError ? ' is-invalid' : ''}`}
                      placeholder="your@email.com"
                      value={email}
                      onChange={(e) => { setEmail(e.target.value); if (emailError) setEmailError(false) }}
                      onBlur={() => {
                        const v = email.trim()
                        if (v.length > 0 && !EMAIL_PATTERN.test(v)) setEmailError(true)
                      }}
                      required
                    />
                    {emailError && <div className="invalid-feedback">Please enter a valid email (e.g. your@email.com).</div>}
                  </div>
                  <div className="col-md-6">
                    <label className="form-label fw-semibold" htmlFor="licensePlate" style={{ fontSize: '0.8rem' }}>
                      License Plate <span className="text-danger">*</span>
                    </label>
                    <input
                      id="licensePlate"
                      type="text"
                      className="form-control"
                      placeholder="e.g. 51A-123.45"
                      value={licensePlate}
                      onChange={(e) => setLicensePlate(e.target.value)}
                      required
                    />
                  </div>
                </div>
              </>
            )}

            {/* Issue type — shown for both flows */}
            <div className="mb-3">
              <label className="form-label fw-semibold" htmlFor="feedbackType" style={{ fontSize: '0.8rem' }}>
                Issue Type <span className="text-danger">*</span>
              </label>
              <select
                id="feedbackType"
                className="form-select"
                value={feedbackType}
                onChange={(e) => setFeedbackType(e.target.value)}
                required
              >
                <option value="" disabled>Select the type of issue...</option>
                {FEEDBACK_TYPES.map((ft) => (
                  <option key={ft.value} value={ft.value}>{ft.label}</option>
                ))}
              </select>
            </div>

            {/* Description */}
            <div className="mb-3">
              <label className="form-label fw-semibold" htmlFor="content" style={{ fontSize: '0.8rem' }}>
                Describe Your Issue <span className="text-danger">*</span>
              </label>
              <textarea
                id="content"
                className="form-control"
                rows={5}
                placeholder="Please describe what happened in as much detail as possible..."
                value={content}
                onChange={(e) => setContent(e.target.value)}
                required
              />
              <div className="text-muted mt-1" style={{ fontSize: '0.75rem' }}>
                The more detail you provide, the easier it is for staff to help you.
              </div>
            </div>

            {/* File upload zone */}
            <div className="mb-4">
              <label className="form-label fw-semibold" style={{ fontSize: '0.8rem' }}>
                📎 Attachments <span className="text-muted fw-normal">(optional, max {uploadLimits.maxCount} files, {uploadLimits.maxSizeMb} MB each)</span>
              </label>
              <div
                className={`${styles.uploadZone} ${isDragging ? styles.uploadZoneDragging : ''}`}
                onDragOver={onDragOver}
                onDragLeave={onDragLeave}
                onDrop={onDrop}
                onClick={() => fileInputRef.current?.click()}
              >
                <div className={styles.uploadZoneContent}>
                  <span style={{ fontSize: '1.2rem' }}>📁</span>
                  <span className="d-block mt-1" style={{ fontSize: '0.8rem' }}>Click or drag files here</span>
                  <small className="text-muted">Images and videos only</small>
                </div>
              </div>
              <input
                ref={fileInputRef}
                type="file"
                multiple
                accept="image/*,video/*"
                style={{ display: 'none' }}
                onChange={(e) => handleFileSelect(e.target.files)}
              />

              {/* Preview grid */}
              {files.length > 0 && (
                <div className={styles.previewGrid}>
                  {files.map((file, idx) => (
                    <div key={`${file.name}-${idx}`} className={styles.previewItem}>
                      {file.type.startsWith('image/') ? (
                        <img
                          src={URL.createObjectURL(file)}
                          alt={file.name}
                          className={styles.previewImage}
                        />
                      ) : (
                        <div className={styles.previewVideo}>🎬</div>
                      )}
                      <button
                        type="button"
                        className={styles.removeBtn}
                        onClick={() => removeFile(idx)}
                        aria-label="Remove file"
                      >
                        ×
                      </button>
                      <small className="d-block text-truncate" style={{ maxWidth: 120, fontSize: '0.7rem' }}>
                        {file.name}
                      </small>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* Submit */}
            <div className="d-flex justify-content-between align-items-center">
              <span className="text-muted" style={{ fontSize: '0.78rem' }}>
                <span className="text-danger">*</span> Required fields
              </span>
              <button type="submit" className={styles.btnSubmit} disabled={submitting}>
                <i className="bi bi-send-fill" />
                {submitting ? 'Submitting...' : 'Submit Feedback'}
              </button>
            </div>
          </form>
        </div>

        {/* Footer note */}
        <div className="text-center mt-4 text-muted" style={{ fontSize: '0.8rem' }}>
          <i className="bi bi-shield-check me-1 text-success" />
          Your information is only used to help resolve your report and will not be shared.
        </div>
      </div>
    </div>
  )
}



