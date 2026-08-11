import PageHeader from '../../components/PageHeader'
import QrScanner from '../../components/QrScanner'
import { AdminLayout } from '../admin/adminShared'

/* ── Main Component ───────────────────────── */

// Renders the dedicated staff QR scanner page for managing vehicle entry and exit scanning.
export default function QrScannerPage() {
  /* ── Render ───────────────────────── */

  return (
    <AdminLayout>
        {/* Renders the page header and a dashboard action button */}
        <PageHeader
          title="QR Check-in / Check-out"
          description="Staff scanner"
        />

        {/* ── QR Scanner Component ───────────────────────── */}
        {/* Mounts the core QR Code Scanner Tool for processing check-ins and check-outs */}
        <QrScanner />
    </AdminLayout>
  )
}
