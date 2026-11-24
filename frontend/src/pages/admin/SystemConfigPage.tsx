import { useCallback, useEffect, useState } from 'react'
import { requestJson } from './adminApi'
import { ENDPOINTS } from '../../api/endpoints'
import { MessageModal } from './adminShared'
import { useAuth } from '../../hooks/useAuth'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const CONFIG_API = ENDPOINTS.systemConfig

// Predefined metadata for configurable system parameters
const PARAMETERS = [
  { key: 'EARLY_CHECK_IN_MINUTES', label: 'Early Check-In Window (Minutes)', description: 'Check-in opens this many minutes before the booked arrival time (for example, 30 means arrival minus 30 minutes).', type: 'number' },
  { key: 'BOOKING_LEAD_MINUTES', label: 'Booking Lead Time (Minutes)', description: 'Minimum minutes before arrival that a booking must be created. The backend enforces this rule.', type: 'number', min: 1, max: 1440 },
  { key: 'BOOKING_UI_BUFFER_MINUTES', label: 'Booking UI Buffer (Minutes)', description: 'Completion buffer shown in the customer UI. This buffer is already included inside the configured booking lead time.', type: 'number', min: 0, max: 1440 },
  { key: 'BOOKING_TURNAROUND_BUFFER_MINUTES', label: 'Booking Turnaround Buffer (Minutes)', description: 'Minimum gap between consecutive bookings on the same space. Enforced by the backend overlap check to prevent back-to-back bookings.', type: 'number', min: 0, max: 1440 },
  { key: 'CAPACITY_THRESHOLD', label: 'Capacity Warning Threshold (%)', description: 'Percentage at which a zone triggers near-full alerts for staff.', type: 'number' },
  { key: 'GRACE_PERIOD_MINUTES', label: 'Arrival / Checkout Grace Window (Minutes)', description: 'Time of allowed late Check-in and Check-out (Minutes)', type: 'number' },
  { key: 'MAX_OVERDUE_DAYS', label: 'Maximum Overdue Days', description: 'Days a vehicle can stay past departure before being flagged as abandoned.', type: 'number' },
  { key: 'MAINTENANCE_MODE', label: 'Global Booking Gate Maintenance Lock', description: 'When TRUE, disables all customer-facing booking and shows a maintenance page.', type: 'select' },
  { key: 'FEEDBACK_ATTACHMENT_MAX_SIZE_MB', label: 'Feedback Attachment Max Size (MB)', description: 'Maximum file size for each image/video uploaded with customer feedback.', type: 'number', min: 1, max: 100 },
  { key: 'FEEDBACK_ATTACHMENT_MAX_COUNT', label: 'Feedback Attachment Max Count', description: 'Maximum number of files a customer can attach to a single feedback submission.', type: 'number', min: 1, max: 20 },
  { key: 'FACE_CAPTURE_ENABLED', label: 'Face Capture Enabled', description: 'Toggles the gate face-capture feature entirely.', type: 'select' },
  { key: 'FACE_CAPTURE_REQUIRED', label: 'Face Capture Required', description: 'When TRUE, a missing face photo blocks check-in until staff visually confirm (manual override).', type: 'select' },
  { key: 'FACE_IMAGE_RETENTION_DAYS', label: 'Face Image Retention (Days)', description: 'Gate face/exit photos are deleted after this many days by the cleanup scheduler.', type: 'number', min: 1, max: 365 },
] as const

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the AdminSystemConfigPage component, managing its local state and rendering
export default function AdminSystemConfigPage() {
  const { role } = useAuth()
  const isAdmin = role === 'admin'

  /* ── State Initialization ───────────────────────────────────────────────── */

  // Key-value store for global operational system settings
  // Holds the state for config and tracks its changes
  const [config, setConfig] = useState<Record<string, string>>({})
  // Loading indicator for system configuration query
  // Holds the state for configLoading and tracks its changes
  const [configLoading, setConfigLoading] = useState(true)
  // Tracks specific key currently being persisted to backend
  // Holds the state for savingKey and tracks its changes
  const [savingKey, setSavingKey] = useState('')
  // Alert message banner state
  // Holds the state for alert and tracks its changes
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })

  // Error handler wrapper for updating alert state
  const showError = useCallback((error: unknown) => {
    setAlert({
      message: error instanceof Error ? error.message : 'Request failed.',
      type: 'danger',
    })
  }, [])

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Fetches current system configuration settings from administrative API
  const fetchConfig = useCallback(async () => {
    setConfigLoading(true)
    try {
      const values = await requestJson<Record<string, unknown>>(CONFIG_API)
      setConfig(
        Object.fromEntries(
          Object.entries(values).map(([key, value]) => [key, String(value ?? '')])
        )
      )
    } catch (error) {
      showError(error)
    } finally {
      setConfigLoading(false)
    }
  }, [showError])

  // Initial load effect to retrieve configuration
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    void fetchConfig()
  }, [fetchConfig])

  // Auto-dismiss alert notification after 4 seconds
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => {
      setAlert((value) => ({ ...value, message: '' }))
    }, 4000)
    /* ── Render ───────────────────────── */
    // Renders the user interface and passes down props
    return () => window.clearTimeout(timer)
  }, [alert.message])

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  // Persists updated key-value system configuration setting to backend API
  /* ── Event Handler ───────────────────────── */
  // Handles the saveParameter action, processes inputs and state
  async function saveParameter(key: string) {
    setSavingKey(key)
    try {
      await requestJson(CONFIG_API, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ key, value: config[key] || '' }),
      })
      setAlert({ message: 'System property updated successfully.', type: 'success' })
    } catch (error) {
      showError(error)
    } finally {
      setSavingKey('')
    }
  }

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <>
      <header className="sp-page-header">
        <div>
          <h1>Global Operations Parameter Control</h1>
          <p>Modify active metric thresholds and operational ceilings used by the parking system.</p>
        </div>
      </header>

      {!isAdmin && (
        <div className="alert alert-info py-2 px-3 mb-3 d-flex align-items-center gap-2" role="alert">
          <i className="bi bi-info-circle-fill" />
          <span>You have read-only access to these settings. Modifications require the Administrator role.</span>
        </div>
      )}

      {alert.message && (
        <MessageModal
          message={alert.message}
          type={alert.type}
          onClose={() => setAlert({ message: '', type: 'success' })}
        />
      )}

      <section className="sp-card p-4 d-flex flex-column gap-4 mt-3">
        {PARAMETERS.map((parameter, index) => (
          <div
            key={parameter.key}
            className={`row align-items-center pb-3 text-dark${
              index < PARAMETERS.length - 1 ? ' border-bottom' : ''
            }`}
          >
            <div className="col-md-6">
              <h2 className="h6 m-0 fw-bold">{parameter.label}</h2>
              <p className="small text-muted m-0">{parameter.description}</p>
            </div>
            <div className="col-md-4 mt-2 mt-md-0">
              {parameter.type === 'select' ? (
                <select
                  className="form-select"
                  value={config[parameter.key] || 'FALSE'}
                  disabled={configLoading || !isAdmin}
                  onChange={(event) =>
                    setConfig((values) => ({ ...values, [parameter.key]: event.target.value }))
                  }
                >
                  {parameter.key === 'FACE_CAPTURE_ENABLED' || parameter.key === 'FACE_CAPTURE_REQUIRED' ? (
                    <>
                      <option value="true">TRUE - Enabled</option>
                      <option value="false">FALSE - Disabled</option>
                    </>
                  ) : (
                    <>
                      <option value="TRUE">TRUE - System Lock Enabled</option>
                      <option value="FALSE">FALSE - Portal Operations Active</option>
                    </>
                  )}
                </select>
              ) : (
                <input
                  className="form-control"
                  type={parameter.type}
                  value={config[parameter.key] || ''}
                  min={'min' in parameter ? (parameter.min as number | string | undefined) : undefined}
                  max={'max' in parameter ? (parameter.max as number | string | undefined) : undefined}
                  step={'step' in parameter ? (parameter.step as number | string | undefined) : undefined}
                  disabled={configLoading || !isAdmin}
                  onChange={(event) =>
                    setConfig((values) => ({ ...values, [parameter.key]: event.target.value }))
                  }
                />
              )}
            </div>
            <div className="col-md-2 mt-2 mt-md-0">
              <button
                type="button"
                className="btn btn-sm sp-btn-teal w-100"
                disabled={configLoading || savingKey === parameter.key || !isAdmin}
                onClick={() => void saveParameter(parameter.key)}
              >
                {savingKey === parameter.key ? 'Saving...' : 'Save'}
              </button>
            </div>
          </div>
        ))}
      </section>
    </>
  )
}
