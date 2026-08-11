import { useState, useEffect, useCallback, type FormEvent } from 'react'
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

/* ── Constants ─────────────────────────────────────────────────────────── */

// Regex matching the backend Vietnamese name pattern: Unicode letters, spaces, apostrophes, dots, hyphens
const NAME_PATTERN = /^[\p{L}]+(?:[\s'.-]+[\p{L}]+)*$/u

// Vietnamese phone: starts with 0, 9–11 total digits
const PHONE_PATTERN = /^0\d{8,10}$/

// Basic email format check (only validated when non-empty, since email is optional)
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

// Available category choices for reporting customer feedback or issues
const FEEDBACK_TYPES = [
  { value: 'Lost Card', label: 'Lost Parking Card / Ticket' },
  { value: 'Wrong Fee', label: 'Wrong Fee Charged' },
  { value: 'Difficulty Finding Car', label: 'Difficulty Finding My Car' },
  { value: 'Occupied Slot', label: 'My Booked Slot Was Already Occupied' },
  { value: 'Wrong License Plate', label: 'Wrong License Plate on My Booking' },
  { value: 'Wrong Parking Area', label: 'Vehicle Parked in Wrong Zone' },
  { value: 'Expired Parking Time', label: 'Parking Time Expired' },
  { value: 'Other', label: 'Other' },
] as const

/* ── Component ─────────────────────────────────────────────────────────── */

export default function CustomerFeedbackPage() {
  const { customer, isAuthenticated } = useCustomerAuth()

  /* ── State ───────────────────────────────────────────────────────────── */

  // Holds the customer's full name. Pre-filled for logged-in users, editable.
  const [customerName, setCustomerName] = useState(customer?.name || '')

  // Holds the customer's phone number. Pre-filled for logged-in users, editable.
  const [phone, setPhone] = useState(customer?.phone || '')

  // Holds the customer's email address. Pre-filled for logged-in users, editable.
  const [email, setEmail] = useState(customer?.email || '')

  // Holds the customer's vehicle license plate. Changes on text input.
  const [licensePlate, setLicensePlate] = useState('')

  // Holds the selected feedback category. Changes on dropdown selection.
  const [feedbackType, setFeedbackType] = useState('')

  // Holds the selected issue severity level. Changes on dropdown selection.
  const [severity, setSeverity] = useState('Low')

  // Holds the detailed description of the feedback or issue. Changes on text area input.
  const [content, setContent] = useState('')

  // Controls the loading state of the submit button. Changes during the API request cycle.
  const [submitting, setSubmitting] = useState(false)

  // Holds the state for the notification banner (type and message). Changes on validation errors or API responses.
  const [alert, setAlert] = useState<AlertState | null>(null)

  // Tracks whether the customer name field has a format error (digits/symbols).
  const [nameError, setNameError] = useState(false)

  // Tracks whether the phone field has a format error.
  const [phoneError, setPhoneError] = useState(false)

  // Tracks whether the email field has a format error.
  const [emailError, setEmailError] = useState(false)

  // Autofill user contact details if customer logs in or profile becomes available
  useEffect(() => {
    if (isAuthenticated && customer) {
      if (customer.name && !customerName) setCustomerName(customer.name)
      if (customer.phone && !phone) setPhone(customer.phone)
      if (customer.email && !email) setEmail(customer.email)
    }
  }, [isAuthenticated, customer])

  /* ── Handlers ────────────────────────────────────────────────────────── */

  /**
   * Validates form input fields and posts feedback submission to the backend endpoint.
   * Clears alerts, validates required fields, triggers the API call, and handles success or error responses.
   * Resets the form fields upon successful submission.
   */
  const handleSubmit = useCallback(
    async (e: FormEvent) => {
      e.preventDefault()

      // Client-side field completeness verification
      if (!customerName.trim() || !phone.trim() || !licensePlate.trim() || !feedbackType || !content.trim()) {
        setAlert({ type: 'warning', message: 'Please fill in all required fields before submitting.' })
        return
      }

      // Validate that customer name contains only letters, spaces, apostrophes, dots, hyphens
      if (!NAME_PATTERN.test(customerName.trim())) {
        setNameError(true)
        setAlert({ type: 'warning', message: 'Full Name must contain only letters, spaces, apostrophes, dots, or hyphens.' })
        return
      }

      // Validate phone number format (Vietnamese: starts with 0, 9–11 digits)
      if (!PHONE_PATTERN.test(phone.trim())) {
        setPhoneError(true)
        setAlert({ type: 'warning', message: 'Phone number must start with 0 and contain 9–11 digits.' })
        return
      }

      // Validate email format when provided (email is optional)
      if (email.trim() && !EMAIL_PATTERN.test(email.trim())) {
        setEmailError(true)
        setAlert({ type: 'warning', message: 'Please enter a valid email address (e.g. your@email.com).' })
        return
      }

      setAlert(null)
      setSubmitting(true)

      try {
        const body = new URLSearchParams()
        body.append('customerName', customerName.trim())
        body.append('phone', phone.trim())
        body.append('email', email.trim())
        body.append('licensePlate', licensePlate.trim())
        body.append('feedbackType', feedbackType)
        body.append('severity', severity)
        body.append('content', content.trim())

        // Link this feedback to the logged-in customer account when available
        if (isAuthenticated && customer) {
          body.append('customerId', String(customer.customerId))
        }

        const res = await fetch('/api/feedback', {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
          body: body.toString(),
        })

        const data: FeedbackResponse = await res.json()

        if (res.ok && data.success) {
          // Reset form fields on successful submission
          setCustomerName('')
          setPhone('')
          setEmail('')
          setLicensePlate('')
          setFeedbackType('')
          setSeverity('Low')
          setContent('')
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
    [customerName, phone, email, licensePlate, feedbackType, content],
  )

  /* ── Render ──────────────────────────────────────────────────────────── */

  return (
    <div className={styles.page}>
      {/* Renders the top navigation bar */}
      <NavBar />
      
      {/* Renders the floating parking assistant chat widget */}
      <ParkingAssistantChat />

      <div className={`sp-route-content ${styles.container}`}>
        {/* Renders the page header section */}
        <div className="text-center mb-4">
          <div className={styles.headingIcon}>💬</div>
          <h1 className="fw-bold mb-1" style={{ fontSize: '1.7rem', letterSpacing: '-0.02em' }}>
            Submit Feedback
          </h1>
          <p className="text-muted mx-auto" style={{ maxWidth: 300, fontSize: '0.88rem' }}>
            Report a parking issue or share an incident. Our staff will follow up as soon as possible.
          </p>
        </div>

        {/* Conditionally renders the alert notification banner based on state */}
        {alert && (
          <div
            className={`alert alert-${alert.type} mb-4`}
            role="alert"
            style={{ borderRadius: 12, fontSize: '0.88rem' }}
          >
            {alert.message}
          </div>
        )}

        {/* Renders the main feedback form card */}
        <div className={styles.feedbackCard}>
          <form onSubmit={handleSubmit} noValidate>
            {/* Renders customer personal and contact information inputs */}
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
                  onChange={(e) => {
                    setCustomerName(e.target.value)
                    if (nameError) setNameError(false)
                  }}
                  onBlur={() => {
                    const v = customerName.trim()
                    if (v.length > 0 && !NAME_PATTERN.test(v)) setNameError(true)
                  }}
                  required
                />
                {nameError && (
                  <div className="invalid-feedback">Name must contain only letters, spaces, apostrophes, dots, or hyphens.</div>
                )}
              </div>

              <div className="col-md-6">
                <label className="form-label fw-semibold" htmlFor="phone" style={{ fontSize: '0.8rem' }}>
                  Phone Number <span className="text-danger">*</span>
                </label>
                <input
                  id="phone"
                  type="tel"
                  className={`form-control${phoneError ? ' is-invalid' : ''}`}
                  placeholder="e.g. 0901000001"
                  value={phone}
                  onChange={(e) => {
                    setPhone(e.target.value)
                    if (phoneError) setPhoneError(false)
                  }}
                  onBlur={() => {
                    const v = phone.trim()
                    if (v.length > 0 && !PHONE_PATTERN.test(v)) setPhoneError(true)
                  }}
                  required
                />
                {phoneError && (
                  <div className="invalid-feedback">Phone must start with 0 and contain 9–11 digits.</div>
                )}
              </div>
            </div>

            {/* Renders optional email and required license plate inputs */}
            <div className="row g-3 mb-3">
              <div className="col-md-6">
                <label className="form-label fw-semibold" htmlFor="email" style={{ fontSize: '0.8rem' }}>
                  Email <span className="text-muted fw-normal">(optional)</span>
                </label>
                <input
                  id="email"
                  type="email"
                  className={`form-control${emailError ? ' is-invalid' : ''}`}
                  placeholder="your@email.com"
                  value={email}
                  onChange={(e) => {
                    setEmail(e.target.value)
                    if (emailError) setEmailError(false)
                  }}
                  onBlur={() => {
                    const v = email.trim()
                    if (v.length > 0 && !EMAIL_PATTERN.test(v)) setEmailError(true)
                  }}
                />
                {emailError && (
                  <div className="invalid-feedback">Please enter a valid email (e.g. your@email.com).</div>
                )}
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

            {/* Renders the issue categorization and severity dropdown selections */}
            <div className="row g-3 mb-3">
              <div className="col-md-7">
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
                  <option value="" disabled>
                    Select the type of issue...
                  </option>
                  {FEEDBACK_TYPES.map((ft) => (
                    <option key={ft.value} value={ft.value}>
                      {ft.label}
                    </option>
                  ))}
                </select>
              </div>
              <div className="col-md-5">
                <label className="form-label fw-semibold" htmlFor="severity" style={{ fontSize: '0.8rem' }}>
                  Severity Level <span className="text-danger">*</span>
                </label>
                <select
                  id="severity"
                  className="form-select"
                  value={severity}
                  onChange={(e) => setSeverity(e.target.value)}
                >
                  <option value="Low">Low (Minor issue)</option>
                  <option value="Medium">Medium (Standard)</option>
                  <option value="High">High (Urgent)</option>
                  <option value="Critical">Critical (Immediate)</option>
                </select>
              </div>
            </div>

            {/* Renders the detailed description text area */}
            <div className="mb-4">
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

            {/* Renders form actions and the submit button */}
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

        {/* Renders a confidentiality note at the bottom of the form */}
        <div className="text-center mt-4 text-muted" style={{ fontSize: '0.8rem' }}>
          <i className="bi bi-shield-check me-1 text-success" />
          Your information is only used to help resolve your report and will not be shared.
        </div>
      </div>
    </div>
  )
}


