import {
  useState,
  useEffect,
  useCallback,
  useRef,
  useMemo,
} from "react";
import { useSearchParams } from "react-router-dom";
import { apiUrl } from "../pages/admin/adminApi";
import { ENDPOINTS } from "../api/endpoints";
import { useVehicleTypes, type VehicleType } from "./useVehicleTypes";
import type {
  CreateResult,
  VehicleConflictResult,
  FieldErrorKey,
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

  // Vehicle
  vehicleType: string;
  vehicleTypeName: string;
  vehicleTypes: VehicleType[] | null;
  loadingVehicleTypes: boolean;
  setVehicleType: (v: string) => void;
  changeVehicleType: (v: string) => void;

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
  setFieldError: (key: FieldErrorKey, msg: string) => void;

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

  // Maintenance
  maintenanceMode: boolean;
  loadingMaintenance: boolean;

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
  isStaffAuthenticated: boolean;
  isCustomerAuthenticated: boolean;
  customerToken: string | null;
  customer: { name?: string; email?: string } | null;
  navigate: (path: string, opts?: { replace?: boolean; state?: unknown }) => void;
}

export function useBookingFlow(opts: UseBookingFlowOptions): UseBookingFlowReturn {
  const {
    isStaffAuthenticated,
    isCustomerAuthenticated,
    customerToken,
    customer,
    navigate,
  } = opts;

  const [searchParams] = useSearchParams();
  const { data: vehicleTypes, loading: loadingVehicleTypes } = useVehicleTypes();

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

  const bookingUiLeadMinutes = bookingLeadMinutes;
  const bookingUiBufferText = `${bookingUiBufferMinutes}-minute`;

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

  useEffect(() => {
    const vtParam = searchParams.get("vehicleTypeId");
    if (vtParam) {
      setVehicleType(vtParam);
      return;
    }
    if (vehicleTypes && vehicleTypes.length > 0) {
      const hasCurrent = vehicleTypes.some((vt) => String(vt.typeId) === vehicleType);
      if (!hasCurrent) {
        setVehicleType(String(vehicleTypes[0].typeId));
      }
    }
  }, [searchParams, vehicleTypes, vehicleType]);

  const vehicleTypeName = useMemo(() => {
    const found = vehicleTypes?.find((vt) => String(vt.typeId) === vehicleType);
    return found?.typeName ?? "";
  }, [vehicleTypes, vehicleType]);

  const changeVehicleType = useCallback((v: string) => {
    setVehicleType(v);
  }, []);

  // ── CAPTCHA ─────────────────────────────────────────────
  const [captchaEnabled, setCaptchaEnabled] = useState(false);
  const [captchaToken, setCaptchaToken] = useState("");
  const [captchaQuestion, setCaptchaQuestion] = useState("");
  const [captchaAnswer, setCaptchaAnswer] = useState("");

  // ── UI state ────────────────────────────────────────────
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<FieldErrorKey, string>>>({});
  const [resultOverlay, setResultOverlay] = useState<{
    type: "success" | "failure";
    title: string;
    msg: string;
  } | null>(null);

  const setFieldError = useCallback((key: FieldErrorKey, msg: string) => {
    setFieldErrors((prev) => {
      const next = { ...prev };
      if (msg) next[key] = msg;
      else delete next[key];
      return next;
    });
  }, []);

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
  const goToStep = useCallback(
    async (step: number) => {
      setAlertMsg("");
      if (step === 2) {
        if (!validateBookingWindow()) return;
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
      validateBookingWindow, validateCustomerDetails,
      checkVehicleScheduleConflict, checkCustomerBlacklist,
      loadCaptcha, currentStep,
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
    const body = new URLSearchParams({
      customerName: customerName.trim(),
      customerEmail: customerEmail.trim(),
      licensePlate: normalizedLicensePlate,
      vehicleType,
      targetTime: arrivalTime,
      departureTime,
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
        setAlertMsg(data.message ?? "Booking conflict.");
        setSubmitting(false);
        void loadCaptcha();
        return;
      }

      if (data.success && data.ticketId && data.qrText) {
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
    submitting, arrivalTime, departureTime,
    customerName, customerEmail, licensePlate, vehicleType,
    customerToken,
    validateCustomerDetails, validateBookingWindow, checkVehicleScheduleConflict,
    checkCustomerBlacklist, setFieldError,
    captchaToken, captchaAnswer, loadCaptcha, isCustomerAuthenticated, navigate,
  ]);

  // ── Redirect staff ──────────────────────────────────────
  useEffect(() => {
    if (isStaffAuthenticated) {
      navigate("/staff/book", { replace: true });
    }
  }, [isStaffAuthenticated, navigate]);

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
    vehicleType, vehicleTypeName, vehicleTypes, loadingVehicleTypes,
    setVehicleType, changeVehicleType,
    customerName, customerEmail, licensePlate,
    setCustomerName, setCustomerEmail, setLicensePlate,
    validateDetailField, validateCustomerDetails,
    checkCustomerBlacklist, checkVehicleScheduleConflict,
    setFieldError,
    captchaEnabled, captchaQuestion, captchaAnswer, setCaptchaAnswer, loadCaptcha,
    submitting, submitBooking,
    alertMsg, fieldErrors,
    resultOverlay,
    maintenanceMode, loadingMaintenance,
    earlyCheckInMinutes, bookingUiLeadMinutes, bookingUiBufferText, bookingLeadMinutes,
    customerToken, isCustomerAuthenticated,
    navigateToCustomerLogin,
    customerVehicles,
  };
}
