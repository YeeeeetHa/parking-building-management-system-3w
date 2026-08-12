// ── Booking Utilities ────────────────────────────────────────────
// Pure helper functions extracted from BookPage.tsx.
// No React dependencies.

export function resolvePaymentPageUrl(rawUrl: string): string {
  try {
    const parsed = new URL(rawUrl, window.location.origin);
    if (/\/customer\/mock-vnpay(?:\.html)?$/i.test(parsed.pathname)) {
      return `/customer/mock-vnpay${parsed.search}`;
    }
    return parsed.href;
  } catch {
    return rawUrl;
  }
}

export function toLocalInputValue(date: Date): string {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000)
    .toISOString()
    .slice(0, 16);
}

export function getMinimumArrivalTime(uiLeadMinutes: number): Date {
  const minimum = Date.now() + uiLeadMinutes * 60 * 1000;
  return new Date(Math.ceil(minimum / 60_000) * 60_000);
}

export function getDefaultArrivalTime(defaultLeadMinutes: number): Date {
  const defaultTime = Date.now() + defaultLeadMinutes * 60 * 1000;
  return new Date(Math.ceil(defaultTime / 60_000) * 60_000);
}

export function getBookingStepFromHistory(): number {
  const step = Number(window.history.state?.smartParkingBookingStep);
  return step >= 1 && step <= 3 ? step : 1;
}

export function formatVnd(amount: number): string {
  return new Intl.NumberFormat("vi-VN").format(amount) + " VND";
}

export function escapeHtml(value: string): string {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#039;");
}

export function getPlateRule(vehicleType: string) {
  if (vehicleType === "1") {
    return {
      pattern: /^[0-9]{2}-?[A-Za-z][A-Za-z0-9][ -]?[0-9]{4,5}$/,
      example: "59-C1 12345 or 59-AA 12345",
      label: "motorbike",
    };
  }
  return {
    pattern: /^[0-9]{2}[A-Za-z]{1,2}-?[0-9]{4,5}$/,
    example: "59A-12345",
    label: "car/SUV",
  };
}

export function formatLicensePlateInput(
  rawValue: string,
  vehicleType: string,
): string {
  const upper = String(rawValue ?? "").toUpperCase();

  // If it starts with T/TEMP, preserve as a temporary/special case plate
  if (/^T[0-9]/i.test(upper) || /^TEMP/i.test(upper)) {
    return upper.replace(/[^0-9A-Z.-]/g, "").slice(0, 16);
  }

  if (vehicleType === "1") {
    const compact = upper.replace(/[^0-9A-Z]/g, "").slice(0, 9);
    const area = compact.slice(0, 2).replace(/[^0-9]/g, "");
    const tail = compact.slice(2);
    const seriesFirst = tail.slice(0, 1).replace(/[^A-Z]/g, "");
    const seriesSecond = seriesFirst
      ? tail.slice(1, 2).replace(/[^A-Z0-9]/g, "")
      : "";
    const numbers = tail
      .slice(seriesFirst.length + seriesSecond.length)
      .replace(/[^0-9]/g, "")
      .slice(0, 5);
    let formatted = area;
    const series = seriesFirst + seriesSecond;
    if (series) formatted += "-" + series;
    if (numbers) formatted += " " + numbers;
    return formatted;
  }

  const compact = upper.replace(/[^0-9A-Z]/g, "").slice(0, 9);
  const area = compact.slice(0, 2).replace(/[^0-9]/g, "");
  const tail = compact.slice(2);
  const lettersMatch = tail.match(/^[A-Z]{0,2}/);
  const letters = lettersMatch ? lettersMatch[0] : "";
  const numbers = tail
    .slice(letters.length)
    .replace(/[^0-9]/g, "")
    .slice(0, 5);

  let formatted = area + letters;
  if (numbers && area.length === 2 && letters.length >= 1) {
    formatted += "-" + numbers;
  } else {
    formatted += numbers;
  }
  return formatted;
}

export function generateHoldToken(): string {
  try {
    if (window.crypto && window.crypto.randomUUID) {
      return window.crypto.randomUUID();
    }
  } catch {
    /* fall through */
  }
  return "hold-" + Date.now() + "-" + Math.random().toString(16).slice(2);
}
