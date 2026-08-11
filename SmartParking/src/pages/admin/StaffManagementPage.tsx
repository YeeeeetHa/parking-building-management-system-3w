import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { formatDate, requestJson, titleCase } from './adminApi'
import { AdminLayout, Alert, Modal, ModalFooter, ModalHeader } from './adminShared'

/* ── Types & Constants ──────────────────────────────────────────────────── */

type Staff = {
  create_at?: string
  email: string
  name: string
  phone?: string
  role: string
  staff_id: number
  status: string
}

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const STAFF_API = '/api/v1/staff'
const ROLES = ['admin', 'manager', 'staff', 'attendant']

/* ── Component Definition ───────────────────────────────────────────────── */

/* ── Component Definition ───────────────────────── */
// Defines the AdminStaffManagementPage component, managing its local state and rendering
export default function AdminStaffManagementPage() {
  /* ── State Initialization ───────────────────────────────────────────────── */

  // Staff account collection fetched from backend
  // Holds the state for staff and tracks its changes
  const [staff, setStaff] = useState<Staff[]>([])
  // Search query filter input value
  // Holds the state for search and tracks its changes
  const [search, setSearch] = useState('')
  // Loading indicator for staff table requests
  // Holds the state for loading and tracks its changes
  const [loading, setLoading] = useState(true)
  // Global alert message container state
  // Holds the state for alert and tracks its changes
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })
  // Modal visibility state for adding new staff
  // Holds the state for addOpen and tracks its changes
  const [addOpen, setAddOpen] = useState(false)
  // Selected staff record for editing modal
  // Holds the state for editing and tracks its changes
  const [editing, setEditing] = useState<Staff | null>(null)
  // Submission indicator state for modal forms
  // Holds the state for submitting and tracks its changes
  const [submitting, setSubmitting] = useState(false)
  // Per-field validation error messages for the Add Staff form
  const [addErrors, setAddErrors] = useState<Record<string, string>>({})
  // Per-field validation error messages for the Edit Staff form
  const [editErrors, setEditErrors] = useState<Record<string, string>>({})

  // Helper callback for displaying alert notifications
  const showAlert = useCallback(
    (message: string, type: AlertState['type']) => setAlert({ message, type }),
    []
  )

  /* ── Data Fetching Hooks & Side Effects ─────────────────────────────────── */

  // Automatically clears alert message after 3.6 seconds
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((value) => ({ ...value, message: '' })), 3600)
    /* ── Render ───────────────────────── */
    // Renders the user interface and passes down props
    return () => window.clearTimeout(timer)
  }, [alert.message])

  // Fetches list of staff members from API endpoint
  const loadStaff = useCallback(
    async (silent = false) => {
      if (!silent) setLoading(true)
      try {
        const rows = await requestJson<Staff[]>(STAFF_API)
        setStaff(Array.isArray(rows) ? rows : [])
      } catch (error) {
        showAlert(
          error instanceof Error ? error.message : 'Could not load staff.',
          'danger'
        )
      } finally {
        setLoading(false)
      }
    },
    [showAlert]
  )

  // Initial load trigger to fetch staff accounts
  /* ── Effect Hook ───────────────────────── */
  // Triggers on dependency changes to perform component side effects
  useEffect(() => {
    void loadStaff()
  }, [loadStaff])

  /* ── Computed Properties ────────────────────────────────────────────────── */

  // Filters staff records based on search query matching name, email, phone, role, or status
  const filtered = useMemo(() => {
    const query = search.trim().toLowerCase()
    return query
      ? staff.filter((row) =>
          [row.name, row.email, row.phone, row.role, row.status].some((value) =>
            String(value || '').toLowerCase().includes(query)
          )
        )
      : staff
  }, [search, staff])

  // Count of staff accounts currently marked active
  const activeCount = staff.filter((row) => row.status.toLowerCase() === 'active').length

  /* ── Helper Functions & Event Handlers ──────────────────────────────────── */

  /**
   * Validates staff form fields against business rules.
   *
   * @param fields the raw form values
   * @returns a map of field-name → error message (empty when valid)
   */
  function validateStaffForm(fields: Record<string, string>): Record<string, string> {
    const errors: Record<string, string> = {}

    // Name: only letters and spaces, at least 2 characters
    const name = (fields.name || '').trim()
    if (!name) {
      errors.name = 'Name is required.'
    } else if (name.length < 2) {
      errors.name = 'Name must be at least 2 characters.'
    } else if (!/^[A-Za-zÀ-ỹ\s]+$/.test(name)) {
      errors.name = 'Name may only contain letters and spaces.'
    }

    // Phone: 10-11 digits only (optional)
    const phone = (fields.phone || '').trim()
    if (phone && !/^\d{10,11}$/.test(phone)) {
      errors.phone = 'Phone must be 10 or 11 digits.'
    }

    // Email: required, valid format
    const email = (fields.email || '').trim()
    if (!email) {
      errors.email = 'Email is required.'
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      errors.email = 'Please enter a valid email address.'
    }

    return errors
  }

  // Submits payload to create a new staff account
  /* ── Event Handler ───────────────────────── */
  // Handles the createStaff action, processes inputs and state
  async function createStaff(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const fields = Object.fromEntries(new FormData(form).entries()) as Record<string, string>
    const errors = validateStaffForm(fields)
    setAddErrors(errors)
    if (Object.keys(errors).length > 0) return
    setSubmitting(true)
    try {
      await requestJson(STAFF_API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams(fields),
      })
      form.reset()
      setAddOpen(false)
      await loadStaff(true)
      showAlert('Staff account created successfully.', 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : 'Could not create staff.',
        'danger'
      )
    } finally {
      setSubmitting(false)
    }
  }

  // Submits updated information for an existing staff member
  /* ── Event Handler ───────────────────────── */
  // Handles the updateStaff action, processes inputs and state
  async function updateStaff(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!editing) return
    const values = Object.fromEntries(new FormData(event.currentTarget).entries()) as Record<string, string>
    const errors = validateStaffForm(values)
    setEditErrors(errors)
    if (Object.keys(errors).length > 0) return
    setSubmitting(true)
    try {
      await requestJson(STAFF_API, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(values),
      })
      setEditing(null)
      await loadStaff(true)
      showAlert('Staff information updated.', 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : 'Could not update staff.',
        'danger'
      )
    } finally {
      setSubmitting(false)
    }
  }

  // Toggles lock/unlock status of a staff member account
  /* ── Event Handler ───────────────────────── */
  // Handles the toggleLock action, processes inputs and state
  async function toggleLock(row: Staff) {
    const action = row.status.toLowerCase() === 'active' ? 'lock' : 'unlock'
    if (!window.confirm(`Are you sure you want to ${action} this account?`)) return
    try {
      await requestJson(`${STAFF_API}/lock`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ staff_id: String(row.staff_id), action }),
      })
      await loadStaff(true)
      showAlert(`Staff account ${action}ed.`, 'success')
    } catch (error) {
      showAlert(
        error instanceof Error ? error.message : `Could not ${action} staff.`,
        'danger'
      )
    }
  }

  // Updates role assigned to a staff member with optimistic state update
  /* ── Event Handler ───────────────────────── */
  // Handles the changeRole action, processes inputs and state
  async function changeRole(row: Staff, role: string) {
    const previous = row.role
    setStaff((rows) =>
      rows.map((item) => (item.staff_id === row.staff_id ? { ...item, role } : item))
    )
    try {
      await requestJson(`${STAFF_API}/role`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: new URLSearchParams({ staff_id: String(row.staff_id), role }),
      })
      showAlert('Staff role updated.', 'success')
    } catch (error) {
      setStaff((rows) =>
        rows.map((item) => (item.staff_id === row.staff_id ? { ...item, role: previous } : item))
      )
      showAlert(
        error instanceof Error ? error.message : 'Could not update role.',
        'danger'
      )
    }
  }

  /* ── Render ─────────────────────────────────────────────────────────────── */

  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <AdminLayout>
      <header className="sp-page-header">
        <div>
          <h1>Staff Management</h1>
          <p>Create accounts, edit profile details, lock access, and update staff roles.</p>
        </div>
        <button type="button" className="btn sp-btn-teal" onClick={() => setAddOpen(true)}>
          <i className="bi bi-person-plus-fill me-2" />
          Add Staff
        </button>
      </header>

      <Alert message={alert.message} type={alert.type} />

      <section className="row g-3 my-1 mb-4">
        <Stat label="Total Staff" value={staff.length} />
        <Stat label="Active" value={activeCount} color="text-success" />
        <Stat label="Locked" value={staff.length - activeCount} color="text-danger" />
        <div className="col-md-3">
          <div className="sp-card p-4 h-100">
            <label htmlFor="staffSearch" className="small text-muted fw-bold text-uppercase mb-2">
              Search
            </label>
            <input
              id="staffSearch"
              className="form-control"
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Name, email, phone"
            />
          </div>
        </div>
      </section>

      <section className="sp-card p-4">
        <div className="d-flex justify-content-between align-items-center mb-3">
          <h2 className="h5 m-0 fw-bold text-dark">Employee Accounts</h2>
          <button
            type="button"
            className="btn btn-light border btn-sm"
            onClick={() => void loadStaff()}
          >
            <i className="bi bi-arrow-clockwise me-1" />
            Refresh
          </button>
        </div>

        <div className="sp-table-wrap">
          <table className="table table-hover align-middle">
            <thead className="table-light">
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Phone</th>
                <th>Email</th>
                <th>Role</th>
                <th>Status</th>
                <th>Created</th>
                <th className="text-end">Actions</th>
              </tr>
            </thead>
            <tbody>
              {loading && (
                <tr>
                  <td colSpan={8} className="text-center text-muted py-4">
                    Loading staff...
                  </td>
                </tr>
              )}
              {!loading && !filtered.length && (
                <tr>
                  <td colSpan={8} className="text-center text-muted py-4">
                    No staff found.
                  </td>
                </tr>
              )}
              {!loading &&
                filtered.map((row) => {
                  const active = row.status.toLowerCase() === 'active'
                  /* ── Render ───────────────────────── */
                  // Renders the user interface and passes down props
                  return (
                    <tr key={row.staff_id}>
                      <td className="fw-semibold">#{row.staff_id}</td>
                      <td>{row.name}</td>
                      <td>{row.phone || '-'}</td>
                      <td>{row.email}</td>
                      <td>
                        <select
                          className="form-select form-select-sm"
                          aria-label={`Role for ${row.name}`}
                          value={row.role.toLowerCase()}
                          onChange={(event) => void changeRole(row, event.target.value)}
                        >
                          {ROLES.map((role) => (
                            <option key={role} value={role}>
                              {titleCase(role)}
                            </option>
                          ))}
                        </select>
                      </td>
                      <td>
                        <span className={`sp-status-dot${active ? ' active' : ''}`} />
                        {active ? 'Active' : 'Locked'}
                      </td>
                      <td>{formatDate(row.create_at)}</td>
                      <td className="text-end text-nowrap">
                        <button
                          type="button"
                          className="btn btn-sm btn-light border me-1"
                          onClick={() => setEditing(row)}
                        >
                          <i className="bi bi-pencil-square me-1" />
                          Edit
                        </button>
                        <button
                          type="button"
                          className={`btn btn-sm ${
                            active ? 'btn-outline-danger' : 'btn-outline-success'
                          }`}
                          onClick={() => void toggleLock(row)}
                        >
                          <i className={`bi ${active ? 'bi-lock-fill' : 'bi-unlock-fill'} me-1`} />
                          {active ? 'Lock' : 'Unlock'}
                        </button>
                      </td>
                    </tr>
                  )
                })}
            </tbody>
          </table>
        </div>
      </section>

      {addOpen && (
        <Modal onClose={() => { setAddOpen(false); setAddErrors({}) }}>
          <form onSubmit={createStaff}>
            <ModalHeader title="Add Staff" close={() => { setAddOpen(false); setAddErrors({}) }} />
            <div className="sp-modal-body">
              <Field id="addName" name="name" label="Name" maxLength={100} required error={addErrors.name} />
              <Field id="addPhone" name="phone" label="Phone" maxLength={15} error={addErrors.phone} />
              <Field id="addEmail" name="email" label="Email" type="email" maxLength={100} required error={addErrors.email} />
              <label className="form-label fw-semibold" htmlFor="addRole">
                Role
              </label>
              <select className="form-select mb-3" id="addRole" name="role" defaultValue="manager">
                {ROLES.map((role) => (
                  <option key={role} value={role}>
                    {titleCase(role)}
                  </option>
                ))}
              </select>
              <Field
                id="addPassword"
                name="password"
                label="Password"
                type="password"
                minLength={3}
                maxLength={30}
                required
                last
              />
            </div>
            <ModalFooter close={() => setAddOpen(false)} busy={submitting} label="Create" />
          </form>
        </Modal>
      )}

      {editing && (
        <Modal onClose={() => { setEditing(null); setEditErrors({}) }}>
          <form onSubmit={updateStaff}>
            <ModalHeader title="Edit Staff" close={() => { setEditing(null); setEditErrors({}) }} />
            <div className="sp-modal-body">
              <input type="hidden" name="staff_id" value={editing.staff_id} />
              <Field
                id="editName"
                name="name"
                label="Name"
                maxLength={100}
                defaultValue={editing.name}
                required
                error={editErrors.name}
              />
              <Field
                id="editPhone"
                name="phone"
                label="Phone"
                maxLength={15}
                defaultValue={editing.phone || ''}
                error={editErrors.phone}
              />
              <Field
                id="editEmail"
                name="email"
                label="Email"
                type="email"
                maxLength={100}
                defaultValue={editing.email}
                required
                error={editErrors.email}
                last
              />
            </div>
            <ModalFooter close={() => setEditing(null)} busy={submitting} label="Save" />
          </form>
        </Modal>
      )}
    </AdminLayout>
  )
}

/* ── Helper Components ──────────────────────────────────────────────────── */

// Renders metric stat summary cards
/* ── Event Handler ───────────────────────── */
// Handles the Stat action, processes inputs and state
function Stat({
  color = 'text-dark',
  label,
  value,
}: {
  color?: string
  label: string
  value: number
}) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <div className="col-md-3">
      <div className="sp-card p-4 h-100">
        <span className="small text-muted fw-bold text-uppercase">{label}</span>
        <h2 className={`fs-2 fw-bold my-2 ${color}`}>{value}</h2>
      </div>
    </div>
  )
}

// Custom input field component wrapper with standard label, styling, and inline error
/* ── Event Handler ───────────────────────── */
// Handles the Field action, processes inputs and state
function Field({
  error,
  last = false,
  label,
  ...props
}: React.InputHTMLAttributes<HTMLInputElement> & { error?: string; label: string; last?: boolean }) {
  /* ── Render ───────────────────────── */
  // Renders the user interface and passes down props
  return (
    <>
      <label className="form-label fw-semibold" htmlFor={props.id}>
        {label}
      </label>
      <input className={`form-control${error ? ' is-invalid' : ''}${last ? '' : ' mb-1'}`} {...props} />
      {error ? (
        <div className={`invalid-feedback d-block${last ? '' : ' mb-3'}`}>{error}</div>
      ) : last ? null : (
        <div className="mb-3" />
      )}
    </>
  )
}
