import { Link } from 'react-router-dom'

/* ── Component ──────────────────────────────────────────────────────────── */

/**
 * Public Terms of Service page detailing operational rules, booking terms,
 * fee structures, acceptable usage, and liability limitations.
 */
export default function TermsOfServicePage() {
  return (
    <div className="legal-page">
      {/* ── Navigation Header ─────────────────────────────────────────── */}
      <header className="legal-navbar">
        <Link to="/" className="legal-brand" aria-label="SmartParking home">
          <span className="legal-brand-icon">P</span>
          <span>
            <span className="brand-name d-block">SmartParking</span>
            <span className="brand-sub d-block">Convenience Parking</span>
          </span>
        </Link>
        <Link to="/" className="legal-back-link">
          <i className="bi bi-arrow-left" aria-hidden="true"></i>
          <span>Back to Home</span>
        </Link>
      </header>

      {/* ── Main Content Area ──────────────────────────────────────────── */}
      <main>
        {/* Banner Section */}
        <section className="legal-hero">
          <div className="legal-eyebrow">
            <i className="bi bi-file-earmark-check-fill" aria-hidden="true"></i> Service rules
          </div>
          <h1>Terms of Service</h1>
          <p>
            These terms describe the rules for using SmartParking, including bookings, tickets, payments, and responsible use of the parking service.
          </p>
        </section>

        {/* Table of Contents and Document Body */}
        <div className="legal-shell">
          <aside className="legal-toc" aria-label="Page contents">
            <h2>On this page</h2>
            <a href="#acceptance">Acceptance</a>
            <a href="#accounts">Accounts and eligibility</a>
            <a href="#bookings">Bookings and tickets</a>
            <a href="#payments">Prices and payments</a>
            <a href="#conduct">Acceptable use</a>
            <a href="#availability">Service availability</a>
            <a href="#liability">Responsibility</a>
            <a href="#changes">Changes and contact</a>
          </aside>

          <article className="legal-document">
            <div className="legal-updated">
              <strong>Last updated:</strong> July 18, 2026
            </div>

            <section className="legal-section" id="acceptance">
              <h2>1. Acceptance of these terms</h2>
              <p>
                By accessing or using SmartParking, you agree to these Terms of Service and our <Link to="/privacy-policy">Privacy Policy</Link>. If you do not agree, do not use the service. Parking facility rules and posted safety instructions also apply while you are on site.
              </p>
            </section>

            <section className="legal-section" id="accounts">
              <h2>2. Accounts and eligibility</h2>
              <p>
                You must provide accurate and current information when creating an account, making a booking, or submitting vehicle details. You are responsible for safeguarding your account access and for activity carried out through your account. Notify SmartParking promptly if you suspect unauthorized use.
              </p>
            </section>

            <section className="legal-section" id="bookings">
              <h2>3. Bookings, QR codes, and parking tickets</h2>
              <ul>
                <li>A booking is subject to live slot availability and is confirmed only when the system issues a valid booking or ticket record.</li>
                <li>Your QR code and ticket identifier are unique to your parking session. Do not share or alter them.</li>
                <li>You must park in the assigned slot, follow entry and exit instructions, and ensure vehicle and license plate details are correct.</li>
                <li>Cancellations, slot changes, late arrivals, lost tickets, and overdue parking may be handled according to the rules shown during booking or at the facility.</li>
              </ul>
            </section>

            <section className="legal-section" id="payments">
              <h2>4. Prices, payments, and refunds</h2>
              <p>
                Parking fees are calculated using the applicable vehicle type, parking duration, pricing rules, and any displayed caps or charges. You agree to pay the final amount shown at checkout. Digital payments may be processed by a third-party provider and remain subject to that provider's terms. Refunds or payment corrections are reviewed based on the transaction record and the circumstances of the request.
              </p>
            </section>

            <section className="legal-section" id="conduct">
              <h2>5. Acceptable use</h2>
              <p>You may not misuse SmartParking or interfere with parking operations. Prohibited conduct includes:</p>
              <ul>
                <li>Using false account, vehicle, booking, or payment information.</li>
                <li>Duplicating, tampering with, or attempting unauthorized use of a QR code or parking ticket.</li>
                <li>Accessing another person's booking or restricted staff functions without permission.</li>
                <li>Disrupting the website, payment flow, gate equipment, parking sensors, or security systems.</li>
                <li>Using the service for unlawful, unsafe, or fraudulent activity.</li>
              </ul>
            </section>

            <section className="legal-section" id="availability">
              <h2>6. Service availability and suspension</h2>
              <p>
                We work to keep slot status, bookings, and payment services accurate and available, but availability may be interrupted by maintenance, network issues, equipment faults, emergencies, or events outside our reasonable control. We may restrict or suspend access when necessary to protect users, investigate misuse, or maintain safe operations.
              </p>
            </section>

            <section className="legal-section" id="liability">
              <h2>7. Your responsibility and service limits</h2>
              <p>
                You remain responsible for your vehicle, belongings, and compliance with on-site safety instructions. To the extent permitted by applicable law, SmartParking is not responsible for indirect losses or for events outside its reasonable control. Nothing in these terms excludes rights or responsibilities that cannot legally be excluded.
              </p>
            </section>

            <section className="legal-section" id="changes">
              <h2>8. Changes and contact</h2>
              <p>
                We may update these terms as the service changes. Continued use after an updated version is posted means the revised terms will apply from their effective date. For questions, call <a href="tel:0813583888">0813 583 888</a> or visit E2a-7 D1 Street, High-Tech Park, Thu Duc, Ho Chi Minh City.
              </p>
            </section>
          </article>
        </div>
      </main>

      {/* ── Footer ─────────────────────────────────────────────────────── */}
      <footer className="legal-footer">
        <div>&copy; SmartParking - Built for people's convenience, time, and space.</div>
        <nav className="legal-footer-links" aria-label="Legal information">
          <Link to="/privacy-policy">Privacy Policy</Link>
          <span aria-hidden="true">&bull;</span>
          <Link to="/terms-of-service" aria-current="page">Terms of Service</Link>
          <span aria-hidden="true">&bull;</span>
          <Link to="/customer/feedback">Feedback</Link>
        </nav>
      </footer>
    </div>
  )
}

/* ── Exports ────────────────────────────────────────────────────────────── */
// Export alias for compatibility across router configuration.
export { TermsOfServicePage as TermsPage }

