export function getPlateRule(vehicleType: string) {
  const vt = vehicleType.toLowerCase();
  if (vt.includes('motorcycle') || vt.includes('motorbike')) {
    return {
      pattern: /^\d{2}[A-Z]{1,2}\d?-\d{4,5}$/,
      example: '29A1-12345 or 59X-1234',
      label: 'Motorcycle Plate (XX-Y/YY-ZZZZ or ZZZZZ)',
    };
  }
  if (vt.includes('electric')) {
    return {
      pattern: /^\d{2}[A-Z]-\d{4,5}$/,
      example: '30K-12345 or 51A-1234',
      label: 'Electric / Car Plate (XXY-ZZZZZ)',
    };
  }
  return {
    pattern: /^\d{2}[A-Z]{1,2}-\d{4,5}$/,
    example: '30A-12345 or 51G-8888',
    label: 'License Plate (XXY-ZZZZZ)',
  };
}

export function formatLicensePlateInput(rawValue: string, vehicleType: string): string {
  const clean = rawValue.replace(/[^A-Za-z0-9]/g, '').toUpperCase();
  if (!clean) return '';

  const vt = vehicleType.toLowerCase();
  const isMoto = vt.includes('motorcycle') || vt.includes('motorbike');

  let prefix = clean.slice(0, 2).replace(/[^0-9]/g, '');
  let idx = Math.min(2, clean.length);

  if (clean.length <= 2) {
    return prefix;
  }

  let series = '';
  if (isMoto) {
    if (clean[idx] && /[A-Z]/.test(clean[idx])) {
      series += clean[idx++];
      if (clean[idx] && /[A-Z0-9]/.test(clean[idx])) {
        series += clean[idx++];
      }
    }
  } else {
    if (clean[idx] && /[A-Z]/.test(clean[idx])) {
      series += clean[idx++];
      if (clean[idx] && /[A-Z]/.test(clean[idx])) {
        series += clean[idx++];
      }
    }
  }

  let numberPart = clean.slice(idx).replace(/[^0-9]/g, '').slice(0, 5);

  if (!series) {
    return prefix;
  }

  if (clean.length > prefix.length + series.length && numberPart.length > 0) {
    return `${prefix}${series}-${numberPart}`;
  }
  if (rawValue.endsWith('-') && numberPart.length === 0) {
    return `${prefix}${series}-`;
  }
  return `${prefix}${series}`;
}
