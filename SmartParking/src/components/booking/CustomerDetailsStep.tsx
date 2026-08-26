import { useState } from "react";
import type { FieldErrorKey } from "../../types/booking";
import { getPlateRule, formatLicensePlateInput } from "../../utils/bookingUtils";
import styles from "./bookingComponents.module.css";

interface CustomerDetailsStepProps {
  customerName: string;
  customerEmail: string;
  licensePlate: string;
  setCustomerName: (v: string) => void;
  setCustomerEmail: (v: string) => void;
  setLicensePlate: (v: string) => void;
  fieldErrors: Partial<Record<FieldErrorKey, string>>;
  validateDetailField: (field: FieldErrorKey) => boolean;
  checkCustomerBlacklist: (checkEmail?: boolean, checkLicensePlate?: boolean) => Promise<boolean>;
  checkVehicleScheduleConflict: () => Promise<boolean>;
  setFieldError: (key: FieldErrorKey, msg: string) => void;
  vehicleType: string;
  selectedSlotLocation: {
    slotCode: string;
    areaCode: string;
    floorName: string;
    buildingName: string;
  } | null;
  isCustomerAuthenticated: boolean;
  customerVehicles: { licensePlate: string; vehicleTypeId: number | string }[];
  onBack: () => void;
  onContinue: () => void;
}

const TYPE_NAMES: Record<string, string> = {
  "1": "Motorbike",
  "2": "Sedan",
  "3": "SUV",
};

// Option value used in the License Plate dropdown when the customer wants to
// type a brand-new plate instead of picking a registered vehicle.
const CUSTOM_PLATE_VALUE = "__custom__";

export default function CustomerDetailsStep({
  customerName,
  customerEmail,
  licensePlate,
  setCustomerName,
  setCustomerEmail,
  setLicensePlate,
  fieldErrors,
  validateDetailField,
  checkCustomerBlacklist,
  checkVehicleScheduleConflict,
  setFieldError,
  vehicleType,
  selectedSlotLocation,
  isCustomerAuthenticated,
  customerVehicles,
  onBack,
  onContinue,
}: CustomerDetailsStepProps) {
  // Only the customer's registered vehicles that match the chosen slot's
  // vehicle type — shown as suggestions in the License Plate field so they can
  // pick one or type a brand-new plate.
  const registeredVehicles = isCustomerAuthenticated
    ? customerVehicles.filter((v) => String(v.vehicleTypeId) === vehicleType)
    : [];

  // Whether the customer opted to type a brand-new plate instead of picking a
  // registered vehicle from the dropdown.
  const [enteringCustomPlate, setEnteringCustomPlate] = useState(false);

  return (
    <div>
      <div className={styles.formCard}>
        <h2 className="fw-bold mb-1" style={{ fontSize: "1.2rem" }}>
          Your Details
        </h2>
        <p className="text-muted mb-3" style={{ fontSize: "0.8rem" }}>
          We use your email and license plate to confirm and track this booking.
        </p>

        {/* Selected slot summary */}
        {selectedSlotLocation && (
          <div className="border rounded-3 p-3 mb-3" style={{ background: "#f8fafc" }}>
            <div className="text-muted small mb-1">Your selected slot</div>
            <div className="fw-bold text-success">{selectedSlotLocation.slotCode}</div>
            <div className="small text-muted">
              Zone {selectedSlotLocation.areaCode}
              {selectedSlotLocation.floorName ? ` · ${selectedSlotLocation.floorName}` : ""}
              {selectedSlotLocation.buildingName ? ` · ${selectedSlotLocation.buildingName}` : ""}
            </div>
          </div>
        )}

        <div className={styles.sectionLabel}>Personal Info</div>

        <div className="mb-3">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
            Full Name <span className="text-danger">*</span>
          </label>
          <input
            type="text"
            className={`form-control ${fieldErrors.customerName ? styles.inputInvalid : ""}`}
            placeholder="e.g. Nguyen Van An"
            maxLength={100}
            value={customerName}
            onChange={(e) => {
              setCustomerName(e.target.value);
              if (fieldErrors.customerName) validateDetailField("customerName");
            }}
            onBlur={() => validateDetailField("customerName")}
          />
          {fieldErrors.customerName && (
            <div className={styles.fieldErrorShow}>{fieldErrors.customerName}</div>
          )}
        </div>

        <div className="mb-3">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
            Email Address <span className="text-danger">*</span>
          </label>
          <input
            type="email"
            className={`form-control ${fieldErrors.customerEmail ? styles.inputInvalid : ""}`}
            placeholder="e.g. nguyenvanan@gmail.com"
            maxLength={100}
            value={customerEmail}
            onChange={(e) => {
              setCustomerEmail(e.target.value);
              if (fieldErrors.customerEmail) setFieldError("customerEmail", "");
            }}
            onBlur={() => {
              if (validateDetailField("customerEmail")) {
                void checkCustomerBlacklist(true, false);
              }
            }}
          />
          {fieldErrors.customerEmail && (
            <div className={styles.fieldErrorShow}>{fieldErrors.customerEmail}</div>
          )}
        </div>

        <div className={`${styles.sectionLabel} mt-3`}>Vehicle Info</div>

        <div className="mb-3">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
            License Plate <span className="text-danger">*</span>
          </label>
          {registeredVehicles.length > 0 && !enteringCustomPlate ? (
            <>
              <select
                className={`form-select ${fieldErrors.licensePlate ? styles.inputInvalid : ""}`}
                value={licensePlate}
                onChange={(e) => {
                  if (e.target.value === CUSTOM_PLATE_VALUE) {
                    setEnteringCustomPlate(true);
                  } else {
                    setLicensePlate(e.target.value);
                    if (fieldErrors.licensePlate) setFieldError("licensePlate", "");
                  }
                }}
                onBlur={() => {
                  if (licensePlate && validateDetailField("licensePlate")) {
                    void checkCustomerBlacklist(false, true);
                  }
                }}
              >
                <option value="" disabled>
                  Select your license plate
                </option>
                {registeredVehicles.map((v) => (
                  <option key={v.licensePlate} value={v.licensePlate}>
                    {v.licensePlate}
                  </option>
                ))}
                <option value={CUSTOM_PLATE_VALUE}>Enter a different license plate…</option>
              </select>
              <div className="form-text">
                Pick one of your registered {TYPE_NAMES[vehicleType]} vehicles, or enter a different
                plate.
              </div>
            </>
          ) : (
            <>
              <input
                type="text"
                className={`form-control ${fieldErrors.licensePlate ? styles.inputInvalid : ""}`}
                placeholder={`e.g. ${getPlateRule(vehicleType).example}`}
                maxLength={12}
                value={licensePlate}
                onChange={(e) => {
                  const formatted = formatLicensePlateInput(e.target.value, vehicleType);
                  setLicensePlate(formatted);
                  if (fieldErrors.licensePlate) setFieldError("licensePlate", "");
                }}
                onBlur={async () => {
                  if (validateDetailField("licensePlate")) {
                    const blacklisted = await checkCustomerBlacklist(false, true);
                    if (!blacklisted) void checkVehicleScheduleConflict();
                  }
                }}
              />
              {registeredVehicles.length > 0 && (
                <button
                  type="button"
                  className="btn btn-link btn-sm p-0 mt-1"
                  onClick={() => {
                    // Clear any leftover typed plate before returning to the
                    // registered-vehicle dropdown so it shows a clean state.
                    setLicensePlate("");
                    if (fieldErrors.licensePlate) setFieldError("licensePlate", "");
                    setEnteringCustomPlate(false);
                  }}
                >
                  <i className="bi bi-arrow-left me-1" />
                  Choose a registered vehicle
                </button>
              )}
            </>
          )}
          {fieldErrors.licensePlate && (
            <div className={styles.fieldErrorShow}>{fieldErrors.licensePlate}</div>
          )}
        </div>

        <div className="mb-3">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
            Vehicle Type
          </label>
          <div className="form-control-plaintext fw-semibold" style={{ fontSize: "0.9rem" }}>
            {TYPE_NAMES[vehicleType] || "—"}
          </div>
        </div>

        <div className="d-flex gap-2">
          <button className="btn btn-outline-secondary w-50" onClick={onBack}>
            <i className="bi bi-arrow-left me-1" />
            Back
          </button>
          <button
            className="btn text-white w-50 fw-semibold"
            style={{ background: "var(--sp-primary)" }}
            onClick={onContinue}
          >
            Continue <i className="bi bi-arrow-right ms-1" />
          </button>
        </div>
      </div>
    </div>
  );
}
