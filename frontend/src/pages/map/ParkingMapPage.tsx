import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import NavBar from '../../components/NavBar'
import ParkingMapCanvas from '../../components/map/ParkingMapCanvas'
import PlotDetailDrawer from '../../components/map/PlotDetailDrawer'
import { ENDPOINTS } from '../../api/endpoints'
import { apiUrl } from '../admin/adminApi'
import { useAuth } from '../../hooks/useAuth'
import {
  AMENITY_OPTIONS,
  formatShortVndPill,
  formatVnd,
  type MapPlotSummary,
  type PlotDetail,
  type VehicleType,
} from '../../types/parkingPlot'
import styles from './ParkingMapPage.module.css'

const HCMC_CITIES = ['Ho Chi Minh City', 'Thu Duc City', 'Hanoi', 'Da Nang']

export default function ParkingMapPage() {
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const { isAuthenticated } = useAuth()

  const [vehicleTypes, setVehicleTypes] = useState<VehicleType[]>([])
  const [plots, setPlots] = useState<MapPlotSummary[]>([])
  const [totalElements, setTotalElements] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  // Filter controls
  const [q, setQ] = useState('')
  const [debouncedQ, setDebouncedQ] = useState('')
  const [city, setCity] = useState('')
  const [vehicleTypeId, setVehicleTypeId] = useState<number | undefined>(undefined)
  const [maxBaseFee, setMaxBaseFee] = useState('')
  const [open24h, setOpen24h] = useState(false)
  const [selectedAmenities, setSelectedAmenities] = useState<string[]>([])
  const [userLocation, setUserLocation] = useState<{ lat: number; lng: number } | null>(null)
  const [geoStatus, setGeoStatus] = useState('')

  // Selection & drawer state
  const [selectedPlotId, setSelectedPlotId] = useState<number | null>(() => {
    const raw = Number(searchParams.get('plotId'))
    return Number.isInteger(raw) && raw > 0 ? raw : null
  })
  const [drawerPlot, setDrawerPlot] = useState<PlotDetail | null>(null)
  const [drawerLoading, setDrawerLoading] = useState(false)

  useEffect(() => {
    const timer = window.setTimeout(() => setDebouncedQ(q.trim()), 280)
    return () => window.clearTimeout(timer)
  }, [q])

  // Load vehicle types for dropdown
  useEffect(() => {
    let active = true
    async function loadVehicleTypes() {
      try {
        const res = await fetch(apiUrl(ENDPOINTS.public.vehicleTypes))
        const data = await res.json()
        if (active && res.ok && Array.isArray(data.vehicleTypes)) {
          setVehicleTypes(data.vehicleTypes)
        }
      } catch {
        // non-fatal
      }
    }
    void loadVehicleTypes()
    return () => {
      active = false
    }
  }, [])

  // Fetch published plots whenever filters change
  const loadPlots = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const params = new URLSearchParams()
      if (debouncedQ) params.set('q', debouncedQ)
      if (city.trim()) params.set('city', city.trim())
      if (vehicleTypeId) params.set('vehicleTypeId', String(vehicleTypeId))
      if (maxBaseFee.trim() && Number(maxBaseFee) >= 0) params.set('maxBaseFee', maxBaseFee.trim())
      if (open24h) params.set('open24h', 'true')
      if (selectedAmenities.length > 0) params.set('amenities', selectedAmenities.join(','))
      params.set('size', '100')

      const res = await fetch(apiUrl(`${ENDPOINTS.public.parkingPlots.list}?${params.toString()}`))
      const data = await res.json()
      if (!res.ok || !data.success) {
        throw new Error(data.message || 'Unable to load parking locations.')
      }
      setPlots(Array.isArray(data.content) ? data.content : [])
      setTotalElements(typeof data.totalElements === 'number' ? data.totalElements : 0)
    } catch (err: any) {
      setError(err?.message || 'Unable to load parking locations.')
      setPlots([])
    } finally {
      setLoading(false)
    }
  }, [debouncedQ, city, vehicleTypeId, maxBaseFee, open24h, selectedAmenities])

  useEffect(() => {
    void loadPlots()
  }, [loadPlots])

  const openPlotDetails = useCallback(async (plotId: number) => {
    setSelectedPlotId(plotId)
    setSearchParams({ plotId: String(plotId) }, { replace: true })
    setDrawerLoading(true)
    try {
      const res = await fetch(apiUrl(ENDPOINTS.public.parkingPlots.byId(plotId)))
      const data = await res.json()
      if (!res.ok || !data.success || !data.plot) {
        throw new Error(data.message || 'Parking plot details unavailable.')
      }
      setDrawerPlot(data.plot as PlotDetail)
    } catch (err: any) {
      setError(err?.message || 'Parking plot details unavailable.')
      setDrawerPlot(null)
    } finally {
      setDrawerLoading(false)
    }
  }, [setSearchParams])

  // Open deep-linked ?plotId= on first mount
  useEffect(() => {
    const initialPlotId = Number(searchParams.get('plotId'))
    if (Number.isInteger(initialPlotId) && initialPlotId > 0) {
      void openPlotDetails(initialPlotId)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  const handleCloseDrawer = () => {
    setDrawerPlot(null)
    setDrawerLoading(false)
    const next = new URLSearchParams(searchParams)
    next.delete('plotId')
    setSearchParams(next, { replace: true })
  }

  const handleGoToLocation = useCallback(
    (plot: { plotId: number; latitude: number; longitude: number }) => {
      if (!isAuthenticated) {
        const nextUrl = `/map?plotId=${plot.plotId}`
        navigate(`/login?next=${encodeURIComponent(nextUrl)}`)
        return
      }
      const mapsUrl = `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(`${plot.latitude},${plot.longitude}`)}`
      window.open(mapsUrl, '_blank', 'noopener,noreferrer')
    },
    [isAuthenticated, navigate]
  )

  const handleNearMe = () => {
    if (!navigator.geolocation) {
      setGeoStatus('Browser geolocation is not supported.')
      return
    }
    setGeoStatus('Locating...')
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setUserLocation({ lat: pos.coords.latitude, lng: pos.coords.longitude })
        setGeoStatus('Centered near you')
        window.setTimeout(() => setGeoStatus(''), 2500)
      },
      () => {
        setGeoStatus('Location permission denied.')
        window.setTimeout(() => setGeoStatus(''), 3000)
      },
      { enableHighAccuracy: true, timeout: 8000 }
    )
  }

  const toggleAmenity = (code: string) => {
    setSelectedAmenities((prev) =>
      prev.includes(code) ? prev.filter((item) => item !== code) : [...prev, code]
    )
  }

  const clearFilters = () => {
    setQ('')
    setCity('')
    setVehicleTypeId(undefined)
    setMaxBaseFee('')
    setOpen24h(false)
    setSelectedAmenities([])
  }

  const sortedPlots = useMemo(() => {
    if (!userLocation) return plots
    const distSq = (lat: number, lng: number) =>
      (lat - userLocation.lat) ** 2 + (lng - userLocation.lng) ** 2
    return [...plots].sort((a, b) => distSq(a.latitude, a.longitude) - distSq(b.latitude, b.longitude))
  }, [plots, userLocation])

  return (
    <div className={styles.mapPageShell}>
      <NavBar />

      {/* ── Filter Toolbar ── */}
      <div className={styles.filterBar}>
        <div className="input-group input-group-sm" style={{ width: 'min(260px, 100%)' }}>
          <span className="input-group-text bg-transparent">
            <i className="bi bi-search" />
          </span>
          <input
            type="text"
            className="form-control"
            placeholder="Search parking name or street..."
            value={q}
            onChange={(e) => setQ(e.target.value)}
            aria-label="Search parking plots"
          />
        </div>

        <select
          className="form-select form-select-sm"
          style={{ width: 'auto', minWidth: 155 }}
          value={city}
          onChange={(e) => setCity(e.target.value)}
          aria-label="Filter by city"
        >
          <option value="">All Cities</option>
          {HCMC_CITIES.map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>

        <select
          className="form-select form-select-sm"
          style={{ width: 'auto', minWidth: 155 }}
          value={vehicleTypeId ?? ''}
          onChange={(e) => setVehicleTypeId(e.target.value ? Number(e.target.value) : undefined)}
          aria-label="Filter by vehicle type"
        >
          <option value="">All Vehicle Types</option>
          {vehicleTypes.map((vt) => (
            <option key={vt.vehicleTypeId} value={vt.vehicleTypeId}>
              {vt.displayName}
            </option>
          ))}
        </select>

        <input
          type="number"
          min={0}
          step={5000}
          className="form-control form-control-sm"
          style={{ width: 135 }}
          placeholder="Max fee (₫)"
          value={maxBaseFee}
          onChange={(e) => setMaxBaseFee(e.target.value)}
          aria-label="Maximum base fee in VND"
        />

        <div className="form-check form-switch mb-0 ms-1">
          <input
            className="form-check-input"
            type="checkbox"
            id="open24hSwitch"
            checked={open24h}
            onChange={(e) => setOpen24h(e.target.checked)}
          />
          <label className="form-check-label small fw-semibold" htmlFor="open24hSwitch">
            24/7 Open
          </label>
        </div>

        <button
          type="button"
          className="btn btn-sm btn-outline-success fw-semibold ms-auto"
          onClick={handleNearMe}
        >
          <i className="bi bi-crosshair me-1" />
          Near Me
        </button>

        {(q || city || vehicleTypeId || maxBaseFee || open24h || selectedAmenities.length > 0) && (
          <button type="button" className="btn btn-sm btn-outline-secondary" onClick={clearFilters}>
            Reset
          </button>
        )}

        {geoStatus && <span className="small text-muted">{geoStatus}</span>}

        {/* Amenity Filter Chips */}
        <div className={`${styles.filterGroup} w-100 pt-1`}>
          <span className="small text-muted fw-semibold me-1">Amenities:</span>
          {AMENITY_OPTIONS.map((am) => {
            const active = selectedAmenities.includes(am.code)
            return (
              <button
                key={am.code}
                type="button"
                className={`${styles.amenityChip} ${active ? styles.amenityChipActive : ''}`}
                onClick={() => toggleAmenity(am.code)}
              >
                <i className={`bi ${am.icon} me-1`} />
                {am.label}
              </button>
            )
          })}
        </div>
      </div>

      {/* ── Split Workspace: Sidebar List + Interactive Map ── */}
      <div className={styles.splitWorkspace}>
        <aside className={styles.sidebarList} aria-label="Published parking facilities">
          <div className="d-flex justify-content-between align-items-center pb-2 border-bottom">
            <span className="fw-bold small text-uppercase text-muted">
              {loading ? 'Searching parking plots...' : `${totalElements} parking plot${totalElements === 1 ? '' : 's'} found`}
            </span>
            {!isAuthenticated && (
              <span className="badge text-bg-light border text-muted" style={{ fontSize: '0.72rem' }}>
                <i className="bi bi-lock me-1" />
                Sign in to navigate
              </span>
            )}
          </div>

          {error && (
            <div className="alert alert-danger py-2 small mb-0" role="alert">
              {error}
            </div>
          )}

          {!loading && sortedPlots.length === 0 && !error && (
            <div className="text-center py-5 text-muted">
              <i className="bi bi-p-circle display-5 d-block mb-2 opacity-50" />
              <div className="fw-semibold mb-1">No matching parking plots</div>
              <div className="small">Try removing a filter or broadening your search keyword.</div>
            </div>
          )}

          {sortedPlots.map((plot) => {
            const selected = plot.plotId === selectedPlotId
            const thumbSrc = plot.coverPhotoUrl ? apiUrl(plot.coverPhotoUrl) : null
            return (
              <div
                key={plot.plotId}
                className={`${styles.plotCard} ${selected ? styles.plotCardSelected : ''}`}
                onClick={() => void openPlotDetails(plot.plotId)}
                role="button"
                tabIndex={0}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault()
                    void openPlotDetails(plot.plotId)
                  }
                }}
              >
                {thumbSrc ? (
                  <img src={thumbSrc} alt={plot.name} className={styles.plotThumb} loading="lazy" />
                ) : (
                  <div className={styles.plotThumbPlaceholder}>
                    <i className="bi bi-p-square-fill" />
                  </div>
                )}

                <div className="d-flex flex-column justify-content-between min-w-0">
                  <div>
                    <div className="d-flex justify-content-between align-items-start gap-2">
                      <h6 className="fw-bold mb-1 text-truncate" title={plot.name}>
                        {plot.name}
                      </h6>
                      <span className={styles.feeTag}>
                        {formatShortVndPill(plot.startingFee, plot.startingPricingModel)}
                      </span>
                    </div>
                    <div className="small text-muted text-truncate">
                      <i className="bi bi-geo-alt me-1" />
                      {[plot.addressLine, plot.wardDistrict, plot.city].filter(Boolean).join(', ')}
                    </div>
                    <div className="small text-muted mt-1">
                      <i className="bi bi-clock me-1" />
                      {plot.isOpen24h ? 'Open 24/7' : plot.operatingHours || 'Standard hours'}
                      {plot.totalCapacity ? ` · ${plot.totalCapacity} slots` : ''}
                    </div>
                  </div>

                  <div className="d-flex align-items-center justify-content-between gap-2 mt-2 pt-2 border-top">
                    <span className="small fw-semibold text-success">
                      {plot.startingFee != null ? `From ${formatVnd(plot.startingFee)}` : 'View fee rates'}
                    </span>
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-success py-0 px-2 fw-semibold"
                      style={{ fontSize: '0.76rem' }}
                      onClick={(e) => {
                        e.stopPropagation()
                        handleGoToLocation(plot)
                      }}
                    >
                      <i className="bi bi-sign-turn-right-fill me-1" />
                      {isAuthenticated ? 'Go to location' : 'Sign in to Go'}
                    </button>
                  </div>
                </div>
              </div>
            )
          })}
        </aside>

        <div className={styles.mapPane}>
          <ParkingMapCanvas
            plots={sortedPlots}
            selectedPlotId={selectedPlotId}
            userLocation={userLocation}
            onSelectPlot={(plot) => setSelectedPlotId(plot.plotId)}
            onOpenDetails={(plot) => void openPlotDetails(plot.plotId)}
            onGoToLocation={handleGoToLocation}
            isAuthenticated={isAuthenticated}
          />
        </div>
      </div>

      <PlotDetailDrawer
        plot={drawerPlot}
        loading={drawerLoading}
        isAuthenticated={isAuthenticated}
        onClose={handleCloseDrawer}
        onGoToLocation={handleGoToLocation}
      />
    </div>
  )
}
