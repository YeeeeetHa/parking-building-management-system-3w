// ── Booking Types ────────────────────────────────────────────────

export interface CreateResult {
  success: boolean;
  errorCode?: string;
  bookingId?: number;
  message?: string;
}

export interface VehicleConflictResult {
  success: boolean;
  conflict: boolean;
  message?: string;
}

export type FieldErrorKey =
  | "targetTime"
  | "departureTime"
  | "customerName"
  | "customerEmail"
  | "licensePlate";
