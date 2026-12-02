import { useEffect, useRef, useState } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { ENDPOINTS } from '../../api/endpoints'
import { requestJson } from '../../pages/admin/adminApi'
import { useTheme } from '../../hooks/useTheme'
import type { GeocodeResult } from '../../types/parkingPlot'

interface LocationPickerMapProps {
  latitude: number
  longitude: number
  onChange: (coords: {
    latitude: number
    longitude: number
    addressLine?: string
    wardDistrict?: string
    city?: string
  }) => void
}

export default function LocationPickerMap({ latitude, longitude, onChange }: LocationPickerMapProps) {
  const { resolvedTheme } = useTheme()
  const isDark = resolvedTheme === 'dark'
  const containerRef = useRef<HTMLDivElement>(null)
  const mapRef = useRef<L.Map | null>(null)
  const tileLayerRef = useRef<L.TileLayer | null>(null)
  const markerRef = useRef<L.Marker | null>(null)
  const onChangeRef = useRef(onChange)
  onChangeRef.current = onChange

  const [searchQuery, setSearchQuery] = useState('')
  const [searching, setSearching] = useState(false)
  const [results, setResults] = useState<GeocodeResult[]>([])
  const [geoError, setGeoError] = useState('')

  useEffect(() => {
    const el = containerRef.current
    if (!el) return

    const map = L.map(el, {
      center: [latitude || 10.7769, longitude || 106.7009],
      zoom: 15,
    })

    const pinIcon = L.divIcon({
      html: '<div style="width:22px;height:22px;border-radius:50%;background:#0f8b82;border:3px solid #fff;box-shadow:0 2px 8px rgba(0,0,0,0.4);"></div>',
      className: '',
      iconSize: [22, 22],
      iconAnchor: [11, 11],
    })

    const marker = L.marker([latitude || 10.7769, longitude || 106.7009], {
      draggable: true,
      icon: pinIcon,
    }).addTo(map)

    marker.on('dragend', () => {
      const pos = marker.getLatLng()
      onChangeRef.current({
        latitude: Number(pos.lat.toFixed(6)),
        longitude: Number(pos.lng.toFixed(6)),
      })
    })

    map.on('click', (e: L.LeafletMouseEvent) => {
      const lat = Number(e.latlng.lat.toFixed(6))
      const lng = Number(e.latlng.lng.toFixed(6))
      marker.setLatLng([lat, lng])
      onChangeRef.current({ latitude: lat, longitude: lng })
    })

    mapRef.current = map
    markerRef.current = marker

    return () => {
      map.remove()
      mapRef.current = null
      tileLayerRef.current = null
      markerRef.current = null
    }
  }, [])

  useEffect(() => {
    const map = mapRef.current
    if (!map) return
    if (tileLayerRef.current) map.removeLayer(tileLayerRef.current)
    const maptilerKey = (import.meta.env.VITE_MAPTILER_API_KEY || '').trim()
    const tileUrl = maptilerKey
      ? isDark
        ? `https://api.maptiler.com/maps/streets-v2-dark/256/{z}/{x}/{y}.png?key=${encodeURIComponent(maptilerKey)}`
        : `https://api.maptiler.com/maps/streets-v2/256/{z}/{x}/{y}.png?key=${encodeURIComponent(maptilerKey)}`
      : 'https://tile.openstreetmap.org/{z}/{x}/{y}.png'
    const attribution = maptilerKey
      ? '&copy; <a href="https://www.maptiler.com/copyright/" target="_blank" rel="noopener noreferrer">MapTiler</a> &copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors'
      : '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors'
    tileLayerRef.current = L.tileLayer(tileUrl, {
      attribution,
      maxZoom: 19,
    }).addTo(map)
  }, [isDark])

  useEffect(() => {
    if (markerRef.current && mapRef.current && Number.isFinite(latitude) && Number.isFinite(longitude)) {
      markerRef.current.setLatLng([latitude, longitude])
    }
  }, [latitude, longitude])

  const handleGeocodeSearch = async () => {
    const q = searchQuery.trim()
    if (q.length < 3) {
      setGeoError('Enter at least 3 characters to search address.')
      return
    }
    setGeoError('')
    setSearching(true)
    try {
      const res = await requestJson<{ results?: GeocodeResult[] }>(
        `${ENDPOINTS.geocode.forward}?q=${encodeURIComponent(q)}`,
      )
      setResults(res.results || [])
      if (!res.results?.length) {
        setGeoError('No matching address found. You can still click or drag the pin directly on the map.')
      }
    } catch (err: any) {
      setGeoError(err?.message || 'Address search unavailable — click or drag the map pin manually.')
    } finally {
      setSearching(false)
    }
  }

  const applySuggestion = (item: GeocodeResult) => {
    setResults([])
    if (mapRef.current && markerRef.current) {
      markerRef.current.setLatLng([item.latitude, item.longitude])
      mapRef.current.setView([item.latitude, item.longitude], 16)
    }
    onChange({
      latitude: Number(item.latitude),
      longitude: Number(item.longitude),
      addressLine: item.addressLine || undefined,
      wardDistrict: item.wardDistrict || undefined,
      city: item.city || undefined,
    })
  }

  return (
    <div className="d-flex flex-column gap-2">
      <div className="d-flex gap-2">
        <input
          type="text"
          className="form-control"
          placeholder="Find address to position pin (e.g., 45 Le Loi, District 1, Ho Chi Minh City)"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              e.preventDefault()
              void handleGeocodeSearch()
            }
          }}
        />
        <button
          type="button"
          className="btn btn-outline-primary text-nowrap"
          disabled={searching}
          onClick={() => void handleGeocodeSearch()}
        >
          <i className="bi bi-search me-1" />
          {searching ? 'Finding…' : 'Find on Map'}
        </button>
      </div>

      {geoError && <div className="small text-warning">{geoError}</div>}

      {results.length > 0 && (
        <div className="list-group shadow-sm">
          {results.map((item, idx) => (
            <button
              key={`${item.latitude}-${item.longitude}-${idx}`}
              type="button"
              className="list-group-item list-group-item-action small"
              onClick={() => applySuggestion(item)}
            >
              <i className="bi bi-geo-alt me-2 text-primary" />
              {item.displayName}
            </button>
          ))}
        </div>
      )}

      <div
        ref={containerRef}
        style={{ width: '100%', height: 320, borderRadius: 12, border: '1px solid var(--sp-line)' }}
      />
      <div className="small text-muted">
        Click anywhere on the map or drag the green pin to set exact entrance coordinates ({latitude.toFixed(6)}, {longitude.toFixed(6)}).
      </div>
    </div>
  )
}
