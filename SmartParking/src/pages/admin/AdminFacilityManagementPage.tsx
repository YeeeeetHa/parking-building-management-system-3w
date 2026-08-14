import { useState } from 'react'
import { AdminLayout, Alert } from './adminShared'
import { useFacilityData } from './facility/useFacilityData'
import BuildingTab from './facility/BuildingTab'
import FloorAndZoneTab from './facility/FloorAndZoneTab'
import SlotManagementTab from './facility/SlotManagementTab'
import VehicleTypeTab from './facility/VehicleTypeTab'

export default function AdminFacilityManagementPage() {
  const [activeTab, setActiveTab] = useState<'buildings' | 'floors' | 'slots' | 'vehicle-types'>('buildings')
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
