// ── Booking Constants ────────────────────────────────────────────
// Extracted from BookPage.tsx — centralises magic values.

export const BAY_LABELS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";

export const MOTORBIKE_BAY_SIZE = 12;
export const CAR_BAY_SIZE = 10;

/** Fallback defaults used before the system config API responds. */
export const FALLBACK_EARLY_CHECK_IN_MINUTES = 30;
export const FALLBACK_BOOKING_LEAD_MINUTES = 15;
export const FALLBACK_BOOKING_UI_BUFFER_MINUTES = 5;
export const FALLBACK_DEFAULT_LEAD_MINUTES = 30;

export const SLOT_ICONS: Record<string, string> = {
  Sedan: "bi-car-front",
  SUV: "bi-truck",
  Motorbike: "bi-bicycle",
};

export const STEP_LABELS = ["SLOT", "DETAILS", "PAYMENT"] as const;

export const ZONE_PREFIX: Record<string, string> = {
  "1": "A",
  "2": "B",
  "3": "C",
};

export const VEHICLE_TYPE_MAP: Record<string, string> = {
  Motorbike: "1",
  Sedan: "2",
  Truck: "3",
  SUV: "3",
};
