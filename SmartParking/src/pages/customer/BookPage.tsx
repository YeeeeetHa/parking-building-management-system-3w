import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { AnimatePresence, motion, useReducedMotion } from "framer-motion";
import ParkingAssistantChat from "../../components/ParkingAssistantChat";
import NavBar from "../../components/NavBar";
import { useCustomerAuth } from "../../hooks/useCustomerAuth";
import { useAuth } from "../../hooks/useAuth";
import { useBookingFlow } from "../../hooks/useBookingFlow";
import BookingStepProgress from "../../components/booking/BookingStepProgress";
import SlotSelectionStep from "../../components/booking/SlotSelectionStep";
import CustomerDetailsStep from "../../components/booking/CustomerDetailsStep";
import PaymentStep from "../../components/booking/PaymentStep";
import MaintenanceScreen from "../../components/booking/MaintenanceScreen";
import ResultOverlay from "../../components/booking/ResultOverlay";
import { stepVariants } from "../../motion/presets";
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

  const reduceMotion = useReducedMotion() === true
  const [stepMeta, setStepMeta] = useState({ step: flow.currentStep, direction: 1 })
  let stepDirection = stepMeta.direction
  if (flow.currentStep !== stepMeta.step) {
    stepDirection = flow.currentStep > stepMeta.step ? 1 : -1
    setStepMeta({ step: flow.currentStep, direction: stepDirection })
  }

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

        <AnimatePresence mode="wait" initial={false} custom={stepDirection}>
        <motion.div
          key={flow.currentStep}
          className={styles.stepStage}
          custom={stepDirection}
          variants={stepVariants(reduceMotion)}
          initial="initial"
          animate="animate"
          exit={reduceMotion ? undefined : "exit"}
        >
        {/* ── STEP 1: Slot Selection ──────────────────────── */}
        {flow.currentStep === 1 && (
          <SlotSelectionStep
            arrivalTime={flow.arrivalTime}
            departureTime={flow.departureTime}
            setArrivalTime={flow.setArrivalTime}
            setDepartureTime={flow.setDepartureTime}
            fieldErrors={flow.fieldErrors}
            validateBookingWindow={flow.validateBookingWindow}
            earlyCheckInMinutes={flow.earlyCheckInMinutes}
            bookingUiLeadMinutes={flow.bookingUiLeadMinutes}
            allSlots={flow.allSlots}
            vehicleType={flow.vehicleType}
            changeVehicleType={flow.changeVehicleType}
            autoPickSlot={flow.autoPickSlot}
            pickNextSlot={flow.pickNextSlot}
            pickPreviousSlot={flow.pickPreviousSlot}
            autoPicking={flow.autoPicking}
            autoPickPosition={flow.autoPickPosition}
            autoPickExhausted={flow.autoPickExhausted}
            selectedSlotId={flow.selectedSlotId}
            selectedSlotCode={flow.selectedSlotCode}
            selectedSlotType={flow.selectedSlotType}
            selectedSlotLocation={flow.selectedSlotLocation}
            zones={flow.zones}
            buildings={flow.buildings}
            floors={flow.floors}
            selectedBuildingId={flow.selectedBuildingId}
            selectedFloorId={flow.selectedFloorId}
            setSelectedBuildingId={flow.setSelectedBuildingId}
            setSelectedFloorId={flow.setSelectedFloorId}
            currentZone={flow.currentZone}
            setCurrentZone={flow.setCurrentZone}
            loadingSlots={flow.loadingSlots}
            mapScale={flow.mapScale}
            setMapScale={flow.setMapScale}
            mapOuterRef={flow.mapOuterRef}
            mapInnerRef={flow.mapInnerRef}
            selectSlot={flow.selectSlot}
            slotSelectionErrRef={flow.slotSelectionErrRef}
            onContinue={() => flow.goToStep(2)}
          />
        )}

        {/* ── STEP 2: Customer Details ────────────────────── */}
        {flow.currentStep === 2 && (
          <CustomerDetailsStep
            customerName={flow.customerName}
            customerEmail={flow.customerEmail}
            licensePlate={flow.licensePlate}
            setCustomerName={flow.setCustomerName}
            setCustomerEmail={flow.setCustomerEmail}
            setLicensePlate={flow.setLicensePlate}
            fieldErrors={flow.fieldErrors}
            validateDetailField={flow.validateDetailField}
            checkCustomerBlacklist={flow.checkCustomerBlacklist}
            checkVehicleScheduleConflict={flow.checkVehicleScheduleConflict}
            setFieldError={flow.setFieldError}
            vehicleType={flow.vehicleType}
            selectedSlotLocation={flow.selectedSlotLocation}
            isCustomerAuthenticated={flow.isCustomerAuthenticated}
            customerVehicles={flow.customerVehicles}
            onBack={flow.goBackOneStep}
            onContinue={() => flow.goToStep(3)}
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
        </motion.div>
        </AnimatePresence>
      </div>

      <ParkingAssistantChat />
    </>
  );
}
