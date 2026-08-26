import { AnimatePresence, motion, useReducedMotion } from 'framer-motion'
import { checkmarkVariants, overlayVariants } from '../motion/presets'

interface SuccessOverlayProps {
  /** Main message (e.g. "Login successful!"). */
  message: string;
  /** Sub-text below the message. */
  subtitle?: string;
  /** If true, the overlay is visible. */
  show: boolean;
}

/**
 * Full-screen success overlay with animated checkmark.
 * Replaces duplicated overlay in LoginPage and ResetPasswordPage.
 */
export default function SuccessOverlay({
  message,
  subtitle = "Redirecting…",
  show,
}: SuccessOverlayProps) {
  const reduceMotion = useReducedMotion() === true

  return (
    <AnimatePresence>
      {show ? (
        <motion.div
          className="auth-overlay"
          variants={overlayVariants(reduceMotion)}
          initial="initial"
          animate="animate"
          exit={reduceMotion ? undefined : 'exit'}
        >
          <motion.div
            className="auth-overlay-check auth-overlay-check-js"
            variants={checkmarkVariants(reduceMotion)}
            initial="initial"
            animate="animate"
          >
            <svg
              width="26"
              height="26"
              viewBox="0 0 24 24"
              fill="none"
              stroke="#059669"
              strokeWidth="2.5"
              strokeLinecap="round"
              strokeLinejoin="round"
            >
              <polyline points="20 6 9 17 4 12" />
            </svg>
          </motion.div>
          <p className="fw-bold fs-5 text-dark m-0">{message}</p>
          <small className="text-muted">{subtitle}</small>
        </motion.div>
      ) : null}
    </AnimatePresence>
  );
}
