// ── Booking Types ────────────────────────────────────────────────

export interface TicketUseResult {
  success: boolean;
  ticketId?: number;
  bookingId?: number;
  qrText?: string;
  ticketCode?: string;
  message?: string;
}

export interface CreateResult {
  success: boolean;
  errorCode?: string;
  ticketId?: string;
  bookingId?: number;
  qrText?: string;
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
