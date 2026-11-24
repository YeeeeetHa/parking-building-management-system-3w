// ── Booking Constants ────────────────────────────────────────────

/** Fallback defaults used before the system config API responds. */
export const FALLBACK_EARLY_CHECK_IN_MINUTES = 30;
export const FALLBACK_BOOKING_LEAD_MINUTES = 15;
export const FALLBACK_BOOKING_UI_BUFFER_MINUTES = 5;
export const FALLBACK_DEFAULT_LEAD_MINUTES = 30;

export const STEP_LABELS = ["SCHEDULE", "DETAILS", "CONFIRM"] as const;

export const VEHICLE_TYPE_MAP: Record<string, string> = {
  Motorbike: "1",
  Sedan: "2",
  Truck: "3",
  SUV: "3",
};
