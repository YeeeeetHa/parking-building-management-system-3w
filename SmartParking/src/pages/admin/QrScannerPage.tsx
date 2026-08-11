import { Link } from 'react-router-dom'
import PageHeader from '../../components/PageHeader'
import QrScanner from '../../components/QrScanner'
import { AdminLayout } from './adminShared'

/* ── Component Definition ───────────────────────── */

// Renders the admin QR code scanner page wrapping the shared QR scanner component
export default function AdminQrScannerPage() {

  /* ── Render ───────────────────────── */

  // Renders the admin layout containing the page header and the scanner component
  return (
    <AdminLayout>
      <PageHeader
        title="QR Check-in / Check-out"
        description="Admin scanner"
        action={
          <Link to="/admin/dashboard" className="btn btn-outline-secondary fw-bold">
            Dashboard
          </Link>
        }
      />

      <QrScanner />
    </AdminLayout>
  )
}
