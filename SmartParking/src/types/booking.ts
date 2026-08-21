// ── Booking Types ────────────────────────────────────────────────
// Extracted from BookPage.tsx for reuse across booking components.

export interface BookingSlot {
  slotId: number;
  slotCode: string;
  areaId?: string | number;
  areaCode: string;
  slotType: string;
  status: string;
  mapLayout?: string;
  floorId?: string | number;
  floorCode?: string;
  floorName?: string;
  buildingId?: string | number;
  buildingCode?: string;
  buildingName?: string;
}

/** One unique zone (Parking_area) in the facility hierarchy. */
export interface FacilityZone {
  areaId: string;
  areaCode: string;
  floorId: string;
  floorCode: string;
  floorName: string;
  buildingId: string;
  buildingCode: string;
  buildingName: string;
  mapLayout: string;
  slotType: string;
}

/** One floor in the facility hierarchy. */
export interface FacilityFloor {
  floorId: string;
  floorCode: string;
  floorName: string;
  buildingId: string;
}

/** One building in the facility hierarchy. */
export interface FacilityBuilding {
  buildingId: string;
  buildingCode: string;
  buildingName: string;
}

export interface AutoPickCandidate {
  slotId: number;
  slotCode: string;
  areaId: number | null;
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
  | "customerEmail"
  | "licensePlate";
