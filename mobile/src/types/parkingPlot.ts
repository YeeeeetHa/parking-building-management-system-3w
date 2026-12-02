import type { ComponentProps } from 'react';
import type { Ionicons } from '@expo/vector-icons';

export type IoniconName = ComponentProps<typeof Ionicons>['name'];

export type PricingModel = 'HOURLY' | 'FLAT_PER_ENTRY' | 'DAILY' | 'FREE';
export type PlotStatus = 'DRAFT' | 'PUBLISHED' | 'PAUSED' | 'SUSPENDED' | 'ARCHIVED';

export const AMENITY_OPTIONS: ReadonlyArray<{
  code: string;
  label: string;
  icon: IoniconName;
}> = [
  { code: 'COVERED', label: 'Covered Roof', icon: 'umbrella-outline' },
  { code: 'CCTV', label: 'CCTV Surveillance', icon: 'videocam-outline' },
  { code: 'SECURITY_24_7', label: '24/7 Security', icon: 'shield-checkmark-outline' },
  { code: 'EV_CHARGING', label: 'EV Charging', icon: 'flash-outline' },
  { code: 'LIGHTING', label: 'Night Lighting', icon: 'bulb-outline' },
  { code: 'WHEELCHAIR_ACCESS', label: 'Wheelchair Access', icon: 'accessibility-outline' },
  { code: 'CAR_WASH', label: 'Car Wash', icon: 'water-outline' },
  { code: 'CASHLESS_PAYMENT', label: 'Cashless / VietQR', icon: 'qr-code-outline' },
];

export interface VehicleType {
  vehicleTypeId: number;
  code: string;
  displayName: string;
  iconName: string;
  sortOrder: number;
}

export interface VehicleFee {
  plotFeeId?: number;
  vehicleTypeId: number;
  vehicleTypeCode?: string;
  vehicleTypeName?: string;
  iconName?: string;
  capacity?: number | null;
  pricingModel: PricingModel;
  baseFee: number;
  extraHourFee?: number | null;
  dailyMaxFee?: number | null;
  overnightFee?: number | null;
  monthlyFee?: number | null;
  currency: string;
  feeNote?: string | null;
  isActive?: boolean;
}

export interface PlotPhoto {
  photoId: number;
  fileName: string;
  filePath: string;
  fileType: string;
  fileSizeBytes: number;
  isCover: boolean;
  sortOrder: number;
}

export interface MapPlotSummary {
  plotId: number;
  name: string;
  addressLine: string;
  wardDistrict: string;
  city: string;
  latitude: number;
  longitude: number;
  totalCapacity?: number | null;
  isOpen24h: boolean;
  operatingHours: string;
  startingFee?: number | null;
  startingPricingModel?: PricingModel | null;
  coverPhotoUrl?: string | null;
  amenities: string[];
  vehicleFees: VehicleFee[];
}

export interface PlotDetail {
  plotId: number;
  name: string;
  addressLine: string;
  wardDistrict: string;
  city: string;
  latitude: number;
  longitude: number;
  totalCapacity?: number | null;
  isOpen24h: boolean;
  operatingHours: string;
  contactPhone: string;
  additionalInfo: string;
  ownerBusinessName: string;
  ownerSupportEmail: string;
  status: PlotStatus;
  publishedAt: string;
  amenities: string[];
  vehicleFees: VehicleFee[];
  photos: PlotPhoto[];
}

export interface FeeLineItem {
  label: string;
  quantity: number;
  unitFee: number;
  amount: number;
}

export interface FeeCalculationResponse {
  success?: boolean;
  plotId: number;
  vehicleTypeId: number;
  vehicleTypeName: string;
  pricingModel: PricingModel;
  currency: string;
  durationMinutes: number;
  billableHours: number;
  billableDays: number;
  overnightNights: number;
  dailyCapSavings: number;
  totalFee: number;
  monthlyFee?: number | null;
  monthlyPassRecommended: boolean;
  breakdown: FeeLineItem[];
}

export function formatVnd(amount?: number | null): string {
  if (amount == null || Number.isNaN(Number(amount))) return '—';
  if (Number(amount) === 0) return 'Free';
  return `${Number(amount).toLocaleString('vi-VN')} ₫`;
}

export function formatShortVndPill(
  amount?: number | null,
  model?: PricingModel | string | null,
): string {
  if (model === 'FREE' || amount === 0) return 'Free';
  if (amount == null) return 'Parking';
  const n = Number(amount);
  const short = n >= 1000 ? `${Math.round(n / 1000)}k₫` : `${n}₫`;
  if (model === 'HOURLY') return `${short}/h`;
  if (model === 'DAILY') return `${short}/d`;
  return short;
}
