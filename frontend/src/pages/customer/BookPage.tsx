import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { AnimatePresence, motion, useReducedMotion } from "framer-motion";
import NavBar from "../../components/NavBar";
import { useCustomerAuth } from "../../hooks/useCustomerAuth";
import { useAuth } from "../../hooks/useAuth";
import { useBookingFlow } from "../../hooks/useBookingFlow";
import BookingStepProgress from "../../components/booking/BookingStepProgress";
import ScheduleStep from "../../components/booking/ScheduleStep";
import CustomerDetailsStep from "../../components/booking/CustomerDetailsStep";
import ConfirmBookingStep from "../../components/booking/ConfirmBookingStep";
import MaintenanceScreen from "../../components/booking/MaintenanceScreen";
import ResultOverlay from "../../components/booking/ResultOverlay";
import { stepVariants } from "../../motion/presets";
import styles from "./BookPage.module.css";

export default function CustomerBookPage() {
  const navigate = useNavigate();
  const { isAuthenticated: isStaffAuthenticated } = useAuth();
  const {
    customer,
    token: customerToken,
    isAuthenticated: isCustomerAuthenticated,
  } = useCustomerAuth();

  const flow = useBookingFlow({
    isStaffAuthenticated,
    isCustomerAuthenticated,
    customerToken,
    customer,
    navigate,
  });

  const reduceMotion = useReducedMotion() === true;
  const [stepMeta, setStepMeta] = useState({ step: flow.currentStep, direction: 1 });
  let stepDirection = stepMeta.direction;
  if (flow.currentStep !== stepMeta.step) {
    stepDirection = flow.currentStep > stepMeta.step ? 1 : -1;
    setStepMeta({ step: flow.currentStep, direction: stepDirection });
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
      <ResultOverlay overlay={flow.resultOverlay} />

      <NavBar layout="wide" />

      <div className={`sp-route-content ${styles.pageWrapper} ${styles.pageWrapperCompact}`}>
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
            {/* ── STEP 1: Schedule & Vehicle Type ───────────────── */}
            {flow.currentStep === 1 && (
              <ScheduleStep
                arrivalTime={flow.arrivalTime}
                departureTime={flow.departureTime}
                setArrivalTime={flow.setArrivalTime}
                setDepartureTime={flow.setDepartureTime}
                fieldErrors={flow.fieldErrors}
                validateBookingWindow={flow.validateBookingWindow}
                earlyCheckInMinutes={flow.earlyCheckInMinutes}
                bookingUiLeadMinutes={flow.bookingUiLeadMinutes}
                vehicleType={flow.vehicleType}
                vehicleTypes={flow.vehicleTypes}
                loadingVehicleTypes={flow.loadingVehicleTypes}
                changeVehicleType={flow.changeVehicleType}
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
                vehicleTypeName={flow.vehicleTypeName}
                isCustomerAuthenticated={flow.isCustomerAuthenticated}
                customerVehicles={flow.customerVehicles}
                onBack={flow.goBackOneStep}
                onContinue={() => flow.goToStep(3)}
              />
            )}

            {/* ── STEP 3: Confirm Booking ───────────────────────── */}
            {flow.currentStep === 3 && (
              <ConfirmBookingStep
                vehicleTypeName={flow.vehicleTypeName}
                customerName={flow.customerName}
                licensePlate={flow.licensePlate}
                arrivalTime={flow.arrivalTime}
                departureTime={flow.departureTime}
                captchaEnabled={flow.captchaEnabled}
                captchaQuestion={flow.captchaQuestion}
                captchaAnswer={flow.captchaAnswer}
                setCaptchaAnswer={flow.setCaptchaAnswer}
                loadCaptcha={flow.loadCaptcha}
                alertMsg={flow.alertMsg}
                submitting={flow.submitting}
                onBack={flow.goBackOneStep}
                onSubmit={flow.submitBooking}
              />
            )}
          </motion.div>
        </AnimatePresence>
      </div>
    </>
  );
}
