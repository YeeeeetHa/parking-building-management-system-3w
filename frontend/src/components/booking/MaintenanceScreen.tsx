import NavBar from "../NavBar";

export default function MaintenanceScreen() {
  return (
    <>
      <NavBar layout="wide" />
      <div
        className="sp-route-content d-flex align-items-center justify-content-center"
        style={{ minHeight: "calc(100vh - 140px)" }}
      >
        <div className="text-center px-4" style={{ maxWidth: 520 }}>
          <div
            className="d-inline-flex align-items-center justify-content-center rounded-circle mb-4"
            style={{
              width: 96,
              height: 96,
              background: "linear-gradient(135deg, #fef3c7, #fde68a)",
            }}
          >
            <i className="bi bi-cone-striped" style={{ fontSize: "2.5rem", color: "#d97706" }} />
          </div>
          <h2 className="fw-bold text-dark mb-2">Scheduled Maintenance</h2>
          <p className="text-muted mb-1">
            Our booking system is temporarily unavailable while we perform essential maintenance.
          </p>
          <p className="text-muted small">
            Please check back shortly. Existing bookings and passes are not affected.
          </p>
          <div className="d-flex justify-content-center gap-2 mt-4">
            <a href="/" className="btn btn-outline-secondary btn-sm">
              Back to Home
            </a>
            <a href="/customer/track" className="btn btn-sm text-white" style={{ background: "var(--sp-primary)" }}>
              Track My Booking
            </a>
          </div>
        </div>
      </div>
    </>
  );
}
