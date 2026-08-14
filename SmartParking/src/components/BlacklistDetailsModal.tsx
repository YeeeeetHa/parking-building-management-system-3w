import { useEffect } from 'react'
import { createPortal } from 'react-dom'
import styles from './NavBar.module.css'

export type BlacklistDetails = {
  identifierLabel: 'Email address' | 'License plate'
  identifierValue: string
  reason: string
  supportPhone: string
}

export default function BlacklistDetailsModal({
  details,
  onClose,
}: {
  details: BlacklistDetails
  onClose: () => void
}) {
  useEffect(() => {
    const previousOverflow = document.body.style.overflow
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClose()
    }
    document.body.style.overflow = 'hidden'
    document.addEventListener('keydown', closeOnEscape)
    return () => {
      document.body.style.overflow = previousOverflow
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [onClose])

  const phoneDigits = details.supportPhone.replace(/\D/g, '')

  return createPortal(
    <div
      className={styles.notificationModalBackdrop}
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <section
        className={styles.notificationModal}
        role="dialog"
        aria-modal="true"
        aria-labelledby="blacklist-details-title"
      >
        <div className={styles.notificationModalHeader}>
          <div className={styles.notificationModalTitle}>
            <span><i className="bi bi-shield-exclamation" /></span>
            <div>
              <small>ACCOUNT RESTRICTION</small>
              <h2 id="blacklist-details-title">Blacklist details</h2>
            </div>
          </div>
          <button
            type="button"
            className={styles.notificationModalClose}
            aria-label="Close blacklist details"
            onClick={onClose}
          >
            <i className="bi bi-x-lg" />
          </button>
        </div>

        <div className={styles.notificationModalBody}>
          <p className={styles.notificationModalLead}>
            This account is currently restricted from using SmartParking booking services.
          </p>
          <div className={styles.notificationDetailGrid}>
            <div>
              <span>Affected identifier</span>
              <strong>{details.identifierLabel}</strong>
              <p>{details.identifierValue}</p>
            </div>
            <div>
              <span>Restriction status</span>
              <strong className={styles.restrictionStatus}>
                <i className="bi bi-slash-circle" /> Blacklisted
              </strong>
            </div>
          </div>
          <div className={styles.notificationReasonBox}>
            <span>Reason provided by parking staff</span>
            <p>{details.reason}</p>
          </div>
          <div className={styles.notificationSupportBox}>
            <div className={styles.notificationSupportIcon}>
              <i className="bi bi-headset" />
            </div>
            <div>
              <span>Need help or want to appeal?</span>
              <strong>Parking Support</strong>
              <p>Contact our parking staff and provide the affected identifier above.</p>
            </div>
            {phoneDigits.length >= 8 ? (
              <a href={`tel:${phoneDigits}`}>
                <i className="bi bi-telephone-fill" />
                {details.supportPhone}
              </a>
            ) : (
              <span className={styles.notificationSupportUnavailable}>{details.supportPhone}</span>
            )}
          </div>
        </div>

        <div className={styles.notificationModalFooter}>
          <button type="button" onClick={onClose}>Close</button>
        </div>
      </section>
    </div>,
    document.body,
  )
}
