import { useCallback } from "react";
import { useNavigate } from "react-router-dom";
import ParkingAssistantChat from "../../components/ParkingAssistantChat";
import NavBar from "../../components/NavBar";
import { useCustomerAuth } from "../../hooks/useCustomerAuth";
import { useAuth } from "../../hooks/useAuth";
import { useBookingFlow } from "../../hooks/useBookingFlow";
import type { BookingSlot } from "../../types/booking";
import BookingStepProgress from "../../components/booking/BookingStepProgress";
import SlotSelectionStep from "../../components/booking/SlotSelectionStep";
import CustomerDetailsStep from "../../components/booking/CustomerDetailsStep";
import PaymentStep from "../../components/booking/PaymentStep";
import MaintenanceScreen from "../../components/booking/MaintenanceScreen";
import ResultOverlay from "../../components/booking/ResultOverlay";
import styles from "./BookPage.module.css";

interface CustomerBookPageProps {
  monthlyPassEnabled?: boolean;
}

/**
 * Customer booking wizard — 3-step flow.
 *
 * Acts as a thin orchestrator: all state and API logic lives in
 * {@link useBookingFlow}.  Each step is rendered by a dedicated
 * sub-component under {@code components/booking/}.
 */
export default function CustomerBookPage({ monthlyPassEnabled = false }: CustomerBookPageProps) {
  const navigate = useNavigate();
  const { isAuthenticated: isStaffAuthenticated } = useAuth();
  const {
    customer,
    token: customerToken,
    isAuthenticated: isCustomerAuthenticated,
  } = useCustomerAuth();

  const flow = useBookingFlow({
    monthlyPassEnabled,
    isStaffAuthenticated,
    isCustomerAuthenticated,
    customerToken,
    customer,
    navigate,
  });

  /** Adapter: BookingSlot → {@code flow.selectSlot} params. */
  const handleSelectSlot = useCallback(
    (s: BookingSlot) => {
      flow.selectSlot(s.slotId, s.slotCode, s.areaCode, s.slotType, s.status);
    },
    [flow.selectSlot],
  );

  // ── Maintenance gate ─────────────────────────────────────
  if (!flow.loadingMaintenance && flow.maintenanceMode) {
    return <MaintenanceScreen />;
  }

  // ── Loading state while checking maintenance ─────────────
  if (flow.loadingMaintenance && flow.currentStep === 1) {
    return (
      <>
        <NavBar layout="wide" />
        <div
          className="sp-route-content d-flex align-items-center justify-content-center"
          style={{ minHeight: "calc(100vh - 140px)" }}
        >
          <div className="text-muted">Loading...</div>
        </div>
      </>
    );
  }

  // ── Normal booking flow ──────────────────────────────────
  return (
    <>
      {/* Result overlay (success / failure) */}
      <ResultOverlay
        overlay={flow.resultOverlay}
        qrTicket={flow.qrTicket}
        onCloseQr={() => flow.setQrTicket(null)}
      />

      <NavBar layout="wide" />

      <div
        className={`sp-route-content ${styles.pageWrapper} ${
          flow.currentStep === 1 ? styles.pageWrapperWide : styles.pageWrapperCompact
        }`}
      >
        {/* Step progress indicator: SLOT → DETAILS → PAYMENT */}
        <BookingStepProgress currentStep={flow.currentStep} />

        {/* ── STEP 1: Slot Selection ──────────────────────── */}
        {flow.currentStep === 1 && (
          <SlotSelectionStep
            arrivalTime={flow.arrivalTime}
            departureTime={flow.departureTime}
            setArrivalTime={flow.setArrivalTime}
            setDepartureTime={flow.setDepartureTime}
            fieldErrors={flow.fieldErrors}
            validateBookingWindow={flow.validateBookingWindow}
            bookingUiLeadMinutes={flow.bookingUiLeadMinutes}
            bookingUiBufferText={flow.bookingUiBufferText}
            bookingLeadMinutes={flow.bookingLeadMinutes}
            zones={flow.zones}
            setCurrentZone={flow.setCurrentZone}
            currentZone={flow.currentZone}
            allSlots={flow.allSlots}
            loadingSlots={flow.loadingSlots}
            mapScale={flow.mapScale}
            setMapScale={flow.setMapScale}
            mapOuterRef={flow.mapOuterRef}
            mapInnerRef={flow.mapInnerRef}
            selectedSlotId={flow.selectedSlotId}
            selectedSlotCode={flow.selectedSlotCode}
            selectedSlotType={flow.selectedSlotType}
            selectedAreaCode={flow.selectedAreaCode}
            slotSelectionErrRef={flow.slotSelectionErrRef}
            onSelectSlot={handleSelectSlot}
            onContinue={() => flow.goToStep(2)}
            vehicleType={flow.vehicleType}
          />
        )}

        {/* ── STEP 2: Customer Details ────────────────────── */}
        {flow.currentStep === 2 && (
          <CustomerDetailsStep
            customerName={flow.customerName}
            customerPhone={flow.customerPhone}
            customerEmail={flow.customerEmail}
            licensePlate={flow.licensePlate}
            setCustomerName={flow.setCustomerName}
            setCustomerPhone={flow.setCustomerPhone}
            setCustomerEmail={flow.setCustomerEmail}
            setLicensePlate={flow.setLicensePlate}
            fieldErrors={flow.fieldErrors}
            validateDetailField={flow.validateDetailField}
            checkCustomerBlacklist={flow.checkCustomerBlacklist}
            checkVehicleScheduleConflict={flow.checkVehicleScheduleConflict}
            setFieldError={flow.setFieldError}
            vehicleType={flow.vehicleType}
            setVehicleType={flow.setVehicleType}
            vehicleTypeLocked={flow.vehicleTypeLocked}
            onBack={flow.goBackOneStep}
            onContinue={() => flow.goToStep(3)}
            customerVehicles={flow.customerVehicles}
          />
        )}

        {/* ── STEP 3: Payment ─────────────────────────────── */}
        {flow.currentStep === 3 && (
          <PaymentStep
            selectedSlotCode={flow.selectedSlotCode}
            selectedAreaCode={flow.selectedAreaCode}
            customerName={flow.customerName}
            licensePlate={flow.licensePlate}
            arrivalTime={flow.arrivalTime}
            departureTime={flow.departureTime}
            billedHours={flow.billedHours}
            billedNights={flow.billedNights}
            loadingQuote={flow.loadingQuote}
            quoteAmount={flow.quoteAmount}
            monthlyPassEligibility={flow.monthlyPassEligibility}
            paymentMethod={flow.paymentMethod}
            setPaymentMethod={flow.setPaymentMethod}
            captchaEnabled={flow.captchaEnabled}
            captchaQuestion={flow.captchaQuestion}
            captchaAnswer={flow.captchaAnswer}
            setCaptchaAnswer={flow.setCaptchaAnswer}
            loadCaptcha={flow.loadCaptcha}
            alertMsg={flow.alertMsg}
            submitting={flow.submitting}
            checkingMonthlyPass={flow.checkingMonthlyPass}
            onBack={flow.goBackOneStep}
            onSubmit={flow.submitBooking}
          />
        )}
      </div>

      <ParkingAssistantChat />
    </>
  );
}
