import { AdminLayout, Alert } from './adminShared'
import useBookingAdmin from '../../hooks/useBookingAdmin'
import BookingSearchBar from './bookings/BookingSearchBar'
import BookingFilterBar from './bookings/BookingFilterBar'
import BookingStatusTabs from './bookings/BookingStatusTabs'
import BookingsTable from './bookings/BookingsTable'
import MassActionBar from './bookings/MassActionBar'
import CancelBookingModal from './bookings/CancelBookingModal'
import EditBookingModal from './bookings/EditBookingModal'
import CheckoutPaymentModal from './bookings/CheckoutPaymentModal'
import CheckoutResultModal from './bookings/CheckoutResultModal'

/**
 * AdminBookingPage — Administrative booking dashboard.
 * Orchestrates search, filterable table, inline row actions,
 * bulk operations, and modal forms via dedicated sub-components.
 */
export default function AdminBookingPage() {
  const {
    alert,
    searchType, setSearchType, searchText, setSearchText,
    filters, setFilters, resetFilters,
    currentPage, setCurrentPage, totalPages,
    paginatedBookings, allSelectedInView, filteredCount,
    selectedIds, expandedRowId,
    toggleSelectAll, toggleRowSelection, toggleRowExpand,
    executeAction, handleMassAction, fetchBookings,
    cancelModalOpen, setCancelModalOpen, cancelIds, cancelReason, cancelError,
    setCancelReason, submitCancel, openSingleCancel, skippedCancelCount,
    editModalOpen, setEditModalOpen, editingBooking,
    editSlotId, setEditSlotId,
    editCustomerName, setEditCustomerName,
    editCustomerEmail, setEditCustomerEmail,
    editTargetTime, setEditTargetTime,
    editDepartureTime, setEditDepartureTime,
    editReason, setEditReason,
    editError,
    availableSlots,
    checkoutPaymentBooking, closeCheckoutPaymentModal, confirmCheckoutPayment,
    checkoutResult, closeCheckoutResult,
    initiateEdit, submitEdit,
    sortKey, sortDir, handleSort,
    submitting,
  } = useBookingAdmin()

  const headerAction = (
    <a
      href="/customer/entry"
      target="_blank"
      rel="noreferrer"
      className="btn btn-sm text-white fw-semibold"
      style={{ backgroundColor: '#0f766e' }}
    >
      <i className="bi bi-box-arrow-up-right me-1" /> Customer Portal
    </a>
  )

  return (
    <AdminLayout>
      <div className="d-flex flex-column gap-4 h-100 position-relative pb-5">
        {/* ── Header + search ────────────────────────────────────────── */}
        <header className="d-flex justify-content-between align-items-center flex-wrap gap-3 sp-account-safe-header">
          <div>
            <h1 className="h3 fw-bold text-dark m-0">Bookings</h1>
            <p className="small text-muted m-0">Manage customer reservations and check-ins</p>
          </div>
          <div className="d-flex align-items-center flex-wrap justify-content-end gap-2">
            <BookingSearchBar
              searchType={searchType}
              searchText={searchText}
              onSearchTypeChange={setSearchType}
              onSearchTextChange={setSearchText}
              onRefresh={() => {
                resetFilters()
                fetchBookings()
              }}
            />
            {headerAction}
          </div>
        </header>

        {/* ── Alert ──────────────────────────────────────────────────── */}
        <Alert message={alert.message} type={alert.type} />

        {/* ── Filter panel ───────────────────────────────────────────── */}
        <BookingFilterBar
          filters={filters}
          onChange={setFilters}
        />

        {/* ── Status tabs ────────────────────────────────────────────── */}
        <BookingStatusTabs
          active={filters.status}
          count={filteredCount}
          onChange={status => setFilters({ ...filters, status })}
        />

        {/* ── Table ──────────────────────────────────────────────────── */}
        <BookingsTable
          paginatedBookings={paginatedBookings}
          allSelectedInView={allSelectedInView}
          selectedIds={selectedIds}
          expandedRowId={expandedRowId}
          submitting={submitting}
          currentPage={currentPage}
          totalPages={totalPages}
          sortKey={sortKey}
          sortDir={sortDir}
          onSort={handleSort}
          onToggleSelectAll={toggleSelectAll}
          onToggleRowSelection={toggleRowSelection}
          onToggleRowExpand={toggleRowExpand}
          onExecuteAction={executeAction}
          onInitiateEdit={initiateEdit}
          onOpenSingleCancel={openSingleCancel}
          onPageChange={setCurrentPage}
        />
      </div>

      {/* ── Mass action bar ──────────────────────────────────────────── */}
      <MassActionBar
        selectedCount={selectedIds.size}
        submitting={submitting}
        onCheckIn={() => handleMassAction('checkin')}
        onCheckOut={() => handleMassAction('checkout')}
        onCancel={() => handleMassAction('cancel')}
        onRemove={() => handleMassAction('remove')}
      />

      {/* ── Cancel modal ─────────────────────────────────────────────── */}
      <CancelBookingModal
        open={cancelModalOpen}
        count={cancelIds.length}
        skippedCount={skippedCancelCount}
        reason={cancelReason}
        error={cancelError}
        submitting={submitting}
        onClose={() => setCancelModalOpen(false)}
        onReasonChange={setCancelReason}
        onSubmit={submitCancel}
      />

      {/* ── Edit modal ───────────────────────────────────────────────── */}
      <EditBookingModal
        open={editModalOpen}
        booking={editingBooking}
        customerName={editCustomerName}
        customerEmail={editCustomerEmail}
        targetTime={editTargetTime}
        departureTime={editDepartureTime}
        slotId={editSlotId}
        availableSlots={availableSlots}
        reason={editReason}
        error={editError}
        submitting={submitting}
        onClose={() => setEditModalOpen(false)}
        onCustomerNameChange={setEditCustomerName}
        onCustomerEmailChange={setEditCustomerEmail}
        onTargetTimeChange={setEditTargetTime}
        onDepartureTimeChange={setEditDepartureTime}
        onSlotChange={setEditSlotId}
        onReasonChange={setEditReason}
        onSubmit={submitEdit}
      />

      {/* ── Checkout payment modal ──────────────────────────────────── */}
      <CheckoutPaymentModal
        open={!!checkoutPaymentBooking}
        booking={checkoutPaymentBooking}
        submitting={submitting}
        onClose={closeCheckoutPaymentModal}
        onConfirmCash={() => void confirmCheckoutPayment('paid')}
        onConfirmUnpaid={() => void confirmCheckoutPayment('unpaid')}
      />

      {/* ── Checkout result modal ────────────────────────────────────── */}
      <CheckoutResultModal
        result={checkoutResult}
        onClose={closeCheckoutResult}
      />
    </AdminLayout>
  )
}
