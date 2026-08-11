import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { useAuth } from '../../hooks/useAuth'
import PageHeader from '../../components/PageHeader'
import { formatDate, requestJson } from '../admin/adminApi'
import { AdminLayout, Alert, Modal, ModalFooter, ModalHeader } from '../admin/adminShared'
import styles from './BlacklistPage.module.css'

type BlacklistEntry = {
  blacklistId: number
  customerName: string
  email?: string | null
  licensePlate?: string | null
  reason?: string | null
  createdByStaffId?: number | null
  createdByName?: string | null
  createdAt?: string | null
  updatedByStaffId?: number | null
  updatedByName?: string | null
  updatedAt?: string | null
}

type BlacklistResponse = {
  success: boolean
  entries: BlacklistEntry[]
}

type AlertState = {
  message: string
  type: 'danger' | 'success'
}

const BLACKLIST_API = '/api/v1/blacklist'

function formatBlacklistLicensePlate(rawValue: string) {
  const upper = rawValue.toUpperCase().trim()
  const separatedPlate = upper.match(/^(\d{2})[.-]?([A-Z][A-Z0-9]?)[ -](\d{0,5})$/)
  if (separatedPlate) {
    return `${separatedPlate[1]}-${separatedPlate[2]}`
      + (separatedPlate[3] ? ` ${separatedPlate[3]}` : '')
  }

  const compact = upper.replace(/[^A-Z0-9]/g, '').slice(0, 9)
  const area = compact.slice(0, 2).replace(/\D/g, '')
  const tail = compact.slice(2)
  const completeMotorbikePlate = /^[A-Z][A-Z0-9]\d{5}$/.test(tail)
  const series = completeMotorbikePlate
    ? tail.slice(0, 2)
    : (tail.match(/^[A-Z]{0,2}/)?.[0] ?? '')
  const numbers = tail.slice(series.length).replace(/\D/g, '').slice(0, 5)

  return area
    + (series ? `-${series}` : '')
    + (numbers ? ` ${numbers}` : '')
}

export default function BlacklistPage() {
  const { role } = useAuth()
  const isManager = role === 'manager'
  const [entries, setEntries] = useState<BlacklistEntry[]>([])
  const [search, setSearch] = useState('')
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [addOpen, setAddOpen] = useState(false)
  const [editing, setEditing] = useState<BlacklistEntry | null>(null)
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })

  const showAlert = useCallback((message: string, type: AlertState['type']) => {
    setAlert({ message, type })
  }, [])

  const loadEntries = useCallback(async (silent = false) => {
    if (!silent) setLoading(true)
    try {
      const response = await requestJson<BlacklistResponse>(BLACKLIST_API)
      setEntries(Array.isArray(response.entries) ? response.entries : [])
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to load the blacklist.', 'danger')
    } finally {
      setLoading(false)
    }
  }, [showAlert])

  useEffect(() => {
    void loadEntries()
  }, [loadEntries])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert((value) => ({ ...value, message: '' })), 4000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  const filtered = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) return entries
    return entries.filter((entry) =>
      [entry.customerName, entry.email, entry.licensePlate, entry.reason, entry.createdByName]
        .some((value) => String(value || '').toLowerCase().includes(query)),
    )
  }, [entries, search])

  async function submitEntry(event: FormEvent<HTMLFormElement>, entry?: BlacklistEntry) {
    event.preventDefault()
    const form = event.currentTarget
    const values = Object.fromEntries(new FormData(form).entries()) as Record<string, string>
    if (!values.email?.trim() && !values.licensePlate?.trim()) {
      showAlert('Enter at least an email address or a license plate.', 'danger')
      return
    }

    const body = new URLSearchParams({
      customerName: values.customerName.trim(),
      email: values.email.trim().toLowerCase(),
      licensePlate: values.licensePlate.trim().toUpperCase(),
      reason: values.reason.trim(),
    })
    if (entry) body.set('blacklistId', String(entry.blacklistId))

    setSubmitting(true)
    try {
      await requestJson(entry ? `${BLACKLIST_API}/update` : BLACKLIST_API, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body,
      })
      form.reset()
      setAddOpen(false)
      setEditing(null)
      await loadEntries(true)
      showAlert(entry ? 'Blacklist entry updated.' : 'Customer added to the blacklist.', 'success')
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to save the blacklist entry.', 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  async function removeEntry(entry: BlacklistEntry) {
    if (!window.confirm(`Remove ${entry.customerName} from the blacklist? They will be allowed to book and check in again.`)) {
      return
    }
    try {
      await requestJson(`${BLACKLIST_API}/delete`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
        body: new URLSearchParams({ blacklistId: String(entry.blacklistId) }),
      })
      await loadEntries(true)
      showAlert('Customer removed from the blacklist.', 'success')
    } catch (error) {
      showAlert(error instanceof Error ? error.message : 'Unable to remove this entry.', 'danger')
    }
  }

  const withoutReason = entries.filter((entry) => !entry.reason?.trim()).length

  return (
    <AdminLayout>
        <PageHeader
          title="Customer Blacklist"
          description="Block dishonest or non-compliant customers from online booking and walk-in check-in."
          action={
            isManager ? (
              <button type="button" className="btn sp-btn-teal" onClick={() => setAddOpen(true)}>
                <i className="bi bi-person-fill-slash me-2" />
                Add to Blacklist
              </button>
            ) : undefined
          }
        />

        <Alert message={alert.message} type={alert.type} />

        <section className="row g-3 my-1 mb-4">
          <Summary label="Blocked Customers" value={entries.length} icon="bi-shield-fill-x" />
          <Summary label="Blocked Emails" value={entries.filter((entry) => entry.email).length} icon="bi-envelope-x-fill" />
          <Summary label="Blocked Plates" value={entries.filter((entry) => entry.licensePlate).length} icon="bi-car-front-fill" />
          <Summary label="Reason Pending" value={withoutReason} icon="bi-pencil-square" />
        </section>

        <section className="sp-card p-4">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-3">
            <div>
              <h2 className="h5 m-0 fw-bold text-dark">Blocked customer list</h2>
              <small className="text-muted">An email or plate match is enough to reject a request.</small>
            </div>
            <div className="d-flex gap-2">
              <input
                className="form-control form-control-sm"
                type="search"
                aria-label="Search blacklist"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                placeholder="Search name, email, plate, reason"
                style={{ minWidth: '260px' }}
              />
              <button type="button" className="btn btn-light border btn-sm" onClick={() => void loadEntries()}>
                <i className="bi bi-arrow-clockwise me-1" /> Refresh
              </button>
            </div>
          </div>

          <div className="sp-table-wrap">
            <table className="table table-hover align-middle">
              <thead className="table-light">
                <tr>
                  <th>Customer</th>
                  <th>Blocked identifiers</th>
                  <th>Reason</th>
                  <th>Last updated</th>
                  <th>Staff</th>
                  {isManager && <th className="text-end">Actions</th>}
                </tr>
              </thead>
              <tbody>
                {loading && <tr><td colSpan={isManager ? 6 : 5} className="text-center text-muted py-4">Loading blacklist...</td></tr>}
                {!loading && filtered.length === 0 && (
                  <tr><td colSpan={isManager ? 6 : 5} className="text-center text-muted py-4">No blacklist entries found.</td></tr>
                )}
                {!loading && filtered.map((entry) => (
                  <tr key={entry.blacklistId}>
                    <td><strong>{entry.customerName}</strong><div className="small text-muted">#{entry.blacklistId}</div></td>
                    <td>
                      {entry.email && <div><i className="bi bi-envelope me-2 text-danger" />{entry.email}</div>}
                      {entry.licensePlate && <div className="mt-1"><i className="bi bi-car-front me-2 text-danger" /><code>{entry.licensePlate}</code></div>}
                    </td>
                    <td style={{ maxWidth: '320px' }}>
                      {entry.reason || <span className="badge text-bg-warning">Pending</span>}
                    </td>
                    <td>{formatDate(entry.updatedAt || entry.createdAt)}</td>
                    <td>{entry.updatedByName || entry.createdByName || '-'}</td>
                    {isManager && (
                      <td className="text-end text-nowrap">
                        <button type="button" className="btn btn-sm btn-light border me-1" onClick={() => setEditing(entry)}>
                          <i className="bi bi-pencil-square me-1" /> Edit
                        </button>
                        <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => void removeEntry(entry)}>
                          <i className="bi bi-trash3 me-1" /> Remove
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        {addOpen && (
          <EntryModal title="Add customer to blacklist" busy={submitting} close={() => setAddOpen(false)} submit={submitEntry} />
        )}
        {editing && (
          <EntryModal
            title="Edit blacklist entry"
            busy={submitting}
            close={() => setEditing(null)}
            submit={(event) => submitEntry(event, editing)}
            entry={editing}
          />
        )}
    </AdminLayout>
  )
}

function Summary({ label, value, icon }: { label: string; value: number; icon: string }) {
  return (
    <div className="col-6 col-xl-3">
      <div className="sp-card p-4 h-100 d-flex align-items-center justify-content-between">
        <div><div className="small text-muted fw-bold text-uppercase">{label}</div><div className="fs-3 fw-bold">{value}</div></div>
        <i className={`bi ${icon} fs-3 text-danger`} />
      </div>
    </div>
  )
}

function EntryModal({ title, busy, close, submit, entry }: {
  title: string
  busy: boolean
  close: () => void
  submit: (event: FormEvent<HTMLFormElement>) => void
  entry?: BlacklistEntry
}) {
  const [errors, setErrors] = useState<Record<string, string>>({})

  function validate(form: HTMLFormElement): boolean {
    const values = Object.fromEntries(new FormData(form).entries()) as Record<string, string>
    const next: Record<string, string> = {}

    // Customer name: required, letters and spaces only
    const name = (values.customerName || '').trim()
    if (!name) {
      next.customerName = 'Customer name is required.'
    } else if (!/^[A-Za-zÀ-ỹ\s]+$/.test(name)) {
      next.customerName = 'Name may only contain letters and spaces.'
    }

    // Email: valid format if provided
    const email = (values.email || '').trim()
    if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      next.email = 'Please enter a valid email address.'
    }

    // At least one identifier required
    if (!email && !(values.licensePlate || '').trim()) {
      next.licensePlate = 'At least one identifier—email or license plate—is required.'
    }

    setErrors(next)
    return Object.keys(next).length === 0
  }

  function handleClose() {
    setErrors({})
    close()
  }

  return (
    <Modal onClose={handleClose} size="lg" className={styles.entryModal}>
      <form onSubmit={(event) => {
        event.preventDefault()
        if (validate(event.currentTarget)) submit(event)
      }}>
        <ModalHeader close={handleClose} title={title} />
        <div className="sp-modal-body">
          <div className="alert alert-warning rounded-3 small">
            Any online booking or walk-in matching the email or license plate will be rejected immediately.
          </div>
          <div className="row g-3">
            <div className="col-12">
              <label className="form-label fw-semibold" htmlFor="blacklist-name">Customer name</label>
              <input
                id="blacklist-name"
                name="customerName"
                className={`form-control${errors.customerName ? ' is-invalid' : ''}`}
                maxLength={100}
                required
                defaultValue={entry?.customerName || ''}
              />
              {errors.customerName && <div className="invalid-feedback d-block">{errors.customerName}</div>}
            </div>
            <div className="col-md-6">
              <label className="form-label fw-semibold" htmlFor="blacklist-email">Email</label>
              <input
                id="blacklist-email"
                name="email"
                className={`form-control${errors.email ? ' is-invalid' : ''}`}
                type="email"
                maxLength={255}
                defaultValue={entry?.email || ''}
                placeholder="customer@email.com"
              />
              {errors.email && <div className="invalid-feedback d-block">{errors.email}</div>}
            </div>
            <div className="col-md-6">
              <label className="form-label fw-semibold" htmlFor="blacklist-plate">License plate</label>
              <input
                id="blacklist-plate"
                name="licensePlate"
                className={`form-control text-uppercase${errors.licensePlate ? ' is-invalid' : ''}`}
                maxLength={12}
                defaultValue={formatBlacklistLicensePlate(entry?.licensePlate || '')}
                onChange={(event) => {
                  event.currentTarget.value = formatBlacklistLicensePlate(event.currentTarget.value)
                }}
                placeholder="51-AA 12345"
              />
              {errors.licensePlate && <div className="invalid-feedback d-block">{errors.licensePlate}</div>}
            </div>
            <div className="col-12"><div className="form-text">At least one identifier—email or license plate—is required.</div></div>
            <div className="col-12">
              <label className="form-label fw-semibold" htmlFor="blacklist-reason">Reason <span className="text-muted fw-normal">(optional)</span></label>
              <textarea id="blacklist-reason" name="reason" className="form-control" rows={4} maxLength={1000} defaultValue={entry?.reason || ''} placeholder="Unpaid parking fee, repeated rule violation, fraud, ..." />
              <div className="form-text">You can leave this blank and update it later.</div>
            </div>
          </div>
        </div>
        <ModalFooter busy={busy} close={handleClose} label={entry ? 'Save Changes' : 'Add to Blacklist'} />
      </form>
    </Modal>
  )
}
