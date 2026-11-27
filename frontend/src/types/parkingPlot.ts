export type AccountType = 'customer' | 'parking_owner' | 'admin'
export type BackendAccountType = 'CUSTOMER' | 'PARKING_OWNER' | 'ADMIN'

export type PricingModel = 'HOURLY' | 'FLAT_PER_ENTRY' | 'DAILY' | 'FREE'
export type PlotStatus = 'DRAFT' | 'PUBLISHED' | 'PAUSED' | 'SUSPENDED' | 'ARCHIVED'

export const AMENITY_OPTIONS = [
  { code: 'COVERED', label: 'Covered Roof', icon: 'bi-umbrella-fill' },
  { code: 'CCTV', label: 'CCTV Surveillance', icon: 'bi-camera-video-fill' },
  { code: 'SECURITY_24_7', label: '24/7 Security', icon: 'bi-shield-check' },
  { code: 'EV_CHARGING', label: 'EV Charging', icon: 'bi-ev-station-fill' },
  { code: 'LIGHTING', label: 'Night Lighting', icon: 'bi-lightbulb-fill' },
  { code: 'WHEELCHAIR_ACCESS', label: 'Wheelchair Access', icon: 'bi-universal-access' },
  { code: 'CAR_WASH', label: 'Car Wash', icon: 'bi-droplet-fill' },
  { code: 'CASHLESS_PAYMENT', label: 'Cashless / VietQR', icon: 'bi-qr-code-scan' },
] as const

export interface AccountSummary {
  accountId: number
  accountType: BackendAccountType
  name: string
  email: string
  phone?: string
  identityCard?: string
  address?: string
  businessName?: string
  supportEmail?: string
  profilePicture?: string
  description?: string
  profileCompleted: boolean
  status: string
  online?: boolean
  createdAt?: string
}

export interface VehicleType {
  vehicleTypeId: number
  code: string
  displayName: string
  iconName: string
  sortOrder: number
}

export interface VehicleFee {
  plotFeeId?: number
  vehicleTypeId: number
  vehicleTypeCode?: string
  vehicleTypeName?: string
  iconName?: string
  capacity?: number | null
  pricingModel: PricingModel
  baseFee: number
  extraHourFee?: number | null
  dailyMaxFee?: number | null
  overnightFee?: number | null
  monthlyFee?: number | null
  currency: string
  feeNote?: string | null
  isActive?: boolean
}

export interface PlotPhoto {
  photoId: number
  fileName: string
  filePath: string
  fileType: string
  fileSizeBytes: number
  isCover: boolean
  sortOrder: number
}

export interface MapPlotSummary {
  plotId: number
  name: string
  addressLine: string
  wardDistrict: string
  city: string
  latitude: number
  longitude: number
  totalCapacity?: number | null
  isOpen24h: boolean
  operatingHours: string
  startingFee?: number | null
  startingPricingModel?: PricingModel | null
  coverPhotoUrl?: string | null
  amenities: string[]
  vehicleFees: VehicleFee[]
}

export interface PlotDetail {
  plotId: number
  name: string
  addressLine: string
  wardDistrict: string
  city: string
  latitude: number
  longitude: number
  totalCapacity?: number | null
  isOpen24h: boolean
  operatingHours: string
  contactPhone: string
  additionalInfo: string
  ownerBusinessName: string
  ownerSupportEmail: string
  status: PlotStatus
  publishedAt: string
  amenities: string[]
  vehicleFees: VehicleFee[]
  photos: PlotPhoto[]
}

export interface OwnerPlotDetail {
  plotId: number
  ownerAccountId: number
  name: string
  addressLine: string
  wardDistrict: string
  city: string
  latitude: number
  longitude: number
  totalCapacity?: number | null
  isOpen24h: boolean
  operatingHours: string
  contactPhone: string
  additionalInfo: string
  status: PlotStatus
  moderationNote: string
  publishedAt: string
  createdAt: string
  updatedAt: string
  amenities: string[]
  vehicleFees: VehicleFee[]
  photos: PlotPhoto[]
}

export interface AdminPlotSummary {
  plotId: number
  ownerAccountId: number
  ownerName: string
  ownerEmail: string
  ownerBusinessName: string
  ownerStatus: string
  name: string
  addressLine: string
  wardDistrict: string
  city: string
  latitude: number
  longitude: number
  totalCapacity?: number | null
  isOpen24h: boolean
  operatingHours: string
  status: PlotStatus
  moderationNote: string
  moderatedByName: string
  publishedAt: string
  updatedAt: string
  amenities: string[]
  vehicleFees: VehicleFee[]
  photos: PlotPhoto[]
}

export interface FeeLineItem {
  label: string
  quantity: number
  unitFee: number
  amount: number
}

export interface FeeCalculationResponse {
  success?: boolean
  plotId: number
  vehicleTypeId: number
  vehicleTypeName: string
  pricingModel: PricingModel
  currency: string
  durationMinutes: number
  billableHours: number
  billableDays: number
  overnightNights: number
  dailyCapSavings: number
  totalFee: number
  monthlyFee?: number | null
  monthlyPassRecommended: boolean
  breakdown: FeeLineItem[]
}

export interface GeocodeResult {
  displayName: string
  addressLine: string
  wardDistrict: string
  city: string
  latitude: number
  longitude: number
}

export interface MapFilters {
  q: string
  city: string
  vehicleTypeId?: number
  maxBaseFee?: number
  open24h: boolean
  amenities: string[]
}

export function formatVnd(amount?: number | null): string {
  if (amount == null || Number.isNaN(Number(amount))) return '—'
  if (Number(amount) === 0) return 'Free'
  return `${Number(amount).toLocaleString('vi-VN')} ₫`
}

export function formatShortVndPill(amount?: number | null, model?: PricingModel | string | null): string {
  if (model === 'FREE' || amount === 0) return 'Free'
  if (amount == null) return 'Parking'
  const n = Number(amount)
  const short = n >= 1000 ? `${Math.round(n / 1000)}k₫` : `${n}₫`
  if (model === 'HOURLY') return `${short}/h`
  if (model === 'DAILY') return `${short}/d`
  return short
}
