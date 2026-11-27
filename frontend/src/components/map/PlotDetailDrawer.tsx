import { useEffect, useState } from 'react'
import { ENDPOINTS } from '../../api/endpoints'
import { apiUrl } from '../../pages/admin/adminApi'
import {
  AMENITY_OPTIONS,
  formatVnd,
  type FeeCalculationResponse,
  type PlotDetail,
} from '../../types/parkingPlot'

interface PlotDetailDrawerProps {
  plot: PlotDetail | null
  loading: boolean
  isAuthenticated: boolean
  onClose: () => void
  onGoToLocation: (plot: { plotId: number; latitude: number; longitude: number }) => void
}

export default function PlotDetailDrawer({
  plot,
  loading,
  isAuthenticated,
  onClose,
  onGoToLocation,
}: PlotDetailDrawerProps) {
  const [selectedVehicleTypeId, setSelectedVehicleTypeId] = useState<number>(0)
  const [durationMinutes, setDurationMinutes] = useState<number>(120)
  const [checkInTime, setCheckInTime] = useState('')
  const [checkOutTime, setCheckOutTime] = useState('')
  const [useExactWindow, setUseExactWindow] = useState(false)
  const [calcResult, setCalcResult] = useState<FeeCalculationResponse | null>(null)
  const [calcLoading, setCalcLoading] = useState(false)
  const [calcError, setCalcError] = useState('')
  const [copied, setCopied] = useState(false)

  useEffect(() => {
    setCalcResult(null)
    setCalcError('')
    if (plot?.vehicleFees?.length) {
      setSelectedVehicleTypeId(plot.vehicleFees[0].vehicleTypeId)
    } else {
      setSelectedVehicleTypeId(0)
    }
  }, [plot?.plotId])

  if (!plot && !loading) return null

  const handleCopyAddress = () => {
    if (!plot) return
    const full = [plot.addressLine, plot.wardDistrict, plot.city].filter(Boolean).join(', ')
    void navigator.clipboard?.writeText(full)
    setCopied(true)
    window.setTimeout(() => setCopied(false), 1800)
  }

  const handleCalculateFee = async () => {
    if (!plot || !selectedVehicleTypeId) return
    setCalcError('')
    setCalcLoading(true)
    try {
      const payload = useExactWindow
        ? { vehicleTypeId: selectedVehicleTypeId, checkInTime, checkOutTime }
        : { vehicleTypeId: selectedVehicleTypeId, durationMinutes }

      const res = await fetch(apiUrl(ENDPOINTS.public.parkingPlots.calculateFee(plot.plotId)), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      })
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Could not calculate parking fee.')
      }
      setCalcResult(data as FeeCalculationResponse)
    } catch (err: any) {
      setCalcError(err?.message || 'Could not calculate parking fee.')
    } finally {
      setCalcLoading(false)
    }
  }

  return (
    <div
      className="position-fixed top-0 end-0 h-100 bg-white shadow-lg border-start overflow-auto"
      style={{ width: 'min(480px, 100vw)', zIndex: 1050, padding: '1.25rem' }}
      role="dialog"
      aria-label="Parking plot details"
    >
      <div className="d-flex justify-content-between align-items-start border-bottom pb-3 mb-3">
        <div>
          <span className="badge bg-success-subtle text-success border border-success-subtle mb-1">
            {plot?.isOpen24h ? 'Open 24/7' : (plot?.operatingHours || 'Scheduled Hours')}
          </span>
          <h2 className="h5 fw-bold m-0">{loading ? 'Loading plot…' : plot?.name}</h2>
          {plot?.ownerBusinessName && (
            <div className="small text-muted">{plot.ownerBusinessName}</div>
          )}
        </div>
        <button type="button" className="btn-close" aria-label="Close" onClick={onClose} />
      </div>

      {loading && (
        <div className="py-5 text-center text-muted">
          <span className="spinner-border spinner-border-sm me-2" />
          Loading parking details…
        </div>
      )}

      {!loading && plot && (
        <div className="d-flex flex-column gap-3">
          {/* Photos */}
          {plot.photos.length > 0 && (
            <div className="d-flex gap-2 overflow-auto pb-1">
              {plot.photos.map((photo) => (
                <img
                  key={photo.photoId}
                  src={apiUrl(photo.filePath)}
                  alt={photo.fileName}
                  style={{ width: 160, height: 108, objectFit: 'cover', borderRadius: 10, flexShrink: 0 }}
                />
              ))}
            </div>
          )}

          {/* Address & Go to location CTA */}
          <div className="p-3 rounded-3 bg-light border">
            <div className="small fw-semibold mb-1">
              <i className="bi bi-geo-alt-fill text-danger me-1" />
              {[plot.addressLine, plot.wardDistrict, plot.city].filter(Boolean).join(', ')}
            </div>
            <div className="d-flex flex-wrap gap-2 mt-2">
              <button
                type="button"
                className="btn btn-primary btn-sm"
                onClick={() => onGoToLocation(plot)}
              >
                <i className="bi bi-sign-turn-right-fill me-1" />
                {isAuthenticated ? 'Go to location (Google Maps)' : 'Sign in to Go to location'}
              </button>
              <button type="button" className="btn btn-outline-secondary btn-sm" onClick={handleCopyAddress}>
                <i className="bi bi-clipboard me-1" />
                {copied ? 'Copied!' : 'Copy Address'}
              </button>
            </div>
          </div>

          {/* Allowed Vehicle Types & Fee Schedule */}
          <div>
            <h3 className="h6 fw-bold mb-2">Allowed Vehicle Types &amp; Fees</h3>
            <div className="table-responsive">
              <table className="table table-sm table-bordered align-middle mb-0" style={{ fontSize: '0.82rem' }}>
                <thead className="table-light">
                  <tr>
                    <th>Vehicle</th>
                    <th>Model</th>
                    <th>Base</th>
                    <th>Extra / Cap</th>
                  </tr>
                </thead>
                <tbody>
                  {plot.vehicleFees.map((fee) => (
                    <tr key={fee.vehicleTypeId}>
                      <td className="fw-semibold">
                        <i className={`bi ${fee.iconName || 'bi-car-front-fill'} me-1 text-primary`} />
                        {fee.vehicleTypeName}
                        {fee.capacity ? <div className="text-muted fw-normal">{fee.capacity} slots</div> : null}
                      </td>
                      <td>{fee.pricingModel.replace(/_/g, ' ')}</td>
                      <td className="fw-semibold">{formatVnd(fee.baseFee)}</td>
                      <td>
                        {fee.extraHourFee != null && <div>+{formatVnd(fee.extraHourFee)}/h</div>}
                        {fee.dailyMaxFee != null && <div className="text-muted">Max {formatVnd(fee.dailyMaxFee)}/d</div>}
                        {fee.overnightFee != null && <div className="text-muted">Night {formatVnd(fee.overnightFee)}</div>}
                        {fee.monthlyFee != null && <div className="text-muted">Month {formatVnd(fee.monthlyFee)}</div>}
                        {fee.feeNote && <div className="text-muted fst-italic">{fee.feeNote}</div>}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          {/* Backend Parking Fee Calculator */}
          {plot.vehicleFees.length > 0 && (
            <div className="p-3 rounded-3 border bg-body-tertiary">
              <div className="d-flex justify-content-between align-items-center mb-2">
                <h3 className="h6 fw-bold m-0">
                  <i className="bi bi-calculator me-1 text-primary" />
                  Parking Fee Estimator
                </h3>
                <button
                  type="button"
                  className="btn btn-link btn-sm p-0 text-decoration-none"
                  onClick={() => setUseExactWindow((v) => !v)}
                >
                  {useExactWindow ? 'Use duration' : 'Use check-in/out'}
                </button>
              </div>

              <div className="row g-2 mb-2">
                <div className="col-12">
                  <select
                    className="form-select form-select-sm"
                    value={selectedVehicleTypeId}
                    onChange={(e) => setSelectedVehicleTypeId(Number(e.target.value))}
                  >
                    {plot.vehicleFees.map((fee) => (
                      <option key={fee.vehicleTypeId} value={fee.vehicleTypeId}>
                        {fee.vehicleTypeName} ({fee.pricingModel.replace(/_/g, ' ')})
                      </option>
                    ))}
                  </select>
                </div>
                {!useExactWindow ? (
                  <div className="col-12">
                    <label className="form-label small mb-1">Estimated stay (minutes)</label>
                    <input
                      type="number"
                      min={1}
                      max={525600}
                      className="form-control form-control-sm"
                      value={durationMinutes}
                      onChange={(e) => setDurationMinutes(Math.max(1, Number(e.target.value) || 60))}
                    />
                  </div>
                ) : (
                  <>
                    <div className="col-6">
                      <label className="form-label small mb-1">Check-in</label>
                      <input
                        type="datetime-local"
                        className="form-control form-control-sm"
                        value={checkInTime}
                        onChange={(e) => setCheckInTime(e.target.value)}
                      />
                    </div>
                    <div className="col-6">
                      <label className="form-label small mb-1">Check-out</label>
                      <input
                        type="datetime-local"
                        className="form-control form-control-sm"
                        value={checkOutTime}
                        onChange={(e) => setCheckOutTime(e.target.value)}
                      />
                    </div>
                  </>
                )}
              </div>

              <button
                type="button"
                className="btn btn-outline-primary btn-sm w-100"
                disabled={calcLoading}
                onClick={() => void handleCalculateFee()}
              >
                {calcLoading ? 'Calculating…' : 'Calculate Estimated Fee'}
              </button>

              {calcError && <div className="small text-danger mt-2">{calcError}</div>}

              {calcResult && (
                <div className="mt-2 pt-2 border-top small">
                  <div className="d-flex justify-content-between fw-bold fs-6">
                    <span>Estimated Total:</span>
                    <span className="text-primary">{formatVnd(calcResult.totalFee)}</span>
                  </div>
                  {calcResult.breakdown.map((item, idx) => (
                    <div key={idx} className="d-flex justify-content-between text-muted">
                      <span>{item.label} × {item.quantity}</span>
                      <span>{formatVnd(item.amount)}</span>
                    </div>
                  ))}
                  {calcResult.dailyCapSavings > 0 && (
                    <div className="text-success mt-1">
                      Daily cap saved you {formatVnd(calcResult.dailyCapSavings)}!
                    </div>
                  )}
                  {calcResult.monthlyPassRecommended && calcResult.monthlyFee != null && (
                    <div className="alert alert-info py-1 px-2 mt-2 mb-0 small">
                      Tip: A monthly pass ({formatVnd(calcResult.monthlyFee)}) is cheaper for this stay.
                    </div>
                  )}
                </div>
              )}
            </div>
          )}

          {/* Amenities */}
          {plot.amenities.length > 0 && (
            <div>
              <h3 className="h6 fw-bold mb-2">Amenities</h3>
              <div className="d-flex flex-wrap gap-1">
                {plot.amenities.map((code) => {
                  const meta = AMENITY_OPTIONS.find((a) => a.code === code)
                  return (
                    <span key={code} className="badge bg-light text-dark border fw-normal py-1 px-2">
                      <i className={`bi ${meta?.icon || 'bi-check2'} me-1 text-primary`} />
                      {meta?.label || code}
                    </span>
                  )
                })}
              </div>
            </div>
          )}

          {/* Additional Information from Owner */}
          {plot.additionalInfo && (
            <div className="p-3 rounded-3 border-start border-4 border-primary bg-primary-subtle bg-opacity-25">
              <div className="fw-bold small mb-1">Additional Information from Owner</div>
              <div className="small" style={{ whiteSpace: 'pre-wrap' }}>{plot.additionalInfo}</div>
            </div>
          )}

          {/* Contact */}
          {(plot.contactPhone || plot.ownerSupportEmail) && (
            <div className="small text-muted border-top pt-2">
              {plot.contactPhone && <div><i className="bi bi-telephone me-1" />Contact: {plot.contactPhone}</div>}
              {plot.ownerSupportEmail && <div><i className="bi bi-envelope me-1" />Support: {plot.ownerSupportEmail}</div>}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
