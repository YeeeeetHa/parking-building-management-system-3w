/* ── Monthly Pass Type Interfaces ─────────────────────────────────────────── */

export interface MonthlyPassRecord {
  passId: number;
  passCode: string;
  customerId?: number;
  customerName?: string;
  customerEmail?: string;
  customerPhone?: string;
  licensePlate: string;
  vehicleType: string;
  status: string;
  amountPaid: number;
  totalPaid?: number;
  lastRenewalPrice?: number;
  renewalCount?: number;
  paymentMethod: string;
  startDate: string;
  endDate: string;
  createdAt?: string;
  model?: string;
  color?: string;
}

export interface PassPlanRecord {
  planId: number;
  planName: string;
  description: string;
  price: number;
  durationDays: number;
  vehicleTypeId: number;
  vehicleType?: string;
  isActive: boolean;
}

export interface VehicleTypeOption {
  vehicleTypeId: number;
  typeName: string;
}
