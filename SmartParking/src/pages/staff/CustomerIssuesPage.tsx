import { useEffect, useRef, useState, type FormEvent } from 'react'
import { requestJson, formatDate } from '../admin/adminApi'
import { Alert, AttachmentLightbox, Modal, ModalHeader, Toast, ThSort, useTableSort } from '../admin/adminShared'
import { formatPaymentMethodLabel } from '../../utils/paymentMethod'

/* ── Types ─────────────────────────────────────────────────────────────── */

type SessionInfo = {
  bookingId?: number | null
  customerId?: number | null
  accountCustomer?: boolean
  ticketId?: number | null
  passId?: number | null
  licensePlate?: string
  slotCode?: string
  areaCode?: string
  paymentMethod?: string
  status?: string
  entryTime?: string
  expectedCheckOutAt?: string
  departureTime?: string
  startDate?: string
  endDate?: string
}

type IssueAttachment = {
  attachmentId: number
  fileName: string
  filePath: string
  fileType: string
  fileSize: number
}

type CustomerIssue = {
  customerIssueId: number
  issueType: string
  description: string
  status: string
  priority: string
  staffResponse: string
  staffNote: string
  staffAction: string
  bookingId: number | null
  passId: number | null
  ticketId: number | null
  licensePlate: string
  customerName: string
  createdAt: string
  updatedAt: string
  resolvedAt: string
  session: SessionInfo
  attachments: IssueAttachment[]
}

type RelocateSlot = {
  slotId: number
  slotCode: string
  areaCode: string
}

const ISSUE_LABELS: Record<string, string> = {
  forgot_slot: 'Forgot where I parked',
  lost_ticket: 'Lost parking card / ticket',
  vehicle_damage: 'Damage / incident on vehicle',
  wrong_fee: 'Wrong fee / billing dispute',
  occupied_slot: 'Booked slot occupied',
  facility_problem: 'Facility / safety problem',
  other: 'Other issue',
  cannot_checkout: 'Cannot checkout using ticket',
  slot_maintenance: 'Slot in maintenance',
}

function label(type: string): string {
  return ISSUE_LABELS[type] ?? type.replace(/_/g, ' ')
}

function statusBadge(status: string) {
  const norm = (status || '').toLowerCase()
  switch (norm) {
    case 'open': return <span className="badge" style={{ background: '#fef3c7', color: '#92400e' }}><i className="bi bi-clock me-1" />Open</span>
    case 'in_progress': return <span className="badge" style={{ background: '#eff6ff', color: '#1d4ed8' }}><i className="bi bi-arrow-repeat me-1" />In Progress</span>
    case 'resolved': return <span className="badge" style={{ background: '#f0fdf4', color: '#15803d' }}><i className="bi bi-check-circle me-1" />Resolved</span>
    case 'rejected': return <span className="badge" style={{ background: '#fef2f2', color: '#b91c1c' }}><i className="bi bi-x-circle me-1" />Rejected</span>
    case 'closed': return <span className="badge bg-secondary">Closed</span>
    case 'escalated': return <span className="badge" style={{ background: '#fef2f2', color: '#b91c1c' }}><i className="bi bi-exclamation-octagon me-1" />Escalated</span>
    default: return <span className="badge bg-secondary">{status}</span>
  }
}

function priorityBadge(priority: string) {
  const norm = (priority || 'medium').toLowerCase()
  const map: Record<string, string> = {
    low: '#e0f2fe', medium: '#fef3c7', high: '#ffedd5', critical: '#dc2626',
  }
  const color = norm === 'critical' ? '#ffffff' : '#1f2937'
  return <span className="badge" style={{ background: map[norm] || '#e5e7eb', color }}>{norm}</span>
}

const PRIORITY_RANK: Record<string, number> = { critical: 4, high: 3, medium: 2, low: 1 }


const STATUS_TABS = [
  { value: '', label: 'All' },
  { value: 'open', label: 'Open' },
  { value: 'resolved', label: 'Resolved' },
  { value: 'rejected', label: 'Rejected' },
]

const CHECKOUT_TONE_META: Record<'success' | 'warning' | 'danger', { icon: string; color: string; title: string }> = {
  success: { icon: 'bi-check-circle-fill', color: 'text-success', title: 'Checkout Successful' },
  warning: { icon: 'bi-exclamation-triangle-fill', color: 'text-warning', title: 'Checkout Completed' },
  danger: { icon: 'bi-x-circle-fill', color: 'text-danger', title: 'Checkout Failed' },
}

/* ── Component ─────────────────────────────────────────────────────────── */

export default function CustomerIssuesPage() {
  const [issues, setIssues] = useState<CustomerIssue[]>([])
  const [loading, setLoading] = useState(true)
  const [globalAlert, setGlobalAlert] = useState<{ message: string; type: 'danger' | 'success' | 'warning' } | null>(null)
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'danger' } | null>(null)

  const [filterStatus, setFilterStatus] = useState('')
  const [filterType, setFilterType] = useState('')
  const [filterPriority, setFilterPriority] = useState('')
  const [filterQ, setFilterQ] = useState('')
  const [sortMode, setSortMode] = useState<'' | 'newest' | 'priority-desc'>('')

  const [selected, setSelected] = useState<CustomerIssue | null>(null)
  const [previewAttachment, setPreviewAttachment] = useState<IssueAttachment | null>(null)
  const [replyText, setReplyText] = useState('')
  const [noteText, setNoteText] = useState('')
  const [busy, setBusy] = useState(false)
  const [suggestion, setSuggestion] = useState<{ slotId: number; slotCode: string; areaCode: string; message: string } | null>(null)
  const [statusChoice, setStatusChoice] = useState<'' | 'in_progress' | 'escalated' | 'resolved' | 'rejected' | 'closed'>('')
  const [checkoutConfirm, setCheckoutConfirm] = useState(false)
  const [checkoutResult, setCheckoutResult] = useState<{ tone: 'success' | 'warning' | 'danger'; message: string } | null>(null)

  // Issue-type action flow (Relocate / Check-out / Reject / Escalate)
  // Pressing Yes on an action only marks the pending status in the UI;
  // everything is persisted when the staff presses "Save reply / note".
  const [confirmAction, setConfirmAction] = useState<'' | 'relocate' | 'checkout' | 'reject' | 'escalate'>('')
  const [pendingAction, setPendingAction] = useState<'' | 'relocate' | 'checkout' | 'reject' | 'escalate'>('')
  const [checkoutDecision, setCheckoutDecision] = useState<'' | 'paid' | 'unpaid'>('')
  const [relocateSuggestions, setRelocateSuggestions] = useState<RelocateSlot[]>([])
  const [relocateIndex, setRelocateIndex] = useState(0)
  const [relocateMessage, setRelocateMessage] = useState('')
  const [relocateSlot, setRelocateSlot] = useState<RelocateSlot | null>(null)

  const selectedStatus = (selected?.status || '').toLowerCase()
  const isFinal = selectedStatus === 'resolved' || selectedStatus === 'rejected'
  const issueType = (selected?.issueType || '').toLowerCase()
  const isRelocateIssue = issueType === 'occupied_slot' || issueType === 'slot_maintenance'
  const isCheckoutIssue = issueType === 'cannot_checkout' || issueType === 'lost_ticket'
  const isActionIssue = isRelocateIssue || isCheckoutIssue
  const pendingStatus = pendingAction ? (pendingAction === 'reject' ? 'rejected' : pendingAction === 'escalate' ? 'escalated' : 'resolved') : ''
  const actionLocked = busy || !!pendingAction || isFinal

  const load = async (statusOverride?: string, silent = false) => {
    if (!silent) setLoading(true)
    try {
      const params = new URLSearchParams()
      const status = statusOverride !== undefined ? statusOverride : filterStatus
      if (status) params.append('status', status)
      if (filterType) params.append('type', filterType)
      if (filterPriority) params.append('priority', filterPriority)
      if (filterQ.trim()) params.append('q', filterQ.trim())
      const data = await requestJson<{ success: boolean; items: CustomerIssue[] }>(`/api/v1/staff/issues?${params.toString()}`)
      if (!Array.isArray(data.items)) {
        throw new Error('The issues API returned an unexpected response.')
      }
      setIssues(data.items)
    } catch (e: unknown) {
      setGlobalAlert({ type: 'danger', message: (e as Error).message || 'Could not load issues.' })
    } finally {
      if (!silent) setLoading(false)
    }
  }

  // Keep the latest load bound to the current filter state for the auto-refresh timer.
  const loadRef = useRef(load)
  loadRef.current = load

  useEffect(() => {
    void load()
    const timer = setInterval(() => { void loadRef.current(undefined, true) }, 15000)
    return () => clearInterval(timer)
  }, []) // eslint-disable-line react-hooks/exhaustive-deps

  const applyStatusTab = (status: string) => {
    setFilterStatus(status)
    void load(status)
  }

  const { sortedItems: displayedIssues, sortKey, sortDir, handleSort } = useTableSort(
    issues,
    'createdAt',
    'desc',
    {
      priority: (i) => PRIORITY_RANK[(i.priority || '').toLowerCase()] || 0,
      session: (i) => i.session?.slotCode || (i.session?.passId ? `Pass #${i.session.passId}` : ''),
    }
  )

  function openDetail(issue: CustomerIssue) {
    setSelected(issue)
    setReplyText(issue.staffResponse || '')
    setNoteText(issue.staffNote || '')
    setSuggestion(null)
    setStatusChoice('')
    setConfirmAction('')
    setPendingAction('')
    setCheckoutDecision('')
    setRelocateSuggestions([])
    setRelocateIndex(0)
    setRelocateMessage('')
    setRelocateSlot(null)
  }

  async function saveReply(e: FormEvent) {
    e.preventDefault()
    if (!selected) return
    setBusy(true)
    try {
      if (isActionIssue && pendingAction && (pendingAction === 'relocate' || pendingAction === 'checkout' || pendingAction === 'reject')) {
        if (pendingAction === 'relocate' && relocateSuggestions.length > 0 && !relocateSlot) {
          setToast({ type: 'danger', message: 'Please select a destination slot before saving.' })
          return
        }
        if (pendingAction === 'checkout' && !checkoutDecision) {
          setCheckoutConfirm(true)
          setToast({ type: 'danger', message: 'Please choose the checkout payment first.' })
          return
        }
        await requestJson<{ success: boolean; status: string; staffAction: string }>(
          `/api/v1/staff/issues/action/${selected.customerIssueId}`,
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ action: pendingAction, staffResponse: replyText, staffNote: noteText }),
          },
        )
        if (pendingAction === 'relocate' && relocateSlot && selected.session?.bookingId) {
          await requestJson(`/api/v1/bookings/relocate?bookingId=${selected.session.bookingId}&newSlotId=${relocateSlot.slotId}&reason=${encodeURIComponent('Customer issue relocation')}`, { method: 'POST' })
        }
        if (pendingAction === 'checkout') {
          const decision = checkoutDecision
          if (!decision) {
            setCheckoutConfirm(true)
            setToast({ type: 'danger', message: 'Please choose the checkout payment first.' })
            return
          }
          setSelected({ ...selected, status: 'resolved', staffAction: 'checkout' })
          setPendingAction('')
          setConfirmAction('')
          setToast({ type: 'success', message: `Issue #${selected.customerIssueId} updated.` })
          load()
          await performCheckout(decision)
          return
        }
        setSelected(null)
        setPendingAction('')
        setConfirmAction('')
        setToast({ type: 'success', message: `Issue #${selected.customerIssueId} ${pendingAction === 'reject' ? 'rejected' : 'resolved'}.` })
        load()
      } else {
        await requestJson(`/api/v1/staff/issues/update/${selected.customerIssueId}`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            status: pendingStatus || statusChoice || (replyText ? 'in_progress' : selected.status),
            staffResponse: replyText,
            staffNote: noteText,
          }),
        })
        setSelected(null)
        setPendingAction('')
        setConfirmAction('')
        setToast({ type: 'success', message: `Issue #${selected.customerIssueId} updated.` })
        load()
      }
    } catch (e: unknown) {
      setToast({ type: 'danger', message: (e as Error).message || 'Could not save.' })
    } finally {
      setBusy(false)
    }
  }

  async function performCheckout(paymentDecision: 'paid' | 'unpaid') {
    if (!selected?.session?.bookingId) return
    setBusy(true)
    try {
      const params = new URLSearchParams({ bookingId: String(selected.session.bookingId) })
      params.append('paymentDecision', paymentDecision)
      const res = await requestJson<{ overstayMinutes?: number; penaltyAmount?: number; debtCreated?: boolean; debtId?: number; amount?: number }>(
        `/api/v1/bookings/checkout?${params.toString()}`, { method: 'POST' })
      setCheckoutConfirm(false)
      if (res.debtCreated) {
        setCheckoutResult({
          tone: 'warning',
          message: `Vehicle checked out with ${Number(res.amount || res.penaltyAmount || 0).toLocaleString('vi-VN')} VND unpaid. Debt #${res.debtId ?? '-'} and a financial blacklist restriction were created immediately.`,
        })
      } else if (Number(res.penaltyAmount || 0) > 0) {
        setCheckoutResult({
          tone: 'warning',
          message: `Overstay detected. Penalty: ${Number(res.penaltyAmount).toLocaleString('vi-VN')} VND (${res.overstayMinutes ?? 0} minutes late).`,
        })
      } else {
        setCheckoutResult({ tone: 'success', message: 'Vehicle successfully checked out!' })
      }
      load()
    } catch (e: unknown) {
      setCheckoutConfirm(false)
      setCheckoutResult({ tone: 'danger', message: (e as Error).message || 'Check-out failed.' })
    } finally {
      setBusy(false)
    }
  }

  /**
   * The "Choose Checkout Payment" pop-up. For the issue-action flow the
   * decision is stored and the check-out runs on Save; for the generic
   * linked-session flow the check-out runs immediately.
   */
  function chooseCheckoutDecision(decision: 'paid' | 'unpaid') {
    if (pendingAction === 'checkout') {
      setCheckoutDecision(decision)
      setCheckoutConfirm(false)
    } else {
      void performCheckout(decision)
    }
  }

  function handleCheckoutClick() {
    setCheckoutConfirm(true)
  }

  async function suggestRelocate() {
    if (!selected?.session?.bookingId) return
    setBusy(true)
    try {
      const data = await requestJson<{ success: boolean; suggestions: { slotId: number; slotCode: string; areaCode: string; message?: string }[]; message: string }>(
        `/api/v1/bookings/relocate/suggest?bookingId=${selected.session.bookingId}`,
      )
      const first = data.suggestions?.[0]
      setSuggestion(first
        ? { slotId: first.slotId, slotCode: first.slotCode, areaCode: first.areaCode, message: data.message }
        : { slotId: 0, slotCode: '', areaCode: '', message: data.message || 'No available slot of this vehicle type.' })
    } catch (e: unknown) {
      setToast({ type: 'danger', message: (e as Error).message || 'Could not suggest a slot.' })
    } finally {
      setBusy(false)
    }
  }

  async function executeRelocate() {
    if (!selected?.session?.bookingId || !suggestion || !suggestion.slotId) return
    setBusy(true)
    try {
      await requestJson(`/api/v1/bookings/relocate?bookingId=${selected.session.bookingId}&newSlotId=${suggestion.slotId}&reason=${encodeURIComponent('Customer issue relocation')}`, { method: 'POST' })
      setSuggestion(null)
      setToast({ type: 'success', message: `Vehicle relocated to ${suggestion.slotCode}.` })
    } catch (e: unknown) {
      setToast({ type: 'danger', message: (e as Error).message || 'Relocation failed.' })
    } finally {
      setBusy(false)
    }
  }

  /**
   * "Yes" on the confirm box: only marks the action as pending in the UI
   * (the status badge updates, buttons lock). The backend call happens in
   * saveReply when the staff presses "Save reply / note".
   */
  function confirmPendingAction() {
    const action = confirmAction
    if (!action) return
    setConfirmAction('')
    setPendingAction(action)
    setRelocateSlot(null)
    if (action === 'reject') {
      // Auto-fill the customer-visible reply; staff can still edit it.
      setReplyText('Your issue has been reviewed and found no issue related to the problem.')
    } else if (action === 'checkout') {
      setReplyText('We have checked out your booking.')
      setCheckoutDecision('')
      setCheckoutConfirm(true)
    } else if (action === 'escalate') {
      setReplyText('Your issue has been escalated to senior management for priority review and follow-up.')
      setNoteText((prev) => (prev ? `${prev}\n[Escalated to management]` : '[Escalated to management for review]'))
    }
    if (action === 'relocate') void loadRelocateSuggestions()
  }

  async function loadRelocateSuggestions() {
    if (!selected?.session?.bookingId) return
    try {
      const data = await requestJson<{ success: boolean; suggestions: RelocateSlot[]; message: string }>(
        `/api/v1/bookings/relocate/suggest?bookingId=${selected.session.bookingId}`,
      )
      setRelocateSuggestions(data.suggestions || [])
      setRelocateIndex(0)
      setRelocateMessage(data.message || '')
    } catch (e: unknown) {
      setRelocateSuggestions([])
      setRelocateMessage((e as Error).message || 'Could not load relocation suggestions.')
    }
  }

  const resetFilters = () => {
    setFilterStatus(''); setFilterType(''); setFilterPriority(''); setFilterQ(''); setSortMode('')
    requestJson<{ success: boolean; items: CustomerIssue[] }>('/api/v1/staff/issues')
      .then((d) => setIssues(d.items || []))
      .catch(() => setGlobalAlert({ type: 'danger', message: 'Could not load issues.' }))
  }

  return (
    <>
      <header className="d-flex justify-content-between align-items-center flex-wrap gap-3 mb-4 sp-account-safe-header">
        <div>
          <h1 className="h3 fw-bold text-dark m-0">Customer Issues</h1>
          <p className="small text-muted m-0">Operational incidents tied to a booking or pass — reply, check-out, relocate, resolve, or escalate.</p>
        </div>
      </header>

      {globalAlert && <Alert type={globalAlert.type} message={globalAlert.message} />}
      <Toast type={toast?.type ?? 'success'} message={toast?.message ?? ''} />

      <>
      <div className="bg-card-custom p-4 mb-4 border rounded bg-white shadow-sm">
        <div className="row g-2 align-items-end">
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>STATUS</label>
            <select className="form-select form-select-sm" value={filterStatus} onChange={(e) => setFilterStatus(e.target.value)}>
              <option value="">All</option>
              <option value="open">Open</option>
              <option value="in_progress">In Progress</option>
              <option value="resolved">Resolved</option>
              <option value="rejected">Rejected</option>
              <option value="closed">Closed</option>
              <option value="escalated">Escalated</option>
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>TYPE</label>
            <select className="form-select form-select-sm" value={filterType} onChange={(e) => setFilterType(e.target.value)}>
              <option value="">All</option>
              {Object.entries(ISSUE_LABELS).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>PRIORITY</label>
            <select className="form-select form-select-sm" value={filterPriority} onChange={(e) => setFilterPriority(e.target.value)}>
              <option value="">All</option>
              <option value="low">Low</option>
              <option value="medium">Medium</option>
              <option value="high">High</option>
              <option value="critical">Critical</option>
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>SORT BY</label>
            <select className="form-select form-select-sm" value={sortMode} onChange={(e) => setSortMode(e.target.value as '' | 'newest' | 'priority-desc')}>
              <option value="">Default (no sorting)</option>
              <option value="newest">Newest first</option>
              <option value="priority-desc">Priority: High → Low</option>
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-3">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>SEARCH</label>
            <input className="form-control form-control-sm" placeholder="Plate, customer, text…" value={filterQ} onChange={(e) => setFilterQ(e.target.value)} />
          </div>
          <div className="col d-flex gap-2">
            <button className="btn btn-sm btn-outline-secondary" onClick={resetFilters}>Reset</button>
            <button className="btn btn-sm sp-btn-teal" onClick={() => load()}>Apply</button>
            <button className="btn btn-sm btn-outline-primary" title="Refresh now (auto-refreshes every 15 seconds)" onClick={() => load()}>
              <i className="bi bi-arrow-clockwise me-1" />Refresh
            </button>
          </div>
        </div>
      </div>

      <div className="d-flex flex-wrap gap-2 mb-3">
        {STATUS_TABS.map((tab) => {
          const isActive = filterStatus === tab.value
          return (
            <button
              key={tab.value || 'all'}
              type="button"
              className={`btn btn-sm fw-semibold ${isActive ? 'text-white' : 'btn-outline-secondary'}`}
              style={isActive ? { background: 'var(--sp-primary)', borderColor: 'var(--sp-primary)' } : undefined}
              onClick={() => applyStatusTab(tab.value)}
            >
              {tab.label}
            </button>
          )
        })}
      </div>

      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table align-middle mb-0">
            <thead className="table-light">
              <tr>
                <ThSort label="Issue #" sortKey="customerIssueId" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} className="ps-3" style={{ width: '90px' }} />
                <ThSort label="Customer" sortKey="customerName" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                <ThSort label="Plate" sortKey="licensePlate" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '120px' }} />
                <ThSort label="Type" sortKey="issueType" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '125px' }} />
                <ThSort label="Priority" sortKey="priority" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '105px' }} />
                <ThSort label="Status" sortKey="status" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '110px' }} />
                <ThSort label="Linked Session" sortKey="session" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} />
                <ThSort label="Submitted" sortKey="createdAt" currentSortKey={sortKey} currentSortDir={sortDir} onSort={handleSort} style={{ width: '140px' }} />
                <th style={{ width: '70px' }}></th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr><td colSpan={9} className="text-center text-muted py-4">Loading…</td></tr>
              ) : displayedIssues.length === 0 ? (
                <tr><td colSpan={9} className="text-center text-muted py-4">No issues found.</td></tr>
              ) : displayedIssues.map((i) => (
                <tr key={i.customerIssueId}>
                  <td className="ps-3 fw-semibold">#{i.customerIssueId}</td>
                  <td>{i.customerName || '-'}</td>
                  <td>{i.licensePlate || '-'}</td>
                  <td>{label(i.issueType)}</td>
                  <td>{priorityBadge(i.priority)}</td>
                  <td>{statusBadge(i.status)}</td>
                  <td>{i.session?.slotCode ? `${i.session.slotCode}${i.session.areaCode ? ' (' + i.session.areaCode + ')' : ''}` : (i.session?.passId ? `Pass #${i.session.passId}` : '-')}</td>
                  <td>{formatDate(i.createdAt)}</td>
                  <td><button className="btn btn-sm btn-outline-primary" onClick={() => openDetail(i)}>Open</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {selected && (
        <Modal onClose={() => setSelected(null)} size="lg">
          <ModalHeader close={() => setSelected(null)} title={`Issue #${selected.customerIssueId}`} />
          <div className="p-4">
            <div className="d-flex gap-2 mb-3 flex-wrap">
              {statusBadge(selected.status)} {priorityBadge(selected.priority)}
              <span className="badge bg-light text-dark border">{label(selected.issueType)}</span>
            </div>
            <p className="mb-1"><strong>Customer:</strong> {selected.customerName || '-'} · <strong>Plate:</strong> {selected.licensePlate || '-'}</p>
            <p><strong>Description:</strong> {selected.description || <em className="text-muted">None</em>}</p>

            {selected.attachments && selected.attachments.length > 0 && (
              <div className="mb-3">
                <div className="text-muted fw-bold text-uppercase mb-2" style={{ fontSize: '10px', letterSpacing: '.06em' }}>
                  📎 Attachments ({selected.attachments.length})
                </div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px' }}>
                  {selected.attachments.map((att) => (
                    <div key={att.attachmentId} style={{ border: '1px solid #e5e7eb', borderRadius: '8px', overflow: 'hidden', background: '#f9fafb', maxWidth: '200px' }}>
                      <button type="button" className="sp-attachment-trigger" onClick={() => setPreviewAttachment(att)} aria-label={`Preview ${att.fileName}`}>
                        {att.fileType.startsWith('image/') ? (
                          <img src={att.filePath} alt={att.fileName} style={{ width: '100%', height: '140px', objectFit: 'cover', display: 'block' }} />
                        ) : att.fileType.startsWith('video/') ? (
                          <span style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '140px', background: '#1f2937', color: '#fff', fontSize: '2rem' }}>
                            🎬
                          </span>
                        ) : (
                          <span style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', height: '140px', background: '#f3f4f6', color: '#6b7280', fontSize: '2rem' }}>
                            📄
                          </span>
                        )}
                      </button>
                      <div style={{ padding: '6px 8px' }}>
                        <div style={{ fontSize: '11px', fontWeight: 600, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={att.fileName}>
                          {att.fileName}
                        </div>
                        <div style={{ fontSize: '10px', color: '#9ca3af' }}>
                          {att.fileType} • {(att.fileSize / 1024).toFixed(1)} KB
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {selected.session && (selected.session.bookingId || selected.session.passId) && (
              <div className="p-3 mb-3 rounded border" style={{ background: '#f8fafc' }}>
                <h6 className="fw-bold mb-2">Linked session</h6>
                {selected.session.bookingId ? (
                  <>
                    <div className="row small">
                      <div className="col-6">Booking: <strong>#{selected.session.bookingId}</strong></div>
                      <div className="col-6">Slot: <strong>{selected.session.slotCode || '-'}</strong> ({selected.session.areaCode || '-'})</div>
                      <div className="col-6">Status: <strong>{selected.session.status || '-'}</strong></div>
                      <div className="col-6">Entry: <strong>{formatDate(selected.session.entryTime)}</strong></div>
                      <div className="col-6">Expected out: <strong>{formatDate(selected.session.departureTime || selected.session.expectedCheckOutAt)}</strong></div>
                    </div>
                    {!isActionIssue && (
                      <div className="d-flex gap-2 mt-3 flex-wrap">
                        <button className="btn btn-sm btn-outline-dark" onClick={handleCheckoutClick} disabled={busy || !selected.session.bookingId}>
                          <i className="bi bi-box-arrow-right me-1" />Check-out
                        </button>
                        <button className="btn btn-sm btn-outline-dark" onClick={suggestRelocate} disabled={busy}>
                          <i className="bi bi-arrows-move me-1" />Relocate
                        </button>
                      </div>
                    )}
                    {suggestion && (
                      <div className="alert alert-info mt-3 mb-0 py-2 small">
                        {suggestion.slotId
                          ? <>Suggested slot: <strong>{suggestion.slotCode}</strong> ({suggestion.areaCode}). {suggestion.message}</>
                          : suggestion.message}
                        {suggestion.slotId ? (
                          <button className="btn btn-sm btn-primary ms-2" onClick={executeRelocate} disabled={busy}>Confirm relocate</button>
                        ) : null}
                      </div>
                    )}
                  </>
                ) : (
                  <div className="small">
                    Pass: <strong>#{selected.session.passId}</strong> · Plate: {selected.session.licensePlate || '-'} ·
                    {formatDate(selected.session.startDate)} → {formatDate(selected.session.endDate)}
                  </div>
                )}
              </div>
            )}

            {isActionIssue && (
              <div className="p-3 mb-3 rounded border" style={{ background: '#fffbeb', borderColor: '#fde68a' }}>
                <h6 className="fw-bold mb-2">Action</h6>
                <div className="d-flex gap-2 flex-wrap">
                  {isRelocateIssue && (
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-primary"
                      disabled={actionLocked || !selected.session?.bookingId}
                      onClick={() => setConfirmAction('relocate')}
                    >
                      <i className="bi bi-arrows-move me-1" />Relocate
                    </button>
                  )}
                  {isCheckoutIssue && (
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-primary"
                      disabled={actionLocked || !selected.session?.bookingId}
                      onClick={() => setConfirmAction('checkout')}
                    >
                      <i className="bi bi-box-arrow-right me-1" />Check-out
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-warning text-dark fw-semibold"
                    disabled={actionLocked}
                    onClick={() => setConfirmAction('escalate')}
                  >
                    <i className="bi bi-arrow-up-right-circle me-1 text-warning" />Escalate
                  </button>
                  <button
                    type="button"
                    className="btn btn-sm btn-outline-danger"
                    disabled={actionLocked}
                    onClick={() => setConfirmAction('reject')}
                  >
                    <i className="bi bi-x-circle me-1" />Reject
                  </button>
                </div>

                {confirmAction && (
                  <div className="alert alert-warning mt-3 mb-0 py-3">
                    <p className="mb-2 small fw-semibold">
                      Do you want to proceed with{' '}
                      <strong>{confirmAction === 'relocate' ? 'Relocate' : confirmAction === 'checkout' ? 'Check-out' : confirmAction === 'escalate' ? 'Escalate to Management' : 'Reject'}</strong>{' '}
                      for issue #{selected.customerIssueId}?
                    </p>
                    <div className="d-flex gap-2">
                      <button type="button" className="btn btn-sm sp-btn-teal" disabled={busy} onClick={confirmPendingAction}>
                        Yes
                      </button>
                      <button type="button" className="btn btn-sm btn-outline-secondary" disabled={busy} onClick={() => setConfirmAction('')}>
                        No
                      </button>
                    </div>
                  </div>
                )}

                {pendingAction === 'escalate' && (
                  <div className="alert alert-warning mt-3 mb-0 py-2 small">
                    <i className="bi bi-arrow-up-right-circle me-1" />
                    This issue will be marked as <strong>Escalated</strong> for management review when you press “Save reply / note”.
                  </div>
                )}

                {pendingAction === 'relocate' && relocateSlot && (
                  <div className="alert alert-info mt-3 mb-0 py-2 small">
                    Destination slot: <strong>{relocateSlot.slotCode}</strong> ({relocateSlot.areaCode}) —
                    it will be applied together with the issue when you press “Save reply / note”.
                    <button type="button" className="btn btn-sm btn-outline-secondary ms-2" disabled={busy} onClick={() => setRelocateSlot(null)}>
                      Change slot
                    </button>
                  </div>
                )}

                {pendingAction === 'relocate' && !relocateSlot && (
                  <div className="alert alert-info mt-3 mb-0 py-3">
                    {relocateSuggestions.length > 0 ? (
                      <>
                        <div className="fw-semibold mb-1">
                          Suggested slot: <strong>{relocateSuggestions[relocateIndex].slotCode}</strong> ({relocateSuggestions[relocateIndex].areaCode})
                        </div>
                        {relocateMessage && <div className="small text-muted mb-2">{relocateMessage}</div>}
                        <div className="d-flex gap-2 flex-wrap align-items-center">
                          <button
                            type="button"
                            className="btn btn-sm btn-outline-secondary"
                            disabled={busy || relocateIndex <= 0}
                            onClick={() => setRelocateIndex((i) => Math.max(0, i - 1))}
                          >
                            <i className="bi bi-chevron-left me-1" />Previous
                          </button>
                          <span className="small text-muted">{relocateIndex + 1} / {relocateSuggestions.length}</span>
                          <button
                            type="button"
                            className="btn btn-sm btn-outline-secondary"
                            disabled={busy || relocateIndex >= relocateSuggestions.length - 1}
                            onClick={() => setRelocateIndex((i) => Math.min(relocateSuggestions.length - 1, i + 1))}
                          >
                            Next<i className="bi bi-chevron-right ms-1" />
                          </button>
                          <button
                            type="button"
                            className="btn btn-sm btn-primary ms-2"
                            disabled={busy}
                            onClick={() => {
                              const slot = relocateSuggestions[relocateIndex]
                              setRelocateSlot(slot)
                              // Auto-fill the customer-visible reply with the chosen slot;
                              // staff can still edit it.
                              setReplyText(`Your slot has been relocated to ${slot.slotCode}.`)
                            }}
                          >
                            Select this slot
                          </button>
                        </div>
                      </>
                    ) : (
                      <div className="small">
                        {relocateMessage || 'No available slot of this vehicle type.'}
                      </div>
                    )}
                  </div>
                )}

                {pendingAction === 'checkout' && (
                  <div className="alert alert-info mt-3 mb-0 py-2 small">
                    <i className="bi bi-box-arrow-right me-1" />
                    {checkoutDecision
                      ? <>Payment decision: <strong>{checkoutDecision === 'paid' ? 'Cash Paid' : 'Unpaid'}</strong> — the check-out will be completed when you press “Save reply / note”.</>
                      : <>Choose the checkout payment to confirm, then press “Save reply / note”.</>}
                    {checkoutDecision ? (
                      <button type="button" className="btn btn-sm btn-outline-secondary ms-2" disabled={busy} onClick={() => setCheckoutConfirm(true)}>
                        Change
                      </button>
                    ) : (
                      <button type="button" className="btn btn-sm btn-outline-primary ms-2" disabled={busy} onClick={() => setCheckoutConfirm(true)}>
                        Choose payment
                      </button>
                    )}
                  </div>
                )}
              </div>
            )}

            <form onSubmit={saveReply}>
              <div className="p-3 mb-3 rounded border" style={{ background: '#f8fafc' }}>
                <label className="form-label fw-semibold mb-2">Report Issue Status</label>
                {isActionIssue ? (
                  pendingAction || isFinal ? (
                    <div className="d-flex align-items-center gap-2 flex-wrap">
                      {statusBadge(pendingStatus || selected.status)}
                      <span className="small text-muted">
                        {pendingAction
                          ? `Will be marked ${pendingStatus} when you press “Save reply / note”.`
                          : selected.status.toLowerCase() === 'resolved'
                            ? (selected.staffAction === 'relocate'
                                ? 'Resolved by staff relocation.'
                                : selected.staffAction === 'checkout'
                                  ? 'Resolved by staff check-out.'
                                  : 'This issue has been resolved.')
                            : selected.status.toLowerCase() === 'rejected'
                              ? 'This issue has been rejected.'
                              : selected.status.toLowerCase() === 'escalated'
                                ? 'This issue has been escalated to management.'
                                : `This issue is marked as ${selected.status}.`}
                      </span>
                    </div>
                  ) : (
                    <div className="small text-muted">No action taken yet — press one of the action buttons above.</div>
                  )
                ) : (
                  <>
                    <select
                      className="form-select"
                      style={{ maxWidth: '220px' }}
                      value={statusChoice}
                      onChange={(e) => setStatusChoice(e.target.value as '' | 'in_progress' | 'escalated' | 'resolved' | 'rejected' | 'closed')}
                      disabled={busy || isFinal}
                    >
                      <option value="">Keep current status</option>
                      <option value="in_progress">In Progress</option>
                      <option value="escalated">Escalated (Management)</option>
                      <option value="resolved">Resolved</option>
                      <option value="rejected">Rejected</option>
                      <option value="closed">Closed</option>
                    </select>
                    {isFinal && (
                      <div className="text-muted small mt-2">
                        This issue has been {selected.status} and can no longer be edited.
                      </div>
                    )}
                  </>
                )}
              </div>

              <label className="form-label fw-semibold">Reply to customer (visible)</label>
              <textarea className="form-control mb-3" rows={2} value={replyText} onChange={(e) => setReplyText(e.target.value)} placeholder="e.g. Your car is at slot A-12…" disabled={busy || isFinal} />
              <label className="form-label fw-semibold">Internal note (staff only)</label>
              <textarea className="form-control mb-3" rows={2} value={noteText} onChange={(e) => setNoteText(e.target.value)} disabled={busy || isFinal} />
              <div className="d-flex gap-2 flex-wrap align-items-center">
                <button type="submit" className="btn sp-btn-teal" disabled={busy || isFinal}>Save reply / note</button>
                {pendingAction && (
                  <span className="small text-muted">
                    Saving will also apply the {pendingAction === 'reject' ? 'Reject' : pendingAction === 'relocate' ? 'Relocate' : 'Check-out'} action.
                  </span>
                )}
              </div>
            </form>
          </div>
          <div className="sp-modal-footer">
            <button type="button" className="btn btn-outline-secondary" onClick={() => setSelected(null)} disabled={busy}>Close</button>
          </div>
        </Modal>
      )}

      {checkoutConfirm && selected && (
        <Modal onClose={() => !busy && setCheckoutConfirm(false)}>
          <div className="p-4" style={{ minWidth: 360 }}>
            <h5 className="fw-bold mb-1">Choose Checkout Payment</h5>
            <p className="small text-muted mb-3">
              Confirm cash collection or record the balance as unpaid. Unpaid creates an immediate debt and financial blacklist for either a guest or account customer.
            </p>
            <div className="border rounded-3 p-3 mb-3 bg-light small">
              <div className="d-flex justify-content-between py-1">
                <span className="text-muted">Booking</span>
                <strong>#{selected.session?.bookingId ?? '-'}</strong>
              </div>
              <div className="d-flex justify-content-between py-1">
                <span className="text-muted">Plate</span>
                <strong>{selected.session?.licensePlate || '-'}</strong>
              </div>
              <div className="d-flex justify-content-between py-1">
                <span className="text-muted">Slot</span>
                <strong>{selected.session?.slotCode || '-'}{selected.session?.areaCode ? ` (${selected.session.areaCode})` : ''}</strong>
              </div>
              <div className="d-flex justify-content-between py-1">
                <span className="text-muted">Payment Method</span>
                <strong>{formatPaymentMethodLabel(selected.session?.paymentMethod)}</strong>
              </div>
            </div>
            <div className="d-flex gap-2 flex-wrap">
              <button className="btn btn-outline-warning fw-semibold flex-grow-1" onClick={() => chooseCheckoutDecision('unpaid')} disabled={busy}>
                Unpaid
              </button>
              <button className="btn btn-success fw-semibold flex-grow-1" onClick={() => chooseCheckoutDecision('paid')} disabled={busy}>
                {busy ? 'Processing...' : 'Cash Paid'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {checkoutResult && (
        <Modal onClose={() => setCheckoutResult(null)}>
          <div className="p-4 text-center">
            <i className={`bi ${CHECKOUT_TONE_META[checkoutResult.tone].icon} ${CHECKOUT_TONE_META[checkoutResult.tone].color}`} style={{ fontSize: '2.75rem' }} />
            <h5 className="fw-bold mt-2 mb-1">{CHECKOUT_TONE_META[checkoutResult.tone].title}</h5>
            <p className="text-muted mb-4">{checkoutResult.message}</p>
            <button className="btn sp-btn-teal fw-semibold px-4" onClick={() => setCheckoutResult(null)}>Close</button>
          </div>
        </Modal>
      )}

      {previewAttachment && (
        <AttachmentLightbox
          fileName={previewAttachment.fileName}
          filePath={previewAttachment.filePath}
          fileType={previewAttachment.fileType}
          onClose={() => setPreviewAttachment(null)}
        />
      )}
      </>
    </>
  )
}
