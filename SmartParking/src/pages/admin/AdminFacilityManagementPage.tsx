import { useState, useEffect } from 'react'
import { useSearchParams } from 'react-router-dom'
import { AdminLayout, Alert } from './adminShared'
import { useFacilityData } from './facility/useFacilityData'
import BuildingTab from './facility/BuildingTab'
import FloorAndZoneTab from './facility/FloorAndZoneTab'
import SlotManagementTab from './facility/SlotManagementTab'
import VehicleTypeTab from './facility/VehicleTypeTab'

type FacilityTab = 'buildings' | 'floors' | 'slots' | 'vehicle-types'
const VALID_TABS: FacilityTab[] = ['buildings', 'floors', 'slots', 'vehicle-types']

export default function AdminFacilityManagementPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const tabFromUrl = searchParams.get('tab') as FacilityTab | null

  const [activeTab, setActiveTabState] = useState<FacilityTab>(() => {
    if (tabFromUrl && VALID_TABS.includes(tabFromUrl)) {
      return tabFromUrl
    }
    const saved = localStorage.getItem('admin_facility_active_tab') as FacilityTab | null
    if (saved && VALID_TABS.includes(saved)) {
      return saved
    }
    return 'buildings'
  })

  const setActiveTab = (tab: FacilityTab) => {
    setActiveTabState(tab)
    try {
      localStorage.setItem('admin_facility_active_tab', tab)
    } catch {}
    setSearchParams(prev => {
      const next = new URLSearchParams(prev)
      next.set('tab', tab)
      return next
    }, { replace: true })
  }

  useEffect(() => {
    if (tabFromUrl && VALID_TABS.includes(tabFromUrl) && tabFromUrl !== activeTab) {
      setActiveTabState(tabFromUrl)
      try {
        localStorage.setItem('admin_facility_active_tab', tabFromUrl)
      } catch {}
    }
  }, [tabFromUrl])

  const { buildings, floors, areas, slots, vehicleTypes, loading, alert, loadAll, showAlert } = useFacilityData()

  return (
    <AdminLayout>
      {alert && <Alert message={alert.message} type={alert.type} />}

      {/* ── Top Mini-Tabs Navigation ─────────────────────────────── */}
      <div className="d-flex justify-content-between align-items-center flex-wrap gap-3 mb-4 pb-2 border-bottom sp-account-safe-header">
        <ul className="nav nav-pills gap-2">
          <li className="nav-item">
            <button
              className={`nav-link fw-semibold px-3 ${activeTab === 'buildings' ? 'active' : 'btn-light'}`}
              onClick={() => setActiveTab('buildings')}
            >
              <i className="bi bi-building me-2"></i>Buildings ({buildings.length})
            </button>
          </li>
          <li className="nav-item">
            <button
              className={`nav-link fw-semibold px-3 ${activeTab === 'floors' ? 'active' : 'btn-light'}`}
              onClick={() => setActiveTab('floors')}
            >
              <i className="bi bi-layers me-2"></i>Floors & Zones ({floors.length} / {areas.length})
            </button>
          </li>
          <li className="nav-item">
            <button
              className={`nav-link fw-semibold px-3 ${activeTab === 'slots' ? 'active' : 'btn-light'}`}
              onClick={() => setActiveTab('slots')}
            >
              <i className="bi bi-grid-3x3-gap me-2"></i>Parking Slots ({slots.length})
            </button>
          </li>
          <li className="nav-item">
            <button
              className={`nav-link fw-semibold px-3 ${activeTab === 'vehicle-types' ? 'active' : 'btn-light'}`}
              onClick={() => setActiveTab('vehicle-types')}
            >
              <i className="bi bi-truck me-2"></i>Vehicle Types ({vehicleTypes.length})
            </button>
          </li>
        </ul>
        <button className="btn btn-outline-primary btn-sm" onClick={() => void loadAll()}>
          <i className="bi bi-arrow-clockwise me-1"></i>Refresh
        </button>
      </div>

      {/* ── Conditional Tab Rendering ────────────────────────────── */}
      {activeTab === 'buildings' && (
        <BuildingTab
          buildings={buildings}
          loading={loading}
          onRefresh={loadAll}
          showAlert={showAlert}
        />
      )}

      {activeTab === 'floors' && (
        <FloorAndZoneTab
          buildings={buildings}
          floors={floors}
          areas={areas}
          vehicleTypes={vehicleTypes}
          loading={loading}
          onRefresh={loadAll}
          showAlert={showAlert}
        />
      )}

      {activeTab === 'slots' && (
        <SlotManagementTab
          buildings={buildings}
          floors={floors}
          areas={areas}
          slots={slots}
          vehicleTypes={vehicleTypes}
          onRefresh={loadAll}
          showAlert={showAlert}
        />
      )}

      {activeTab === 'vehicle-types' && (
        <VehicleTypeTab
          vehicleTypes={vehicleTypes}
          loading={loading}
          onRefresh={loadAll}
          showAlert={showAlert}
        />
      )}
    </AdminLayout>
  )
}
