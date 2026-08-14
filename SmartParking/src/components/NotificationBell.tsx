import { useState, useRef, useEffect } from 'react'
import { useNotifications } from '../hooks/useNotifications'

/**
 * Format relative time (e.g. "2m ago", "1h ago", "yesterday")
 */
function formatTimeAgo(isoString: string): string {
  try {
    const d = new Date(isoString)
    const now = new Date()
    const diffSec = Math.floor((now.getTime() - d.getTime()) / 1000)
    if (diffSec < 60) return 'Just now'
    const diffMin = Math.floor(diffSec / 60)
    if (diffMin < 60) return `${diffMin}m ago`
    const diffHr = Math.floor(diffMin / 60)
    if (diffHr < 24) return `${diffHr}h ago`
    const diffDays = Math.floor(diffHr / 24)
    if (diffDays === 1) return 'Yesterday'
    return `${diffDays}d ago`
  } catch {
    return ''
  }
}

function getEventIcon(eventType: string) {
  switch (eventType?.toUpperCase()) {
    case 'FACILITY_STATUS_CHANGE':
    case 'FACILITY_CREATED':
      return { icon: 'bi-building-gear', color: 'text-primary' }
    case 'CUSTOMER_ISSUE':
      return { icon: 'bi-exclamation-triangle-fill', color: 'text-warning' }
    case 'OVERSTAY_ALERT':
      return { icon: 'bi-clock-history', color: 'text-danger' }
    default:
      return { icon: 'bi-bell-fill', color: 'text-info' }
  }
}

/**
 * Global Notification Bell component with live unread counter and interactive dropdown panel.
 */
export default function NotificationBell() {
  const { notifications, unreadCount, markAsRead, markAllAsRead, refresh } = useNotifications()
  const [isOpen, setIsOpen] = useState(false)
  const dropdownRef = useRef<HTMLDivElement>(null)

  // Close on outside click
  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClickOutside)
    return () => document.removeEventListener('mousedown', handleClickOutside)
  }, [])

  return (
    <div className="position-relative" ref={dropdownRef}>
      <button
        className="btn btn-light position-relative rounded-circle p-2 d-flex align-items-center justify-content-center shadow-sm"
        style={{ width: '38px', height: '38px' }}
        onClick={() => setIsOpen(prev => !prev)}
        title="Notifications"
      >
        <i className="bi bi-bell fs-6 text-secondary"></i>
        {unreadCount > 0 && (
          <span
            className="position-absolute top-0 start-100 translate-middle badge rounded-pill bg-danger"
            style={{ fontSize: '0.65rem' }}
          >
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </button>

      {isOpen && (
        <div
          className="position-absolute bg-white rounded-3 shadow-lg border mt-2 end-0"
          style={{ width: '340px', maxWidth: '90vw', zIndex: 1060 }}
        >
          {/* Header */}
          <div className="p-3 border-bottom d-flex justify-content-between align-items-center">
            <div className="d-flex align-items-center gap-2">
              <i className="bi bi-bell-fill text-primary"></i>
              <span className="fw-bold">Notifications</span>
              {unreadCount > 0 && (
                <span className="badge bg-danger-subtle text-danger">{unreadCount} new</span>
              )}
            </div>
            <div className="d-flex gap-2">
              {unreadCount > 0 && (
                <button
                  className="btn btn-link btn-sm p-0 text-decoration-none text-muted"
                  style={{ fontSize: '0.75rem' }}
                  onClick={() => void markAllAsRead()}
                >
                  Mark all read
                </button>
              )}
              <button
                className="btn btn-link btn-sm p-0 text-decoration-none text-muted"
                style={{ fontSize: '0.75rem' }}
                onClick={() => void refresh()}
                title="Refresh"
              >
                <i className="bi bi-arrow-clockwise"></i>
              </button>
            </div>
          </div>

          {/* List */}
          <div style={{ maxHeight: '380px', overflowY: 'auto' }}>
            {notifications.length === 0 ? (
              <div className="p-4 text-center text-muted">
                <i className="bi bi-bell-slash fs-3 d-block mb-1 opacity-50"></i>
                <span className="small">No notifications at this time</span>
              </div>
            ) : (
              notifications.map(n => {
                const { icon, color } = getEventIcon(n.eventType)
                return (
                  <div
                    key={n.notificationId}
                    className={`p-3 border-bottom transition-all d-flex gap-2.5 ${
                      !n.isRead ? 'bg-light bg-opacity-75' : 'bg-white'
                    }`}
                    style={{ cursor: 'pointer' }}
                    onClick={() => {
                      if (!n.isRead) void markAsRead(n.notificationId)
                    }}
                  >
                    <div className="pt-0.5">
                      <i className={`bi ${icon} ${color} fs-5`}></i>
                    </div>
                    <div className="flex-grow-1" style={{ minWidth: 0 }}>
                      <div className="d-flex justify-content-between align-items-start gap-1">
                        <span className={`small mb-1 ${!n.isRead ? 'fw-bold text-dark' : 'text-secondary'}`}>
                          {n.title}
                        </span>
                        {!n.isRead && (
                          <span
                            className="badge rounded-circle bg-primary p-1 mt-1"
                            style={{ width: '6px', height: '6px' }}
                          ></span>
                        )}
                      </div>
                      {n.body && (
                        <p className="text-muted mb-1" style={{ fontSize: '0.75rem', lineHeight: '1.3' }}>
                          {n.body}
                        </p>
                      )}
                      <div className="text-muted" style={{ fontSize: '0.7rem' }}>
                        {formatTimeAgo(n.createdAt)}
                      </div>
                    </div>
                  </div>
                )
              })
            )}
          </div>
        </div>
      )}
    </div>
  )
}
