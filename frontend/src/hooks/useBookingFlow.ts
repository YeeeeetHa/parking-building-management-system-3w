import {
  useState,
  useEffect,
  useLayoutEffect,
  useCallback,
  useRef,
  useMemo,
} from "react";
import { useSearchParams } from "react-router-dom";
import { apiUrl } from "../pages/admin/adminApi";
import { ENDPOINTS } from "../api/endpoints";
import type {
  BookingSlot,
  FacilityBuilding,
  FacilityFloor,
  FacilityZone,
  HoldResult,
  QuoteResult,
  CreateResult,
  MonthlyPassEligibility,
  VehicleConflictResult,
  TicketResult,
  FieldErrorKey,
  AutoPickCandidate,
  AutoPickResult,
} from "../types/booking";
import {
  FALLBACK_EARLY_CHECK_IN_MINUTES,
  FALLBACK_BOOKING_LEAD_MINUTES,
  FALLBACK_BOOKING_UI_BUFFER_MINUTES,
  FALLBACK_DEFAULT_LEAD_MINUTES,
} from "../constants/bookingConstants";
import {
  toLocalInputValue,
  getDefaultArrivalTime,
  getBookingStepFromHistory,
  getPlateRule,
  formatLicensePlateInput,
  generateHoldToken,
} from "../utils/bookingUtils";
import { checkBlacklistIdentifiers } from "../utils/blacklistCheck";

export interface UseBookingFlowReturn {
  // Step state
  currentStep: number;
  goToStep: (step: number) => Promise<void>;
  goBackOneStep: () => void;

  // Time window
  arrivalTime: string;
  departureTime: string;
  setArrivalTime: (v: string) => void;
  setDepartureTime: (v: string) => void;
  validateBookingWindow: () => boolean;
  defaultArrival: string;

  // Slots
  allSlots: BookingSlot[];
  zones: FacilityZone[];
  buildings: FacilityBuilding[];
  floors: FacilityFloor[];
  selectedBuildingId: string | null;
  selectedFloorId: string | null;
  setSelectedBuildingId: (id: string | null) => void;
  setSelectedFloorId: (id: string | null) => void;
  currentZone: string | null;
  setCurrentZone: (z: string | null) => void;
  loadingSlots: boolean;

  // Selection
  selectedSlotId: number | null;
  selectedSlotCode: string | null;
  selectedAreaCode: string | null;
  selectedSlotType: string | null;
  selectSlot: (slot: BookingSlot) => Promise<void>;
  autoPickSlot: () => Promise<void>;
  pickNextSlot: () => Promise<void>;
  pickPreviousSlot: () => Promise<void>;
  autoPicking: boolean;
  autoPickCandidate: AutoPickCandidate | null;
  autoPickPosition: { index: number; total: number };
  autoPickExhausted: boolean;
  selectedSlotLocation: { slotCode: string; areaCode: string; floorName: string; buildingName: string } | null;
  changeVehicleType: (v: string) => Promise<void>;

  // Customer details
  customerName: string;
  customerEmail: string;
  licensePlate: string;
  setCustomerName: (v: string) => void;
  setCustomerEmail: (v: string) => void;
  setLicensePlate: (v: string) => void;
  validateDetailField: (field: FieldErrorKey) => boolean;
  validateCustomerDetails: () => boolean;
  checkCustomerBlacklist: (checkEmail?: boolean, checkLicensePlate?: boolean) => Promise<boolean>;
  checkVehicleScheduleConflict: () => Promise<boolean>;

  // Vehicle
  vehicleType: string;
  setVehicleType: (v: string) => void;
  vehicleTypeLocked: boolean;
  setFieldError: (key: FieldErrorKey, msg: string) => void;

  // Payment
  paymentMethod: "Cash" | "VNPay";
  setPaymentMethod: (v: "Cash" | "VNPay") => void;
  quoteAmount: number | null;
  billedHours: number;
  billedNights: number;
  loadingQuote: boolean;
  monthlyPassEligibility: MonthlyPassEligibility | null;
  checkingMonthlyPass: boolean;

  // CAPTCHA
  captchaEnabled: boolean;
  captchaQuestion: string;
  captchaAnswer: string;
  setCaptchaAnswer: (v: string) => void;
  loadCaptcha: () => Promise<void>;

  // Submit
  submitting: boolean;
  submitBooking: () => Promise<void>;

  // UI
  alertMsg: string;
  fieldErrors: Partial<Record<FieldErrorKey, string>>;
  resultOverlay: { type: "success" | "failure"; title: string; msg: string } | null;
  qrTicket: { ticketId: string; qrText: string; slot?: string } | null;
  setQrTicket: (v: { ticketId: string; qrText: string; slot?: string } | null) => void;

  // Map
  mapScale: number;
  setMapScale: (v: number | ((prev: number) => number)) => void;
  mapOuterRef: React.RefObject<HTMLDivElement | null>;
  mapInnerRef: React.RefObject<HTMLDivElement | null>;

  // Maintenance
  maintenanceMode: boolean;
  loadingMaintenance: boolean;

  // Refs
  slotSelectionErrRef: React.MutableRefObject<string>;

  // Config
  earlyCheckInMinutes: number;
  bookingUiLeadMinutes: number;
  bookingUiBufferText: string;
  bookingLeadMinutes: number;

  // Auth
  customerToken: string | null;
  isCustomerAuthenticated: boolean;

  // Navigate helpers
  navigateToCustomerLogin: () => void;
  customerVehicles: any[];
}

interface UseBookingFlowOptions {
  monthlyPassEnabled: boolean;
  isStaffAuthenticated: boolean;
  isCustomerAuthenticated: boolean;
  customerToken: string | null;
  customer: { name?: string; email?: string } | null;
  navigate: (path: string, opts?: { replace?: boolean; state?: unknown }) => void;
}

export function useBookingFlow(opts: UseBookingFlowOptions): UseBookingFlowReturn {
  const {
    monthlyPassEnabled,
    isStaffAuthenticated,
    isCustomerAuthenticated,
    customerToken,
    customer,
    navigate,
  } = opts;

  const [searchParams] = useSearchParams();

  // ── Maintenance Mode ────────────────────────────────────
  const [maintenanceMode, setMaintenanceMode] = useState(false);
  const [loadingMaintenance, setLoadingMaintenance] = useState(true);

  useEffect(() => {
    fetch(apiUrl(ENDPOINTS.public.maintenanceStatus))
      .then((res) => res.json())
      .then((data) => {
        setMaintenanceMode(!!data.maintenanceMode);
      })
      .catch(() => {
        setMaintenanceMode(false);
      })
      .finally(() => setLoadingMaintenance(false));
  }, []);

  // ── System config ───────────────────────────────────────
  const [earlyCheckInMinutes, setEarlyCheckInMinutes] = useState(FALLBACK_EARLY_CHECK_IN_MINUTES);
  const [bookingLeadMinutes, setBookingLeadMinutes] = useState(FALLBACK_BOOKING_LEAD_MINUTES);
  const [bookingUiBufferMinutes, setBookingUiBufferMinutes] = useState(FALLBACK_BOOKING_UI_BUFFER_MINUTES);

  useEffect(() => {
    fetch(apiUrl(ENDPOINTS.public.config))
      .then((res) => {
        if (!res.ok) throw new Error("config/public not available");
        return res.json();
      })
      .then((data: Record<string, string>) => {
        const earlyCheckIn = parseInt(data.EARLY_CHECK_IN_MINUTES, 10);
        const lead = parseInt(data.BOOKING_LEAD_MINUTES, 10);
        const buffer = parseInt(data.BOOKING_UI_BUFFER_MINUTES, 10);
        if (!isNaN(earlyCheckIn) && earlyCheckIn >= 0) setEarlyCheckInMinutes(earlyCheckIn);
        if (!isNaN(lead) && lead > 0) setBookingLeadMinutes(lead);
        if (!isNaN(buffer) && buffer >= 0) setBookingUiBufferMinutes(buffer);
      })
      .catch(() => { /* use fallbacks */ });
  }, []);

  // BOOKING_LEAD_MINUTES is the total minimum and already includes the
  // completion buffer displayed to the customer.
  const bookingUiLeadMinutes = bookingLeadMinutes;
  const bookingUiBufferText = `${bookingUiBufferMinutes}-minute`;

  // ── AI / URL param prefills ─────────────────────────────
  const aiPrefill = useMemo(() => {
    if (searchParams.get("ai") !== "1") return null;
    return {
      slotId: searchParams.get("slotId"),
      vehicleTypeId: searchParams.get("vehicleTypeId"),
      strategy: searchParams.get("strategy") || "heuristic",
    };
  }, [searchParams]);

  // ── Step state ──────────────────────────────────────────
  const [currentStep, setCurrentStep] = useState(getBookingStepFromHistory);
  const [alertMsg, setAlertMsg] = useState("");

  useEffect(() => {
    const currentState = window.history.state ?? {};
    if (!currentState.smartParkingBookingStep) {
      window.history.replaceState(
        { ...currentState, smartParkingBookingStep: 1 },
        "",
        window.location.href,
      );
    }
    const handlePopState = (event: PopStateEvent) => {
      const step = Number(event.state?.smartParkingBookingStep);
      if (step >= 1 && step <= 3) {
        setCurrentStep(step);
        setAlertMsg("");
        window.scrollTo({ top: 0, behavior: "smooth" });
      }
    };
    window.addEventListener("popstate", handlePopState);
    return () => window.removeEventListener("popstate", handlePopState);
  }, []);

  // ── Time window ─────────────────────────────────────────
  const minTime = useRef(getDefaultArrivalTime(FALLBACK_DEFAULT_LEAD_MINUTES));
  const defaultArrival = toLocalInputValue(minTime.current);
  const defaultDeparture = toLocalInputValue(
    new Date(minTime.current.getTime() + 2 * 60 * 60 * 1000),
  );

  const [arrivalTime, setArrivalTime] = useState(defaultArrival);
  const [departureTime, setDepartureTime] = useState(defaultDeparture);

  // ── Slot map ────────────────────────────────────────────
  const [allSlots, setAllSlots] = useState<BookingSlot[]>([]);
  const [zones, setZones] = useState<FacilityZone[]>([]);
  const [buildings, setBuildings] = useState<FacilityBuilding[]>([]);
  const [floors, setFloors] = useState<FacilityFloor[]>([]);
  const [selectedBuildingId, setSelectedBuildingId] = useState<string | null>(null);
  const [selectedFloorId, setSelectedFloorId] = useState<string | null>(null);
  const [currentZone, setCurrentZone] = useState<string | null>(null);
  const [loadingSlots, setLoadingSlots] = useState(true);
  const slotRequestIdRef = useRef(0);

  // ── Selection ───────────────────────────────────────────
  const [selectedSlotId, setSelectedSlotId] = useState<number | null>(null);
  const [selectedSlotCode, setSelectedSlotCode] = useState<string | null>(null);
  const [selectedAreaCode, setSelectedAreaCode] = useState<string | null>(null);
  const [selectedSlotType, setSelectedSlotType] = useState<string | null>(null);
  const [holdId, setHoldId] = useState<number | null>(null);
  const holdTokenRef = useRef(generateHoldToken());
  const holdRenewTimerRef = useRef<ReturnType<typeof setInterval> | null>(null);

  // ── Layout refs ─────────────────────────────────────────
  const mapOuterRef = useRef<HTMLDivElement>(null);
  const mapInnerRef = useRef<HTMLDivElement>(null);
  const autoScaled = useRef(false);

  // ── Customer details ────────────────────────────────────
  const [customerName, setCustomerName] = useState(customer?.name || "");
  const [customerEmail, setCustomerEmail] = useState(customer?.email || "");
  const [licensePlate, setLicensePlate] = useState("");

  useEffect(() => {
    if (customer) {
      if (!customerName && customer.name) setCustomerName(customer.name);
      if (!customerEmail && customer.email) setCustomerEmail(customer.email);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [customer]);

  const [customerVehicles, setCustomerVehicles] = useState<any[]>([]);

  useEffect(() => {
    if (isCustomerAuthenticated && customerToken) {
      fetch(apiUrl(ENDPOINTS.customer.vehicles), {
        headers: {
          Authorization: `Bearer ${customerToken}`,
        },
      })
        .then((res) => {
          if (!res.ok) throw new Error();
          return res.json();
        })
        .then((data) => {
          if (data.success && data.vehicles) {
            setCustomerVehicles(data.vehicles);
          }
        })
        .catch(() => {});
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isCustomerAuthenticated, customerToken]);
  const [vehicleType, setVehicleType] = useState("1");
  const [vehicleTypeLocked, setVehicleTypeLocked] = useState(false);

  // ── CAPTCHA ─────────────────────────────────────────────
  const [captchaEnabled, setCaptchaEnabled] = useState(false);
  const [captchaToken, setCaptchaToken] = useState("");
  const [captchaQuestion, setCaptchaQuestion] = useState("");
  const [captchaAnswer, setCaptchaAnswer] = useState("");

  // ── Payment ─────────────────────────────────────────────
  const [paymentMethod, setPaymentMethod] = useState<"Cash" | "VNPay">("VNPay");
  const [quoteAmount, setQuoteAmount] = useState<number | null>(null);
  const [billedHours, setBilledHours] = useState(0);
  const [billedNights, setBilledNights] = useState(0);
  const [loadingQuote, setLoadingQuote] = useState(false);
  const [monthlyPassEligibility, setMonthlyPassEligibility] = useState<MonthlyPassEligibility | null>(null);
  const [checkingMonthlyPass, setCheckingMonthlyPass] = useState(false);

  // ── UI state ────────────────────────────────────────────
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<FieldErrorKey, string>>>({});
  const [mapScale, setMapScale] = useState(1);
  const slotSelectionErrRef = useRef("");

  // ── Result overlays ─────────────────────────────────────
  const [resultOverlay, setResultOverlay] = useState<{
    type: "success" | "failure";
    title: string;
    msg: string;
  } | null>(null);

  const [qrTicket, setQrTicket] = useState<{
    ticketId: string;
    qrText: string;
    slot?: string;
  } | null>(null);

  // ── Helpers ─────────────────────────────────────────────
  const setFieldError = useCallback((key: FieldErrorKey, msg: string) => {
    setFieldErrors((prev) => {
      const next = { ...prev };
      if (msg) next[key] = msg;
      else delete next[key];
      return next;
    });
  }, []);

  const stopHoldRenewal = useCallback(() => {
    if (holdRenewTimerRef.current) {
      clearInterval(holdRenewTimerRef.current);
      holdRenewTimerRef.current = null;
    }
  }, []);

  // ── Slot Map Loading ────────────────────────────────────
  const loadSlotMap = useCallback(async () => {
    const reqId = ++slotRequestIdRef.current;
    setLoadingSlots(true);

    if (arrivalTime && departureTime && new Date(departureTime) <= new Date(arrivalTime)) {
      setAllSlots([]);
      setZones([]);
      setBuildings([]);
      setFloors([]);
      setSelectedBuildingId(null);
      setSelectedFloorId(null);
      setCurrentZone(null);
      setLoadingSlots(false);
      return;
    }

    try {
      const query = arrivalTime && departureTime
        ? "?" +
          new URLSearchParams({
            arrivalTime,
            departureTime,
            ...(holdId ? { holdId: String(holdId) } : {}),
            ...(holdTokenRef.current ? { holdToken: holdTokenRef.current } : {}),
          }).toString()
        : "";
      const res = await fetch(apiUrl(ENDPOINTS.public.bookings.slots + query));
      if (!res.ok) throw new Error("Failed to load slots");
      const slots: BookingSlot[] = await res.json();
      if (reqId !== slotRequestIdRef.current) return;

      setAllSlots(slots);

      // Build the building → floor → zone hierarchy from the flat slot list.
      const zoneMap = new Map<string, FacilityZone>();
      const buildingMap = new Map<string, FacilityBuilding>();
      const floorMap = new Map<string, FacilityFloor>();
      slots.forEach((s) => {
        const areaId = String(s.areaId ?? s.areaCode);
        const floorId = String(s.floorId ?? "");
        const buildingId = String(s.buildingId ?? "");
        if (!zoneMap.has(areaId)) {
          zoneMap.set(areaId, {
            areaId,
            areaCode: s.areaCode,
            floorId,
            floorCode: s.floorCode ?? "",
            floorName: s.floorName ?? "",
            buildingId,
            buildingCode: s.buildingCode ?? "",
            buildingName: s.buildingName ?? "",
            mapLayout: s.mapLayout ?? "STANDARD_CAR",
            slotType: s.slotType,
          });
        }
        if (buildingId && !buildingMap.has(buildingId)) {
          buildingMap.set(buildingId, {
            buildingId,
            buildingCode: s.buildingCode ?? "",
            buildingName: s.buildingName ?? "",
          });
        }
        if (floorId && !floorMap.has(floorId)) {
          floorMap.set(floorId, {
            floorId,
            floorCode: s.floorCode ?? "",
            floorName: s.floorName ?? "",
            buildingId,
          });
        }
      });

      const zoneList = Array.from(zoneMap.values());
      const buildingList = Array.from(buildingMap.values());
      const floorList = Array.from(floorMap.values());
      setZones(zoneList);
      setBuildings(buildingList);
      setFloors(floorList);
      setCurrentZone((prev) =>
        prev && zoneMap.has(prev) ? prev : zoneList[0]?.areaId ?? null,
      );
      setSelectedBuildingId((prev) =>
        prev && buildingMap.has(prev) ? prev : buildingList[0]?.buildingId ?? null,
      );
      setSelectedFloorId((prev) =>
        prev && floorMap.has(prev) ? prev : floorList[0]?.floorId ?? null,
      );
    } catch {
      if (reqId !== slotRequestIdRef.current) return;
      setAllSlots([]);
      setZones([]);
      setBuildings([]);
      setFloors([]);
    } finally {
      if (reqId === slotRequestIdRef.current) setLoadingSlots(false);
    }
  }, [arrivalTime, departureTime, holdId]);

  useEffect(() => {
    loadSlotMap();
  }, [loadSlotMap]);

  // ── Hold Management ─────────────────────────────────────
  const refreshSlotsAfterConflict = useCallback(
    async (msg: string) => {
      setAlertMsg(msg);
      if (holdId) {
        try {
          await fetch(apiUrl(ENDPOINTS.public.bookings.holdByToken(holdTokenRef.current)), {
            method: "DELETE",
            headers: { "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8" },
            body: new URLSearchParams({
              holdId: String(holdId),
              holdToken: holdTokenRef.current,
              reason: "slot conflict",
            }),
            keepalive: true,
          });
        } catch { /* ignore */ }
      }
      stopHoldRenewal();
      setHoldId(null);
      setSelectedSlotId(null);
      setSelectedSlotCode(null);
      setSelectedAreaCode(null);
      setSelectedSlotType(null);
      setVehicleTypeLocked(false);
      slotSelectionErrRef.current = "";
      await loadSlotMap();
      window.history.replaceState(
        { ...(window.history.state ?? {}), smartParkingBookingStep: 1 },
        "",
        window.location.href,
      );
      setCurrentStep(1);
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [holdId, loadSlotMap, stopHoldRenewal],
  );

  const acquireSlotHold = useCallback(
    async (slotId: number): Promise<{ ok: boolean; data: HoldResult }> => {
      const body = new URLSearchParams({
        slotId: String(slotId),
        targetTime: arrivalTime,
        departureTime,
        holdToken: holdTokenRef.current,
      });
      const res = await fetch(apiUrl(ENDPOINTS.public.bookings.holds), {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8" },
        body,
      });
      const text = await res.text();
      let data: HoldResult = { success: false };
      try {
        data = text ? JSON.parse(text) : {};
      } catch {
        data = { success: false, message: text || "Unable to reserve this slot." };
      }
      return { ok: res.ok && !!data.success, data };
    },
    [arrivalTime, departureTime],
  );

  const releaseHold = useCallback(
    async (hId: number, reason: string) => {
      stopHoldRenewal();
      try {
        await fetch(apiUrl(ENDPOINTS.public.bookings.holdByToken(holdTokenRef.current)), {
          method: "DELETE",
          headers: { "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8" },
          body: new URLSearchParams({
            holdId: String(hId),
            holdToken: holdTokenRef.current,
            reason,
          }),
          keepalive: true,
        });
      } catch {
        /* ignore — hold expires automatically */
      }
    },
    [stopHoldRenewal],
  );

  const startHoldRenewal = useCallback(
    (hId: number) => {
      stopHoldRenewal();
      holdRenewTimerRef.current = setInterval(async () => {
        try {
          const body = new URLSearchParams({
            holdId: String(hId),
            holdToken: holdTokenRef.current,
          });
          const res = await fetch(apiUrl(ENDPOINTS.public.bookings.holdByToken(holdTokenRef.current)), {
            method: "PUT",
            headers: { "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8" },
            body,
          });
          if (!res.ok) {
            await refreshSlotsAfterConflict("Your slot hold expired. Please select again.");
          }
        } catch {
          /* retry next interval */
        }
      }, 60_000);
    },
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [stopHoldRenewal, refreshSlotsAfterConflict],
  );

  // ── Cleanup hold on unmount ─────────────────────────────
  useEffect(() => {
    return () => {
      const hId = holdId;
      if (hId) {
        navigator.sendBeacon(
          apiUrl(ENDPOINTS.public.bookings.releaseHoldBeacon(holdTokenRef.current)),
          new URLSearchParams({
            holdId: String(hId),
            holdToken: holdTokenRef.current,
            reason: "page unload",
          }),
        );
      }
      stopHoldRenewal();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // ── Slot Selection ──────────────────────────────────────
  const selectSlot = useCallback(
    async (slot: BookingSlot) => {
      const { slotId, slotCode, areaCode, slotType, status } = slot;
      if (String(status ?? "").trim().toLowerCase() !== "empty") return;
      if (!arrivalTime || !departureTime || new Date(departureTime) <= new Date(arrivalTime)) return;
      if (selectedSlotId === slotId && holdId) return;

      const hold = await acquireSlotHold(slotId);
      if (!hold.ok) {
        await refreshSlotsAfterConflict(hold.data.message || "That slot is no longer available.");
        return;
      }

      setSelectedSlotId(slotId);
      setSelectedSlotCode(slotCode);
      setSelectedAreaCode(areaCode);
      setSelectedSlotType(slotType);
      setSelectedSlotLocation({
        slotCode,
        areaCode,
        floorName: slot.floorName || "",
        buildingName: slot.buildingName || "",
      });
      setHoldId(hold.data.holdId ?? null);
      slotSelectionErrRef.current = "";
      setAlertMsg("");

      const vtMap: Record<string, string> = {
        Motorbike: "1",
        Sedan: "2",
        Truck: "3",
        SUV: "3",
      };
      if (vtMap[slotType]) {
        setVehicleType(vtMap[slotType]);
        setVehicleTypeLocked(true);
      }

      startHoldRenewal(hold.data.holdId ?? 0);
    },
    [arrivalTime, departureTime, selectedSlotId, holdId, acquireSlotHold, refreshSlotsAfterConflict, startHoldRenewal],
  );

  // ── Auto-pick ───────────────────────────────────────────
  const [autoPicking, setAutoPicking] = useState(false);
  const [autoPickCandidate, setAutoPickCandidate] = useState<AutoPickCandidate | null>(null);
  const [autoPickPosition, setAutoPickPosition] = useState({ index: 0, total: 0 });
  const [autoPickExhausted, setAutoPickExhausted] = useState(false);
  const [selectedSlotLocation, setSelectedSlotLocation] = useState<{
    slotCode: string;
    areaCode: string;
    floorName: string;
    buildingName: string;
  } | null>(null);
  const autoPickCandidatesRef = useRef<AutoPickCandidate[]>([]);
  const autoPickCursorRef = useRef(0);

  const applyAutoPickCandidate = useCallback(
    async (candidate: AutoPickCandidate): Promise<boolean> => {
      const hold = await acquireSlotHold(candidate.slotId);
      if (!hold.ok) {
        await refreshSlotsAfterConflict(hold.data.message || "That slot is no longer available.");
        return false;
      }
      setSelectedSlotId(candidate.slotId);
      setSelectedSlotCode(candidate.slotCode);
      setSelectedAreaCode(candidate.areaCode);
      setSelectedSlotType(candidate.slotType);
      setSelectedSlotLocation({
        slotCode: candidate.slotCode,
        areaCode: candidate.areaCode,
        floorName: candidate.floorName,
        buildingName: candidate.buildingName,
      });
      const pickedZone = zones.find((z) => z.areaId === String(candidate.areaId ?? ""));
      if (pickedZone) {
        setCurrentZone(pickedZone.areaId);
        setSelectedFloorId(pickedZone.floorId || null);
        setSelectedBuildingId(pickedZone.buildingId || null);
      } else {
        setCurrentZone(String(candidate.areaId ?? ""));
      }
      setHoldId(hold.data.holdId ?? null);
      slotSelectionErrRef.current = "";
      setAlertMsg("");
      const vtMap: Record<string, string> = { Motorbike: "1", Sedan: "2", Truck: "3", SUV: "3" };
      if (vtMap[candidate.slotType]) {
        setVehicleType(vtMap[candidate.slotType]);
        setVehicleTypeLocked(true);
      }
      startHoldRenewal(hold.data.holdId ?? 0);
      setAutoPickCandidate(candidate);
      return true;
    },
    [acquireSlotHold, refreshSlotsAfterConflict, startHoldRenewal, setCurrentZone, zones],
  );

  // Slots currently shown as empty on the map. Used to keep the auto-pick
  // "Slot X of Y" counter limited to available slots only (excluding any
  // slot that is reserved or occupied).
  const availableSlotIds = useMemo(
    () =>
      new Set(
        allSlots
          .filter((s) => String(s.status ?? "").trim().toLowerCase() === "empty")
          .map((s) => String(s.slotId)),
      ),
    [allSlots],
  );

  const fetchAutoPickBatch = useCallback(
    async (excludeIds: number[]): Promise<{ candidates: AutoPickCandidate[]; exhausted: boolean }> => {
      const query = new URLSearchParams({ vehicleTypeId: vehicleType, arrivalTime, departureTime });
      if (excludeIds.length > 0) {
        query.set("exclude", excludeIds.join(","));
      }
      const res = await fetch(apiUrl(`${ENDPOINTS.public.bookings.autoPick}?${query.toString()}`));
      const data = (await res.json()) as AutoPickResult;
      if (!res.ok || !data.success) {
        throw new Error((data as { message?: string }).message || "Unable to auto-pick a slot.");
      }
      // Exclude reserved/occupied slots from the candidate list so the
      // counter reflects only slots the customer can actually pick.
      const candidates = (data.candidates || []).filter((c) =>
        availableSlotIds.has(String(c.slotId)),
      );
      return { candidates, exhausted: !!data.exhausted };
    },
    [vehicleType, arrivalTime, departureTime, availableSlotIds],
  );

  const showAutoPickCandidateAt = useCallback(
    async (index: number): Promise<boolean> => {
      const candidates = autoPickCandidatesRef.current;
      if (index < 0 || index >= candidates.length) return false;
      const applied = await applyAutoPickCandidate(candidates[index]);
      if (applied) {
        autoPickCursorRef.current = index;
        setAutoPickPosition({ index, total: candidates.length });
      }
      return applied;
    },
    [applyAutoPickCandidate],
  );

  const autoPickSlot = useCallback(async () => {
    if (!vehicleType) {
      slotSelectionErrRef.current = "Please choose a vehicle type first.";
      return;
    }
    if (!arrivalTime || !departureTime || new Date(departureTime) <= new Date(arrivalTime)) {
      slotSelectionErrRef.current = "Choose a valid arrival and departure time first.";
      return;
    }
    setAutoPicking(true);
    slotSelectionErrRef.current = "";
    try {
      const { candidates, exhausted } = await fetchAutoPickBatch([]);
      if (candidates.length === 0) {
        slotSelectionErrRef.current = "No available slots for this vehicle type in the selected window.";
        return;
      }
      autoPickCandidatesRef.current = candidates;
      autoPickCursorRef.current = 0;
      setAutoPickExhausted(exhausted);
      await showAutoPickCandidateAt(0);
    } catch (err) {
      slotSelectionErrRef.current = err instanceof Error ? err.message : "Unable to auto-pick a slot.";
    } finally {
      setAutoPicking(false);
    }
  }, [vehicleType, arrivalTime, departureTime, fetchAutoPickBatch, showAutoPickCandidateAt]);

  const pickNextSlot = useCallback(async () => {
    setAutoPicking(true);
    slotSelectionErrRef.current = "";
    try {
      const candidates = autoPickCandidatesRef.current;
      const cursor = autoPickCursorRef.current;
      if (cursor + 1 < candidates.length) {
        await showAutoPickCandidateAt(cursor + 1);
        return;
      }
      // Reached the end of the current list — fetch the next batch,
      // excluding every slot the customer has already been shown.
      const seenIds = candidates.map((c) => c.slotId);
      const { candidates: batch, exhausted } = await fetchAutoPickBatch(seenIds);
      if (batch.length === 0) {
        setAutoPickExhausted(true);
        slotSelectionErrRef.current = "No more available slots for this vehicle type in the selected window.";
        return;
      }
      const combined = [...candidates, ...batch];
      autoPickCandidatesRef.current = combined;
      setAutoPickExhausted(exhausted);
      await showAutoPickCandidateAt(candidates.length);
    } catch (err) {
      slotSelectionErrRef.current = err instanceof Error ? err.message : "Unable to pick another slot.";
    } finally {
      setAutoPicking(false);
    }
  }, [fetchAutoPickBatch, showAutoPickCandidateAt]);

  const pickPreviousSlot = useCallback(async () => {
    const cursor = autoPickCursorRef.current;
    if (cursor <= 0) return;
    setAutoPicking(true);
    slotSelectionErrRef.current = "";
    try {
      await showAutoPickCandidateAt(cursor - 1);
    } catch (err) {
      slotSelectionErrRef.current = err instanceof Error ? err.message : "Unable to pick the previous slot.";
    } finally {
      setAutoPicking(false);
    }
  }, [showAutoPickCandidateAt]);

  const changeVehicleType = useCallback(async (v: string) => {
    if (holdId) {
      await releaseHold(holdId, "vehicle type changed");
      setHoldId(null);
    }
    setSelectedSlotId(null);
    setSelectedSlotCode(null);
    setSelectedAreaCode(null);
    setSelectedSlotType(null);
    setSelectedSlotLocation(null);
    setVehicleTypeLocked(false);
    autoPickCandidatesRef.current = [];
    autoPickCursorRef.current = 0;
    setAutoPickPosition({ index: 0, total: 0 });
    setAutoPickExhausted(false);
    setAutoPickCandidate(null);
    setVehicleType(v);
  }, [holdId, releaseHold]);

  // Reset the auto-pick batch when the window or vehicle type changes.
  useEffect(() => {
    autoPickCandidatesRef.current = [];
    autoPickCursorRef.current = 0;
    setAutoPickPosition({ index: 0, total: 0 });
    setAutoPickExhausted(false);
    setAutoPickCandidate(null);
  }, [vehicleType, arrivalTime, departureTime]);

  // ── AI Prefill ──────────────────────────────────────────
  const aiPrefillApplied = useRef(false);
  useEffect(() => {
    if (aiPrefillApplied.current) return;
    if (!aiPrefill || allSlots.length === 0) return;
    const slot = allSlots.find((s) => String(s.slotId) === String(aiPrefill.slotId));
    if (!slot) return;
    if (String(slot.status ?? "").trim().toLowerCase() !== "empty") {
      setAlertMsg("The AI-recommended slot is no longer available. Please choose another slot.");
      aiPrefillApplied.current = true;
      return;
    }
    if (aiPrefill.vehicleTypeId) {
      setVehicleType(aiPrefill.vehicleTypeId);
      setVehicleTypeLocked(true);
    }
    setCurrentZone(String(slot.areaId ?? slot.areaCode));
    setSelectedFloorId(slot.floorId != null ? String(slot.floorId) : null);
    setSelectedBuildingId(slot.buildingId != null ? String(slot.buildingId) : null);
    aiPrefillApplied.current = true;
    selectSlot(slot);
  }, [aiPrefill, allSlots, selectSlot]);

  // ── Vehicle Type Prefill ────────────────────────────────
  const vehicleTypePrefillApplied = useRef(false);
  const vehicleTypeZoneApplied = useRef(false);

  useEffect(() => {
    if (vehicleTypePrefillApplied.current) return;
    if (aiPrefill?.vehicleTypeId) return;
    const vtParam = searchParams.get("vehicleTypeId");
    if (!vtParam) return;
    setVehicleType(vtParam);
    setVehicleTypeLocked(true);
    vehicleTypePrefillApplied.current = true;
  }, [aiPrefill, searchParams]);

  useEffect(() => {
    if (vehicleTypeZoneApplied.current) return;
    if (zones.length === 0) return;
    if (!vehicleTypeLocked) return;
    if (searchParams.get("ai") === "1") return;
    const vtParam = searchParams.get("vehicleTypeId");
    if (!vtParam) return;
    const zonePrefix: Record<string, string> = { "1": "A", "2": "B", "3": "C" };
    const prefix = zonePrefix[vtParam];
    if (!prefix) return;
    const matchingZone = zones.find((z) => z.areaCode.startsWith(prefix));
    if (matchingZone) {
      setCurrentZone(matchingZone.areaId);
      setSelectedFloorId(matchingZone.floorId || null);
      setSelectedBuildingId(matchingZone.buildingId || null);
      vehicleTypeZoneApplied.current = true;
    }
  }, [zones, vehicleTypeLocked, searchParams]);

  // ── Validation ──────────────────────────────────────────
  const validateBookingWindow = useCallback((): boolean => {
    let valid = true;
    if (!arrivalTime) {
      setFieldError("targetTime", "Arrival date and time are required.");
      valid = false;
    } else if (new Date(arrivalTime).getTime() < Date.now() + bookingUiLeadMinutes * 60 * 1000) {
      setFieldError(
        "targetTime",
        `Please start your booking at least ${bookingUiLeadMinutes} minutes before arrival.`,
      );
      valid = false;
    } else {
      setFieldError("targetTime", "");
    }
    if (!departureTime) {
      setFieldError("departureTime", "Departure date and time are required.");
      valid = false;
    } else if (arrivalTime && new Date(departureTime) <= new Date(arrivalTime)) {
      setFieldError("departureTime", "Departure must be after the arrival time.");
      valid = false;
    } else {
      setFieldError("departureTime", "");
    }
    return valid;
  }, [arrivalTime, departureTime, setFieldError, bookingUiLeadMinutes]);

  const validateDetailField = useCallback(
    (field: FieldErrorKey): boolean => {
      let msg = "";
      if (field === "customerName") {
        const v = customerName.trim();
        if (!v) msg = "Full name is required.";
        else if (v.length < 2 || !/^[\p{L}]+(?:[\s.'-][\p{L}]+)*$/u.test(v))
          msg = "Enter a valid name using letters only.";
      } else if (field === "customerEmail") {
        const v = customerEmail.trim();
        if (!v) msg = "Email address is required.";
        else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v)) msg = "Enter a valid email address.";
      } else if (field === "licensePlate") {
        const v = licensePlate.trim();
        const tempPattern = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/;
        const isTemp = tempPattern.test(v);
        const rule = getPlateRule(vehicleType);
        if (!v) msg = "License plate is required.";
        else if (!isTemp && !rule.pattern.test(v))
          msg = `Enter a valid Vietnamese ${rule.label} plate (e.g. ${rule.example}) or a temporary plate (e.g. T51-123.45, TEMP-MATBIEN).`;
      }
      setFieldError(field, msg);
      return !msg;
    },
    [customerName, customerEmail, licensePlate, vehicleType, setFieldError],
  );

  const validateCustomerDetails = useCallback((): boolean => {
    const fields: FieldErrorKey[] = ["customerName", "customerEmail", "licensePlate"];
    return fields.map((f) => validateDetailField(f)).every(Boolean);
  }, [validateDetailField]);

  const checkVehicleScheduleConflict = useCallback(async (): Promise<boolean> => {
    const normalizedPlate = formatLicensePlateInput(licensePlate, vehicleType);
    const tempPattern = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/;
    const isTemp = tempPattern.test(normalizedPlate);
    const rule = getPlateRule(vehicleType);
    if ((!isTemp && !rule.pattern.test(normalizedPlate)) || !arrivalTime || !departureTime) return false;
    try {
      const query = new URLSearchParams({ licensePlate: normalizedPlate, vehicleType, arrivalTime, departureTime });
      const response = await fetch(apiUrl(`${ENDPOINTS.public.bookings.vehicleConflict}?${query}`));
      const data = (await response.json()) as VehicleConflictResult;
      if (!response.ok || !data.success) {
        setFieldError("licensePlate", data.message || "Unable to verify this vehicle's booking schedule.");
        return true;
      }
      if (data.conflict) {
        setFieldError("licensePlate", "This vehicle already has a booking that overlaps the selected parking time.");
        return true;
      }
      setFieldError("licensePlate", "");
      return false;
    } catch {
      setFieldError("licensePlate", "Unable to verify this vehicle's booking schedule. Please try again.");
      return true;
    }
  }, [arrivalTime, departureTime, licensePlate, vehicleType, setFieldError]);

  const checkCustomerBlacklist = useCallback(async (
    checkEmail = true,
    checkLicensePlate = true,
  ): Promise<boolean> => {
    const emailValue = customerEmail.trim();
    const plateValue = formatLicensePlateInput(licensePlate, vehicleType);
    const tempPattern = /^(?:[Tt][0-9]{2}|[Tt][Ee][Mm][Pp]|[Tt])[- ]?(?:[A-Za-z0-9.-]{4,12})$/;
    const isTemp = tempPattern.test(plateValue);
    const checkedEmail = checkEmail && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailValue) ? emailValue : undefined;
    const checkedPlate =
      checkLicensePlate && (isTemp || getPlateRule(vehicleType).pattern.test(plateValue)) ? plateValue : undefined;
    if (!checkedEmail && !checkedPlate) return false;
    try {
      const accountPlates = isCustomerAuthenticated && checkEmail
        ? customerVehicles
            .map((vehicle) => String(vehicle.licensePlate || "").trim())
            .filter((plate, index, plates) => plate && plates.indexOf(plate) === index)
        : [];
      const [status, ...accountPlateStatuses] = await Promise.all([
        checkBlacklistIdentifiers({ email: checkedEmail, licensePlate: checkedPlate }),
        ...accountPlates.map((plate) => checkBlacklistIdentifiers({ licensePlate: plate })),
      ]);
      const accountPlateBlacklisted = accountPlateStatuses.some((result) => result.licensePlateBlacklisted);
      if (checkEmail) {
        setFieldError("customerEmail", status.emailBlacklisted
          ? "Mail is blacklisted"
          : accountPlateBlacklisted
            ? "This account contains a blacklisted vehicle and cannot make bookings"
            : "");
      }
      if (checkLicensePlate)
        setFieldError("licensePlate", status.licensePlateBlacklisted ? "License plate is blacklisted" : "");
      return status.emailBlacklisted || status.licensePlateBlacklisted || accountPlateBlacklisted;
    } catch {
      return false;
    }
  }, [customerEmail, licensePlate, vehicleType, setFieldError, isCustomerAuthenticated, customerVehicles]);

  // ── Price Quote ─────────────────────────────────────────
  const loadPriceQuote = useCallback(async () => {
    setLoadingQuote(true);
    setQuoteAmount(null);
    try {
      const query = new URLSearchParams({ vehicleType, arrivalTime, departureTime });
      const res = await fetch(apiUrl(`${ENDPOINTS.public.bookings.quote}?${query}`));
      const data: QuoteResult = await res.json();
      if (!res.ok || !data.success) throw new Error(data.message || "Unable to calculate the parking fee.");
      setQuoteAmount(data.amount);
      setBilledHours(data.billedHours);
      setBilledNights(data.billedNights);
    } catch (err) {
      setAlertMsg(err instanceof Error ? err.message : "Unable to calculate the parking fee.");
    } finally {
      setLoadingQuote(false);
    }
  }, [vehicleType, arrivalTime, departureTime]);

  // ── Monthly Pass Eligibility ────────────────────────────
  const checkMonthlyPassEligibility = useCallback(async (): Promise<boolean> => {
    if (!monthlyPassEnabled) {
      setMonthlyPassEligibility(null);
      return true;
    }
    setCheckingMonthlyPass(true);
    try {
      const query = new URLSearchParams({
        licensePlate: formatLicensePlateInput(licensePlate, vehicleType),
        vehicleType,
        arrivalTime,
        departureTime,
      });
      const res = await fetch(apiUrl(`${ENDPOINTS.customer.monthlyPassEligibility}?${query}`), {
        headers: customerToken ? { Authorization: `Bearer ${customerToken}` } : undefined,
      });
      const data: MonthlyPassEligibility = await res.json();
      if (res.status === 401) {
        navigate("/customer/login", {
          replace: true,
          state: { from: window.location.pathname + window.location.search },
        });
        return false;
      }
      if (!res.ok || !data.success) throw new Error(data.message || "Unable to verify your monthly pass.");
      setMonthlyPassEligibility(data);
      return true;
    } catch (err) {
      setMonthlyPassEligibility(null);
      setAlertMsg(err instanceof Error ? err.message : "Unable to verify your monthly pass.");
      return false;
    } finally {
      setCheckingMonthlyPass(false);
    }
  }, [monthlyPassEnabled, licensePlate, vehicleType, arrivalTime, departureTime, customerToken, navigate]);

  useEffect(() => {
    setMonthlyPassEligibility(null);
  }, [licensePlate, vehicleType, arrivalTime, departureTime]);

  // ── CAPTCHA ─────────────────────────────────────────────
  const loadCaptcha = useCallback(async () => {
    try {
      const res = await fetch(apiUrl(ENDPOINTS.public.captcha));
      if (res.ok) {
        const data = await res.json();
        if (data.success) {
          setCaptchaEnabled(data.captchaEnabled || false);
          setCaptchaToken(data.captchaToken || "");
          setCaptchaQuestion(data.question || "");
          setCaptchaAnswer("");
        }
      }
    } catch {
      /* ignore */
    }
  }, []);

  // ── Step Navigation ─────────────────────────────────────
  // ── Validate slot availability before Continue ─────────
  const validateSlotForContinue = useCallback(async (): Promise<boolean> => {
    if (selectedSlotId == null || !arrivalTime || !departureTime) return false;
    try {
      const params = new URLSearchParams({
        slotId: String(selectedSlotId),
        slotCode: selectedSlotCode ?? "",
        arrivalTime,
        departureTime,
        ...(holdId ? { holdId: String(holdId) } : {}),
        ...(holdTokenRef.current ? { holdToken: holdTokenRef.current } : {}),
      });
      const res = await fetch(apiUrl(`${ENDPOINTS.public.bookings.validateSlot}?${params.toString()}`));
      if (!res.ok) return true; // backend error → let the user proceed, final check will catch it
      const data = await res.json();
      if (data.available) return true;
      // Slot unavailable — show user-friendly message
      slotSelectionErrRef.current = data.reason
        ?? "This parking space is no longer available for your selected time. Please choose a different space or adjust your times.";
      return false;
    } catch {
      return true; // network error → let user proceed, final check at submit will catch it
    }
  }, [selectedSlotId, selectedSlotCode, arrivalTime, departureTime, holdId]);

  const goToStep = useCallback(
    async (step: number) => {
      setAlertMsg("");
      if (step === 2) {
        if (!selectedSlotId) {
          slotSelectionErrRef.current = "Please select a parking slot first.";
          return;
        }
        if (!validateBookingWindow()) return;
        // Pre-validate slot availability with buffer before letting user proceed
        if (!(await validateSlotForContinue())) return;
        slotSelectionErrRef.current = "";
      }
      if (step === 3) {
        if (!validateCustomerDetails()) return;
        if (!validateBookingWindow()) {
          setAlertMsg("The arrival time is no longer valid. Please go back and choose a later arrival time.");
          window.history.replaceState(
            { ...(window.history.state ?? {}), smartParkingBookingStep: 1 },
            "",
            window.location.href,
          );
          setCurrentStep(1);
          return;
        }
        if (await checkCustomerBlacklist()) return;
        if (await checkVehicleScheduleConflict()) return;
        if (!(await checkMonthlyPassEligibility())) return;
        void loadPriceQuote();
        void loadCaptcha();
      }
      if (step !== currentStep) {
        window.history.pushState(
          { ...(window.history.state ?? {}), smartParkingBookingStep: step },
          "",
          window.location.href,
        );
      }
      setCurrentStep(step);
      window.scrollTo({ top: 0, behavior: "smooth" });
    },
    [
      selectedSlotId, validateBookingWindow, validateSlotForContinue, validateCustomerDetails,
      checkVehicleScheduleConflict, checkCustomerBlacklist, checkMonthlyPassEligibility,
      loadPriceQuote, loadCaptcha, currentStep,
    ],
  );

  const goBackOneStep = useCallback(() => {
    const historyStep = Number(window.history.state?.smartParkingBookingStep);
    if (historyStep === currentStep && currentStep > 1) {
      window.history.back();
      return;
    }
    const previousStep = Math.max(1, currentStep - 1);
    window.history.replaceState(
      { ...(window.history.state ?? {}), smartParkingBookingStep: previousStep },
      "",
      window.location.href,
    );
    setCurrentStep(previousStep);
  }, [currentStep]);

  // ── Submit Booking ──────────────────────────────────────
  const submitBooking = useCallback(async () => {
    if (submitting) return;
    if (selectedSlotId == null) {
      setAlertMsg("Please select a parking slot before confirming your booking.");
      window.history.replaceState(
        { ...(window.history.state ?? {}), smartParkingBookingStep: 1 },
        "",
        window.location.href,
      );
      setCurrentStep(1);
      return;
    }
    if (!validateCustomerDetails() || !validateBookingWindow()) {
      setCurrentStep(2);
      window.history.replaceState(
        { ...(window.history.state ?? {}), smartParkingBookingStep: 2 },
        "",
        window.location.href,
      );
      return;
    }
    if (await checkCustomerBlacklist()) {
      setAlertMsg("This booking cannot be created because the highlighted information is blacklisted.");
      setCurrentStep(2);
      window.history.replaceState(
        { ...(window.history.state ?? {}), smartParkingBookingStep: 2 },
        "",
        window.location.href,
      );
      return;
    }
    if (await checkVehicleScheduleConflict()) {
      setAlertMsg("");
      setCurrentStep(2);
      window.history.replaceState(
        { ...(window.history.state ?? {}), smartParkingBookingStep: 2 },
        "",
        window.location.href,
      );
      return;
    }
    setSubmitting(true);
    setAlertMsg("");

    const normalizedLicensePlate = formatLicensePlateInput(licensePlate, vehicleType);

    // Recheck slot availability
    try {
      const query = new URLSearchParams({
        arrivalTime,
        departureTime,
        holdId: String(holdId ?? ""),
        holdToken: holdTokenRef.current,
      });
      const res = await fetch(apiUrl(`${ENDPOINTS.public.bookings.slots}?${query}`));
      if (res.ok) {
        const slots: BookingSlot[] = await res.json();
        setAllSlots(slots);
        const current = slots.find((s) => String(s.slotId) === String(selectedSlotId));
        const currentStatus = String((current && current.status) ?? "").toLowerCase();
        if (current && currentStatus !== "empty" && !(currentStatus === "reserved" && holdId)) {
          await refreshSlotsAfterConflict(
            `${current.slotCode} is no longer available. Please pick another slot.`,
          );
          setSubmitting(false);
          return;
        }
      }
    } catch {
      /* proceed — create endpoint still protects the slot */
    }

    const body = new URLSearchParams({
      customerName: customerName.trim(),
      customerEmail: customerEmail.trim(),
      licensePlate: normalizedLicensePlate,
      vehicleType,
      slotId: String(selectedSlotId ?? ""),
      holdId: String(holdId ?? ""),
      holdToken: holdTokenRef.current,
      targetTime: arrivalTime,
      departureTime,
      paymentMethod: paymentMethod === "VNPay" ? "VNPay_Sandbox" : paymentMethod,
      monthlyPassRequested: String(
        monthlyPassEnabled && monthlyPassEligibility?.eligible === true,
      ),
      captchaToken,
      captchaAnswer,
    });

    try {
      const res = await fetch(apiUrl(ENDPOINTS.public.bookings.root), {
        method: "POST",
        headers: {
          "Content-Type": "application/x-www-form-urlencoded; charset=UTF-8",
          ...(customerToken ? { Authorization: `Bearer ${customerToken}` } : {}),
        },
        body,
      });
      const text = await res.text();
      let data: CreateResult = { success: false };
      try {
        data = text ? JSON.parse(text) : {};
      } catch {
        data = { success: false, message: "The server could not create your booking. Please try again." };
      }

      if (res.status === 403 && data.errorCode === "BLACKLISTED_CUSTOMER") {
        await checkCustomerBlacklist();
        setAlertMsg(data.message || "This booking is blocked by the customer blacklist.");
        setCurrentStep(2);
        window.history.replaceState(
          { ...(window.history.state ?? {}), smartParkingBookingStep: 2 },
          "",
          window.location.href,
        );
        void loadCaptcha();
        return;
      }

      if (res.status === 409) {
        if (data.errorCode === "MONTHLY_PASS_NOT_ELIGIBLE") {
          setMonthlyPassEligibility(null);
          setAlertMsg(
            data.message || "This monthly pass no longer covers the selected booking period. Please review the vehicle and time.",
          );
          setSubmitting(false);
          void loadCaptcha();
          return;
        }
        if (data.errorCode === "VEHICLE_TIME_CONFLICT") {
          setFieldError("licensePlate", "This vehicle already has a booking that overlaps the selected parking time.");
          setAlertMsg("");
          setCurrentStep(2);
          window.history.replaceState(
            { ...(window.history.state ?? {}), smartParkingBookingStep: 2 },
            "",
            window.location.href,
          );
          setSubmitting(false);
          void loadCaptcha();
          return;
        }
        if (data.errorCode === "ACTIVE_LIMIT_EXCEEDED") {
          setAlertMsg(data.message || "You have reached the maximum active bookings limit.");
          setSubmitting(false);
          void loadCaptcha();
          return;
        }
        if (data.errorCode === "RESTRICTED_BY_NO_SHOW") {
          setAlertMsg(data.message || "Your account is temporarily restricted from bookings due to multiple no-shows.");
          setSubmitting(false);
          void loadCaptcha();
          return;
        }
        await refreshSlotsAfterConflict(data.message ?? "Slot conflict.");
        setSubmitting(false);
        void loadCaptcha();
        return;
      }

      if (data.success && data.paymentUrl) {
        if (holdId) await releaseHold(holdId, "redirect VNPay");
        window.location.assign(data.paymentUrl);
        return;
      }

      if (data.success && data.ticketId && data.qrText) {
        if (holdId) await releaseHold(holdId, "booking created");
        const ticketId = data.ticketId;
        localStorage.setItem(
          "lastBookingQr",
          JSON.stringify({ bookingId: data.bookingId, ticketId, qrText: data.qrText }),
        );
        if (isCustomerAuthenticated) {
          setResultOverlay({
            type: "success",
            title: "Booking created successfully",
            msg: "Your booking is confirmed. Find it in My Bookings and press \"Use\" to show your QR code.",
          });
          window.setTimeout(() => {
            navigate("/customer/dashboard?tab=bookings", { replace: true });
          }, 1600);
        } else {
          setResultOverlay({
            type: "success",
            title: "Booking created successfully",
            msg: "Opening your ticket…",
          });
          window.setTimeout(() => {
            window.location.href = "/customer/booking-qr?ticketId=" + encodeURIComponent(ticketId);
          }, 1600);
        }
        return;
      }

      if (data.success) {
        if (holdId) await releaseHold(holdId, "booking created");
        setResultOverlay({
          type: "success",
          title: "Booking created successfully",
          msg: "Your booking is confirmed.",
        });
      } else {
        setAlertMsg(data.message || "Something went wrong. Please try again.");
        void loadCaptcha();
      }
    } catch {
      setAlertMsg("Network error. Please check your connection and try again.");
      void loadCaptcha();
    } finally {
      setSubmitting(false);
    }
  }, [
    submitting, arrivalTime, departureTime, holdId, selectedSlotId,
    customerName, customerEmail, licensePlate, vehicleType,
    paymentMethod, monthlyPassEnabled, monthlyPassEligibility, customerToken,
    validateCustomerDetails, validateBookingWindow, checkVehicleScheduleConflict,
    checkCustomerBlacklist, setFieldError, refreshSlotsAfterConflict, releaseHold,
    captchaToken, captchaAnswer, loadCaptcha, isCustomerAuthenticated, navigate,
  ]);

  // ── VNPay Return Check ──────────────────────────────────
  useEffect(() => {
    const result = searchParams.get("result");
    if (result === "success") {
      setResultOverlay({
        type: "success",
        title: "Payment Successful!",
        msg: "Your booking is confirmed. Save your ticket QR for check-in and check-out.",
      });
      const ref = searchParams.get("ref");
      if (ref) {
        fetch(apiUrl(`${ENDPOINTS.public.bookings.ticket}?ref=${encodeURIComponent(ref)}`))
          .then((r) => r.json())
          .then((d: TicketResult) => {
            if (d.success)
              setQrTicket({ ticketId: d.ticketId ?? "", qrText: d.qrText ?? "", slot: d.slot });
          })
          .catch(() => {});
      }
      setTimeout(() => window.history.replaceState({}, document.title, window.location.pathname), 2000);
    } else if (result === "failed") {
      const vnpCode = searchParams.get("vnpCode");
      let msg = "Your payment was incomplete or cancelled. Please try again.";
      if (vnpCode === "99") msg = "VNPay test server for international transactions is currently down or undergoing maintenance.";
      else if (vnpCode) msg = "Payment failed with VNPay response code: " + vnpCode;
      setResultOverlay({ type: "failure", title: "Payment Incomplete", msg });
      setTimeout(() => window.history.replaceState({}, document.title, window.location.pathname), 2000);
    }
  }, [searchParams]);

  // ── Auto-scale map ──────────────────────────────────────
  useLayoutEffect(() => {
    if (autoScaled.current || !mapOuterRef.current || !mapInnerRef.current) return;
    if (allSlots.length === 0 || loadingSlots) return;
    const outerWidth = mapOuterRef.current.clientWidth;
    const innerWidth = mapInnerRef.current.scrollWidth;
    if (innerWidth > 0 && outerWidth > 0) {
      if (innerWidth > outerWidth) {
        const neededScale = +(outerWidth / innerWidth).toFixed(2);
        setMapScale(Math.max(0.4, neededScale - 0.05));
      } else {
        setMapScale(1);
      }
      autoScaled.current = true;
    }
  }, [allSlots, loadingSlots]);

  // ── Redirect staff / unauthenticated customers ──────────
  useEffect(() => {
    if (isStaffAuthenticated) {
      navigate("/staff/book", { replace: true });
    }
  }, [isStaffAuthenticated, navigate]);

  useEffect(() => {
    if (monthlyPassEnabled && !isCustomerAuthenticated) {
      navigate("/customer/login", {
        replace: true,
        state: { from: window.location.pathname + window.location.search },
      });
    }
  }, [monthlyPassEnabled, isCustomerAuthenticated, navigate]);

  const navigateToCustomerLogin = useCallback(() => {
    navigate("/customer/login", {
      replace: true,
      state: { from: window.location.pathname + window.location.search },
    });
  }, [navigate]);

  // ── Return ──────────────────────────────────────────────
  return {
    currentStep, goToStep, goBackOneStep,
    arrivalTime, departureTime, setArrivalTime, setDepartureTime,
    validateBookingWindow, defaultArrival,
    allSlots, zones, buildings, floors,
    selectedBuildingId, selectedFloorId,
    setSelectedBuildingId, setSelectedFloorId,
    currentZone, setCurrentZone, loadingSlots,
    selectedSlotId, selectedSlotCode, selectedAreaCode, selectedSlotType, selectSlot,
    autoPickSlot, pickNextSlot, pickPreviousSlot, autoPicking, autoPickCandidate,
    autoPickPosition, autoPickExhausted, selectedSlotLocation,
    changeVehicleType,
    customerName, customerEmail, licensePlate,
    setCustomerName, setCustomerEmail, setLicensePlate,
    validateDetailField, validateCustomerDetails,
    checkCustomerBlacklist, checkVehicleScheduleConflict,
    vehicleType, setVehicleType, vehicleTypeLocked, setFieldError,
    paymentMethod, setPaymentMethod, quoteAmount, billedHours, billedNights,
    loadingQuote, monthlyPassEligibility, checkingMonthlyPass,
    captchaEnabled, captchaQuestion, captchaAnswer, setCaptchaAnswer, loadCaptcha,
    submitting, submitBooking,
    alertMsg, fieldErrors,
    resultOverlay, qrTicket, setQrTicket,
    mapScale, setMapScale, mapOuterRef, mapInnerRef,
    maintenanceMode, loadingMaintenance,
    slotSelectionErrRef,
    earlyCheckInMinutes, bookingUiLeadMinutes, bookingUiBufferText, bookingLeadMinutes,
    customerToken, isCustomerAuthenticated,
    navigateToCustomerLogin,
    customerVehicles,
  };
}
