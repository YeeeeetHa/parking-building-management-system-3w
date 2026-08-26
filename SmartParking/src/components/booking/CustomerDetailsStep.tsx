import { useEffect } from "react";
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
  "2": "Sedan / Car",
  "3": "Truck",
};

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
  const registeredVehicles = isCustomerAuthenticated
    ? customerVehicles.filter((v) => String(v.vehicleTypeId) === vehicleType)
    : [];

  // Auto-select the only registered vehicle of this type; otherwise default to the first match.
  useEffect(() => {
    if (registeredVehicles.length > 0) {
      const plates = registeredVehicles.map((v) => v.licensePlate);
      if (!plates.includes(licensePlate)) {
        setLicensePlate(registeredVehicles[0].licensePlate);
      }
    }
  }, [registeredVehicles, licensePlate, setLicensePlate]);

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
          {registeredVehicles.length > 0 ? (
            <>
              <select
                className={`form-select ${fieldErrors.licensePlate ? styles.inputInvalid : ""}`}
                value={licensePlate}
                disabled={registeredVehicles.length === 1}
                onChange={(e) => {
                  setLicensePlate(e.target.value);
                  if (fieldErrors.licensePlate) setFieldError("licensePlate", "");
                }}
              >
                {registeredVehicles.map((v) => (
                  <option key={v.licensePlate} value={v.licensePlate}>
                    {v.licensePlate}
                  </option>
                ))}
              </select>
              {registeredVehicles.length === 1 && (
                <div className="form-text">Your registered {TYPE_NAMES[vehicleType]} vehicle.</div>
              )}
            </>
          ) : (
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
