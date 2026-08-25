import { useAuth } from '../../hooks/useAuth'
import { AdminLayout, Alert } from './adminShared'
import useMonthlyPassAdmin from '../../hooks/useMonthlyPassAdmin'
import MonthlyPassSummaryCards from './monthly-passes/MonthlyPassSummaryCards'
import PassesTable from './monthly-passes/PassesTable'
import PlansTable from './monthly-passes/PlansTable'
import IssuePassModal from './monthly-passes/IssuePassModal'
import PlanFormModal from './monthly-passes/PlanFormModal'

/**
 * AdminMonthlyPassesPage — Comprehensive administrative portal for managing
 * recurring parking subscriptions. Orchestrates summary cards, filterable
 * pass/plan tables, and modal forms via dedicated sub-components.
 */
export default function AdminMonthlyPassesPage() {
  const { role } = useAuth()
  const isAdmin = role === 'admin'
  const isManager = role === 'manager'

  const {
    activeTab, setActiveTab,
    plans, loading, alertMsg, loadData,
    searchTerm, setSearchTerm,
    statusFilter, setStatusFilter,
    vehicleTypeFilter, setVehicleTypeFilter,
    paymentMethodFilter, setPaymentMethodFilter,
    startDateFilter, setStartDateFilter,
    endDateFilter, setEndDateFilter,
    minPriceFilter, setMinPriceFilter,
    maxPriceFilter, setMaxPriceFilter,
    page, setPage,
    pageSize, setPageSize,
    total, totalPages,
    processingId,
    handleDeactivate,
    issueModalOpen, setIssueModalOpen, issuePlans,
    issueIdentifier, setIssueIdentifier,
    issuePlanId, setIssuePlanId,
    issuePlate, setIssuePlate,
    issuePayment, setIssuePayment,
    issueSubmitting, issueFormError,
    openIssueModal, handleIssueSubmit,
    planModalOpen, setPlanModalOpen, editingPlan,
    planName, setPlanName,
    planDesc, setPlanDesc,
    planPrice, setPlanPrice,
    planVehicleType, setPlanVehicleType,
    planSubmitting, planFormError,
    openPlanModal, handleSavePlan,
    handleTogglePlanStatus,
    vehicleTypes,
    filteredPasses, activeCount, totalRevenue, totalRecords,
  } = useMonthlyPassAdmin()

  const pageActions = (
    <div className="d-flex align-items-center gap-2">
      {isAdmin && activeTab === 'plans' && (
        <button
          type="button"
          onClick={() => openPlanModal(null)}
          className="btn btn-primary btn-sm rounded-pill px-3 py-2 fw-semibold shadow-sm d-flex align-items-center gap-2"
        >
          <i className="bi bi-plus-circle-fill"></i>
          <span>Create New Plan Tier</span>
        </button>
      )}
      {(isManager || isAdmin) && (
        <button
          type="button"
          onClick={openIssueModal}
          className="btn btn-outline-success btn-sm rounded-pill px-3 py-2 fw-semibold shadow-sm d-flex align-items-center gap-2"
          aria-label="Directly issue a monthly pass to a vehicle"
        >
          <i className="bi bi-person-badge-fill"></i>
          <span>Issue Direct Pass</span>
        </button>
      )}
    </div>
  )

  return (
    <AdminLayout>
      <div className="container-fluid px-0 pb-4 sp-monthly-page">
        {/* ── Page header + tab switcher ───────────────────────────────── */}
        <div className="sp-account-safe-header sp-monthly-page-header">
          <div className="sp-monthly-heading">
            <h1 className="h3 mb-1 fw-bold text-dark">Monthly Subscriptions & Plan Tier Management</h1>
            <p className="text-muted small mb-0">
              Oversee customer recurring billing, plate associations, direct issuances, and tariff tier definitions.
            </p>
          </div>
          <div className="sp-monthly-controls">
            <div className="sp-monthly-tabs" role="tablist" aria-label="Monthly pass management views">
              <button
                type="button"
                className={`btn btn-sm px-4 rounded-pill fw-semibold ${activeTab === 'passes' ? 'btn-dark' : 'btn-light text-secondary'}`}
                onClick={() => setActiveTab('passes')}
                role="tab"
                aria-selected={activeTab === 'passes'}
              >
                <i className="bi bi-card-checklist me-2"></i>Issued Subscriptions
              </button>
              <button
                type="button"
                className={`btn btn-sm px-4 rounded-pill fw-semibold ${activeTab === 'plans' ? 'btn-dark' : 'btn-light text-secondary'}`}
                onClick={() => setActiveTab('plans')}
                role="tab"
                aria-selected={activeTab === 'plans'}
              >
                <i className="bi bi-tags-fill me-2"></i>Pricing & Plan Tiers
              </button>
            </div>
            <div className="sp-monthly-actions">{pageActions}</div>
          </div>
        </div>

        {/* ── Alert banner ─────────────────────────────────────────────── */}
        {alertMsg.message && (
          <div className="mb-4">
            <Alert message={alertMsg.message} type={alertMsg.type} />
          </div>
        )}

        {/* ── Tab content ──────────────────────────────────────────────── */}
        {activeTab === 'passes' ? (
          <>
            <MonthlyPassSummaryCards
              activeCount={activeCount}
              totalRevenue={totalRevenue}
              totalRecords={totalRecords}
            />
            <PassesTable
              passes={filteredPasses}
              loading={loading}
              searchTerm={searchTerm}
              statusFilter={statusFilter}
              vehicleTypeFilter={vehicleTypeFilter}
              paymentMethodFilter={paymentMethodFilter}
              startDateFilter={startDateFilter}
              endDateFilter={endDateFilter}
              minPriceFilter={minPriceFilter}
              maxPriceFilter={maxPriceFilter}
              page={page}
              pageSize={pageSize}
              total={total}
              totalPages={totalPages}
              processingId={processingId}
              onSearchChange={setSearchTerm}
              onFilterChange={setStatusFilter}
              onVehicleTypeFilterChange={setVehicleTypeFilter}
              onPaymentMethodFilterChange={setPaymentMethodFilter}
              onStartDateFilterChange={setStartDateFilter}
              onEndDateFilterChange={setEndDateFilter}
              onMinPriceFilterChange={setMinPriceFilter}
              onMaxPriceFilterChange={setMaxPriceFilter}
              onPageChange={setPage}
              onPageSizeChange={setPageSize}
              onRefresh={() => loadData(true)}
              onDeactivate={handleDeactivate}
            />
          </>
        ) : (
          <PlansTable
            plans={plans}
            loading={loading}
            isAdmin={isAdmin}
            onRefresh={() => loadData(true)}
            onEdit={openPlanModal}
            onToggleStatus={handleTogglePlanStatus}
          />
        )}

        {/* ── Modals ───────────────────────────────────────────────────── */}
        <IssuePassModal
          open={issueModalOpen}
          plans={issuePlans}
          identifier={issueIdentifier}
          planId={issuePlanId}
          plate={issuePlate}
          payment={issuePayment}
          submitting={issueSubmitting}
          formError={issueFormError}
          onClose={() => setIssueModalOpen(false)}
          onSubmit={handleIssueSubmit}
          onIdentifierChange={setIssueIdentifier}
          onPlanChange={setIssuePlanId}
          onPlateChange={setIssuePlate}
          onPaymentChange={setIssuePayment}
        />

        <PlanFormModal
          open={planModalOpen}
          editingPlan={editingPlan}
          vehicleTypes={vehicleTypes}
          name={planName}
          desc={planDesc}
          price={planPrice}
          vehicleTypeId={planVehicleType}
          submitting={planSubmitting}
          formError={planFormError}
          onClose={() => setPlanModalOpen(false)}
          onSubmit={handleSavePlan}
          onNameChange={setPlanName}
          onDescChange={setPlanDesc}
          onPriceChange={setPlanPrice}
          onVehicleTypeChange={setPlanVehicleType}
        />
      </div>
    </AdminLayout>
  )
}
