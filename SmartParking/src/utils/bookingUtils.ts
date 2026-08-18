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

export function toDisplayDateTime(value: string): string {
  if (!value) return "";
  const match = value.match(/^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/);
  if (!match) return value;
  const [, y, mo, d, h, mi] = match;
  const hour24 = parseInt(h, 10);
  const ampm = hour24 >= 12 ? "PM" : "AM";
  const hour12 = hour24 % 12 || 12;
  return `${mo}/${d}/${y} ${String(hour12).padStart(2, "0")}:${mi} ${ampm}`;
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
      pattern: /^[0-9]{2}[- ]?[A-Za-z][A-Za-z0-9][ -]?(?:[0-9]{4,5}|[0-9]{3}\.[0-9]{2})$/,
      example: "59-C1 123.45 or 59-AA 123.45",
      label: "motorbike",
    };
  }
  return {
    pattern: /^[0-9]{2}[- ]?[A-Za-z]{1,2}[- ]?(?:[0-9]{4,5}|[0-9]{3}\.[0-9]{2})$/,
    example: "29A-123.45",
    label: "car/SUV",
  };
}

export function formatLicensePlateInput(
  rawValue: string,
  vehicleType: string,
): string {
  const upper = String(rawValue ?? "").toUpperCase();

  // Check if it's a temporary plate (starts with T or TEMP) and format accordingly
  if (/^T/i.test(upper)) {
    const clean = upper.replace(/[^0-9A-Z]/g, "");
    
    // 1. Starts with TEMP
    if (clean.startsWith("TEMP")) {
      const rest = clean.slice(4).slice(0, 12);
      return rest ? `TEMP-${rest}` : "TEMP";
    }
    
    // 2. Starts with T followed by 2 digits (e.g. T51)
    const matchT2 = clean.match(/^T([0-9]{0,2})/);
    if (matchT2 && matchT2[1].length === 2) {
      const prefix = "T" + matchT2[1];
      const rest = clean.slice(3);
      if (rest) {
        if (/^[0-9]+$/.test(rest)) {
          if (rest.length <= 3) {
            return `${prefix}-${rest}`;
          } else {
            const firstThree = rest.slice(0, 3);
            const lastTwo = rest.slice(3, 5);
            return `${prefix}-${firstThree}.${lastTwo}`;
          }
        } else {
          return `${prefix}-${rest.slice(0, 12)}`;
        }
      }
      return prefix;
    }
    
    // 3. Starts with T followed by non-digits, or just T
    const matchT1 = clean.match(/^T[0-9]?$/);
    if (matchT1) {
      return clean;
    }
    
    // Otherwise it is T + letters, format as T-rest
    const rest = clean.slice(1).slice(0, 12);
    return rest ? `T-${rest}` : "T";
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

    let formattedNumbers = numbers;
    if (numbers.length === 5) {
      formattedNumbers = numbers.slice(0, 3) + "." + numbers.slice(3);
    }

    let formatted = area;
    const series = seriesFirst + seriesSecond;
    if (series) formatted += "-" + series;
    if (formattedNumbers) formatted += " " + formattedNumbers;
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

  let formattedNumbers = numbers;
  if (numbers.length === 5) {
    formattedNumbers = numbers.slice(0, 3) + "." + numbers.slice(3);
  }

  let formatted = area + letters;
  if (formattedNumbers && area.length === 2 && letters.length >= 1) {
    formatted += "-" + formattedNumbers;
  } else {
    formatted += formattedNumbers;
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

export function formatLicensePlateDisplay(
  plate: string,
  vehicleType?: string | number,
): string {
  if (!plate) return "";
  const upper = plate.toUpperCase().trim();

  // Check if it is a temporary plate
  if (/^(?:TEMP|T[0-9]{2}|T)/i.test(upper)) {
    return upper; // Leave temporary plates as is
  }

  // Strip all non-alphanumeric characters
  const clean = upper.replace(/[^A-Z0-9]/g, "");
  if (clean.length < 4) return upper; // Too short to format

  const area = clean.slice(0, 2);
  const rest = clean.slice(2);

  // Find letters at the start of the rest
  const lettersMatch = rest.match(/^[A-Z]+/);
  const letters = lettersMatch ? lettersMatch[0] : "";
  const numbers = rest.slice(letters.length);

  if (!letters) return upper;

  let formattedNumbers = numbers;
  if (numbers.length === 5) {
    formattedNumbers = numbers.slice(0, 3) + "." + numbers.slice(3);
  }

  // Determine if it's a motorbike
  let isMotorbike = false;
  if (vehicleType !== undefined) {
    const vtStr = String(vehicleType).toLowerCase();
    isMotorbike = vtStr === "1" || vtStr.includes("motorbike") || vtStr.includes("xe may");
  } else {
    // Auto-detect based on typical motorbike pattern:
    // Motorbike series has a digit after the first letter (like C1) or has two letters (like AB)
    const isMotorbikeSeries = letters.length === 1 && numbers.length >= 1 && /^[0-9]/.test(numbers);
    const isTwoLetterSeries = letters.length === 2;
    if (isTwoLetterSeries) {
      isMotorbike = true;
    } else if (isMotorbikeSeries) {
      if (clean.length === 9) {
        isMotorbike = true;
      } else if (clean.length === 8 && numbers.length === 5) {
        isMotorbike = false;
      } else {
        isMotorbike = true;
      }
    }
  }

  if (isMotorbike) {
    // Motorbike pattern: XX-YY ZZZ.ZZ (where YY can be C1 or AA)
    if (letters.length === 1 && numbers.length >= 1 && /^[0-9]/.test(numbers)) {
      const series = letters + numbers[0];
      const finalNumbers = numbers.slice(1);
      let formattedFinalNumbers = finalNumbers;
      if (finalNumbers.length === 5) {
        formattedFinalNumbers = finalNumbers.slice(0, 3) + "." + finalNumbers.slice(3);
      }
      return `${area}-${series} ${formattedFinalNumbers}`;
    } else {
      return `${area}-${letters} ${formattedNumbers}`;
    }
  } else {
    // Car pattern: XXY-ZZZ.ZZ or XXYY-ZZZ.ZZ
    return `${area}${letters}-${formattedNumbers}`;
  }
}
