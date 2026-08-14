import { useState, useEffect, useCallback } from 'react'
import type { SystemNotification } from '../pages/admin/facility/types'

interface NotificationsResponse {
  success: boolean
  unreadCount: number
  data: SystemNotification[]
}

/**
 * Custom React hook managing real-time system notifications.
 * Auto-polls every 30 seconds and provides instant mark-read actions.
 */
export function useNotifications() {
  const [notifications, setNotifications] = useState<SystemNotification[]>([])
  const [unreadCount, setUnreadCount] = useState<number>(0)
  const [loading, setLoading] = useState<boolean>(false)

  const fetchNotifications = useCallback(async () => {
    try {
      setLoading(true)
      const res = await fetch('/api/v1/notifications?limit=30', {
        headers: { 'Accept': 'application/json' },
      })
      if (!res.ok) return
      const data: NotificationsResponse = await res.json()
      if (data.success) {
        setNotifications(data.data || [])
        setUnreadCount(data.unreadCount || 0)
      }
    } catch {
      // Silently catch background polling errors
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    fetchNotifications()
    const timer = setInterval(fetchNotifications, 30000)
    return () => clearInterval(timer)
  }, [fetchNotifications])

  const markAsRead = async (notificationId: number) => {
    try {
      // Optimistic update
      setNotifications(prev =>
        prev.map(n => (n.notificationId === notificationId ? { ...n, isRead: true } : n))
      )
      setUnreadCount(prev => Math.max(0, prev - 1))

      await fetch(`/api/v1/notifications?action=mark-read&id=${notificationId}`, {
        method: 'POST',
      })
    } catch {
      // Revert if error
      fetchNotifications()
    }
  }

  const markAllAsRead = async () => {
    try {
      setNotifications(prev => prev.map(n => ({ ...n, isRead: true })))
      setUnreadCount(0)
      await fetch('/api/v1/notifications?action=mark-all-read', { method: 'POST' })
    } catch {
      fetchNotifications()
    }
  }

  return {
    notifications,
    unreadCount,
    loading,
    refresh: fetchNotifications,
    markAsRead,
    markAllAsRead,
  }
}
