import { Alert } from './adminShared'
import { useFacilityData } from './facility/useFacilityData'
import VehicleTypeTab from './facility/VehicleTypeTab'

export default function AdminFacilityManagementPage() {
  const { vehicleTypes, loading, alert, loadAll, showAlert } = useFacilityData()

  return (
    <>
      {alert && <Alert message={alert.message} type={alert.type} />}

      <div className="d-flex justify-content-between align-items-center flex-wrap gap-3 mb-4 pb-2 border-bottom sp-account-safe-header">
        <div>
          <h1 className="h4 fw-bold text-dark m-0">
            <i className="bi bi-car-front-fill me-2 text-primary"></i>Vehicle Types ({vehicleTypes.length})
          </h1>
          <p className="small text-muted m-0">Manage supported vehicle classifications</p>
        </div>
        <button className="btn btn-outline-primary btn-sm d-inline-flex align-items-center gap-1" onClick={() => void loadAll()}>
          <i className="bi bi-arrow-clockwise"></i>Refresh
        </button>
      </div>

      <VehicleTypeTab
        vehicleTypes={vehicleTypes}
        loading={loading}
        onRefresh={loadAll}
        showAlert={showAlert}
      />
    </>
  )
}
