import { useEffect, useState, type FormEvent } from 'react'
import { requestJson, formatDate } from '../admin/adminApi'
import { Alert, Modal, ModalHeader, Toast } from '../admin/adminShared'

/* ── Types ─────────────────────────────────────────────────────────────── */

type DamageIncident = {
  damageIncidentId: number
  bookingId: number | null
  ticketId: number | null
  staffId: number
  customerName: string
  customerPhone: string
  licensePlate: string
  description: string
  estimatedCost: number | null
  severity: string
  photoUrls: string | null
  status: string
  damageType: string
  sourceType: string | null
  sourceId: number | null
  reviewedBy: number | null
  reviewNote: string | null
  finalChargeAmount: number | null
  chargeMethod: string | null
  createdAt: string
  updatedAt: string
  resolvedAt: string
}

/* ── Helpers ───────────────────────────────────────────────────────────── */

function statusBadge(status: string) {
  const norm = (status || '').toLowerCase()
  if (norm === 'resolved') {
    return <span className="badge" style={{ background: '#f0fdf4', color: '#15803d' }}><i className="bi bi-check-circle me-1" />Resolved</span>
  }
  if (norm === 'open') {
    return <span className="badge" style={{ background: '#fef3c7', color: '#92400e' }}><i className="bi bi-hourglass-split me-1" />Open</span>
  }
  return <span className="badge bg-secondary">{status || '-'}</span>
}

function typeBadge(damageType: string) {
  const norm = (damageType || 'vehicle').toLowerCase()
  if (norm === 'infrastructure') {
    return <span className="badge" style={{ background: '#eff6ff', color: '#1d4ed8' }}><i className="bi bi-building me-1" />Infrastructure</span>
  }
  return <span className="badge" style={{ background: '#f1f5f9', color: '#334155' }}><i className="bi bi-car-front me-1" />Vehicle</span>
}

function sourceLabel(sourceType: string | null, sourceId: number | null) {
  const norm = (sourceType || '').toLowerCase()
  if (norm === 'customer_issue') return `From issue #${sourceId ?? '-'}`
  if (norm === 'feedback') return `From feedback #${sourceId ?? '-'}`
  return 'Manual'
}

const SEVERITY_TONES: Record<string, { bg: string; fg: string }> = {
  low: { bg: '#e0f2fe', fg: '#075985' },
  medium: { bg: '#fef3c7', fg: '#92400e' },
  high: { bg: '#ffedd5', fg: '#9a3412' },
  critical: { bg: '#fee2e2', fg: '#b91c1c' },
}

function severityBadge(severity: string) {
  const norm = (severity || 'medium').toLowerCase()
  const tone = SEVERITY_TONES[norm] || { bg: '#e5e7eb', fg: '#1f2937' }
  return <span className="badge" style={{ background: tone.bg, color: tone.fg }}>{norm}</span>
}

function money(value: number | null | undefined) {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '-'
  return `${Number(value).toLocaleString('vi-VN')} VND`
}

/* ── Component ─────────────────────────────────────────────────────────── */

export default function DamageIncidentsTab() {
  const [incidents, setIncidents] = useState<DamageIncident[]>([])
  const [loading, setLoading] = useState(true)
  const [globalAlert, setGlobalAlert] = useState<{ message: string; type: 'danger' | 'success' | 'warning' } | null>(null)
  const [toast, setToast] = useState<{ message: string; type: 'success' | 'danger' } | null>(null)

  const [filterStatus, setFilterStatus] = useState('')
  const [filterType, setFilterType] = useState('')

  const [selected, setSelected] = useState<DamageIncident | null>(null)
  const [busy, setBusy] = useState(false)

  // Resolve form
  const [resolveNote, setResolveNote] = useState('')
  const [resolveCost, setResolveCost] = useState('')
  const [resolveChargeMethod, setResolveChargeMethod] = useState('manual_invoice')

  // Create form
  const [showCreate, setShowCreate] = useState(false)
  const [createType, setCreateType] = useState<'vehicle' | 'infrastructure'>('vehicle')
  const [createBookingId, setCreateBookingId] = useState('')
  const [createPlate, setCreatePlate] = useState('')
  const [createName, setCreateName] = useState('')
  const [createPhone, setCreatePhone] = useState('')
  const [createDescription, setCreateDescription] = useState('')
  const [createSeverity, setCreateSeverity] = useState('medium')
  const [createCost, setCreateCost] = useState('')

  const load = async () => {
    setLoading(true)
    try {
      const params = new URLSearchParams()
      if (filterStatus) params.append('status', filterStatus)
      if (filterType) params.append('type', filterType)
      const data = await requestJson<DamageIncident[]>(`/api/v1/damage-incidents/list?${params.toString()}`)
      setIncidents(Array.isArray(data) ? data : [])
    } catch (e: unknown) {
      setGlobalAlert({ type: 'danger', message: (e as Error).message || 'Could not load damage incidents.' })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { load() }, []) // eslint-disable-line react-hooks/exhaustive-deps

  function openDetail(incident: DamageIncident) {
    setSelected(incident)
    setResolveNote(incident.reviewNote || '')
    setResolveCost(incident.finalChargeAmount != null ? String(incident.finalChargeAmount) : '')
    setResolveChargeMethod(incident.chargeMethod || 'manual_invoice')
  }

  async function resolve() {
    if (!selected) return
    setBusy(true)
    try {
      await requestJson(`/api/v1/damage-incidents/${selected.damageIncidentId}/resolve`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          note: resolveNote,
          finalCost: resolveCost.trim() ? Number(resolveCost) : null,
          chargeMethod: resolveChargeMethod,
        }),
      })
      setSelected(null)
      setToast({ type: 'success', message: `Incident #${selected.damageIncidentId} resolved.` })
      load()
    } catch (e: unknown) {
      setToast({ type: 'danger', message: (e as Error).message || 'Could not resolve incident.' })
    } finally {
      setBusy(false)
    }
  }

  async function create(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    try {
      const body: Record<string, unknown> = {
        damageType: createType,
        description: createDescription,
        severity: createSeverity,
        estimatedCost: Number(createCost || 0),
        customerName: createName.trim() || null,
        customerPhone: createPhone.trim() || null,
        licensePlate: createPlate.trim() || null,
      }
      if (createType === 'vehicle') {
        body.bookingId = Number(createBookingId)
      }
      const data = await requestJson<{ success: boolean; damageIncidentId: number }>(
        '/api/v1/damage-incidents/create', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify(body),
        })
      setShowCreate(false)
      setCreateDescription('')
      setCreateBookingId('')
      setCreateCost('')
      setToast({ type: 'success', message: `Incident #${data.damageIncidentId} created.` })
      load()
    } catch (e: unknown) {
      setToast({ type: 'danger', message: (e as Error).message || 'Could not create incident.' })
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      {globalAlert && <Alert type={globalAlert.type} message={globalAlert.message} />}
      {toast && <Toast type={toast.type} message={toast.message} />}

      <div className="bg-card-custom p-4 mb-4 border rounded bg-white shadow-sm">
        <div className="row g-2 align-items-end">
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>STATUS</label>
            <select className="form-select form-select-sm" value={filterStatus} onChange={(e) => setFilterStatus(e.target.value)}>
              <option value="">All</option>
              <option value="open">Open</option>
              <option value="resolved">Resolved</option>
            </select>
          </div>
          <div className="col-6 col-md-3 col-lg-2">
            <label className="form-label small fw-semibold text-uppercase text-muted mb-1" style={{ fontSize: '10px' }}>TYPE</label>
            <select className="form-select form-select-sm" value={filterType} onChange={(e) => setFilterType(e.target.value)}>
              <option value="">All</option>
              <option value="vehicle">Vehicle</option>
              <option value="infrastructure">Infrastructure</option>
            </select>
          </div>
          <div className="col d-flex gap-2">
            <button className="btn btn-sm btn-outline-secondary" onClick={() => { setFilterStatus(''); setFilterType(''); load() }}>Reset</button>
            <button className="btn btn-sm sp-btn-teal" onClick={load}>Apply</button>
          </div>
          <div className="col-auto ms-auto">
            <button className="btn btn-sm sp-btn-teal" onClick={() => setShowCreate(true)}>
              <i className="bi bi-plus-lg me-1" />New incident
            </button>
          </div>
        </div>
      </div>

      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table align-middle mb-0">
            <thead className="table-light">
              <tr>
                <th>Incident #</th><th>Type</th><th>Source</th><th>Customer</th><th>Plate</th><th>Severity</th><th>Est. cost</th><th>Status</th><th>Created</th><th></th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr><td colSpan={10} className="text-center text-muted py-4">Loading…</td></tr>
              ) : incidents.length === 0 ? (
                <tr><td colSpan={10} className="text-center text-muted py-4">No damage incidents found.</td></tr>
              ) : incidents.map((inc) => (
                <tr key={inc.damageIncidentId}>
                  <td className="ps-3 fw-semibold">#{inc.damageIncidentId}</td>
                  <td>{typeBadge(inc.damageType)}</td>
                  <td className="small text-muted">{sourceLabel(inc.sourceType, inc.sourceId)}</td>
                  <td>{inc.customerName || '-'}</td>
                  <td>{inc.licensePlate || '-'}</td>
                  <td>{severityBadge(inc.severity)}</td>
                  <td>{money(inc.estimatedCost)}</td>
                  <td>{statusBadge(inc.status)}</td>
                  <td>{formatDate(inc.createdAt)}</td>
                  <td><button className="btn btn-sm btn-outline-primary" onClick={() => openDetail(inc)}>Open</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {selected && (
        <Modal onClose={() => setSelected(null)} size="lg">
          <ModalHeader close={() => setSelected(null)} title={`Damage incident #${selected.damageIncidentId}`} />
          <div className="p-4">
            <div className="d-flex gap-2 mb-3 flex-wrap">
              {statusBadge(selected.status)} {typeBadge(selected.damageType)} {severityBadge(selected.severity)}
            </div>
            <p className="mb-1">
              <strong>Source:</strong> {sourceLabel(selected.sourceType, selected.sourceId)}
            </p>
            <p className="mb-1">
              <strong>Customer:</strong> {selected.customerName || '-'}
              {selected.customerPhone ? ` · ${selected.customerPhone}` : ''}
              {selected.licensePlate ? ` · ${selected.licensePlate}` : ''}
            </p>
            <p className="mb-1"><strong>Booking:</strong> {selected.bookingId ? `#${selected.bookingId}` : '-'}</p>
            <p><strong>Description:</strong> {selected.description || <em className="text-muted">None</em>}</p>

            <div className="row small mb-3">
              <div className="col-6">Estimated cost: <strong>{money(selected.estimatedCost)}</strong></div>
              <div className="col-6">Final charge: <strong>{money(selected.finalChargeAmount)}</strong></div>
              <div className="col-6">Charge method: <strong>{selected.chargeMethod || '-'}</strong></div>
              <div className="col-6">Created: <strong>{formatDate(selected.createdAt)}</strong></div>
              {selected.resolvedAt && <div className="col-6">Resolved: <strong>{formatDate(selected.resolvedAt)}</strong></div>}
            </div>

            {selected.photoUrls && (
              <p className="small text-muted mb-3">Photos: {selected.photoUrls}</p>
            )}

            {(selected.status || '').toLowerCase() === 'open' ? (
              <div className="p-3 rounded border" style={{ background: '#f8fafc' }}>
                <h6 className="fw-bold mb-2">Resolve incident</h6>
                <label className="form-label small fw-semibold text-muted">Internal note</label>
                <textarea className="form-control mb-2" rows={2} value={resolveNote} onChange={(e) => setResolveNote(e.target.value)} placeholder="e.g. unfounded / duplicate, or what was done…" />
                <div className="row g-2">
                  <div className="col-6">
                    <label className="form-label small fw-semibold text-muted">Final charge (VND, optional)</label>
                    <input className="form-control" type="number" value={resolveCost} onChange={(e) => setResolveCost(e.target.value)} />
                  </div>
                  <div className="col-6">
                    <label className="form-label small fw-semibold text-muted">Charge method</label>
                    <select className="form-select" value={resolveChargeMethod} onChange={(e) => setResolveChargeMethod(e.target.value)}>
                      <option value="manual_invoice">Manual invoice</option>
                      <option value="cash">Cash</option>
                      <option value="card">Card</option>
                      <option value="vnpay">VNPay</option>
                    </select>
                  </div>
                </div>
                <div className="d-flex gap-2 mt-3">
                  <button className="btn sp-btn-teal" onClick={resolve} disabled={busy}>Resolve</button>
                  <button className="btn btn-outline-secondary" onClick={() => setSelected(null)} disabled={busy}>Close</button>
                </div>
              </div>
            ) : (
              <div className="text-muted small">This incident is resolved and can no longer be edited.</div>
            )}
          </div>
        </Modal>
      )}

      {showCreate && (
        <Modal onClose={() => setShowCreate(false)} size="lg">
          <ModalHeader close={() => setShowCreate(false)} title="New damage incident" />
          <form onSubmit={create}>
            <div className="p-4">
              <div className="row g-3">
                <div className="col-6">
                  <label className="form-label fw-semibold">Damage type</label>
                  <select className="form-select" value={createType} onChange={(e) => setCreateType(e.target.value as 'vehicle' | 'infrastructure')}>
                    <option value="vehicle">Vehicle</option>
                    <option value="infrastructure">Infrastructure</option>
                  </select>
                </div>
                <div className="col-6">
                  <label className="form-label fw-semibold">Severity</label>
                  <select className="form-select" value={createSeverity} onChange={(e) => setCreateSeverity(e.target.value)}>
                    <option value="low">Low</option>
                    <option value="medium">Medium</option>
                    <option value="high">High</option>
                    <option value="critical">Critical</option>
                  </select>
                </div>
                {createType === 'vehicle' && (
                  <div className="col-6">
                    <label className="form-label fw-semibold">Booking #</label>
                    <input className="form-control" type="number" value={createBookingId} onChange={(e) => setCreateBookingId(e.target.value)} required />
                  </div>
                )}
                <div className="col-6">
                  <label className="form-label fw-semibold">License plate (optional)</label>
                  <input className="form-control" value={createPlate} onChange={(e) => setCreatePlate(e.target.value)} />
                </div>
                <div className="col-6">
                  <label className="form-label fw-semibold">Customer name (optional)</label>
                  <input className="form-control" value={createName} onChange={(e) => setCreateName(e.target.value)} />
                </div>
                <div className="col-6">
                  <label className="form-label fw-semibold">Customer phone (optional)</label>
                  <input className="form-control" value={createPhone} onChange={(e) => setCreatePhone(e.target.value)} />
                </div>
                <div className="col-6">
                  <label className="form-label fw-semibold">Estimated cost (VND)</label>
                  <input className="form-control" type="number" value={createCost} onChange={(e) => setCreateCost(e.target.value)} required />
                </div>
                <div className="col-12">
                  <label className="form-label fw-semibold">Description</label>
                  <textarea className="form-control" rows={3} value={createDescription} onChange={(e) => setCreateDescription(e.target.value)} required />
                </div>
              </div>
            </div>
            <div className="sp-modal-footer">
              <button type="button" className="btn btn-outline-secondary" onClick={() => setShowCreate(false)} disabled={busy}>Cancel</button>
              <button type="submit" className="btn sp-btn-teal" disabled={busy}>Create incident</button>
            </div>
          </form>
        </Modal>
      )}
    </>
  )
}
