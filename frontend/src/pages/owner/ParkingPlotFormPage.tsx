import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import StepProgress from '../../components/StepProgress'
import LocationPickerMap from '../../components/map/LocationPickerMap'
import { ENDPOINTS } from '../../api/endpoints'
import { apiUrl, requestJson } from '../admin/adminApi'
import {
  AMENITY_OPTIONS,
  formatVnd,
  type OwnerPlotDetail,
  type PlotPhoto,
  type PricingModel,
  type VehicleType,
} from '../../types/parkingPlot'
import styles from './OwnerPortal.module.css'

interface FeeDraftRow {
  enabled: boolean
  vehicleTypeId: number
  vehicleTypeName: string
  pricingModel: PricingModel
  baseFee: string
  extraHourFee: string
  dailyMaxFee: string
  overnightFee: string
  monthlyFee: string
  capacity: string
  feeNote: string
}

const STEP_LABELS = [
  '1. Location & Pin',
  '2. Hours & Amenities',
  '3. Vehicle Fee Schedule',
  '4. Photos & Publish',
]

export default function ParkingPlotFormPage() {
  const { plotId } = useParams<{ plotId?: string }>()
  const isEdit = Boolean(plotId)
  const navigate = useNavigate()

  const [step, setStep] = useState(1)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})

  // Form fields
  const [name, setName] = useState('')
  const [addressLine, setAddressLine] = useState('')
  const [wardDistrict, setWardDistrict] = useState('')
  const [city, setCity] = useState('Ho Chi Minh City')
  const [latitude, setLatitude] = useState(10.7769)
  const [longitude, setLongitude] = useState(106.7009)
  const [totalCapacity, setTotalCapacity] = useState('')
  const [isOpen24h, setIsOpen24h] = useState(true)
  const [operatingHours, setOperatingHours] = useState('24/7')
  const [contactPhone, setContactPhone] = useState('')
  const [additionalInfo, setAdditionalInfo] = useState('')
  const [amenities, setAmenities] = useState<string[]>([])
  const [feeRows, setFeeRows] = useState<FeeDraftRow[]>([])

  // Photo state & policy
  const [existingPhotos, setExistingPhotos] = useState<PlotPhoto[]>([])
  const [pendingFiles, setPendingFiles] = useState<File[]>([])
  const [maxPhotoCount, setMaxPhotoCount] = useState(10)
  const [maxPhotoSizeMb, setMaxPhotoSizeMb] = useState(10)
  const [allowedPhotoTypes, setAllowedPhotoTypes] = useState('jpg,jpeg,png,webp')

  useEffect(() => {
    let active = true
    async function init() {
      setLoading(true)
      setError('')
      try {
        const [vtRes, cfgRes, existingRes] = await Promise.all([
          fetch(apiUrl(ENDPOINTS.public.vehicleTypes)).then((r) => r.json()),
          fetch(apiUrl(ENDPOINTS.public.config)).then((r) => r.json()).catch(() => ({})),
          isEdit && plotId
            ? requestJson<{ success: boolean; plot: OwnerPlotDetail }>(
                ENDPOINTS.owner.parkingPlots.byId(plotId)
              )
            : Promise.resolve(null),
        ])
        if (!active) return

        if (cfgRes?.PARKING_IMAGE_MAX_COUNT) setMaxPhotoCount(Number(cfgRes.PARKING_IMAGE_MAX_COUNT) || 10)
        if (cfgRes?.PARKING_IMAGE_MAX_SIZE_MB) setMaxPhotoSizeMb(Number(cfgRes.PARKING_IMAGE_MAX_SIZE_MB) || 10)
        if (cfgRes?.PARKING_IMAGE_ALLOWED_TYPES) setAllowedPhotoTypes(String(cfgRes.PARKING_IMAGE_ALLOWED_TYPES))

        const vts: VehicleType[] = Array.isArray(vtRes?.vehicleTypes) ? vtRes.vehicleTypes : []
        const existingPlot = existingRes?.plot

        if (existingPlot) {
          setName(existingPlot.name || '')
          setAddressLine(existingPlot.addressLine || '')
          setWardDistrict(existingPlot.wardDistrict || '')
          setCity(existingPlot.city || 'Ho Chi Minh City')
          setLatitude(Number(existingPlot.latitude) || 10.7769)
          setLongitude(Number(existingPlot.longitude) || 106.7009)
          setTotalCapacity(existingPlot.totalCapacity != null ? String(existingPlot.totalCapacity) : '')
          setIsOpen24h(Boolean(existingPlot.isOpen24h))
          setOperatingHours(existingPlot.operatingHours || '06:00 - 22:00')
          setContactPhone(existingPlot.contactPhone || '')
          setAdditionalInfo(existingPlot.additionalInfo || '')
          setAmenities(Array.isArray(existingPlot.amenities) ? existingPlot.amenities : [])
          setExistingPhotos(Array.isArray(existingPlot.photos) ? existingPlot.photos : [])
        }

        const existingFeeByVt = new Map<number, any>(
          (existingPlot?.vehicleFees || []).map((vf) => [vf.vehicleTypeId, vf])
        )

        setFeeRows(
          vts.map((vt, idx) => {
            const match = existingFeeByVt.get(vt.vehicleTypeId)
            return {
              enabled: match ? match.isActive !== false : !existingPlot && idx === 0,
              vehicleTypeId: vt.vehicleTypeId,
              vehicleTypeName: vt.displayName,
              pricingModel: (match?.pricingModel as PricingModel) || 'HOURLY',
              baseFee: match?.baseFee != null ? String(match.baseFee) : idx === 0 ? '10000' : '25000',
              extraHourFee: match?.extraHourFee != null ? String(match.extraHourFee) : '',
              dailyMaxFee: match?.dailyMaxFee != null ? String(match.dailyMaxFee) : '',
              overnightFee: match?.overnightFee != null ? String(match.overnightFee) : '',
              monthlyFee: match?.monthlyFee != null ? String(match.monthlyFee) : '',
              capacity: match?.capacity != null ? String(match.capacity) : '',
              feeNote: match?.feeNote || '',
            }
          })
        )
      } catch (err: any) {
        if (active) setError(err?.message || 'Unable to load parking plot wizard.')
      } finally {
        if (active) setLoading(false)
      }
    }
    void init()
    return () => {
      active = false
    }
  }, [isEdit, plotId])

  const updateFeeRow = (vehicleTypeId: number, patch: Partial<FeeDraftRow>) => {
    setFeeRows((prev) =>
      prev.map((row) => (row.vehicleTypeId === vehicleTypeId ? { ...row, ...patch } : row))
    )
  }

  const toggleAmenity = (code: string) => {
    setAmenities((prev) => (prev.includes(code) ? prev.filter((c) => c !== code) : [...prev, code]))
  }

  const handlePendingFiles = (files: FileList | null) => {
    if (!files) return
    setError('')
    const selected = Array.from(files)
    if (existingPhotos.length + pendingFiles.length + selected.length > maxPhotoCount) {
      setError(`Maximum ${maxPhotoCount} photos allowed per parking plot.`)
      return
    }
    const maxBytes = maxPhotoSizeMb * 1024 * 1024
    for (const f of selected) {
      if (f.size > maxBytes) {
        setError(`"${f.name}" exceeds the ${maxPhotoSizeMb} MB limit.`)
        return
      }
    }
    setPendingFiles((prev) => [...prev, ...selected])
  }

  const handleDeleteExistingPhoto = async (photoId: number) => {
    if (!plotId) return
    try {
      await requestJson(ENDPOINTS.owner.parkingPlots.deletePhoto(plotId, photoId), {
        method: 'DELETE',
      })
      setExistingPhotos((prev) => prev.filter((p) => p.photoId !== photoId))
    } catch (err: any) {
      setError(err?.message || 'Unable to delete photo.')
    }
  }

  const uploadQueuedPhotos = async (targetPlotId: number) => {
    if (pendingFiles.length === 0) return
    const formData = new FormData()
    pendingFiles.forEach((f) => formData.append('photos', f))
    const res = await requestJson<{ success: boolean; photos: PlotPhoto[] }>(
      ENDPOINTS.owner.parkingPlots.photos(targetPlotId),
      {
        method: 'POST',
        body: formData,
      }
    )
    if (Array.isArray(res.photos)) {
      setExistingPhotos(res.photos)
      setPendingFiles([])
    }
  }

  const handleSave = async (saveAsDraft: boolean) => {
    setError('')
    setSuccess('')
    setFieldErrors({})
    setSaving(true)

    try {
      const enabledFees = feeRows
        .filter((r) => r.enabled)
        .map((r) => ({
          vehicleTypeId: r.vehicleTypeId,
          pricingModel: r.pricingModel,
          baseFee: r.pricingModel === 'FREE' ? 0 : Number(r.baseFee || 0),
          extraHourFee: r.extraHourFee ? Number(r.extraHourFee) : null,
          dailyMaxFee: r.dailyMaxFee ? Number(r.dailyMaxFee) : null,
          overnightFee: r.overnightFee ? Number(r.overnightFee) : null,
          monthlyFee: r.monthlyFee ? Number(r.monthlyFee) : null,
          capacity: r.capacity ? Number(r.capacity) : null,
          feeNote: r.feeNote.trim() || null,
          currency: 'VND',
          isActive: true,
        }))

      const payload = {
        name: name.trim(),
        addressLine: addressLine.trim(),
        wardDistrict: wardDistrict.trim() || null,
        city: city.trim(),
        latitude: Number(latitude),
        longitude: Number(longitude),
        totalCapacity: totalCapacity ? Number(totalCapacity) : null,
        isOpen24h,
        operatingHours: isOpen24h ? '24/7' : operatingHours.trim(),
        contactPhone: contactPhone.trim() || null,
        additionalInfo: additionalInfo.trim() || null,
        amenities,
        saveAsDraft,
        vehicleFees: enabledFees,
      }

      const targetUrl =
        isEdit && plotId
          ? apiUrl(ENDPOINTS.owner.parkingPlots.byId(plotId))
          : apiUrl(ENDPOINTS.owner.parkingPlots.list)

      const res = await fetch(targetUrl, {
        method: isEdit ? 'PUT' : 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      })
      const data = await res.json().catch(() => ({}))
      if (!res.ok || !data.success || !data.plot) {
        if (data.fieldErrors && typeof data.fieldErrors === 'object') {
          setFieldErrors(data.fieldErrors as Record<string, string>)
        }
        throw new Error(data.message || 'Could not save parking plot.')
      }

      const savedPlotId = data.plot.plotId as number
      if (pendingFiles.length > 0) {
        await uploadQueuedPhotos(savedPlotId)
      }

      setSuccess(saveAsDraft ? 'Saved as draft!' : 'Parking plot published to public map!')
      window.setTimeout(() => {
        navigate('/owner/dashboard')
      }, 650)
    } catch (err: any) {
      setError(err?.message || 'Could not save parking plot.')
    } finally {
      setSaving(false)
    }
  }

  if (loading) {
    return (
      <div className="text-center py-5">
        <div className="spinner-border text-success" role="status" />
        <p className="text-muted small mt-2 mb-0">Loading parking plot form...</p>
      </div>
    )
  }

  return (
    <div className={styles.surfaceCard}>
      <div className="d-flex justify-content-between align-items-center mb-3 pb-3 border-bottom">
        <div>
          <h2 className="fw-bold mb-1" style={{ fontSize: '1.35rem' }}>
            {isEdit ? 'Edit Parking Plot' : 'Create Parking Plot'}
          </h2>
          <p className="text-muted small mb-0">
            Configure location coordinates, operating details, vehicle pricing, and facility photos.
          </p>
        </div>
        <Link to="/owner/dashboard" className="btn btn-sm btn-outline-secondary">
          <i className="bi bi-arrow-left me-1" />
          Back to Portfolio
        </Link>
      </div>

      <StepProgress totalSteps={4} currentStep={step} variant="bars" />

      <div className="d-flex flex-wrap gap-2 mb-4">
        {STEP_LABELS.map((label, idx) => (
          <button
            key={label}
            type="button"
            className={`btn btn-sm fw-semibold ${step === idx + 1 ? 'btn-success' : 'btn-outline-secondary'}`}
            onClick={() => setStep(idx + 1)}
          >
            {label}
          </button>
        ))}
      </div>

      {error && (
        <div className="alert alert-danger py-2 small" role="alert">
          {error}
        </div>
      )}
      {success && (
        <div className="alert alert-success py-2 small" role="alert">
          {success}
        </div>
      )}

      {/* Step 1: Location & Identity */}
      {step === 1 && (
        <div className="row g-3">
          <div className="col-md-6">
            <label htmlFor="plotName" className="form-label fw-semibold">
              Parking Plot Name <span className="text-danger">*</span>
            </label>
            <input
              id="plotName"
              type="text"
              className={`form-control ${fieldErrors.name ? 'is-invalid' : ''}`}
              placeholder="e.g. Ben Thanh Central Garage"
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
            {fieldErrors.name && <div className="invalid-feedback">{fieldErrors.name}</div>}
          </div>

          <div className="col-md-6">
            <label htmlFor="plotCity" className="form-label fw-semibold">
              City / Province <span className="text-danger">*</span>
            </label>
            <input
              id="plotCity"
              type="text"
              className={`form-control ${fieldErrors.city ? 'is-invalid' : ''}`}
              value={city}
              onChange={(e) => setCity(e.target.value)}
            />
            {fieldErrors.city && <div className="invalid-feedback">{fieldErrors.city}</div>}
          </div>

          <div className="col-md-8">
            <label htmlFor="plotAddress" className="form-label fw-semibold">
              Street Address <span className="text-danger">*</span>
            </label>
            <input
              id="plotAddress"
              type="text"
              className={`form-control ${fieldErrors.addressLine ? 'is-invalid' : ''}`}
              placeholder="e.g. 123 Le Loi Street"
              value={addressLine}
              onChange={(e) => setAddressLine(e.target.value)}
            />
            {fieldErrors.addressLine && <div className="invalid-feedback">{fieldErrors.addressLine}</div>}
          </div>

          <div className="col-md-4">
            <label htmlFor="plotDistrict" className="form-label fw-semibold">
              Ward / District
            </label>
            <input
              id="plotDistrict"
              type="text"
              className="form-control"
              placeholder="e.g. District 1"
              value={wardDistrict}
              onChange={(e) => setWardDistrict(e.target.value)}
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="plotLat" className="form-label fw-semibold">
              Latitude
            </label>
            <input
              id="plotLat"
              type="number"
              step="0.000001"
              className="form-control"
              value={latitude}
              onChange={(e) => setLatitude(Number(e.target.value))}
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="plotLng" className="form-label fw-semibold">
              Longitude
            </label>
            <input
              id="plotLng"
              type="number"
              step="0.000001"
              className="form-control"
              value={longitude}
              onChange={(e) => setLongitude(Number(e.target.value))}
            />
          </div>

          <div className="col-12">
            <label className="form-label fw-semibold">Pin Exact Entrance on Map</label>
            <LocationPickerMap
              latitude={latitude}
              longitude={longitude}
              onChange={(coords) => {
                setLatitude(coords.latitude)
                setLongitude(coords.longitude)
                if (coords.addressLine && !addressLine.trim()) setAddressLine(coords.addressLine)
                if (coords.wardDistrict && !wardDistrict.trim()) setWardDistrict(coords.wardDistrict)
                if (coords.city) setCity(coords.city)
              }}
            />
          </div>
        </div>
      )}

      {/* Step 2: Capacity, Hours, Contact & Amenities */}
      {step === 2 && (
        <div className="row g-3">
          <div className="col-md-4">
            <label htmlFor="plotCapacity" className="form-label fw-semibold">
              Total Parking Capacity
            </label>
            <input
              id="plotCapacity"
              type="number"
              min={1}
              className="form-control"
              placeholder="e.g. 120"
              value={totalCapacity}
              onChange={(e) => setTotalCapacity(e.target.value)}
            />
          </div>

          <div className="col-md-4">
            <label htmlFor="plotPhone" className="form-label fw-semibold">
              Site Contact Phone
            </label>
            <input
              id="plotPhone"
              type="text"
              className="form-control"
              placeholder="Defaults to account phone if blank"
              value={contactPhone}
              onChange={(e) => setContactPhone(e.target.value)}
            />
          </div>

          <div className="col-md-4 d-flex align-items-end">
            <div className="form-check form-switch mb-2">
              <input
                id="plotOpen24h"
                type="checkbox"
                className="form-check-input"
                checked={isOpen24h}
                onChange={(e) => {
                  const checked = e.target.checked
                  setIsOpen24h(checked)
                  setOperatingHours(checked ? '24/7' : '06:00 - 22:00')
                }}
              />
              <label htmlFor="plotOpen24h" className="form-check-label fw-semibold">
                Open 24/7
              </label>
            </div>
          </div>

          {!isOpen24h && (
            <div className="col-12">
              <label htmlFor="plotHours" className="form-label fw-semibold">
                Operating Hours <span className="text-danger">*</span>
              </label>
              <input
                id="plotHours"
                type="text"
                className="form-control"
                placeholder="e.g. Mon-Sun 06:00 - 22:30"
                value={operatingHours}
                onChange={(e) => setOperatingHours(e.target.value)}
              />
            </div>
          )}

          <div className="col-12">
            <label className="form-label fw-semibold">Amenities</label>
            <div className="d-flex flex-wrap gap-2">
              {AMENITY_OPTIONS.map((am) => {
                const selected = amenities.includes(am.code)
                return (
                  <button
                    key={am.code}
                    type="button"
                    className={`btn btn-sm fw-semibold ${
                      selected ? 'btn-success' : 'btn-outline-secondary'
                    }`}
                    onClick={() => toggleAmenity(am.code)}
                  >
                    <i className={`bi ${am.icon} me-1`} />
                    {am.label}
                  </button>
                )
              })}
            </div>
          </div>

          <div className="col-12">
            <label htmlFor="plotInfo" className="form-label fw-semibold">
              Driver Notes & Additional Info
            </label>
            <textarea
              id="plotInfo"
              rows={3}
              maxLength={1000}
              className="form-control"
              placeholder="Height clearance, basement levels, ramp access instructions..."
              value={additionalInfo}
              onChange={(e) => setAdditionalInfo(e.target.value)}
            />
          </div>
        </div>
      )}

      {/* Step 3: Vehicle Type Fee Schedules */}
      {step === 3 && (
        <div className="d-flex flex-column gap-3">
          <div className="alert alert-info py-2 small mb-1">
            Enable each vehicle category accepted at this location and define its pricing model. At least one active vehicle fee is required to publish.
          </div>

          {feeRows.map((row) => (
            <div
              key={row.vehicleTypeId}
              className={`border rounded-3 p-3 ${row.enabled ? 'border-success bg-light-subtle' : 'opacity-75'}`}
            >
              <div className="d-flex justify-content-between align-items-center mb-2">
                <div className="form-check form-switch mb-0">
                  <input
                    id={`vt-${row.vehicleTypeId}`}
                    type="checkbox"
                    className="form-check-input"
                    checked={row.enabled}
                    onChange={(e) => updateFeeRow(row.vehicleTypeId, { enabled: e.target.checked })}
                  />
                  <label htmlFor={`vt-${row.vehicleTypeId}`} className="form-check-label fw-bold">
                    {row.vehicleTypeName}
                  </label>
                </div>
                {row.enabled && (
                  <span className="badge bg-success-subtle text-success">
                    Preview: {formatVnd(Number(row.pricingModel === 'FREE' ? 0 : row.baseFee || 0))}
                  </span>
                )}
              </div>

              {row.enabled && (
                <div className="row g-2 mt-1">
                  <div className="col-md-3">
                    <label className="form-label small fw-semibold">Pricing Model</label>
                    <select
                      className="form-select form-select-sm"
                      value={row.pricingModel}
                      onChange={(e) =>
                        updateFeeRow(row.vehicleTypeId, {
                          pricingModel: e.target.value as PricingModel,
                        })
                      }
                    >
                      <option value="HOURLY">Hourly</option>
                      <option value="FLAT_PER_ENTRY">Flat per Entry</option>
                      <option value="DAILY">Daily Rate</option>
                      <option value="FREE">Free</option>
                    </select>
                  </div>

                  <div className="col-md-3">
                    <label className="form-label small fw-semibold">Base Fee (VND)</label>
                    <input
                      type="number"
                      min={0}
                      disabled={row.pricingModel === 'FREE'}
                      className="form-control form-control-sm"
                      value={row.pricingModel === 'FREE' ? '0' : row.baseFee}
                      onChange={(e) => updateFeeRow(row.vehicleTypeId, { baseFee: e.target.value })}
                    />
                  </div>

                  {row.pricingModel === 'HOURLY' && (
                    <>
                      <div className="col-md-3">
                        <label className="form-label small fw-semibold">Extra Hour (VND)</label>
                        <input
                          type="number"
                          min={0}
                          className="form-control form-control-sm"
                          placeholder="Defaults to base"
                          value={row.extraHourFee}
                          onChange={(e) =>
                            updateFeeRow(row.vehicleTypeId, { extraHourFee: e.target.value })
                          }
                        />
                      </div>
                      <div className="col-md-3">
                        <label className="form-label small fw-semibold">Daily Max Cap (VND)</label>
                        <input
                          type="number"
                          min={0}
                          className="form-control form-control-sm"
                          placeholder="Optional cap"
                          value={row.dailyMaxFee}
                          onChange={(e) =>
                            updateFeeRow(row.vehicleTypeId, { dailyMaxFee: e.target.value })
                          }
                        />
                      </div>
                    </>
                  )}

                  <div className="col-md-3">
                    <label className="form-label small fw-semibold">Overnight Surcharge</label>
                    <input
                      type="number"
                      min={0}
                      className="form-control form-control-sm"
                      placeholder="Optional"
                      value={row.overnightFee}
                      onChange={(e) => updateFeeRow(row.vehicleTypeId, { overnightFee: e.target.value })}
                    />
                  </div>

                  <div className="col-md-3">
                    <label className="form-label small fw-semibold">Monthly Pass (VND)</label>
                    <input
                      type="number"
                      min={0}
                      className="form-control form-control-sm"
                      placeholder="Optional"
                      value={row.monthlyFee}
                      onChange={(e) => updateFeeRow(row.vehicleTypeId, { monthlyFee: e.target.value })}
                    />
                  </div>

                  <div className="col-md-2">
                    <label className="form-label small fw-semibold">Slot Allocation</label>
                    <input
                      type="number"
                      min={0}
                      className="form-control form-control-sm"
                      placeholder="Optional"
                      value={row.capacity}
                      onChange={(e) => updateFeeRow(row.vehicleTypeId, { capacity: e.target.value })}
                    />
                  </div>

                  <div className="col-md-4">
                    <label className="form-label small fw-semibold">Fee Note</label>
                    <input
                      type="text"
                      className="form-control form-control-sm"
                      placeholder="e.g. First 2 hours flat"
                      value={row.feeNote}
                      onChange={(e) => updateFeeRow(row.vehicleTypeId, { feeNote: e.target.value })}
                    />
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>
      )}

      {/* Step 4: Photos & Publish */}
      {step === 4 && (
        <div className="d-flex flex-column gap-3">
          <div className="border rounded-3 p-3 bg-light-subtle">
            <label htmlFor="plotPhotoInput" className="form-label fw-semibold">
              Facility Photos ({existingPhotos.length + pendingFiles.length}/{maxPhotoCount})
            </label>
            <input
              id="plotPhotoInput"
              type="file"
              accept="image/*"
              multiple
              className="form-control"
              onChange={(e) => handlePendingFiles(e.target.files)}
            />
            <div className="form-text">
              Allowed types: {allowedPhotoTypes}. Max size per photo: {maxPhotoSizeMb} MB. Max photos: {maxPhotoCount}.
            </div>
          </div>

          {(existingPhotos.length > 0 || pendingFiles.length > 0) && (
            <div className={styles.photoGrid}>
              {existingPhotos.map((photo) => (
                <div key={photo.photoId} className={styles.photoCard}>
                  <img src={apiUrl(photo.filePath)} alt={photo.fileName} className={styles.photoImg} />
                  <div className="p-2 d-flex justify-content-between align-items-center bg-white">
                    <span className="small text-truncate">{photo.isCover ? 'Cover Photo' : photo.fileName}</span>
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-danger py-0 px-2"
                      onClick={() => void handleDeleteExistingPhoto(photo.photoId)}
                    >
                      <i className="bi bi-trash" />
                    </button>
                  </div>
                </div>
              ))}
              {pendingFiles.map((file, idx) => (
                <div key={`${file.name}-${idx}`} className={styles.photoCard}>
                  <div
                    className="d-flex align-items-center justify-content-center bg-light text-muted"
                    style={{ height: 120 }}
                  >
                    <i className="bi bi-image fs-3" />
                  </div>
                  <div className="p-2 d-flex justify-content-between align-items-center bg-white">
                    <span className="small text-truncate">{file.name}</span>
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-danger py-0 px-2"
                      onClick={() =>
                        setPendingFiles((prev) => prev.filter((_, i) => i !== idx))
                      }
                    >
                      <i className="bi bi-x-lg" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          <div className="border rounded-3 p-3">
            <h6 className="fw-bold mb-2">Listing Summary</h6>
            <div className="small text-muted">
              <div>
                <strong>Name:</strong> {name || '—'} ({city || '—'})
              </div>
              <div>
                <strong>Coordinates:</strong> {latitude}, {longitude}
              </div>
              <div>
                <strong>Hours:</strong> {isOpen24h ? '24/7' : operatingHours || '—'}
              </div>
              <div>
                <strong>Active Vehicle Fees:</strong>{' '}
                {feeRows.filter((r) => r.enabled).map((r) => r.vehicleTypeName).join(', ') || 'None'}
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Wizard Navigation & Actions */}
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mt-4 pt-3 border-top">
        <div className="d-flex gap-2">
          {step > 1 && (
            <button
              type="button"
              className="btn btn-outline-secondary fw-semibold"
              onClick={() => setStep((s) => Math.max(1, s - 1))}
            >
              Previous
            </button>
          )}
          {step < 4 && (
            <button
              type="button"
              className="btn btn-outline-success fw-semibold"
              onClick={() => setStep((s) => Math.min(4, s + 1))}
            >
              Next Step
            </button>
          )}
        </div>

        <div className="d-flex gap-2">
          <button
            type="button"
            className="btn btn-outline-secondary fw-semibold"
            disabled={saving}
            onClick={() => void handleSave(true)}
          >
            Save as Draft
          </button>
          <button
            type="button"
            className="btn btn-success fw-bold px-4"
            disabled={saving}
            onClick={() => void handleSave(false)}
          >
            {saving ? 'Saving...' : isEdit ? 'Save & Publish' : 'Publish Parking Plot'}
          </button>
        </div>
      </div>
    </div>
  )
}
