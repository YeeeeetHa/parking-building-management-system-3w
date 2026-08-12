import { useState, useEffect } from "react";
import type { FieldErrorKey } from "../../types/booking";
import { getPlateRule, formatLicensePlateInput } from "../../utils/bookingUtils";
import styles from "./bookingComponents.module.css";

interface CustomerDetailsStepProps {
  customerName: string;
  customerPhone: string;
  customerEmail: string;
  licensePlate: string;
  setCustomerName: (v: string) => void;
  setCustomerPhone: (v: string) => void;
  setCustomerEmail: (v: string) => void;
  setLicensePlate: (v: string) => void;
  fieldErrors: Partial<Record<FieldErrorKey, string>>;
  validateDetailField: (field: FieldErrorKey) => boolean;
  checkCustomerBlacklist: (checkEmail?: boolean, checkLicensePlate?: boolean) => Promise<boolean>;
  checkVehicleScheduleConflict: () => Promise<boolean>;
  setFieldError: (key: FieldErrorKey, msg: string) => void;
  vehicleType: string;
  setVehicleType: (v: string) => void;
  vehicleTypeLocked: boolean;
  onBack: () => void;
  onContinue: () => void;
  customerVehicles?: any[];
}

export default function CustomerDetailsStep({
  customerName,
  customerPhone,
  customerEmail,
  licensePlate,
  setCustomerName,
  setCustomerPhone,
  setCustomerEmail,
  setLicensePlate,
  fieldErrors,
  validateDetailField,
  checkCustomerBlacklist,
  checkVehicleScheduleConflict,
  setFieldError,
  vehicleType,
  setVehicleType,
  vehicleTypeLocked,
  onBack,
  onContinue,
  customerVehicles = [],
}: CustomerDetailsStepProps) {
  const [selectedVehicleId, setSelectedVehicleId] = useState<string>(() => {
    if (customerVehicles && customerVehicles.length > 0 && licensePlate) {
      const found = customerVehicles.find(v => v.licensePlate === licensePlate);
      return found ? String(found.vehicleId) : "new";
    }
    return customerVehicles && customerVehicles.length > 0 ? String(customerVehicles[0].vehicleId) : "new";
  });

  useEffect(() => {
    if (customerVehicles && customerVehicles.length > 0) {
      const found = customerVehicles.find(v => v.licensePlate === licensePlate);
      if (found) {
        setSelectedVehicleId(String(found.vehicleId));
      } else if (!licensePlate) {
        setSelectedVehicleId(String(customerVehicles[0].vehicleId));
        setLicensePlate(customerVehicles[0].licensePlate);
        setVehicleType(String(customerVehicles[0].vehicleTypeId));
      } else {
        setSelectedVehicleId("new");
      }
    }
  }, [customerVehicles]);

  const handleVehicleSelect = (vehicleIdStr: string) => {
    setSelectedVehicleId(vehicleIdStr);
    setFieldError("licensePlate", "");
    if (vehicleIdStr === "new") {
      setLicensePlate("");
      setVehicleType("1");
    } else {
      const found = customerVehicles.find(v => String(v.vehicleId) === vehicleIdStr);
      if (found) {
        setLicensePlate(found.licensePlate);
        setVehicleType(String(found.vehicleTypeId));
      }
    }
  };
  return (
    <div>
      <div className={styles.formCard}>
        <h2 className="fw-bold mb-1" style={{ fontSize: "1.2rem" }}>
          Your Details
        </h2>
        <p className="text-muted mb-3" style={{ fontSize: "0.8rem" }}>
          We use your phone number and license plate to let you track this booking later.
        </p>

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
            Phone Number <span className="text-danger">*</span>
          </label>
          <input
            type="tel"
            className={`form-control ${fieldErrors.customerPhone ? styles.inputInvalid : ""}`}
            placeholder="e.g. 0901234567"
            maxLength={10}
            value={customerPhone}
            onChange={(e) => {
              setCustomerPhone(e.target.value.replace(/\D/g, ""));
              if (fieldErrors.customerPhone) validateDetailField("customerPhone");
            }}
            onBlur={() => validateDetailField("customerPhone")}
          />
          {fieldErrors.customerPhone && (
            <div className={styles.fieldErrorShow}>{fieldErrors.customerPhone}</div>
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

        {customerVehicles.length > 0 && (
          <div className="mb-3">
            <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
              Select Vehicle <span className="text-danger">*</span>
            </label>
            <select
              className="form-select"
              value={selectedVehicleId}
              onChange={(e) => handleVehicleSelect(e.target.value)}
            >
              {customerVehicles.map((v: any) => (
                <option key={v.vehicleId} value={v.vehicleId}>
                  {v.licensePlate} ({v.vehicleTypeName})
                </option>
              ))}
              <option value="new">+ Register new vehicle</option>
            </select>
          </div>
        )}

        <div className="mb-3">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
            License Plate <span className="text-danger">*</span>
          </label>
          <input
            type="text"
            className={`form-control ${fieldErrors.licensePlate ? styles.inputInvalid : ""}`}
            placeholder={`e.g. ${getPlateRule(vehicleType).example}`}
            maxLength={12}
            value={licensePlate}
            disabled={selectedVehicleId !== "new"}
            onChange={(e) => {
              const formatted = formatLicensePlateInput(e.target.value, vehicleType);
              setLicensePlate(formatted);
              if (fieldErrors.licensePlate) setFieldError("licensePlate", "");
            }}
            onBlur={async () => {
              if (selectedVehicleId === "new") {
                if (validateDetailField("licensePlate")) {
                  const blacklisted = await checkCustomerBlacklist(false, true);
                  if (!blacklisted) void checkVehicleScheduleConflict();
                }
              }
            }}
          />
          {fieldErrors.licensePlate && (
            <div className={styles.fieldErrorShow}>{fieldErrors.licensePlate}</div>
          )}
        </div>

        <div className="mb-3">
          <label className="form-label fw-semibold" style={{ fontSize: "0.78rem" }}>
            Vehicle Type <span className="text-danger">*</span>
          </label>
          <select
            className="form-select"
            value={vehicleType}
            disabled={vehicleTypeLocked || selectedVehicleId !== "new"}
            onChange={(e) => {
              setVehicleType(e.target.value);
              setLicensePlate("");
              setFieldError("licensePlate", "");
            }}
          >
            <option value="1">Motorbike</option>
            <option value="2">Sedan / Car</option>
            <option value="3">Truck</option>
          </select>
        </div>

        <div className="d-flex gap-2">
          <button className="btn btn-outline-secondary w-50" onClick={onBack}>
            <i className="bi bi-arrow-left me-1" />
            Back
          </button>
          <button
            className="btn text-white w-50 fw-semibold"
            style={{ background: "#0f766e" }}
            onClick={onContinue}
          >
            Continue <i className="bi bi-arrow-right ms-1" />
          </button>
        </div>
      </div>
    </div>
  );
}
