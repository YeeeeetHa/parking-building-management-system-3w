// ── Booking Types ────────────────────────────────────────────────
// Extracted from BookPage.tsx for reuse across booking components.

export interface BookingSlot {
  slotId: number;
  slotCode: string;
  areaCode: string;
  slotType: string;
  status: string;
  mapLayout?: string;
  floorId?: string;
  floorName?: string;
  buildingName?: string;
}

export interface AutoPickCandidate {
  slotId: number;
  slotCode: string;
  areaCode: string;
  floorId: number | null;
  floorName: string;
  buildingName: string;
  slotType: string;
}

export interface AutoPickResult {
  success: boolean;
  candidates: AutoPickCandidate[];
  exhausted: boolean;
}

export interface TicketUseResult {
  success: boolean;
  ticketId?: number;
  bookingId?: number;
  qrText?: string;
  ticketCode?: string;
  expiresInSeconds?: number;
  slot?: string;
  message?: string;
}

export interface HoldResult {
  success: boolean;
  holdId?: number;
  message?: string;
}

export interface QuoteResult {
  success: boolean;
  amount: number;
  billedHours: number;
  billedNights: number;
  message?: string;
}

export interface CreateResult {
  success: boolean;
  errorCode?: string;
  ticketId?: string;
  bookingId?: number;
  qrText?: string;
  paymentUrl?: string;
  amount?: number;
  monthlyPass?: boolean;
  passCode?: string;
  message?: string;
}

export interface MonthlyPassEligibility {
  success: boolean;
  eligible: boolean;
  passId?: number;
  passCode?: string;
  endDate?: number;
  message?: string;
}

export interface VehicleConflictResult {
  success: boolean;
  conflict: boolean;
  message?: string;
}

export interface TicketResult {
  success: boolean;
  ticketId?: string;
  slot?: string;
  qrText?: string;
}

export type FieldErrorKey =
  | "targetTime"
  | "departureTime"
  | "customerName"
  | "customerPhone"
  | "customerEmail"
  | "licensePlate";
