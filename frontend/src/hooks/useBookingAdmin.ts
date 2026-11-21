import { useCallback, useEffect, useMemo, useState } from 'react'
import { requestJson } from '../pages/admin/adminApi'
import { ENDPOINTS } from '../api/endpoints'
import {
  getBookingStatusText,
  toDateTimeLocalValue,
  toBookingApiDateTime,
  DEFAULT_BOOKING_FILTERS,
  type BookingFilters,
} from '../utils/bookingAdminUtils'
import type { Booking, Slot, AlertState, CheckoutResult } from '../types/bookingAdmin'

const ROWS_PER_PAGE = 10

/**
 * useBookingAdmin — Consolidates all state, API calls, filtering, pagination,
 * selection, modal orchestration, and action handlers for the admin bookings view.
 */
export default function useBookingAdmin() {
  // ── Repository ──────────────────────────────────────────────────────
  const [bookings, setBookings] = useState<Booking[]>([])
  const [alert, setAlert] = useState<AlertState>({ message: '', type: 'success' })

  // ── Search & Filter ─────────────────────────────────────────────────
  const [searchType, setSearchType] = useState('plate')
  const [searchText, setSearchText] = useState('')
  const [filters, setFilters] = useState<BookingFilters>(DEFAULT_BOOKING_FILTERS)
  const resetFilters = useCallback(() => {
    setFilters(DEFAULT_BOOKING_FILTERS)
    setSortKey('bookingId')
    setSortDir('desc')
  }, [])

  // ── Pagination & Selection ───────────────────────────────────────────
  const [currentPage, setCurrentPage] = useState(1)
  const [selectedIds, setSelectedIds] = useState<Set<number>>(new Set())
  const [expandedRowId, setExpandedRowId] = useState<number | null>(null)

  // ── Cancel modal ────────────────────────────────────────────────────
  const [cancelModalOpen, setCancelModalOpen] = useState(false)
  const [cancelIds, setCancelIds] = useState<number[]>([])
  const [cancelReason, setCancelReason] = useState('')
  const [cancelError, setCancelError] = useState('')

  // ── Edit modal ──────────────────────────────────────────────────────
  const [editModalOpen, setEditModalOpen] = useState(false)
  const [editingBooking, setEditingBooking] = useState<Booking | null>(null)
  const [editSlotId, setEditSlotId] = useState('')
  const [editCustomerName, setEditCustomerName] = useState('')
  const [editCustomerEmail, setEditCustomerEmail] = useState('')
  const [editTargetTime, setEditTargetTime] = useState('')
  const [editDepartureTime, setEditDepartureTime] = useState('')
  const [editReason, setEditReason] = useState('')
  const [editError, setEditError] = useState('')
  const [availableSlots, setAvailableSlots] = useState<Slot[]>([])

  // ── Checkout payment modal ───────────────────────────────────────────
  const [checkoutPaymentBooking, setCheckoutPaymentBooking] = useState<Booking | null>(null)
  const [checkoutResult, setCheckoutResult] = useState<CheckoutResult | null>(null)

  // ── Global submitting lock ───────────────────────────────────────────
  const [submitting, setSubmitting] = useState(false)

  // ── Alert auto-dismiss ───────────────────────────────────────────────
  const showAlert = useCallback((message: string, type: AlertState['type']) => setAlert({ message, type }), [])

  useEffect(() => {
    if (!alert.message) return
    const timer = window.setTimeout(() => setAlert(v => ({ ...v, message: '' })), 5000)
    return () => window.clearTimeout(timer)
  }, [alert.message])

  // ── Data fetching ────────────────────────────────────────────────────
  const fetchBookings = useCallback(async () => {
    try {
      const data = await requestJson<any>(ENDPOINTS.bookings.root)
      const rawList: Booking[] = Array.isArray(data)
        ? data
        : (Array.isArray(data?.bookings) ? data.bookings : [])

      rawList.sort((a, b) => {
        const timeA = a?.targetTime ? new Date(a.targetTime).getTime() : 0
        const timeB = b?.targetTime ? new Date(b.targetTime).getTime() : 0
        return (isNaN(timeB) ? 0 : timeB) - (isNaN(timeA) ? 0 : timeA)
      })

      const activeIds = new Set(rawList.map(b => b.bookingId))
      setSelectedIds(prev => {
        const next = new Set(prev)
        for (const id of next) if (!activeIds.has(id)) next.delete(id)
        return next
      })

      setBookings(rawList)
    } catch (err: any) {
      showAlert(err?.message || 'Unable to load reservations.', 'danger')
    }
  }, [showAlert])

  useEffect(() => {
    fetchBookings()
  }, [fetchBookings])

  // ── Filtering (Optimized lookup with pre-normalized filter criteria) ───────────────────
  const filteredBookings = useMemo(() => {
    const query = searchText.trim().toLowerCase()
    const targetVehType = (filters.vehicleType || '').toLowerCase()
    const targetPayment = (filters.paymentMethod || '').toLowerCase()
    const targetStatus = (filters.status || '').toLowerCase()
    const { dateFrom, dateTo } = filters

    return bookings.filter(b => {
      if (!b) return false

      // ── Filter box (vehicle type, payment, status, date range) ──
      if (targetVehType && (b.vehicleTypeName || '').toLowerCase() !== targetVehType) {
        return false
      }
      if (targetPayment && (b.paymentMethod || '').toLowerCase() !== targetPayment) {
        return false
      }
      if (targetStatus && getBookingStatusText(b).toLowerCase() !== targetStatus) {
        return false
      }
      const targetDate = b.targetTime ? b.targetTime.slice(0, 10) : ''
      if (dateFrom && targetDate < dateFrom) return false
      if (dateTo && targetDate > dateTo) return false

      // ── Search box ──
      if (!query) return true
      if (searchType === 'plate') return (b.licensePlate || '').toLowerCase().includes(query)
      if (searchType === 'name') {
        return (b.customerName || '').toLowerCase().includes(query) ||
               (b.customerEmail || '').toLowerCase().includes(query)
      }
      if (searchType === 'slot') return (b.slotCode || '').toLowerCase().includes(query)
      if (searchType === 'status') {
        return getBookingStatusText(b).toLowerCase().includes(query)
      }
      if (searchType === 'id') return String(b.bookingId).includes(query)
      if (searchType === 'vehicleType') return (b.vehicleTypeName || '').toLowerCase().includes(query)
      if (searchType === 'paymentMethod') return (b.paymentMethod || '').toLowerCase().includes(query)
      if (searchType === 'date') {
        const target = b.targetTime ? b.targetTime.slice(0, 10) : ''
        return target === query
      }
      return false
    })
  }, [searchType, searchText, bookings, filters])

  // ── Sorting ──────────────────────────────────────────────────────────
  const [sortKey, setSortKey] = useState('bookingId')
  const [sortDir, setSortDir] = useState<'asc' | 'desc'>('desc')

  const handleSort = (key: string) => {
    if (sortKey === key) {
      setSortDir(prev => (prev === 'asc' ? 'desc' : 'asc'))
    } else {
      setSortKey(key)
      setSortDir('asc')
    }
  }

  useEffect(() => {
    setCurrentPage(1)
  }, [searchType, searchText, filters, sortKey, sortDir])

  // ── Sorted Bookings ──────────────────────────────────────────────────
  const sortedBookings = useMemo(() => {
    return [...filteredBookings].sort((a: any, b: any) => {
      let valA: any = a[sortKey]
      let valB: any = b[sortKey]

      if (sortKey === 'status') {
        valA = getBookingStatusText(a)
        valB = getBookingStatusText(b)
      } else if (sortKey === 'totalAmount') {
        valA = a.totalAmount ?? a.originalAmount ?? 0
        valB = b.totalAmount ?? b.originalAmount ?? 0
      }

      if (valA == null && valB == null) return 0
      if (valA == null) return sortDir === 'asc' ? 1 : -1
      if (valB == null) return sortDir === 'asc' ? -1 : 1

      if (typeof valA === 'number' && typeof valB === 'number') {
        return sortDir === 'asc' ? valA - valB : valB - valA
      }

      if (valA instanceof Date && valB instanceof Date) {
        return sortDir === 'asc' ? valA.getTime() - valB.getTime() : valB.getTime() - valA.getTime()
      }

      const strA = String(valA).trim()
      const strB = String(valB).trim()

      const isDateA = !isNaN(Date.parse(strA)) && (strA.includes('-') || strA.includes('/') || strA.includes('T') || strA.includes(':'))
      const isDateB = !isNaN(Date.parse(strB)) && (strB.includes('-') || strB.includes('/') || strB.includes('T') || strB.includes(':'))
      if (isDateA && isDateB) {
        const timeA = new Date(strA).getTime()
        const timeB = new Date(strB).getTime()
        if (!isNaN(timeA) && !isNaN(timeB)) {
          return sortDir === 'asc' ? timeA - timeB : timeB - timeA
        }
      }

      return sortDir === 'asc'
        ? strA.toLowerCase().localeCompare(strB.toLowerCase(), undefined, { numeric: true, sensitivity: 'base' })
        : strB.toLowerCase().localeCompare(strA.toLowerCase(), undefined, { numeric: true, sensitivity: 'base' })
    })
  }, [filteredBookings, sortKey, sortDir])

  // ── Pagination ───────────────────────────────────────────────────────
  const filteredCount = filteredBookings.length
  const totalPages = Math.ceil(filteredBookings.length / ROWS_PER_PAGE)
  const paginatedBookings = sortedBookings.slice(
    (currentPage - 1) * ROWS_PER_PAGE,
    currentPage * ROWS_PER_PAGE,
  )
  const allSelectedInView = paginatedBookings.length > 0
    && paginatedBookings.every(b => selectedIds.has(b.bookingId))

  // ── Selection togglers ───────────────────────────────────────────────
  const toggleSelectAll = () => {
    if (allSelectedInView) {
      setSelectedIds(new Set())
    } else {
      const next = new Set<number>()
      filteredBookings.forEach(b => next.add(b.bookingId))
      setSelectedIds(next)
      setExpandedRowId(null)
    }
  }

  const toggleRowSelection = (id: number, e: React.ChangeEvent<HTMLInputElement>) => {
    e.stopPropagation()
    const next = new Set(selectedIds)
    if (next.has(id)) next.delete(id)
    else next.add(id)
    setSelectedIds(next)
    setExpandedRowId(null)
  }

  const toggleRowExpand = (id: number) => {
    if (selectedIds.size > 0) return
    setExpandedRowId(prev => prev === id ? null : id)
  }

  // ── Single action ────────────────────────────────────────────────────
  const executeAction = async (id: number, action: string, suppliedReason = '') => {
    if (action === 'checkout') {
      const booking = bookings.find(b => b.bookingId === id)
      if (booking && !booking.isMonthlyPass && booking.bookingType !== 'MONTHLY_PASS') {
        setCheckoutPaymentBooking(booking)
        return
      }
    }
    if (action === 'remove') {
      const targetBooking = bookings.find(b => b.bookingId === id)
      if (targetBooking) {
        const status = getBookingStatusText(targetBooking).toLowerCase()
        if (status !== 'completed' && status !== 'cancelled' && status !== 'canceled' && status !== 'expired') {
          showAlert('Only completed, cancelled, or expired reservations can be removed from active history view.', 'warning')
          return
        }
      }
    }
    setSubmitting(true)
    try {
      let method: 'POST' | 'DELETE' = 'POST'
      let url = ENDPOINTS.bookings.byId(id)
      let body: string | undefined

      if (action === 'checkin') {
        url = ENDPOINTS.bookings.checkIn(id)
      } else if (action === 'checkout') {
        url = ENDPOINTS.bookings.checkOut(id)
      } else if (action === 'approve') {
        url = ENDPOINTS.bookings.approve(id)
      } else if (action === 'cancel') {
        url = ENDPOINTS.bookings.cancel(id)
        body = new URLSearchParams({ reason: suppliedReason.trim() }).toString()
      } else {
        method = 'DELETE'
      }

      const res = await requestJson<any>(url, {
        method,
        headers: body ? { 'Content-Type': 'application/x-www-form-urlencoded' } : undefined,
        body,
      })

      if (action === 'cancel') {
        const emailMsg = res.emailSent
          ? 'The cancellation reason was emailed to the customer.'
          : 'The booking was cancelled, but the customer email could not be sent.'
        const refMsg = res.refundRequired
          ? `Refund exception #${res.refundExceptionId} was created for manager review.`
          : ''
        showAlert(
          `Booking cancelled successfully. ${refMsg} ${emailMsg}`,
          res.emailSent ? (res.refundRequired ? 'warning' : 'success') : 'warning',
        )
      } else if (action === 'checkout') {
        if (Number(res.penaltyAmount || 0) > 0) {
          showAlert(
            `Overstay detected. Penalty: ${Number(res.penaltyAmount).toLocaleString('vi-VN')} VND (${res.overstayMinutes} minutes late).`,
            'warning',
          )
        } else {
          showAlert('Vehicle successfully checked out!', 'success')
        }
      } else {
        showAlert(action === 'checkin' ? 'Vehicle successfully checked in!' : 'Action completed.', 'success')
      }

      setSelectedIds(prev => {
        const next = new Set(prev)
        next.delete(id)
        return next
      })
      fetchBookings()
    } catch (err: any) {
      showAlert(`Error: ${err.message || 'Request failed'}`, 'danger')
    } finally {
      setSubmitting(false)
    }
  }

  // ── Mass action ──────────────────────────────────────────────────────
  const handleMassAction = async (action: string) => {
    if (selectedIds.size === 0) return

    if (action === 'cancel') {
      setCancelIds(Array.from(selectedIds))
      setCancelReason('')
      setCancelError('')
      setCancelModalOpen(true)
      return
    }

    setSubmitting(true)
    let successCount = 0
    let lastError = ''

    for (const id of selectedIds) {
      try {
        let method: 'POST' | 'DELETE' = 'POST'
        let url = ENDPOINTS.bookings.byId(id)
        if (action === 'checkin') {
          url = ENDPOINTS.bookings.checkIn(id)
        } else if (action === 'checkout') {
          url = ENDPOINTS.bookings.checkOut(id)
        } else {
          method = 'DELETE'
        }

        await requestJson<any>(url, { method })
        successCount++
      } catch (err: any) {
        lastError = err.message
      }
    }

    if (successCount > 0) {
      showAlert(`Successfully processed ${successCount} bookings!`, 'success')
      setSelectedIds(new Set())
    }
    if (lastError) showAlert(`Some actions failed: ${lastError}`, 'warning')

    fetchBookings()
    setSubmitting(false)
  }

  const skippedCancelCount = useMemo(() => {
    return cancelIds.filter(id => {
      const b = bookings.find(item => item.bookingId === id)
      if (!b) return false
      const status = getBookingStatusText(b).toLowerCase()
      return status === 'occupied' || status === 'completed' || status === 'expired' || status === 'canceled'
    }).length
  }, [cancelIds, bookings])

  // ── Cancel submission ────────────────────────────────────────────────
  const submitCancel = async () => {
    const reason = cancelReason.trim()
    if (!reason) {
      setCancelError('Please enter a cancellation reason.')
      return
    }
    setSubmitting(true)
    setCancelError('')

    let successCount = 0
    let lastError = ''
    const eligibleIds = cancelIds.filter(id => {
      const b = bookings.find(item => item.bookingId === id)
      if (!b) return true
      const status = getBookingStatusText(b).toLowerCase()
      return status !== 'occupied' && status !== 'completed' && status !== 'expired' && status !== 'canceled'
    })

    if (eligibleIds.length === 0) {
      setCancelError('None of the selected reservations are eligible for cancellation.')
      setSubmitting(false)
      return
    }

    for (const id of eligibleIds) {
      try {
        await requestJson<any>(
          ENDPOINTS.bookings.cancel(id),
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: new URLSearchParams({ reason }).toString(),
          },
        )
        successCount++
        setSelectedIds(prev => {
          const next = new Set(prev)
          next.delete(id)
          return next
        })
      } catch (err: any) {
        lastError = err.message
      }
    }

    if (successCount > 0) showAlert(`Successfully cancelled ${successCount} booking(s).`, 'success')
    if (lastError) showAlert(`Failure on some cancellations: ${lastError}`, 'danger')

    setCancelModalOpen(false)
    fetchBookings()
    setSubmitting(false)
  }

  // ── Edit initiation ──────────────────────────────────────────────────
  const initiateEdit = async (booking: Booking) => {
    setEditingBooking(booking)
    setEditSlotId(booking.slotId ? String(booking.slotId) : '')
    setEditCustomerName(booking.customerName || '')
    setEditCustomerEmail(booking.customerEmail || '')
    setEditTargetTime(toDateTimeLocalValue(booking.targetTime))
    setEditDepartureTime(toDateTimeLocalValue(booking.departureTime))
    setEditReason('')
    setEditError('')
    setEditModalOpen(true)

    try {
      const slots = await requestJson<Slot[]>(ENDPOINTS.public.bookings.slots)
      const available = slots.filter(s => s.areaCode === booking.areaCode && s.status === 'Empty')
      const currentFromPool = booking.slotId ? slots.find(s => s.slotId === booking.slotId) : undefined
      const currentSlot = booking.slotId
        ? [{
            slotId: Number(booking.slotId),
            slotCode: booking.slotCode,
            areaCode: booking.areaCode || '',
            status: 'Current',
            floorName: currentFromPool?.floorName || '',
            buildingName: currentFromPool?.buildingName || '',
          }]
        : []
      setAvailableSlots([...currentSlot, ...available.filter(s => s.slotId !== booking.slotId)])
    } catch {
      setEditError('Could not load target slot pools.')
      setAvailableSlots(
        booking.slotId
          ? [{ slotId: Number(booking.slotId), slotCode: booking.slotCode, areaCode: booking.areaCode || '', status: 'Current' }]
          : [],
      )
    }
  }

  // ── Edit submission ──────────────────────────────────────────────────
  const submitEdit = async () => {
    if (!editingBooking) return
    if (!editSlotId) return setEditError('Please select a target parking slot.')
    if (!editCustomerName.trim()) return setEditError('Customer name is required.')
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(editCustomerEmail.trim())) return setEditError('Customer email is invalid.')
    if (!editTargetTime || !editDepartureTime) return setEditError('Arrival and departure date/time are required.')
    if (new Date(editDepartureTime) <= new Date(editTargetTime)) {
      return setEditError('Departure must be after the arrival date and time.')
    }
    const reason = editReason.trim()
    if (!reason) return setEditError('A reason is required for editing a booking.')

    setSubmitting(true)
    setEditError('')

    // Verify slot availability in real-time if the slot assignment is being modified
    if (editSlotId !== String(editingBooking.slotId)) {
      try {
        const liveSlots = await requestJson<Slot[]>(ENDPOINTS.public.bookings.slots)
        const targetSlot = liveSlots.find(s => String(s.slotId) === String(editSlotId))
        if (!targetSlot || targetSlot.status !== 'Empty') {
          setEditError(`Slot ${targetSlot?.slotCode || editSlotId} is no longer available. Please select another slot.`)
          setSubmitting(false)
          return
        }
      } catch {
        // Continue to server-side atomic validation if live lookup fails
      }
    }

    try {
      const body = new URLSearchParams()
      body.append('bookingId', String(editingBooking.bookingId))
      body.append('customerName', editCustomerName.trim())
      body.append('customerEmail', editCustomerEmail.trim())
      body.append('licensePlate', editingBooking.licensePlate)
      body.append('vehicleType', editingBooking.vehicleTypeId || '1')
      body.append('slotId', editSlotId)
      body.append('targetTime', toBookingApiDateTime(editTargetTime))
      body.append('departureTime', toBookingApiDateTime(editDepartureTime))
      body.append('reason', reason)

      await requestJson(ENDPOINTS.bookings.byId(editingBooking.bookingId), {
        method: 'PUT',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString(),
      })

      showAlert('Booking modified successfully.', 'success')
      setEditModalOpen(false)
      fetchBookings()
    } catch (err: any) {
      setEditError(err.message || 'Error editing booking.')
    } finally {
      setSubmitting(false)
    }
  }

  // ── Single-cancel shortcut (opens modal for one booking) ─────────────
  const openSingleCancel = (id: number) => {
    setCancelIds([id])
    setCancelReason('')
    setCancelModalOpen(true)
  }

  // ── Cash checkout payment confirmation ───────────────────────────────
  const closeCheckoutPaymentModal = () => {
    if (submitting) return
    setCheckoutPaymentBooking(null)
  }

  const closeCheckoutResult = () => setCheckoutResult(null)

  const confirmCheckoutPayment = async (paymentDecision: 'paid' | 'unpaid') => {
    const booking = checkoutPaymentBooking
    if (!booking) return
    setSubmitting(true)
    try {
      const body = new URLSearchParams()
      body.append('bookingId', String(booking.bookingId))
      body.append('paymentDecision', paymentDecision)

      const res = await requestJson<any>(ENDPOINTS.bookings.checkOut(booking.bookingId), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString(),
      })

      if (res.debtCreated) {
        setCheckoutResult({
          tone: 'warning',
          message: `Vehicle checked out with ${Number(res.amount || res.penaltyAmount || 0).toLocaleString('vi-VN')} VND unpaid. Debt #${res.debtId ?? '-'} and a financial blacklist restriction were created immediately.`,
        })
      } else if (Number(res.penaltyAmount || 0) > 0) {
        setCheckoutResult({
          tone: 'warning',
          message: `Overstay detected. Penalty: ${Number(res.penaltyAmount).toLocaleString('vi-VN')} VND (${res.overstayMinutes} minutes late).`,
        })
      } else {
        setCheckoutResult({ tone: 'success', message: 'Vehicle successfully checked out!' })
      }
      setCheckoutPaymentBooking(null)
      fetchBookings()
    } catch (err: any) {
      setCheckoutResult({ tone: 'danger', message: err.message || 'Request failed' })
      setCheckoutPaymentBooking(null)
    } finally {
      setSubmitting(false)
    }
  }

  // ── Return ───────────────────────────────────────────────────────────
  return {
    // Data
    bookings, alert,
    // Search
    searchType, setSearchType, searchText, setSearchText,
    // Filters
    filters, setFilters, resetFilters,
    // Pagination
    currentPage, setCurrentPage, totalPages,
    paginatedBookings, allSelectedInView, filteredCount,
    // Selection
    selectedIds, expandedRowId,
    toggleSelectAll, toggleRowSelection, toggleRowExpand,
    // Actions
    executeAction, handleMassAction, fetchBookings,
    // Cancel modal
    cancelModalOpen, setCancelModalOpen, cancelIds, cancelReason, cancelError,
    setCancelReason, submitCancel, openSingleCancel, skippedCancelCount,
    // Edit modal
    editModalOpen, setEditModalOpen, editingBooking,
    editSlotId, setEditSlotId,
    editCustomerName, setEditCustomerName,
    editCustomerEmail, setEditCustomerEmail,
    editTargetTime, setEditTargetTime,
    editDepartureTime, setEditDepartureTime,
    editReason, setEditReason,
    editError,
    availableSlots,
    initiateEdit, submitEdit,
    // Checkout payment modal
    checkoutPaymentBooking, closeCheckoutPaymentModal, confirmCheckoutPayment,
    checkoutResult, closeCheckoutResult,
    // Sorting
    sortKey, sortDir, handleSort,
    // Global
    submitting,
  }
}
