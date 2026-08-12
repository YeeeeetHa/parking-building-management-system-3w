import { useMemo } from "react";
import type { BookingSlot, FieldErrorKey } from "../../types/booking";
import { MOTORBIKE_BAY_SIZE, CAR_BAY_SIZE } from "../../constants/bookingConstants";
import { toLocalInputValue, getMinimumArrivalTime } from "../../utils/bookingUtils";
import SlotMap from "./SlotMap";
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
  zones: string[];
  setCurrentZone: (z: string) => void;
  currentZone: string | null;
  allSlots: BookingSlot[];
  loadingSlots: boolean;
  mapScale: number;
  setMapScale: (v: number | ((prev: number) => number)) => void;
  mapOuterRef: React.RefObject<HTMLDivElement | null>;
  mapInnerRef: React.RefObject<HTMLDivElement | null>;
  selectedSlotId: number | null;
  selectedSlotCode: string | null;
  selectedSlotType: string | null;
  selectedAreaCode: string | null;
  slotSelectionErrRef: React.MutableRefObject<string>;
  onSelectSlot: (s: BookingSlot) => void;
  onContinue: () => void;
  vehicleType: string;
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
  zones,
  setCurrentZone,
  currentZone,
  allSlots,
  loadingSlots,
  mapScale,
  setMapScale,
  mapOuterRef,
  mapInnerRef,
  selectedSlotId,
  selectedSlotCode,
  selectedSlotType,
  selectedAreaCode,
  slotSelectionErrRef,
  onSelectSlot,
  onContinue,
  vehicleType,
}: SlotSelectionStepProps) {
  const zoneSlots = useMemo(
    () => allSlots.filter((s) => s.areaCode === currentZone),
    [allSlots, currentZone],
  );

  const activeLayout = zoneSlots[0]?.mapLayout || "STANDARD_CAR";
  const isMotorbike =
    activeLayout === "MOTORBIKE_COMPACT" ||
    /motor|bike/i.test(zoneSlots[0]?.slotType || "") ||
    /motor|bike/i.test(vehicleType || "");
  const isSuvTruck =
    activeLayout === "LARGE_SUV_TRUCK" || /suv|truck|van/i.test(zoneSlots[0]?.slotType || "");
  const isVipEv =
    activeLayout === "VIP_CHARGING" || /ev|vip/i.test(zoneSlots[0]?.slotType || "");
  const baySize = isMotorbike ? MOTORBIKE_BAY_SIZE : isSuvTruck ? 6 : CAR_BAY_SIZE;

  return (
    <div>
      <div className={styles.formCard}>
        <h2 className="fw-bold mb-1" style={{ fontSize: "1.2rem" }}>
          Choose a Parking Space
        </h2>
        <p className="text-muted mb-3" style={{ fontSize: "0.8rem" }}>
          Choose your arrival and departure date and time, then select an available spot.
        </p>

        <div className="row g-2 mb-3">
          <div className="col-md-6">
            <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
              Arrival Date &amp; Time <span className="text-danger">*</span>
            </label>
            <input
              type="datetime-local"
              inputMode="numeric"
              step={60}
              autoComplete="off"
              title="Type the arrival date and time, or use the calendar button."
              className={`form-control ${fieldErrors.targetTime ? styles.inputInvalid : ""}`}
              value={arrivalTime}
              min={toLocalInputValue(getMinimumArrivalTime(bookingUiLeadMinutes))}
              onFocus={(event) => {
                event.currentTarget.min = toLocalInputValue(getMinimumArrivalTime(bookingUiLeadMinutes));
              }}
              onBlur={validateBookingWindow}
              onChange={(e) => {
                setArrivalTime(e.target.value);
                if (!e.target.value) return;
                if (departureTime && new Date(departureTime) <= new Date(e.target.value)) {
                  setDepartureTime("");
                }
                if (fieldErrors.targetTime) validateBookingWindow();
              }}
            />
            {fieldErrors.targetTime && (
              <div className={styles.fieldErrorShow}>{fieldErrors.targetTime}</div>
            )}
          </div>
          <div className="col-md-6">
            <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
              Departure Date &amp; Time <span className="text-danger">*</span>
            </label>
            <input
              type="datetime-local"
              inputMode="numeric"
              step={60}
              autoComplete="off"
              title="Type the departure date and time, or use the calendar button."
              className={`form-control ${fieldErrors.departureTime ? styles.inputInvalid : ""}`}
              value={departureTime}
              min={toLocalInputValue(
                new Date(new Date(arrivalTime || "").getTime() + 30 * 60 * 1000),
              )}
              onChange={(e) => {
                setDepartureTime(e.target.value);
                if (fieldErrors.departureTime) validateBookingWindow();
              }}
            />
            {fieldErrors.departureTime && (
              <div className={styles.fieldErrorShow}>{fieldErrors.departureTime}</div>
            )}
          </div>
          <div className="col-12 form-text">
            You can type the date and time directly with the keyboard or use the calendar button.{" "}
            <br />
            Start at least {bookingUiLeadMinutes} minutes before arrival: the{" "}
            {bookingLeadMinutes}-minute booking rule plus a {bookingUiBufferText} completion buffer.
          </div>
        </div>

        {/* Legend */}
        <div className="d-flex gap-3 mb-3 flex-wrap">
          {[
            { color: "#dcfce7", border: "#86efac", label: "Available" },
            { color: "#fee2e2", border: "#fca5a5", label: "Occupied" },
            { color: "#fef3c7", border: "#fcd34d", label: "Reserved" },
            { color: "#f1f5f9", border: "#cbd5e1", label: "Maintenance" },
          ].map((l) => (
            <span key={l.label} className="d-flex align-items-center gap-1" style={{ fontSize: "0.72rem" }}>
              <span
                className={styles.legendDot}
                style={{ background: l.color, border: `1.5px solid ${l.border}` }}
              />
              {l.label}
            </span>
          ))}
        </div>

        {/* Zone floor switcher */}
        <div className={styles.floorNav}>
          {zones.map((z) => {
            const slotsInZone = allSlots.filter((s) => s.areaCode === z);
            const distinctTypes = Array.from(
              new Set(slotsInZone.map((s) => s.slotType).filter(Boolean))
            );
            const isHybrid =
              distinctTypes.length > 1 ||
              distinctTypes.some((t) => /hybrid|multi-vehicle|mixed/i.test(t));
            const zoneLabel = isHybrid
              ? "Hybrid / Multi-Vehicle"
              : distinctTypes[0] || "";

            return (
              <button
                key={z}
                className={`${styles.floorPill} ${z === currentZone ? styles.floorPillActive : ""}`}
                onClick={() => setCurrentZone(z)}
              >
                Zone {z}
                {zoneLabel && (
                  <span className="ms-1 fw-normal" style={{ fontSize: "0.65rem", opacity: 0.75 }}>
                    {" "}
                    &mdash; {zoneLabel}
                  </span>
                )}
              </button>
            );
          })}
        </div>

        {/* Slot map */}
        <div className={styles.mapOuter} ref={mapOuterRef}>
          <div className={styles.mapInner} ref={mapInnerRef} style={{ transform: `scale(${mapScale})` }}>
            {loadingSlots ? (
              <div className="text-center py-4 text-muted">
                <div className="spinner-border spinner-border-sm me-2" role="status" />
                Loading slot map…
              </div>
            ) : (
              <SlotMap
                zoneSlots={zoneSlots}
                baySize={baySize}
                isMotorbike={isMotorbike}
                isSuvTruck={isSuvTruck}
                isVipEv={isVipEv}
                selectedSlotId={selectedSlotId}
                onSelectSlot={onSelectSlot}
              />
            )}
          </div>
        </div>

        {/* Zoom controls */}
        <div className={styles.zoomControls}>
          <button
            onClick={() => setMapScale((s: number) => Math.max(0.4, +(s - 0.1).toFixed(1)))}
            title="Zoom out"
          >
            <i className="bi bi-dash" />
          </button>
          <span className={styles.zoomLabel}>{Math.round(mapScale * 100)}%</span>
          <button
            onClick={() => setMapScale((s: number) => Math.min(1.6, +(s + 0.1).toFixed(1)))}
            title="Zoom in"
          >
            <i className="bi bi-plus" />
          </button>
        </div>

        {/* Selected slot info bar */}
        {selectedSlotId && (
          <div className={styles.selectedBar}>
            <div>
              <div className={styles.selectedLabel}>
                Selected: <span className="text-success">{selectedSlotCode} {selectedSlotType && `(${selectedSlotType})`}</span>
              </div>
              <div className={styles.selectedZone}>{selectedAreaCode}</div>
            </div>
            <button
              className="btn btn-sm text-white fw-semibold"
              style={{ background: "#0f766e" }}
              onClick={onContinue}
            >
              Continue <i className="bi bi-arrow-right ms-1" />
            </button>
          </div>
        )}
        {slotSelectionErrRef.current && (
          <div className={`${styles.fieldError} ${styles.fieldErrorShow} justify-content-center`}>
            {slotSelectionErrRef.current}
          </div>
        )}
      </div>
    </div>
  );
}
