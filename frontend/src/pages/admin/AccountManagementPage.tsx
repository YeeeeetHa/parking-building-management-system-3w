import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { ENDPOINTS } from '../../api/endpoints'
import { formatDate, requestJson } from './adminApi'
import { AdminPagination, Alert, Modal, ModalFooter, ModalHeader } from './adminShared'
import { Button } from '../../components/reusable'
import type { AccountSummary } from '../../types/parkingPlot'

interface AccountListResponse {
  success: boolean
  accounts: AccountSummary[]
  page: number
  pageSize: number
  total: number
  totalPages: number
}

function accountTypeBadge(type: string) {
  switch (type?.toUpperCase()) {
    case 'ADMIN':
      return 'badge bg-dark text-white'
    case 'PARKING_OWNER':
      return 'badge bg-primary-subtle text-primary-emphasis border border-primary-subtle'
    default:
      return 'badge bg-success-subtle text-success border border-success-subtle'
  }
}

function statusBadge(status: string) {
  switch (status?.toUpperCase()) {
    case 'ACTIVE':
      return 'badge bg-success-subtle text-success'
    case 'LOCKED':
    case 'SUSPENDED':
      return 'badge bg-danger-subtle text-danger'
    case 'INACTIVE':
      return 'badge bg-warning-subtle text-warning-emphasis'
    default:
      return 'badge bg-secondary-subtle text-secondary'
  }
}

export default function AccountManagementPage() {
  const [accounts, setAccounts] = useState<AccountSummary[]>([])
  const [accountTypeFilter, setAccountTypeFilter] = useState('ALL')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [profileFilter, setProfileFilter] = useState('ALL')
  const [search, setSearch] = useState('')
  const [debouncedSearch, setDebouncedSearch] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(10)
  const [total, setTotal] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [alert, setAlert] = useState<{ message: string; type: 'danger' | 'success' }>({
    message: '',
    type: 'success',
  })

  // Create modal
  const [createOpen, setCreateOpen] = useState(false)
  const [createForm, setCreateForm] = useState({
    accountType: 'PARKING_OWNER',
    name: '',
    email: '',
    phone: '',
    password: '',
    businessName: '',
    identityCard: '',
    address: '',
  })

  // Edit modal
  const [editTarget, setEditTarget] = useState<AccountSummary | null>(null)
  const [editForm, setEditForm] = useState({
    name: '',
    email: '',
    phone: '',
    businessName: '',
    address: '',
  })

  // Detail modal
  const [detailTarget, setDetailTarget] = useState<AccountSummary | null>(null)

  // Status / Blacklist modal
  const [actionModal, setActionModal] = useState<{
    mode: 'STATUS' | 'BLACKLIST'
    account: AccountSummary
    targetStatus?: string
    reason: string
  } | null>(null)

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setDebouncedSearch(search.trim())
      setPage(1)
    }, 300)
    return () => window.clearTimeout(timer)
  }, [search])

  const loadAccounts = useCallback(async () => {
    setLoading(true)
    try {
      const params = new URLSearchParams({
        page: String(page),
        pageSize: String(pageSize),
      })
      if (accountTypeFilter !== 'ALL') params.set('accountType', accountTypeFilter)
      if (statusFilter !== 'ALL') params.set('status', statusFilter)
      if (profileFilter !== 'ALL') params.set('profileCompleted', profileFilter)
      if (debouncedSearch) params.set('q', debouncedSearch)

      const res = await requestJson<AccountListResponse>(
        `${ENDPOINTS.admin.accounts.root}?${params.toString()}`
      )
      setAccounts(Array.isArray(res.accounts) ? res.accounts : [])
      setTotal(res.total || 0)
      setTotalPages(res.totalPages || 0)
    } catch (err: any) {
      setAlert({ message: err?.message || 'Unable to load accounts.', type: 'danger' })
    } finally {
      setLoading(false)
    }
  }, [accountTypeFilter, statusFilter, profileFilter, debouncedSearch, page, pageSize])

  useEffect(() => {
    void loadAccounts()
  }, [loadAccounts])

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault()
    setBusy(true)
    try {
      await requestJson(ENDPOINTS.admin.accounts.root, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(createForm),
      })
      setAlert({ message: 'Account created successfully.', type: 'success' })
      setCreateOpen(false)
      setCreateForm({
        accountType: 'PARKING_OWNER',
        name: '',
        email: '',
        phone: '',
        password: '',
        businessName: '',
        identityCard: '',
        address: '',
      })
      await loadAccounts()
    } catch (err: any) {
      setAlert({ message: err?.message || 'Failed to create account.', type: 'danger' })
    } finally {
      setBusy(false)
    }
  }

  const openEdit = (acc: AccountSummary) => {
    setEditTarget(acc)
    setEditForm({
      name: acc.name || '',
      email: acc.email || '',
      phone: acc.phone || '',
      businessName: acc.businessName || '',
      address: acc.address || '',
    })
  }

  const handleEdit = async (e: FormEvent) => {
    e.preventDefault()
    if (!editTarget) return
    setBusy(true)
    try {
      await requestJson(ENDPOINTS.admin.accounts.byId(editTarget.accountId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(editForm),
      })
      setAlert({ message: 'Account updated.', type: 'success' })
      setEditTarget(null)
      await loadAccounts()
    } catch (err: any) {
      setAlert({ message: err?.message || 'Failed to update account.', type: 'danger' })
    } finally {
      setBusy(false)
    }
  }

  const handleActionSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!actionModal) return
    setBusy(true)
    try {
      if (actionModal.mode === 'BLACKLIST') {
        await requestJson(ENDPOINTS.admin.accounts.blacklist(actionModal.account.accountId), {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ reason: actionModal.reason }),
        })
        setAlert({ message: `Account #${actionModal.account.accountId} blacklisted.`, type: 'success' })
      } else {
        await requestJson(ENDPOINTS.admin.accounts.status(actionModal.account.accountId), {
          method: 'PATCH',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            status: actionModal.targetStatus,
            reason: actionModal.reason,
          }),
        })
        setAlert({
          message: `Account #${actionModal.account.accountId} status changed to ${actionModal.targetStatus}.`,
          type: 'success',
        })
      }
      setActionModal(null)
      await loadAccounts()
    } catch (err: any) {
      setAlert({ message: err?.message || 'Action failed.', type: 'danger' })
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <header className="sp-page-header d-flex flex-wrap justify-content-between align-items-center gap-3">
        <div>
          <h1>Account Directory</h1>
          <p>Manage customer, parking owner, and administrator accounts across SmartParking.</p>
        </div>
        <Button variant="primary" onClick={() => setCreateOpen(true)}>
          <i className="bi bi-person-plus-fill me-2" />
          New Account
        </Button>
      </header>

      <Alert message={alert.message} type={alert.type} />

      <div className="sp-card mb-3">
        <div className="row g-2 align-items-end">
          <div className="col-md-4">
            <label className="form-label small fw-semibold">Search</label>
            <input
              type="text"
              className="form-control form-control-sm"
              placeholder="Name, email, business, phone..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>
          <div className="col-md-3">
            <label className="form-label small fw-semibold">Account Type</label>
            <select
              className="form-select form-select-sm"
              value={accountTypeFilter}
              onChange={(e) => {
                setAccountTypeFilter(e.target.value)
                setPage(1)
              }}
            >
              <option value="ALL">All Types</option>
              <option value="CUSTOMER">Customer</option>
              <option value="PARKING_OWNER">Parking Owner</option>
              <option value="ADMIN">Admin</option>
            </select>
          </div>
          <div className="col-md-3">
            <label className="form-label small fw-semibold">Status</label>
            <select
              className="form-select form-select-sm"
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value)
                setPage(1)
              }}
            >
              <option value="ALL">All Statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="LOCKED">Locked</option>
              <option value="SUSPENDED">Suspended</option>
              <option value="INACTIVE">Inactive</option>
              <option value="DELETED">Deleted</option>
            </select>
          </div>
          <div className="col-md-2">
            <label className="form-label small fw-semibold">Setup</label>
            <select
              className="form-select form-select-sm"
              value={profileFilter}
              onChange={(e) => {
                setProfileFilter(e.target.value)
                setPage(1)
              }}
            >
              <option value="ALL">Any Setup</option>
              <option value="true">Completed</option>
              <option value="false">Incomplete</option>
            </select>
          </div>
        </div>
      </div>

      <div className="sp-card p-0 overflow-hidden">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0">
            <thead className="table-light small text-uppercase text-muted">
              <tr>
                <th className="ps-3 py-3">ID</th>
                <th className="py-3">Account</th>
                <th className="py-3">Type</th>
                <th className="py-3">Setup / Business</th>
                <th className="py-3">Status</th>
                <th className="py-3">Created</th>
                <th className="pe-3 py-3 text-end">Actions</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={7} className="text-center py-4 text-muted">
                    Loading accounts...
                  </td>
                </tr>
              ) : accounts.length === 0 ? (
                <tr>
                  <td colSpan={7} className="text-center py-4 text-muted">
                    No matching accounts found.
                  </td>
                </tr>
              ) : (
                accounts.map((acc) => (
                  <tr key={acc.accountId}>
                    <td className="ps-3 fw-semibold">#{acc.accountId}</td>
                    <td>
                      <div className="fw-semibold d-flex align-items-center gap-2">
                        <span>{acc.name}</span>
                        {acc.online && (
                          <span
                            className="badge rounded-pill bg-success"
                            style={{ fontSize: '0.62rem' }}
                            title="Online session active"
                          >
                            Online
                          </span>
                        )}
                      </div>
                      <div className="small text-muted">{acc.email}</div>
                    </td>
                    <td>
                      <span className={accountTypeBadge(acc.accountType)}>
                        {acc.accountType.replace('_', ' ')}
                      </span>
                    </td>
                    <td>
                      {acc.accountType === 'PARKING_OWNER' ? (
                        <div>
                          <div className="small fw-semibold">{acc.businessName || 'Not set'}</div>
                          <span
                            className={`badge ${
                              acc.profileCompleted ? 'bg-success-subtle text-success' : 'bg-warning-subtle text-warning-emphasis'
                            }`}
                          >
                            {acc.profileCompleted ? 'Profile Complete' : 'Setup Incomplete'}
                          </span>
                        </div>
                      ) : (
                        <span className="small text-muted">{acc.phone || '—'}</span>
                      )}
                    </td>
                    <td>
                      <span className={statusBadge(acc.status)}>{acc.status}</span>
                    </td>
                    <td className="small text-muted">{formatDate(acc.createdAt || '')}</td>
                    <td className="pe-3 text-end text-nowrap">
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-secondary me-1"
                        onClick={() => setDetailTarget(acc)}
                      >
                        View
                      </button>
                      <button
                        type="button"
                        className="btn btn-sm btn-outline-primary me-1"
                        onClick={() => openEdit(acc)}
                      >
                        Edit
                      </button>
                      {acc.status !== 'ACTIVE' ? (
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-success me-1"
                          onClick={() =>
                            setActionModal({
                              mode: 'STATUS',
                              account: acc,
                              targetStatus: 'ACTIVE',
                              reason: '',
                            })
                          }
                        >
                          Activate
                        </button>
                      ) : (
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-warning me-1"
                          onClick={() =>
                            setActionModal({
                              mode: 'STATUS',
                              account: acc,
                              targetStatus: 'SUSPENDED',
                              reason: '',
                            })
                          }
                        >
                          Suspend
                        </button>
                      )}
                      {acc.accountType !== 'ADMIN' && (
                        <button
                          type="button"
                          className="btn btn-sm btn-outline-danger"
                          onClick={() =>
                            setActionModal({
                              mode: 'BLACKLIST',
                              account: acc,
                              reason: '',
                            })
                          }
                        >
                          Blacklist
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        <div className="p-3 border-top">
          <AdminPagination
            page={page}
            pageSize={pageSize}
            total={total}
            totalPages={totalPages}
            onPageChange={setPage}
            onPageSizeChange={(next) => {
              setPageSize(next)
              setPage(1)
            }}
            summaryLabel="accounts"
          />
        </div>
      </div>

      {/* Create Modal */}
      {createOpen && (
        <Modal size="lg" onClose={() => setCreateOpen(false)}>
          <ModalHeader title="Create Account" close={() => setCreateOpen(false)} />
          <form onSubmit={handleCreate}>
            <div className="modal-body p-4 row g-3">
              <div className="col-md-6">
                <label className="form-label fw-semibold">Account Type</label>
                <select
                  className="form-select"
                  value={createForm.accountType}
                  onChange={(e) => setCreateForm({ ...createForm, accountType: e.target.value })}
                >
                  <option value="CUSTOMER">Customer</option>
                  <option value="PARKING_OWNER">Parking Owner</option>
                  <option value="ADMIN">Administrator</option>
                </select>
              </div>
              <div className="col-md-6">
                <label className="form-label fw-semibold">Full Name</label>
                <input
                  type="text"
                  className="form-control"
                  required
                  value={createForm.name}
                  onChange={(e) => setCreateForm({ ...createForm, name: e.target.value })}
                />
              </div>
              <div className="col-md-6">
                <label className="form-label fw-semibold">Email</label>
                <input
                  type="email"
                  className="form-control"
                  required
                  value={createForm.email}
                  onChange={(e) => setCreateForm({ ...createForm, email: e.target.value })}
                />
              </div>
              <div className="col-md-6">
                <label className="form-label fw-semibold">Password</label>
                <input
                  type="password"
                  className="form-control"
                  required
                  minLength={6}
                  value={createForm.password}
                  onChange={(e) => setCreateForm({ ...createForm, password: e.target.value })}
                />
              </div>
              <div className="col-md-6">
                <label className="form-label fw-semibold">Phone</label>
                <input
                  type="text"
                  className="form-control"
                  value={createForm.phone}
                  onChange={(e) => setCreateForm({ ...createForm, phone: e.target.value })}
                />
              </div>
              <div className="col-md-6">
                <label className="form-label fw-semibold">Business Name (Owners)</label>
                <input
                  type="text"
                  className="form-control"
                  value={createForm.businessName}
                  onChange={(e) => setCreateForm({ ...createForm, businessName: e.target.value })}
                />
              </div>
              <div className="col-md-6">
                <label className="form-label fw-semibold">Identity Card</label>
                <input
                  type="text"
                  className="form-control"
                  value={createForm.identityCard}
                  onChange={(e) => setCreateForm({ ...createForm, identityCard: e.target.value })}
                />
              </div>
              <div className="col-md-6">
                <label className="form-label fw-semibold">Address</label>
                <input
                  type="text"
                  className="form-control"
                  value={createForm.address}
                  onChange={(e) => setCreateForm({ ...createForm, address: e.target.value })}
                />
              </div>
            </div>
            <ModalFooter busy={busy} close={() => setCreateOpen(false)} label="Create Account" />
          </form>
        </Modal>
      )}

      {/* Edit Modal */}
      {editTarget && (
        <Modal onClose={() => setEditTarget(null)}>
          <ModalHeader title={`Edit Account #${editTarget.accountId}`} close={() => setEditTarget(null)} />
          <form onSubmit={handleEdit}>
            <div className="modal-body p-4 d-flex flex-column gap-3">
              <div>
                <label className="form-label fw-semibold">Name</label>
                <input
                  type="text"
                  className="form-control"
                  required
                  value={editForm.name}
                  onChange={(e) => setEditForm({ ...editForm, name: e.target.value })}
                />
              </div>
              <div>
                <label className="form-label fw-semibold">Email</label>
                <input
                  type="email"
                  className="form-control"
                  required
                  value={editForm.email}
                  onChange={(e) => setEditForm({ ...editForm, email: e.target.value })}
                />
              </div>
              <div>
                <label className="form-label fw-semibold">Phone</label>
                <input
                  type="text"
                  className="form-control"
                  value={editForm.phone}
                  onChange={(e) => setEditForm({ ...editForm, phone: e.target.value })}
                />
              </div>
              {editTarget.accountType === 'PARKING_OWNER' && (
                <div>
                  <label className="form-label fw-semibold">Business Name</label>
                  <input
                    type="text"
                    className="form-control"
                    value={editForm.businessName}
                    onChange={(e) => setEditForm({ ...editForm, businessName: e.target.value })}
                  />
                </div>
              )}
              <div>
                <label className="form-label fw-semibold">Address</label>
                <input
                  type="text"
                  className="form-control"
                  value={editForm.address}
                  onChange={(e) => setEditForm({ ...editForm, address: e.target.value })}
                />
              </div>
            </div>
            <ModalFooter busy={busy} close={() => setEditTarget(null)} label="Save Changes" />
          </form>
        </Modal>
      )}

      {/* Detail Modal */}
      {detailTarget && (
        <Modal onClose={() => setDetailTarget(null)}>
          <ModalHeader title={`Account #${detailTarget.accountId}`} close={() => setDetailTarget(null)} />
          <div className="modal-body p-4 small">
            <div className="mb-2"><strong>Name:</strong> {detailTarget.name}</div>
            <div className="mb-2"><strong>Email:</strong> {detailTarget.email}</div>
            <div className="mb-2"><strong>Type:</strong> {detailTarget.accountType}</div>
            <div className="mb-2"><strong>Status:</strong> {detailTarget.status}</div>
            <div className="mb-2"><strong>Phone:</strong> {detailTarget.phone || '—'}</div>
            <div className="mb-2"><strong>Identity Card:</strong> {detailTarget.identityCard || '—'}</div>
            <div className="mb-2"><strong>Business Name:</strong> {detailTarget.businessName || '—'}</div>
            <div className="mb-2"><strong>Support Email:</strong> {detailTarget.supportEmail || '—'}</div>
            <div className="mb-2"><strong>Address:</strong> {detailTarget.address || '—'}</div>
            <div className="mb-2">
              <strong>Profile Completed:</strong> {detailTarget.profileCompleted ? 'Yes' : 'No'}
            </div>
            {detailTarget.description && (
              <div className="mt-2 p-2 bg-light rounded border">{detailTarget.description}</div>
            )}
          </div>
        </Modal>
      )}

      {/* Status / Blacklist Modal */}
      {actionModal && (
        <Modal onClose={() => setActionModal(null)}>
          <ModalHeader
            title={
              actionModal.mode === 'BLACKLIST'
                ? `Blacklist ${actionModal.account.email}`
                : `Change Status to ${actionModal.targetStatus}`
            }
            close={() => setActionModal(null)}
          />
          <form onSubmit={handleActionSubmit}>
            <div className="modal-body p-4">
              <p className="small text-muted">
                Target account: <strong>{actionModal.account.name}</strong> ({actionModal.account.email})
              </p>
              <label className="form-label fw-semibold">Reason / Audit Note</label>
              <textarea
                rows={3}
                className="form-control"
                required
                placeholder="Provide a reason for audit logs..."
                value={actionModal.reason}
                onChange={(e) => setActionModal({ ...actionModal, reason: e.target.value })}
              />
            </div>
            <ModalFooter
              busy={busy}
              close={() => setActionModal(null)}
              label={actionModal.mode === 'BLACKLIST' ? 'Confirm Blacklist' : 'Confirm Status Change'}
            />
          </form>
        </Modal>
      )}
    </>
  )
}
