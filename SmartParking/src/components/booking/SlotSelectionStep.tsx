import { useMemo } from "react";
import type { BookingSlot, FieldErrorKey } from "../../types/booking";
import { MOTORBIKE_BAY_SIZE, CAR_BAY_SIZE } from "../../constants/bookingConstants";
import { toLocalInputValue, getMinimumArrivalTime } from "../../utils/bookingUtils";
import SlotMap from "./SlotMap";
import DateTimePicker from "./DateTimePicker";
import styles from "./bookingComponents.module.css";

interface SlotSelectionStepProps {
  arrivalTime: string;
  departureTime: string;
  setArrivalTime: (v: string) => void;
  setDepartureTime: (v: string) => void;
  fieldErrors: Partial<Record<FieldErrorKey, string>>;
  validateBookingWindow: () => boolean;
  bookingUiLeadMinutes: number;
  bookingUiBufferText: string;
  bookingLeadMinutes: number;
  allSlots: BookingSlot[];
  vehicleType: string;
  changeVehicleType: (v: string) => Promise<void>;
  autoPickSlot: () => Promise<void>;
  pickAnotherSlot: () => Promise<void>;
  autoPicking: boolean;
  selectedSlotId: number | null;
  selectedSlotCode: string | null;
  selectedSlotType: string | null;
  selectedSlotLocation: {
    slotCode: string;
    areaCode: string;
    floorName: string;
    buildingName: string;
  } | null;
  slotSelectionErrRef: React.MutableRefObject<string>;
  onContinue: () => void;
}

export default function SlotSelectionStep({
  arrivalTime,
  departureTime,
  setArrivalTime,
  setDepartureTime,
  fieldErrors,
  validateBookingWindow,
  bookingUiLeadMinutes,
  bookingUiBufferText,
  bookingLeadMinutes,
  allSlots,
  vehicleType,
  changeVehicleType,
  autoPickSlot,
  pickAnotherSlot,
  autoPicking,
  selectedSlotId,
  selectedSlotCode,
  selectedSlotType,
  selectedSlotLocation,
  slotSelectionErrRef,
  onContinue,
}: SlotSelectionStepProps) {
  const selectedZoneSlots = useMemo(
    () =>
      selectedSlotLocation
        ? allSlots.filter((s) => s.areaCode === selectedSlotLocation.areaCode)
        : [],
    [allSlots, selectedSlotLocation],
  );
  const isMotorbike = /motor|bike/i.test(selectedSlotType || "");
  const isSuvTruck = /suv|truck|van/i.test(selectedSlotType || "");
  const isVipEv = /ev|vip/i.test(selectedSlotType || "");
  const baySize = isMotorbike ? MOTORBIKE_BAY_SIZE : isSuvTruck ? 6 : CAR_BAY_SIZE;

  const DURATIONS = [
    { label: "+1h", hours: 1 },
    { label: "+2h", hours: 2 },
    { label: "+3h", hours: 3 },
    { label: "+6h", hours: 6 },
    { label: "+12h", hours: 12 },
  ];

  const arrivalDate = arrivalTime ? new Date(arrivalTime) : null;
  const departureDate = departureTime ? new Date(departureTime) : null;
  const overnightDate = arrivalDate
    ? new Date(
        arrivalDate.getFullYear(),
        arrivalDate.getMonth(),
        arrivalDate.getDate() + 1,
        8,
        0,
        0,
        0,
      )
    : null;

  const applyDuration = (hours: number) => {
    if (!arrivalDate || isNaN(arrivalDate.getTime())) return;
    setDepartureTime(
      toLocalInputValue(new Date(arrivalDate.getTime() + hours * 60 * 60 * 1000)),
    );
    if (fieldErrors.departureTime) validateBookingWindow();
  };

  const applyOvernight = () => {
    if (!overnightDate) return;
    setDepartureTime(toLocalInputValue(overnightDate));
    if (fieldErrors.departureTime) validateBookingWindow();
  };

  const isDurationActive = (hours: number) =>
    !!arrivalDate &&
    !!departureDate &&
    Math.abs(departureDate.getTime() - (arrivalDate.getTime() + hours * 60 * 60 * 1000)) <
      60_000;

  const isOvernightActive = () =>
    !!departureDate &&
    !!overnightDate &&
    Math.abs(departureDate.getTime() - overnightDate.getTime()) < 60_000;

  const handleArrivalChange = (v: string) => {
    setArrivalTime(v);
    if (!v) return;
    if (departureTime && new Date(departureTime) <= new Date(v)) {
      setDepartureTime("");
    }
    if (fieldErrors.targetTime) validateBookingWindow();
  };

  const handleDepartureChange = (v: string) => {
    setDepartureTime(v);
    if (fieldErrors.departureTime) validateBookingWindow();
  };

  return (
    <div>
      <div className={styles.formCard}>
        <h2 className="fw-bold mb-1" style={{ fontSize: "1.2rem" }}>
          Choose a Parking Space
        </h2>
        <p className="text-muted mb-3" style={{ fontSize: "0.8rem" }}>
          Choose your arrival and departure time and vehicle type — we&apos;ll automatically pick a suitable slot for you.
        </p>

        <div className="row g-2 mb-3">
          <div className="col-md-6">
            <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
              Arrival Date &amp; Time <span className="text-danger">*</span>
            </label>
            <DateTimePicker
              id="arrival-time"
              value={arrivalTime}
              min={getMinimumArrivalTime(bookingUiLeadMinutes)}
              onChange={handleArrivalChange}
              onBlur={validateBookingWindow}
              invalid={!!fieldErrors.targetTime}
              align="start"
            />
            <div className={styles.durationChips} aria-label="Quick departure duration">
              {DURATIONS.map((d) => (
                <button
                  key={d.hours}
                  type="button"
                  className={`${styles.durationChip} ${
                    isDurationActive(d.hours) ? styles.durationChipActive : ""
                  }`}
                  onClick={() => applyDuration(d.hours)}
                >
                  {d.label}
                </button>
              ))}
              <button
                type="button"
                className={`${styles.durationChip} ${
                  isOvernightActive() ? styles.durationChipActive : ""
                }`}
                onClick={applyOvernight}
              >
                Overnight
              </button>
            </div>
            {fieldErrors.targetTime && (
              <div className={styles.fieldErrorShow}>{fieldErrors.targetTime}</div>
            )}
          </div>
          <div className="col-md-6">
            <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
              Departure Date &amp; Time <span className="text-danger">*</span>
            </label>
            <DateTimePicker
              id="departure-time"
              value={departureTime}
              min={
                arrivalTime
                  ? new Date(new Date(arrivalTime).getTime() + 30 * 60 * 1000)
                  : undefined
              }
              onChange={handleDepartureChange}
              onBlur={validateBookingWindow}
              invalid={!!fieldErrors.departureTime}
              align="end"
            />
            {fieldErrors.departureTime && (
              <div className={styles.fieldErrorShow}>{fieldErrors.departureTime}</div>
            )}
          </div>
          <div className="col-12 form-text">
            Pick a date, then set the time in the same panel — no second step. Use a quick
            duration button to auto-fill departure.{" "}
            <br />
            Start at least {bookingUiLeadMinutes} minutes before arrival: the{" "}
            {bookingLeadMinutes}-minute booking rule plus a {bookingUiBufferText} completion buffer.
          </div>
        </div>

        {/* Vehicle type */}
        <div className="mb-3">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
            Vehicle Type <span className="text-danger">*</span>
          </label>
          <select
            className="form-select"
            value={vehicleType}
            onChange={(e) => {
              void changeVehicleType(e.target.value);
            }}
          >
            <option value="1">Motorbike</option>
            <option value="2">Sedan / Car</option>
            <option value="3">Truck</option>
          </select>
        </div>

        {/* Auto-pick controls */}
        <div className="d-flex gap-2 flex-wrap mb-3">
          <button
            type="button"
            className="btn text-white fw-semibold"
            style={{ background: "#0f766e" }}
            onClick={() => void autoPickSlot()}
            disabled={autoPicking}
          >
            {autoPicking ? (
              <>
                <span className="spinner-border spinner-border-sm me-2" role="status" />
                Picking…
              </>
            ) : (
              <>
                <i className="bi bi-magic me-1" />
                Auto-pick Slot
              </>
            )}
          </button>
          {selectedSlotId != null && (
            <button
              type="button"
              className="btn btn-outline-secondary fw-semibold"
              onClick={() => void pickAnotherSlot()}
              disabled={autoPicking}
            >
              <i className="bi bi-arrow-repeat me-1" />
              Pick another slot
            </button>
          )}
        </div>

        {/* Slot preview */}
        {selectedSlotId != null && (
          <div
            className="border rounded-3 p-3 mb-3"
            style={{ background: "#f0fdfa", borderColor: "#99f6e4" }}
          >
            <div className="text-muted small mb-1">Your assigned slot</div>
            <div className="fs-4 fw-bold text-success">
              {selectedSlotCode}
              {selectedSlotType && (
                <span className="badge bg-light text-dark border ms-2" style={{ fontSize: "0.7rem" }}>
                  {selectedSlotType}
                </span>
              )}
            </div>
            {selectedSlotLocation && (
              <div className="small text-muted mt-1">
                <i className="bi bi-geo-alt me-1" />
                Zone {selectedSlotLocation.areaCode}
                {selectedSlotLocation.floorName ? ` · ${selectedSlotLocation.floorName}` : ""}
                {selectedSlotLocation.buildingName ? ` · ${selectedSlotLocation.buildingName}` : ""}
              </div>
            )}
            {selectedZoneSlots.length > 0 && (
              <div
                className="mt-3 border rounded-3 overflow-auto"
                style={{ maxHeight: 260, background: "#ffffff" }}
              >
                <SlotMap
                  zoneSlots={selectedZoneSlots}
                  baySize={baySize}
                  isMotorbike={isMotorbike}
                  isSuvTruck={isSuvTruck}
                  isVipEv={isVipEv}
                  selectedSlotId={selectedSlotId}
                  onSelectSlot={() => {}}
                  readonly
                />
              </div>
            )}
          </div>
        )}

        {slotSelectionErrRef.current && (
          <div className={`${styles.fieldError} ${styles.fieldErrorShow}`}>
            {slotSelectionErrRef.current}
          </div>
        )}

        {selectedSlotId != null && (
          <button
            className="btn text-white w-100 fw-semibold"
            style={{ background: "#0f766e" }}
            onClick={onContinue}
          >
            Continue <i className="bi bi-arrow-right ms-1" />
          </button>
        )}
      </div>
    </div>
  );
}
