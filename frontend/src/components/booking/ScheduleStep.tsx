import DateTimePicker from "./DateTimePicker";
import type { VehicleType } from "../../hooks/useVehicleTypes";
import type { FieldErrorKey } from "../../types/booking";
import { getMinimumArrivalTime, toLocalInputValue } from "../../utils/bookingUtils";
import styles from "./bookingComponents.module.css";

interface ScheduleStepProps {
  arrivalTime: string;
  departureTime: string;
  setArrivalTime: (v: string) => void;
  setDepartureTime: (v: string) => void;
  fieldErrors: Partial<Record<FieldErrorKey, string>>;
  validateBookingWindow: () => boolean;
  earlyCheckInMinutes: number;
  bookingUiLeadMinutes: number;
  vehicleType: string;
  vehicleTypes: VehicleType[] | null;
  loadingVehicleTypes: boolean;
  changeVehicleType: (v: string) => void;
  onContinue: () => void;
}

const DURATION_HOURS = [1, 2, 4, 8] as const;

export default function ScheduleStep({
  arrivalTime,
  departureTime,
  setArrivalTime,
  setDepartureTime,
  fieldErrors,
  validateBookingWindow,
  earlyCheckInMinutes,
  bookingUiLeadMinutes,
  vehicleType,
  vehicleTypes,
  loadingVehicleTypes,
  changeVehicleType,
  onContinue,
}: ScheduleStepProps) {
  const minArrivalDate = getMinimumArrivalTime(bookingUiLeadMinutes);

  const selectedDurationHours = (() => {
    if (!arrivalTime || !departureTime) return null;
    const diffMs = new Date(departureTime).getTime() - new Date(arrivalTime).getTime();
    if (!Number.isFinite(diffMs) || diffMs <= 0) return null;
    const hours = diffMs / (60 * 60 * 1000);
    return DURATION_HOURS.find((h) => Math.abs(h - hours) < 0.01) ?? null;
  })();

  const applyDuration = (hours: number) => {
    const base = arrivalTime ? new Date(arrivalTime) : minArrivalDate;
    if (isNaN(base.getTime())) return;
    setDepartureTime(toLocalInputValue(new Date(base.getTime() + hours * 60 * 60 * 1000)));
  };

  return (
    <div className={styles.formCard}>
      <h2 className="fw-bold mb-1" style={{ fontSize: "1.2rem" }}>
        Schedule &amp; Vehicle Type
      </h2>
      <p className="text-muted mb-3" style={{ fontSize: "0.82rem" }}>
        Choose your parking window and vehicle category. Reservations are free and include instant QR gate access.
      </p>

      <div className="row g-3 mb-3">
        <div className="col-md-6">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }} htmlFor="booking-arrival">
            Arrival Time <span className="text-danger">*</span>
          </label>
          <DateTimePicker
            id="booking-arrival"
            value={arrivalTime}
            min={minArrivalDate}
            onChange={setArrivalTime}
            onBlur={validateBookingWindow}
            invalid={Boolean(fieldErrors.targetTime)}
          />
          {fieldErrors.targetTime && (
            <div className={styles.fieldErrorShow}>{fieldErrors.targetTime}</div>
          )}
        </div>

        <div className="col-md-6">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }} htmlFor="booking-departure">
            Departure Time <span className="text-danger">*</span>
          </label>
          <DateTimePicker
            id="booking-departure"
            value={departureTime}
            min={arrivalTime ? new Date(arrivalTime) : minArrivalDate}
            onChange={setDepartureTime}
            onBlur={validateBookingWindow}
            align="end"
            invalid={Boolean(fieldErrors.departureTime)}
          />
          {fieldErrors.departureTime && (
            <div className={styles.fieldErrorShow}>{fieldErrors.departureTime}</div>
          )}
        </div>
      </div>

      <div className="mb-3">
        <span className="form-label fw-semibold d-block mb-2" style={{ fontSize: "0.78rem" }}>
          Quick Duration
        </span>
        <div className="d-flex flex-wrap gap-2">
          {DURATION_HOURS.map((hours) => {
            const active = selectedDurationHours === hours;
            return (
              <button
                key={hours}
                type="button"
                className={`btn btn-sm ${active ? "btn-primary" : "btn-outline-secondary"}`}
                onClick={() => applyDuration(hours)}
              >
                {hours} {hours === 1 ? "hour" : "hours"}
              </button>
            );
          })}
        </div>
      </div>

      <div className="mb-3">
        <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }} htmlFor="booking-vehicle-type">
          Vehicle Type <span className="text-danger">*</span>
        </label>
        <select
          id="booking-vehicle-type"
          className="form-select"
          value={vehicleType}
          disabled={loadingVehicleTypes}
          onChange={(e) => changeVehicleType(e.target.value)}
        >
          {loadingVehicleTypes && <option value={vehicleType}>Loading vehicle types...</option>}
          {(vehicleTypes ?? []).map((vt) => (
            <option key={vt.typeId} value={String(vt.typeId)}>
              {vt.typeName}
            </option>
          ))}
        </select>
      </div>

      <div
        className="rounded-3 p-3 mb-4 small text-muted"
        style={{ background: "#f8fafc", border: "1px solid #e2e8f0" }}
      >
        <i className="bi bi-info-circle me-2 text-primary" />
        Book at least <strong>{bookingUiLeadMinutes} minutes</strong> ahead. You can scan in up to{" "}
        <strong>{earlyCheckInMinutes} minutes</strong> before your arrival time.
      </div>

      <button
        type="button"
        className="btn text-white w-100 fw-semibold py-2"
        style={{ background: "var(--sp-primary)" }}
        disabled={loadingVehicleTypes || !vehicleType}
        onClick={onContinue}
      >
        Continue to Details <i className="bi bi-arrow-right ms-1" />
      </button>
    </div>
  );
}
