import { useMemo } from "react";
import type {
  BookingSlot,
  FacilityBuilding,
  FacilityFloor,
  FacilityZone,
  FieldErrorKey,
} from "../../types/booking";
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
  allSlots: BookingSlot[];
  vehicleType: string;
  changeVehicleType: (v: string) => Promise<void>;
  autoPickSlot: () => Promise<void>;
  pickNextSlot: () => Promise<void>;
  pickPreviousSlot: () => Promise<void>;
  autoPicking: boolean;
  autoPickPosition: { index: number; total: number };
  autoPickExhausted: boolean;
  selectedSlotId: number | null;
  selectedSlotCode: string | null;
  selectedSlotType: string | null;
  selectedSlotLocation: {
    slotCode: string;
    areaCode: string;
    floorName: string;
    buildingName: string;
  } | null;
  zones: FacilityZone[];
  buildings: FacilityBuilding[];
  floors: FacilityFloor[];
  selectedBuildingId: string | null;
  selectedFloorId: string | null;
  setSelectedBuildingId: (id: string | null) => void;
  setSelectedFloorId: (id: string | null) => void;
  currentZone: string | null;
  setCurrentZone: (z: string | null) => void;
  loadingSlots: boolean;
  mapScale: number;
  setMapScale: (v: number | ((prev: number) => number)) => void;
  mapOuterRef: React.RefObject<HTMLDivElement | null>;
  mapInnerRef: React.RefObject<HTMLDivElement | null>;
  selectSlot: (slot: BookingSlot) => Promise<void>;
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
  allSlots,
  vehicleType,
  changeVehicleType,
  autoPickSlot,
  pickNextSlot,
  pickPreviousSlot,
  autoPicking,
  autoPickPosition,
  autoPickExhausted,
  selectedSlotId,
  selectedSlotCode,
  selectedSlotType,
  selectedSlotLocation,
  zones,
  buildings,
  floors,
  selectedBuildingId,
  selectedFloorId,
  setSelectedBuildingId,
  setSelectedFloorId,
  currentZone,
  setCurrentZone,
  loadingSlots,
  mapScale,
  setMapScale,
  mapOuterRef,
  mapInnerRef,
  selectSlot,
  slotSelectionErrRef,
  onContinue,
}: SlotSelectionStepProps) {
  const currentZoneSlots = useMemo(
    () => (currentZone ? allSlots.filter((s) => String(s.areaId ?? s.areaCode) === currentZone) : []),
    [allSlots, currentZone],
  );
  const filteredFloors = useMemo(
    () => floors.filter((f) => !selectedBuildingId || f.buildingId === selectedBuildingId),
    [floors, selectedBuildingId],
  );
  const filteredZones = useMemo(
    () =>
      zones.filter(
        (z) =>
          (!selectedBuildingId || z.buildingId === selectedBuildingId) &&
          (!selectedFloorId || z.floorId === selectedFloorId),
      ),
    [zones, selectedBuildingId, selectedFloorId],
  );

  // Unique vehicle types (slot classifications) available per floor, so the
  // customer can see what they can park on each floor before choosing one.
  const floorVehicleTypes = useMemo(() => {
    const byFloor: Record<string, Set<string>> = {};
    allSlots.forEach((s) => {
      const floorId = String(s.floorId ?? "");
      const type = (s.slotType || "").trim();
      if (!floorId || !type) return;
      (byFloor[floorId] ??= new Set<string>()).add(type);
    });
    const result: Record<string, string[]> = {};
    Object.keys(byFloor).forEach((k) => {
      result[k] = Array.from(byFloor[k]).sort();
    });
    return result;
  }, [allSlots]);

  const handleBuildingChange = (id: string) => {
    setSelectedBuildingId(id || null);
    const buildingFloors = floors.filter((f) => f.buildingId === id);
    const firstFloorId = buildingFloors[0]?.floorId ?? null;
    setSelectedFloorId(firstFloorId);
    const firstZone = zones.find(
      (z) => z.buildingId === id && (firstFloorId ? z.floorId === firstFloorId : true),
    );
    setCurrentZone(firstZone?.areaId ?? null);
  };

  const handleFloorChange = (id: string) => {
    setSelectedFloorId(id || null);
    const firstZone = zones.find((z) => z.buildingId === selectedBuildingId && z.floorId === id);
    setCurrentZone(firstZone?.areaId ?? null);
  };
  const zoneSlotType = currentZoneSlots[0]?.slotType || selectedSlotType || "";
  const isMotorbike = /motor|bike/i.test(zoneSlotType);
  const isSuvTruck = /suv|truck|van/i.test(zoneSlotType);
  const isVipEv = /ev|vip/i.test(zoneSlotType);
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
            Start at least {bookingUiLeadMinutes} minutes before arrival.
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
        <div className="d-flex gap-2 flex-wrap align-items-center mb-3">
          <button
            type="button"
            className="btn text-white fw-semibold"
            style={{ background: "var(--sp-primary)" }}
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
          {autoPickPosition.total > 0 && (
            <div className="btn-group" role="group" aria-label="Auto-pick slot navigation">
              <button
                type="button"
                className="btn btn-outline-secondary fw-semibold"
                onClick={() => void pickPreviousSlot()}
                disabled={autoPicking || autoPickPosition.index <= 0}
                aria-label="Previous slot"
              >
                <i className="bi bi-chevron-left" />
                <span className="d-none d-sm-inline ms-1">Previous</span>
              </button>
              <button
                type="button"
                className="btn btn-outline-secondary fw-semibold"
                onClick={() => void pickNextSlot()}
                disabled={
                  autoPicking ||
                  (autoPickPosition.index >= autoPickPosition.total - 1 && autoPickExhausted)
                }
                aria-label="Next slot"
              >
                <span className="d-none d-sm-inline me-1">Next</span>
                <i className="bi bi-chevron-right" />
              </button>
            </div>
          )}
          {selectedSlotCode && (
            <span className="small text-muted">
              Selected slot: {selectedSlotCode}
            </span>
          )}
        </div>

        {/* Parking map */}
        <div className="mb-3">
          <div className="d-flex justify-content-between align-items-center mb-2">
            <span className="fw-semibold" style={{ fontSize: "0.85rem" }}>
              <i className="bi bi-map me-1" />
              Parking Map
            </span>
            <div className="d-flex align-items-center gap-2">
              <button
                type="button"
                className="btn btn-sm btn-outline-secondary"
                onClick={() => setMapScale((prev) => Math.max(0.5, prev - 0.1))}
                aria-label="Zoom out"
              >
                <i className="bi bi-dash" />
              </button>
              <button
                type="button"
                className="btn btn-sm btn-outline-secondary"
                onClick={() => setMapScale((prev) => Math.min(2, prev + 0.1))}
                aria-label="Zoom in"
              >
                <i className="bi bi-plus" />
              </button>
            </div>
          </div>

          <div className="row g-2 mb-2">
            <div className="col-md-6">
              <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
                Building
              </label>
              <select
                className="form-select"
                value={selectedBuildingId ?? ""}
                onChange={(e) => handleBuildingChange(e.target.value)}
              >
                <option value="">All buildings</option>
                {buildings.map((b) => (
                  <option key={b.buildingId} value={b.buildingId}>
                    {b.buildingName || b.buildingCode || `Building ${b.buildingId}`}
                  </option>
                ))}
              </select>
            </div>
            <div className="col-md-6">
              <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
                Floor
              </label>
              <select
                className="form-select"
                value={selectedFloorId ?? ""}
                onChange={(e) => handleFloorChange(e.target.value)}
              >
                <option value="">All floors</option>
                {filteredFloors.map((f) => {
                  const types = floorVehicleTypes[f.floorId] ?? [];
                  return (
                    <option key={f.floorId} value={f.floorId}>
                      {f.floorName || f.floorCode || `Floor ${f.floorId}`}
                      {types.length > 0 ? ` · ${types.join(", ")}` : ""}
                    </option>
                  );
                })}
              </select>
            </div>
          </div>

          <div className={styles.floorNav}>
            {filteredZones.map((zone) => (
              <button
                key={zone.areaId}
                type="button"
                className={`${styles.floorPill} ${currentZone === zone.areaId ? styles.floorPillActive : ""}`}
                onClick={() => setCurrentZone(zone.areaId)}
              >
                Zone {zone.areaCode}
              </button>
            ))}
          </div>

          {loadingSlots ? (
            <div className="text-center py-5 text-muted">
              <span className="spinner-border spinner-border-sm me-2" role="status" />
              Loading parking map…
            </div>
          ) : (
            <div className={styles.mapOuter} ref={mapOuterRef}>
              <div
                className={styles.mapInner}
                ref={mapInnerRef}
                style={{ transform: `scale(${mapScale})` }}
              >
                <SlotMap
                  zoneSlots={currentZoneSlots}
                  baySize={baySize}
                  mapLayout={currentZoneSlots[0]?.mapLayout}
                  isMotorbike={isMotorbike}
                  isSuvTruck={isSuvTruck}
                  isVipEv={isVipEv}
                  selectedSlotId={selectedSlotId}
                  onSelectSlot={(s) => { void selectSlot(s) }}
                />
              </div>
            </div>
          )}

          <div className="d-flex flex-wrap gap-3 mt-2 small text-muted" style={{ fontSize: "0.72rem" }}>
            <span><span className={styles.legendDot} style={{ background: "#dcfce7", border: "1px solid #86efac" }} /> Available</span>
            <span><span className={styles.legendDot} style={{ background: "var(--sp-primary)" }} /> Selected</span>
            <span><span className={styles.legendDot} style={{ background: "#fee2e2", border: "1px solid #fca5a5" }} /> Occupied</span>
            <span><span className={styles.legendDot} style={{ background: "#fef3c7", border: "1px solid #fcd34d" }} /> Reserved</span>
            <span><span className={styles.legendDot} style={{ background: "#f1f5f9", border: "1px solid #cbd5e1" }} /> Unavailable</span>
          </div>
        </div>

        {/* Selected slot summary */}
        {selectedSlotId != null && (
          <div
            className="border rounded-3 p-3 mb-3"
            style={{ background: "#f0fdfa", borderColor: "var(--sp-primary-soft)" }}
          >
            <div className="text-muted small mb-1">Your selected slot</div>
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
            style={{ background: "var(--sp-primary)" }}
            onClick={onContinue}
          >
            Continue <i className="bi bi-arrow-right ms-1" />
          </button>
        )}
      </div>
    </div>
  );
}
