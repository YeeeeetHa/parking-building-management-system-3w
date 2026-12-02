import { useEffect, useRef } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { useTheme } from '../../hooks/useTheme'
import { formatShortVndPill, type MapPlotSummary } from '../../types/parkingPlot'

interface ParkingMapCanvasProps {
  plots: MapPlotSummary[]
  selectedPlotId: number | null
  userLocation?: { lat: number; lng: number } | null
  onSelectPlot: (plot: MapPlotSummary) => void
  onOpenDetails: (plot: MapPlotSummary) => void
  onGoToLocation: (plot: MapPlotSummary) => void
  isAuthenticated: boolean
}

const HCMC_CENTER: [number, number] = [10.7769, 106.7009]

export default function ParkingMapCanvas({
  plots,
  selectedPlotId,
  userLocation,
  onSelectPlot,
  onOpenDetails,
  onGoToLocation,
  isAuthenticated,
}: ParkingMapCanvasProps) {
  const { resolvedTheme } = useTheme()
  const isDark = resolvedTheme === 'dark'
  const containerRef = useRef<HTMLDivElement>(null)
  const mapRef = useRef<L.Map | null>(null)
  const tileLayerRef = useRef<L.TileLayer | null>(null)
  const markersLayerRef = useRef<L.LayerGroup | null>(null)
  const userLayerRef = useRef<L.LayerGroup | null>(null)

  const callbacksRef = useRef({ onSelectPlot, onOpenDetails, onGoToLocation, isAuthenticated })
  callbacksRef.current = { onSelectPlot, onOpenDetails, onGoToLocation, isAuthenticated }

  // Initialize Leaflet map safely under React 19 StrictMode
  useEffect(() => {
    const el = containerRef.current
    if (!el) return

    const map = L.map(el, {
      center: HCMC_CENTER,
      zoom: 13,
      zoomControl: true,
    })

    const markersGroup = L.layerGroup().addTo(map)
    const userGroup = L.layerGroup().addTo(map)

    mapRef.current = map
    markersLayerRef.current = markersGroup
    userLayerRef.current = userGroup

    return () => {
      map.remove()
      mapRef.current = null
      tileLayerRef.current = null
      markersLayerRef.current = null
      userLayerRef.current = null
    }
  }, [])

  // Sync light/dark CartoDB base map tiles with ThemeContext
  useEffect(() => {
    const map = mapRef.current
    if (!map) return

    if (tileLayerRef.current) {
      map.removeLayer(tileLayerRef.current)
    }

    const maptilerKey = (import.meta.env.VITE_MAPTILER_API_KEY || '').trim()
    const tileUrl = maptilerKey
      ? isDark
        ? `https://api.maptiler.com/maps/streets-v2-dark/256/{z}/{x}/{y}.png?key=${encodeURIComponent(maptilerKey)}`
        : `https://api.maptiler.com/maps/streets-v2/256/{z}/{x}/{y}.png?key=${encodeURIComponent(maptilerKey)}`
      : 'https://tile.openstreetmap.org/{z}/{x}/{y}.png'

    const attribution = maptilerKey
      ? '&copy; <a href="https://www.maptiler.com/copyright/" target="_blank" rel="noopener noreferrer">MapTiler</a> &copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors'
      : '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors'

    const layer = L.tileLayer(tileUrl, {
      attribution,
      maxZoom: 19,
    }).addTo(map)
    tileLayerRef.current = layer
  }, [isDark])

  // Render price-pill markers and XSS-safe DOM popups
  useEffect(() => {
    const group = markersLayerRef.current
    const map = mapRef.current
    if (!group || !map) return

    group.clearLayers()

    for (const plot of plots) {
      const lat = Number(plot.latitude)
      const lng = Number(plot.longitude)
      if (!Number.isFinite(lat) || !Number.isFinite(lng)) continue

      const isSelected = plot.plotId === selectedPlotId
      const pillLabel = formatShortVndPill(plot.startingFee, plot.startingPricingModel)

      const iconEl = document.createElement('div')
      iconEl.className = `sp-map-price-pill${isSelected ? ' sp-map-price-pill-active' : ''}`
      iconEl.textContent = pillLabel

      const icon = L.divIcon({
        html: iconEl,
        className: 'sp-map-marker-wrapper',
        iconSize: [78, 30],
        iconAnchor: [39, 15],
      })

      const popupNode = document.createElement('div')
      popupNode.className = 'sp-map-popup'

      const titleEl = document.createElement('div')
      titleEl.className = 'fw-bold mb-1'
      titleEl.textContent = plot.name
      popupNode.appendChild(titleEl)

      const addrEl = document.createElement('div')
      addrEl.className = 'small text-muted mb-2'
      addrEl.textContent = `${plot.addressLine}${plot.wardDistrict ? `, ${plot.wardDistrict}` : ''}`
      popupNode.appendChild(addrEl)

      const feeEl = document.createElement('div')
      feeEl.className = 'small fw-semibold mb-2'
      feeEl.textContent = `Starting from ${pillLabel} • ${plot.isOpen24h ? 'Open 24/7' : (plot.operatingHours || 'Scheduled')}`
      popupNode.appendChild(feeEl)

      const btnRow = document.createElement('div')
      btnRow.className = 'd-flex gap-2'

      const detailBtn = document.createElement('button')
      detailBtn.type = 'button'
      detailBtn.className = 'btn btn-sm btn-outline-primary'
      detailBtn.textContent = 'View Details'
      detailBtn.onclick = () => callbacksRef.current.onOpenDetails(plot)
      btnRow.appendChild(detailBtn)

      const goBtn = document.createElement('button')
      goBtn.type = 'button'
      goBtn.className = 'btn btn-sm btn-primary'
      goBtn.textContent = callbacksRef.current.isAuthenticated ? 'Go to location' : 'Sign in to Go'
      goBtn.onclick = () => callbacksRef.current.onGoToLocation(plot)
      btnRow.appendChild(goBtn)

      popupNode.appendChild(btnRow)

      const marker = L.marker([lat, lng], { icon })
        .bindPopup(popupNode, { maxWidth: 280 })
        .on('click', () => callbacksRef.current.onSelectPlot(plot))
        .addTo(group)

      if (isSelected) {
        map.panTo([lat, lng], { animate: true })
        marker.openPopup()
      }
    }
  }, [plots, selectedPlotId, isAuthenticated])

  // Render user "Near Me" marker
  useEffect(() => {
    const group = userLayerRef.current
    const map = mapRef.current
    if (!group || !map) return

    group.clearLayers()
    if (!userLocation) return

    L.circleMarker([userLocation.lat, userLocation.lng], {
      radius: 8,
      color: '#ffffff',
      weight: 2,
      fillColor: '#0f8b82',
      fillOpacity: 1,
    })
      .bindTooltip('Your Location')
      .addTo(group)

    map.setView([userLocation.lat, userLocation.lng], 14, { animate: true })
  }, [userLocation])

  return (
    <div
      ref={containerRef}
      style={{ width: '100%', height: '100%', minHeight: 480, borderRadius: 16, overflow: 'hidden' }}
    />
  )
}
