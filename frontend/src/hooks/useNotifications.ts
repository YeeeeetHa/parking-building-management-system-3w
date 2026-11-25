import { useState, useEffect, useCallback } from 'react'
import { getAuthToken, requestJson } from '../pages/admin/adminApi'
import { ENDPOINTS } from '../api/endpoints'

export interface SystemNotification {
  notificationId: number
  eventType: string
  title: string
  body?: string
  targetRole?: string
  entityType?: string | null
  entityId?: number | null
  createdAt: string
  isRead: boolean
}

interface NotificationsResponse {
  success: boolean
  unreadCount: number
  data: SystemNotification[]
}

/**
 * Custom React hook managing real-time system notifications for the signed-in staff user.
 * Auto-polls every 30 seconds and provides instant mark-read actions.
 */
export function useNotifications() {
  const [notifications, setNotifications] = useState<SystemNotification[]>([])
  const [unreadCount, setUnreadCount] = useState<number>(0)
  const [loading, setLoading] = useState<boolean>(false)

  const fetchNotifications = useCallback(async () => {
    if (!getAuthToken()) return
    try {
      setLoading(true)
      const data = await requestJson<NotificationsResponse>(`${ENDPOINTS.me.notifications}?limit=30`, {
        headers: { 'Accept': 'application/json' },
      })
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
    void fetchNotifications()
    const timer = setInterval(() => { void fetchNotifications() }, 30000)
    return () => clearInterval(timer)
  }, [fetchNotifications])

  const markAsRead = async (notificationId: number) => {
    if (!getAuthToken()) return
    try {
      setNotifications(prev =>
        prev.map(n => (n.notificationId === notificationId ? { ...n, isRead: true } : n))
      )
      setUnreadCount(prev => Math.max(0, prev - 1))

      await requestJson(ENDPOINTS.me.markNotificationRead(notificationId), {
        method: 'POST',
      })
    } catch {
      void fetchNotifications()
    }
  }

  const markAllAsRead = async () => {
    if (!getAuthToken()) return
    try {
      setNotifications(prev => prev.map(n => ({ ...n, isRead: true })))
      setUnreadCount(0)
      await requestJson(ENDPOINTS.me.markAllNotificationsRead, { method: 'POST' })
    } catch {
      void fetchNotifications()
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
