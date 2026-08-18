import { useCallback, useEffect, useState } from 'react'
import { requestJson } from './adminApi'
import { AdminLayout, MessageModal } from './adminShared'
import { useAuth } from '../../hooks/useAuth'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type PricingRule = {
  dayType: string
  description?: string
  firstHourPrice: number | string
  isActive: boolean
  maxDailyPrice: number | string
  nextHourPrice: number | string
  ruleId: number
  vehicleTypeId: number
  vehicleTypeName: string
  startTime?: string
  endTime?: string
  revision?: number
  replacesRuleId?: number | null
}

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const CONFIG_API = '/api/v1/admin/config'
const PRICING_API = '/api/v1/admin/pricing-rules'

// Predefined metadata for configurable system parameters
const PARAMETERS = [
  { key: 'EARLY_CHECK_IN_MINUTES', label: 'Early Check-In Window (Minutes)', description: 'How early a customer can check in before their booked arrival time.', type: 'number' },
  { key: 'FREE_CANCELLATION_MINUTES', label: 'Free Cancellation Window (Minutes)', description: 'Full-refund cancellation allowed up to this many minutes before arrival. After this window, fees may be retained.', type: 'number', min: 0, max: 1440 },
  { key: 'BOOKING_LEAD_MINUTES', label: 'Booking Lead Time (Minutes)', description: 'Minimum minutes before arrival that a booking must be created. The backend enforces this rule.', type: 'number', min: 1, max: 1440 },
  { key: 'BOOKING_UI_BUFFER_MINUTES', label: 'Booking UI Buffer (Minutes)', description: 'Extra minutes added to the booking lead time as a completion buffer shown in the customer UI. The enforced minimum = lead time + buffer.', type: 'number', min: 0, max: 1440 },
  { key: 'BOOKING_TURNAROUND_BUFFER_MINUTES', label: 'Booking Turnaround Buffer (Minutes)', description: 'Minimum gap between consecutive bookings on the same space. Enforced by the backend overlap check to prevent back-to-back bookings.', type: 'number', min: 0, max: 1440 },
  { key: 'CAPACITY_THRESHOLD', label: 'Capacity Warning Threshold (%)', description: 'Percentage at which a zone triggers near-full alerts for staff.', type: 'number' },
  { key: 'CURRENCY_SYMBOL', label: 'Global Currency Format Token', description: 'Currency symbol shown on all prices, invoices, and receipts.', type: 'text' },
  { key: 'GRACE_PERIOD_MINUTES', label: 'Arrival / Checkout Grace Window (Minutes)', description: 'Free minutes after expected departure before overstay penalties start accruing.', type: 'number' },
  { key: 'BILLING_ROUNDING_MINUTES', label: 'Billing Rounding Unit (Minutes)', description: 'Parking duration is rounded up to this billing unit before the first/subsequent-hour tariff is applied.', type: 'number', min: 1, max: 60 },
  { key: 'MAX_OVERDUE_DAYS', label: 'Maximum Overdue Days', description: 'Days a vehicle can stay past departure before being flagged as abandoned.', type: 'number' },
  { key: 'MAX_OVERNIGHT_CHARGE', label: 'Maximum Capped Overnight Flat Fee', description: 'Ceiling on overnight charges — customers are never billed more than this for a single overnight stay.', type: 'money' },
  { key: 'MIN_PARKING_FEE', label: 'Minimum Parking Fee', description: 'Floor price — if the calculated fee is lower, this minimum is charged instead.', type: 'money' },
  { key: 'OVERDUE_FEE_PER_HOUR', label: 'Overdue Fee Per Hour', description: 'Penalty rate per hour added on top of normal pricing after the grace window expires.', type: 'money' },
  { key: 'MAINTENANCE_MODE', label: 'Global Booking Gate Maintenance Lock', description: 'When TRUE, disables all customer-facing booking and shows a maintenance page.', type: 'select' },
  { key: 'VNPAY_REAL_SANDBOX_ENABLED', label: 'Real VNPay Gateway Sandbox Toggle', description: 'FALSE = mock VNPay (no real money). TRUE = real VNPay sandbox with test bank cards.', type: 'select' },
  { key: 'FEEDBACK_ATTACHMENT_MAX_SIZE_MB', label: 'Feedback Attachment Max Size (MB)', description: 'Maximum file size for each image/video uploaded with customer feedback.', type: 'number', min: 1, max: 100 },
  { key: 'FEEDBACK_ATTACHMENT_MAX_COUNT', label: 'Feedback Attachment Max Count', description: 'Maximum number of files a customer can attach to a single feedback submission.', type: 'number', min: 1, max: 20 },
  { key: 'FACE_CAPTURE_ENABLED', label: 'Face Capture Enabled', description: 'Toggles the gate face-capture feature entirely.', type: 'select' },
  { key: 'FACE_CAPTURE_REQUIRED', label: 'Face Capture Required', description: 'When TRUE, a missing face photo blocks check-in until staff visually confirm (manual override).', type: 'select' },
  { key: 'FACE_IMAGE_RETENTION_DAYS', label: 'Face Image Retention (Days)', description: 'Gate face/exit photos are deleted after this many days by the cleanup scheduler.', type: 'number', min: 1, max: 365 },
] as const

/** Formats a numeric string with thousand separators (e.g. "100000" → "100,000"). */
function formatMoneyDisplay(raw: string): string {
  const num = Number(raw)
  if (isNaN(num)) return raw
  return num.toLocaleString('en-US')
}

/** Strips commas and non-numeric chars (except dot/minus) from a money input. */
function parseMoneyInput(value: string): string {
  return value.replace(/[^0-9.-]/g, '')
}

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
  // Array of active pricing rules for different vehicle categories
  // Holds the state for pricing and tracks its changes
  const [pricing, setPricing] = useState<PricingRule[]>([])
  // Loading indicators for system configuration and pricing rule queries
  // Holds the state for configLoading and tracks its changes
  const [configLoading, setConfigLoading] = useState(true)
  // Holds the state for pricingLoading and tracks its changes
  const [pricingLoading, setPricingLoading] = useState(true)
  // Tracks specific key or rule ID currently being persisted to backend
  // Holds the state for savingKey and tracks its changes
  const [savingKey, setSavingKey] = useState('')
  // Holds the state for savingRule and tracks its changes
  const [savingRule, setSavingRule] = useState<number | null>(null)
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

  // Fetches pricing rules defined for vehicle types and day classifications
  const fetchPricing = useCallback(async () => {
    setPricingLoading(true)
    try {
      const rows = await requestJson<PricingRule[]>(PRICING_API)
      setPricing(Array.isArray(rows) ? rows : [])
    } catch (error) {
      showError(error)
    } finally {
      setPricingLoading(false)
    }
  }, [showError])

  // Initial load effect to retrieve configuration and pricing rules
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    void fetchConfig()
    if (!isAdmin) {
      void fetchPricing()
    }
  }, [fetchConfig, fetchPricing, isAdmin])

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
        method: 'POST',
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

  // Modifies a field in local pricing rules state array
  /* ── Event Handler ───────────────────────── */
  // Handles the updateRule action, processes inputs and state
  function updateRule(index: number, field: keyof PricingRule, value: string | boolean) {
    setPricing((rows) =>
      rows.map((row, rowIndex) => (rowIndex === index ? { ...row, [field]: value } : row))
    )
  }

  // Submits updated pricing rule entry to backend API
  /* ── Event Handler ───────────────────────── */
  // Handles the savePricingRule action, processes inputs and state
  async function savePricingRule(index: number) {
    const rule = pricing[index]
    if (!rule) return
    setSavingRule(index)
    try {
      const result = await requestJson<{ revised?: boolean; revision?: number }>(PRICING_API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({
          ruleId: String(rule.ruleId || 0),
          vehicleTypeId: String(rule.vehicleTypeId || 0),
          dayType: rule.dayType,
          firstHourPrice: String(rule.firstHourPrice || 0),
          nextHourPrice: String(rule.nextHourPrice || 0),
          maxDailyPrice: String(rule.maxDailyPrice || 0),
          description: rule.description || '',
          isActive: String(rule.isActive),
        }),
      })
      setAlert({
        message: result.revised
          ? `Pricing revision ${result.revision || ''} created. Existing tickets keep their original price snapshot.`
          : 'Pricing rule status updated successfully.',
        type: 'success',
      })
      await fetchPricing()
    } catch (error) {
      showError(error)
    } finally {
      setSavingRule(null)
    }
  }

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <AdminLayout>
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
                  {parameter.key === 'VNPAY_REAL_SANDBOX_ENABLED' ? (
                    <>
                      <option value="FALSE">FALSE - Use Simulated Mock VNPay</option>
                      <option value="TRUE">TRUE - Use Real VNPay Gateway Sandbox</option>
                    </>
                  ) : parameter.key === 'FACE_CAPTURE_ENABLED' || parameter.key === 'FACE_CAPTURE_REQUIRED' ? (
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
              ) : parameter.type === 'money' ? (
                <input
                  className="form-control"
                  type="text"
                  inputMode="numeric"
                  value={formatMoneyDisplay(config[parameter.key] || '0')}
                  disabled={configLoading || !isAdmin}
                  onChange={(event) =>
                    setConfig((values) => ({ ...values, [parameter.key]: parseMoneyInput(event.target.value) }))
                  }
                />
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

      {!isAdmin && (
        <section className="sp-card p-4 mt-4">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
            <div>
              <h2 className="h5 m-0 fw-bold text-dark">Pricing Rules Management</h2>
              <p className="small text-muted m-0">Update pricing, descriptions, and active status by vehicle type.</p>
            </div>
            <button type="button" className="btn btn-sm sp-btn-teal" onClick={() => void fetchPricing()}>
              <i className="bi bi-arrow-clockwise me-1" />
              Refresh
            </button>
          </div>

          <div className="sp-table-wrap">
            <table className="table table-sm align-middle">
              <thead className="table-light">
                <tr>
                  <th>Vehicle Type</th>
                  <th>Day Type</th>
                  <th>Time Window</th>
                  <th>First Hour</th>
                  <th>Next Hour</th>
                  <th>Max Daily</th>
                  <th>Description</th>
                  <th>Active</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {pricingLoading && (
                  <tr>
                    <td colSpan={9} className="text-muted py-3">
                      Loading pricing rules...
                    </td>
                  </tr>
                )}
                {!pricingLoading && !pricing.length && (
                  <tr>
                    <td colSpan={9} className="text-muted py-3">
                      No pricing rules found.
                    </td>
                  </tr>
                )}
                {!pricingLoading &&
                  pricing.map((rule, index) => (
                    <tr key={`${rule.ruleId}-${rule.vehicleTypeId}-${index}`}>
                      <td>
                        <div className="fw-semibold">{rule.vehicleTypeName}</div>
                        <small className="text-muted">ID {rule.vehicleTypeId}</small>
                      </td>
                      <td>
                        <select
                          className="form-select form-select-sm"
                          value={rule.dayType}
                          onChange={(event) => updateRule(index, 'dayType', event.target.value)}
                        >
                          <option value="All">All</option>
                          <option value="Weekday">Weekday</option>
                          <option value="Weekend">Weekend</option>
                        </select>
                      </td>
                      <td>
                        <span className="badge bg-secondary-subtle text-secondary border px-2 py-1">
                          {rule.startTime && rule.endTime && rule.startTime !== '00:00:00'
                            ? `${rule.startTime.slice(0, 5)} - ${rule.endTime.slice(0, 5)}`
                            : 'All day (24h)'}
                        </span>
                      </td>
                      <td>
                        <input
                          className="form-control form-control-sm"
                          type="text"
                          inputMode="numeric"
                          value={formatMoneyDisplay(String(rule.firstHourPrice ?? 0))}
                          onChange={(event) => updateRule(index, 'firstHourPrice', parseMoneyInput(event.target.value))}
                        />
                      </td>
                      <td>
                        <input
                          className="form-control form-control-sm"
                          type="text"
                          inputMode="numeric"
                          value={formatMoneyDisplay(String(rule.nextHourPrice ?? 0))}
                          onChange={(event) => updateRule(index, 'nextHourPrice', parseMoneyInput(event.target.value))}
                        />
                      </td>
                      <td>
                        <input
                          className="form-control form-control-sm"
                          type="text"
                          inputMode="numeric"
                          value={formatMoneyDisplay(String(rule.maxDailyPrice ?? 0))}
                          onChange={(event) => updateRule(index, 'maxDailyPrice', parseMoneyInput(event.target.value))}
                        />
                      </td>
                      <td>
                        <input
                          className="form-control form-control-sm"
                          maxLength={255}
                          value={rule.description || ''}
                          onChange={(event) => updateRule(index, 'description', event.target.value)}
                        />
                      </td>
                      <td>
                        <select
                          className="form-select form-select-sm"
                          value={String(rule.isActive)}
                          onChange={(event) => updateRule(index, 'isActive', event.target.value === 'true')}
                        >
                          <option value="true">Enabled</option>
                          <option value="false">Disabled</option>
                        </select>
                      </td>
                      <td>
                        <button
                          type="button"
                          className="btn btn-sm sp-btn-teal"
                          disabled={savingRule === index}
                          onClick={() => void savePricingRule(index)}
                        >
                          {savingRule === index ? 'Saving...' : 'Save'}
                        </button>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
        </section>
      )}
    </AdminLayout>
  )
}
