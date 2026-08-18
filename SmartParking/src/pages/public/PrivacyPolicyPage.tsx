import { Link } from 'react-router-dom'

/* ── Component ──────────────────────────────────────────────────────────── */

/**
 * Public Privacy Policy page presenting data collection, usage, sharing,
 * retention, and user choices for SmartParking users.
 */
export default function PrivacyPolicyPage() {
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
            <i className="bi bi-shield-lock-fill" aria-hidden="true"></i> Your privacy
          </div>
          <h1>Privacy Policy</h1>
          <p>
            This policy explains what information SmartParking handles, why we use it, and the choices available to you when using our parking services.
          </p>
        </section>

        {/* Table of Contents and Policy Body */}
        <div className="legal-shell">
          <aside className="legal-toc" aria-label="Page contents">
            <h2>On this page</h2>
            <a href="#information">Information we collect</a>
            <a href="#use">How we use information</a>
            <a href="#sharing">How information is shared</a>
            <a href="#retention">Retention and security</a>
            <a href="#choices">Your choices</a>
            <a href="#updates">Policy updates</a>
            <a href="#contact">Contact us</a>
          </aside>

          <article className="legal-document">
            <div className="legal-updated">
              <strong>Last updated:</strong> July 18, 2026
            </div>

            <section className="legal-section" id="information">
              <h2>1. Information we collect</h2>
              <p>Depending on how you use SmartParking, we may process:</p>
              <ul>
                <li>Contact and account details, such as your name, email address, phone number, and login information.</li>
                <li>Vehicle and parking details, including license plate, vehicle type, selected parking slot, entry and exit times, ticket status, and booking history.</li>
                <li>Transaction details, such as the amount, payment method, and payment status. Payment credentials may be handled directly by the applicable payment provider.</li>
                <li>Support content, including feedback, issue reports, and related communications.</li>
                <li>Technical information needed to operate and secure the service, such as browser data, device data, access logs, and security verification results.</li>
                <li>Gate security imagery, including a photograph of the customer's face captured at check-in and an exit photo captured at check-out, used as parking-session evidence.</li>
              </ul>
            </section>

            <section className="legal-section" id="use">
              <h2>2. How we use information</h2>
              <p>We use information to provide and improve SmartParking, including to:</p>
              <ul>
                <li>Create and manage bookings, parking tickets, check-in, check-out, and slot availability.</li>
                <li>Calculate parking fees, process payment status, and issue booking or service notifications.</li>
                <li>Verify identities, prevent duplicate or unauthorized parking sessions, and protect system security.</li>
                <li>Respond to support requests, investigate incidents, and resolve refunds or service exceptions.</li>
                <li>Maintain audit records, monitor performance, and comply with applicable operational or legal requirements.</li>
              </ul>
            </section>

            <section className="legal-section" id="sharing">
              <h2>3. How information is shared</h2>
              <p>
                We do not sell your personal information. We may share limited information with service providers that help operate SmartParking, such as payment, authentication, email, security verification, infrastructure, or technical support providers. We may also disclose information when required by law, to protect users and the service, or as part of a properly authorized business transfer.
              </p>
            </section>

            <section className="legal-section" id="retention">
              <h2>4. Retention and security</h2>
              <p>
                We retain information only for as long as reasonably needed for parking operations, transaction records, security, dispute handling, and applicable legal obligations. Gate face and exit photos are automatically deleted after the configured retention period (default 30 days). We use administrative and technical safeguards designed to protect information; however, no online service can guarantee absolute security.
              </p>
            </section>

            <section className="legal-section" id="choices">
              <h2>5. Your choices</h2>
              <p>
                You may request access to or correction of your account information, ask about deletion where applicable, or raise a privacy concern using the contact details below. Some records may need to be retained for completed transactions, safety, fraud prevention, or legal obligations.
              </p>
            </section>

            <section className="legal-section" id="updates">
              <h2>6. Updates to this policy</h2>
              <p>
                We may update this policy when SmartParking features, service providers, or legal requirements change. The revised version will be posted on this page with a new “Last updated” date.
              </p>
            </section>

            <section className="legal-section" id="contact">
              <h2>7. Contact us</h2>
              <p>
                For privacy questions or requests, contact SmartParking at <a href="tel:0813583888">0813 583 888</a> or visit us at E2a-7 D1 Street, High-Tech Park, Thu Duc, Ho Chi Minh City.
              </p>
            </section>
          </article>
        </div>
      </main>

      {/* ── Footer ─────────────────────────────────────────────────────── */}
      <footer className="legal-footer">
        <div>&copy; SmartParking - Built for people's convenience, time, and space.</div>
        <nav className="legal-footer-links" aria-label="Legal information">
          <Link to="/privacy-policy" aria-current="page">Privacy Policy</Link>
          <span aria-hidden="true">&bull;</span>
          <Link to="/terms-of-service">Terms of Service</Link>
          <span aria-hidden="true">&bull;</span>
          <Link to="/customer/feedback">Feedback</Link>
        </nav>
      </footer>
    </div>
  )
}

