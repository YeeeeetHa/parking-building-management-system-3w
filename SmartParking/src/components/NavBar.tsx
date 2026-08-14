import { useState, useEffect, useRef, type ReactNode } from "react";
import { createPortal } from "react-dom";
import { Link, useLocation, useNavigate } from "react-router-dom";
import BrandLogo from "./BrandLogo";
import { useCustomerAuth, clearCustomerAuth } from "../hooks/useCustomerAuth";
import { useAuth, clearAuth } from "../hooks/useAuth";
import styles from "./NavBar.module.css";

/* ── Interfaces ─────────────────────────────────────────────────────────── */

interface NavBarProps {
  /** Optional custom content or navigation controls to render on the right side. */
  rightContent?: ReactNode;
  /** Keeps the navigation controls aligned with the page content below. */
  layout?: "standard" | "wide" | "compact";
  /** Customer notifications shown in the bell dialog. */
  notifications?: CustomerNotification[];
}

export interface CustomerNotification {
  id: string;
  type: "danger" | "warning" | "success" | "info";
  title: string;
  message: string;
  link?: string;
  blacklistDetails?: {
    identifierLabel: "Email address" | "License plate";
    identifierValue: string;
    reason: string;
    supportPhone: string;
  };
  licensePlate?: string;
  status?: string;
}

/* ── Component ──────────────────────────────────────────────────────────── */

/**
 * Top navigation bar component providing a frosted-glass header with branding
 * and role-aware right-side interactive indicators (Customer, Staff, or Guest popover).
 */
export default function NavBar({ rightContent, layout = "standard", notifications = [] }: NavBarProps) {
  const { customer, isAuthenticated: isCustomerAuthenticated } = useCustomerAuth();
  const { role: staffRole, isAuthenticated: isStaffAuthenticated } = useAuth();
  const [open, setOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [selectedNotification, setSelectedNotification] = useState<CustomerNotification | null>(null);
  const [readNotificationIds, setReadNotificationIds] = useState<string[]>([]);
  const menuRef = useRef<HTMLDivElement>(null);
  const notificationsRef = useRef<HTMLDivElement>(null);
  const closeTimerRef = useRef<number | null>(null);
  const location = useLocation();
  const navigate = useNavigate();

  const handleMouseEnter = () => {
    if (closeTimerRef.current) {
      window.clearTimeout(closeTimerRef.current);
      closeTimerRef.current = null;
    }
    setNotificationsOpen(false);
    setOpen(true);
  };

  const handleMouseLeave = () => {
    closeTimerRef.current = window.setTimeout(() => {
      setOpen(false);
    }, 180);
  };

  useEffect(() => {
    if (!open && !notificationsOpen && !selectedNotification) return;
    const closeOnOutside = (e: PointerEvent) => {
      if (!menuRef.current?.contains(e.target as Node)
          && !notificationsRef.current?.contains(e.target as Node)) {
        setOpen(false);
        setNotificationsOpen(false);
      }
    };
    const closeOnEsc = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        setOpen(false);
        setNotificationsOpen(false);
        setSelectedNotification(null);
      }
    };
    document.addEventListener("pointerdown", closeOnOutside);
    document.addEventListener("keydown", closeOnEsc);
    return () => {
      document.removeEventListener("pointerdown", closeOnOutside);
      document.removeEventListener("keydown", closeOnEsc);
    };
  }, [open, notificationsOpen, selectedNotification]);

  useEffect(() => {
    if (!selectedNotification) return;
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = previousOverflow;
    };
  }, [selectedNotification]);

  const notificationStorageKey = customer
    ? `smartparking:read-notifications:${customer.customerId}`
    : "";

  useEffect(() => {
    if (!notificationStorageKey) {
      setReadNotificationIds([]);
      return;
    }
    try {
      const stored = JSON.parse(localStorage.getItem(notificationStorageKey) || "[]");
      setReadNotificationIds(Array.isArray(stored) ? stored : []);
    } catch {
      setReadNotificationIds([]);
    }
  }, [notificationStorageKey]);

  const [systemNotifs, setSystemNotifs] = useState<CustomerNotification[]>([]);

  useEffect(() => {
    async function loadSystemNotifications() {
      try {
        const res = await fetch("/api/v1/notifications?limit=15");
        if (!res.ok) return;
        const data = await res.json();
        if (data?.success && Array.isArray(data.data)) {
          const mapped: CustomerNotification[] = data.data.map((item: any) => ({
            id: `sys-${item.notificationId}`,
            type: item.eventType === 'CUSTOMER_ISSUE' ? 'warning' : item.eventType === 'FACILITY_STATUS_CHANGE' ? 'info' : 'info',
            title: item.title || 'System Notification',
            message: item.body || '',
            link: undefined,
          }));
          setSystemNotifs(mapped);
        }
      } catch {}
    }
    loadSystemNotifications();
    const timer = setInterval(loadSystemNotifications, 30000);
    return () => clearInterval(timer);
  }, []);

  const allNotifications = [...notifications, ...systemNotifs];

  const unreadCount = allNotifications.filter(
    (notification) => !readNotificationIds.includes(notification.id),
  ).length;

  const markNotificationsRead = () => {
    if (!notificationStorageKey) return;
    const ids = allNotifications.map((notification) => notification.id);
    setReadNotificationIds(ids);
    localStorage.setItem(notificationStorageKey, JSON.stringify(ids));
  };

  const toggleNotifications = () => {
    setOpen(false);
    setNotificationsOpen((previous) => {
      const next = !previous;
      if (next) markNotificationsRead();
      return next;
    });
  };

  const handleCustomerLogout = () => {
    setOpen(false);
    setNotificationsOpen(false);
    setSelectedNotification(null);
    clearCustomerAuth();
    navigate("/customer/login");
  };

  const handleStaffLogout = () => {
    setOpen(false);
    clearAuth();
    navigate("/login");
  };

  const staffDashboardPath = staffRole === "staff" || staffRole === "attendant"
    ? "/staff/dashboard"
    : "/admin/dashboard";

  /* ── Render ─────────────────────────────────────────────────────────── */
  return (
    <nav className={styles.navbarBlur}>
      <div
        className={`${styles.navShell} ${
          layout === "wide"
            ? styles.navShellWide
            : layout === "compact"
              ? styles.navShellCompact
              : ""
        }`}
      >
        <div className={styles.navBrand}><BrandLogo /></div>
        <div className={styles.navActions}>
          {rightContent || (
            <div className={styles.navAccountCluster}>
              <Link to="/" className={styles.homeBtn}>
                <i className="bi bi-house-door me-1" />
                <span className={styles.navActionLabel}>Home</span>
              </Link>

              {/* 1. CUSTOMER LOGGED IN */}
              {isCustomerAuthenticated && customer ? (
                <>
                  {location.pathname !== "/customer/dashboard" && (
                    <Link to="/customer/dashboard" className={styles.dashBtnSolid}>
                      <i className="bi bi-speedometer2 me-1" />
                      <span className={styles.navActionLabel}>Customer Dashboard</span>
                    </Link>
                  )}

                  <div className={styles.notificationContainer} ref={notificationsRef}>
                    <button
                      type="button"
                      className={styles.notificationBellBtn}
                      aria-label={`Notifications${unreadCount ? ` (${unreadCount} unread)` : ""}`}
                      aria-expanded={notificationsOpen}
                      onClick={toggleNotifications}
                    >
                      <i className="bi bi-bell-fill" />
                      {unreadCount > 0 && (
                        <span className={styles.notificationBadge}>
                          {unreadCount > 9 ? "9+" : unreadCount}
                        </span>
                      )}
                    </button>
                    {notificationsOpen && (
                      <div className={styles.notificationPopover}>
                        <div className={styles.notificationHeader}>
                          <div>
                            <strong>Notifications</strong>
                            <small>{allNotifications.length} update{allNotifications.length === 1 ? "" : "s"}</small>
                          </div>
                          <i className="bi bi-bell text-primary" />
                        </div>
                        <div className={styles.notificationList}>
                          {allNotifications.length ? allNotifications.map((notification) => (
                            <div
                              key={notification.id}
                              className={`${styles.notificationItem} ${styles[`notification_${notification.type}`]}`}
                            >
                              <div className={styles.notificationIcon}>
                                <i className={`bi ${
                                  notification.type === "danger" ? "bi-shield-exclamation"
                                    : notification.type === "warning" ? "bi-clock-fill"
                                      : notification.type === "success" ? "bi-check-circle-fill"
                                        : "bi-info-circle-fill"
                                }`} />
                              </div>
                              <div className={styles.notificationCopy}>
                                <strong>{notification.title}</strong>
                                <p>{notification.message}</p>
                                {notification.blacklistDetails ? (
                                  <button
                                    type="button"
                                    className={styles.notificationDetailsBtn}
                                    onClick={() => {
                                      setNotificationsOpen(false);
                                      setSelectedNotification(notification);
                                    }}
                                  >
                                    View details
                                  </button>
                                ) : notification.link && (
                                  <Link
                                    to={notification.link}
                                    onClick={() => setNotificationsOpen(false)}
                                  >
                                    View details
                                  </Link>
                                )}
                              </div>
                            </div>
                          )) : (
                            <div className={styles.notificationEmpty}>
                              <i className="bi bi-bell-slash" />
                              <strong>You're all caught up</strong>
                              <span>No account notifications right now.</span>
                            </div>
                          )}
                        </div>
                      </div>
                    )}
                  </div>

                  {selectedNotification?.blacklistDetails && createPortal((
                    <div
                      className={styles.notificationModalBackdrop}
                      role="presentation"
                      onMouseDown={(event) => {
                        if (event.target === event.currentTarget) setSelectedNotification(null);
                      }}
                    >
                      <section
                        className={styles.notificationModal}
                        role="dialog"
                        aria-modal="true"
                        aria-labelledby="blacklist-details-title"
                      >
                        <div className={styles.notificationModalHeader}>
                          <div className={styles.notificationModalTitle}>
                            <span><i className="bi bi-shield-exclamation" /></span>
                            <div>
                              <small>ACCOUNT RESTRICTION</small>
                              <h2 id="blacklist-details-title">Blacklist details</h2>
                            </div>
                          </div>
                          <button
                            type="button"
                            className={styles.notificationModalClose}
                            aria-label="Close blacklist details"
                            onClick={() => setSelectedNotification(null)}
                          >
                            <i className="bi bi-x-lg" />
                          </button>
                        </div>

                        <div className={styles.notificationModalBody}>
                          <p className={styles.notificationModalLead}>
                            This identifier is currently restricted from using SmartParking booking services.
                          </p>
                          <div className={styles.notificationDetailGrid}>
                            <div>
                              <span>Affected identifier</span>
                              <strong>{selectedNotification.blacklistDetails.identifierLabel}</strong>
                              <p>{selectedNotification.blacklistDetails.identifierValue}</p>
                            </div>
                            <div>
                              <span>Restriction status</span>
                              <strong className={styles.restrictionStatus}>
                                <i className="bi bi-slash-circle" /> Blacklisted
                              </strong>
                            </div>
                          </div>
                          <div className={styles.notificationReasonBox}>
                            <span>Reason provided by parking staff</span>
                            <p>{selectedNotification.blacklistDetails.reason}</p>
                          </div>
                          <div className={styles.notificationSupportBox}>
                            <div className={styles.notificationSupportIcon}>
                              <i className="bi bi-headset" />
                            </div>
                            <div>
                              <span>Need help or want to appeal?</span>
                              <strong>Parking Support</strong>
                              <p>Contact our parking staff and provide the affected identifier above.</p>
                            </div>
                            {/\d{8,}/.test(selectedNotification.blacklistDetails.supportPhone.replace(/\D/g, "")) ? (
                              <a href={`tel:${selectedNotification.blacklistDetails.supportPhone.replace(/\s/g, "")}`}>
                                <i className="bi bi-telephone-fill" />
                                {selectedNotification.blacklistDetails.supportPhone}
                              </a>
                            ) : (
                              <span className={styles.notificationSupportUnavailable}>
                                {selectedNotification.blacklistDetails.supportPhone}
                              </span>
                            )}
                          </div>
                        </div>

                        <div className={styles.notificationModalFooter}>
                          <button type="button" onClick={() => setSelectedNotification(null)}>Close</button>
                        </div>
                      </section>
                    </div>
                  ), document.body)}

                  <div
                    className={styles.indicatorContainer}
                    ref={menuRef}
                    onMouseEnter={handleMouseEnter}
                    onMouseLeave={handleMouseLeave}
                  >
                    <button
                      type="button"
                      className={styles.profileAvatarBtn}
                      aria-label="Account options"
                      aria-expanded={open}
                      onClick={() => setOpen((prev) => !prev)}
                    >
                      {customer.name.charAt(0).toUpperCase() || "C"}
                    </button>
                    {open && (
                      <div className={styles.popover}>
                        <div className={styles.popoverHeader}>
                          <div className={styles.popoverAvatar}>
                            {customer.name.charAt(0).toUpperCase() || "C"}
                          </div>
                          <div className={styles.popoverMeta}>
                            <strong>{customer.name}</strong>
                            <small>{customer.email || "Registered Driver"}</small>
                          </div>
                        </div>
                        <div className={styles.popoverMenu}>
                          <Link
                            to="/customer/dashboard?tab=bookings"
                            className={styles.menuItem}
                            onClick={() => setOpen(false)}
                          >
                            <i className="bi bi-journal-check me-2 text-primary" />
                            My Dashboard
                          </Link>
                          <button
                            type="button"
                            className={styles.menuItem}
                            onClick={toggleNotifications}
                          >
                            <i className="bi bi-bell-fill me-2 text-warning" />
                            Notifications
                            {unreadCount > 0 && (
                              <span className={styles.menuNotificationCount}>{unreadCount}</span>
                            )}
                          </button>
                          <Link
                            to="/customer/dashboard?tab=settings"
                            className={styles.menuItem}
                            onClick={() => setOpen(false)}
                          >
                            <i className="bi bi-gear-fill me-2 text-secondary" />
                            Profile Settings
                          </Link>
                          <button
                            type="button"
                            className={styles.menuItemDanger}
                            onClick={handleCustomerLogout}
                          >
                            <i className="bi bi-box-arrow-right me-2" />
                            Sign Out
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                </>
              ) : isStaffAuthenticated ? (
                /* 2. STAFF LOGGED IN */
                <>
                  <Link to={staffDashboardPath} className={styles.dashBtnStaff}>
                    <i className="bi bi-shield-lock-fill me-1" />
                    <span className={styles.navActionLabel}>Return to Staff Dashboard</span>
                  </Link>

                  <div
                    className={styles.indicatorContainer}
                    ref={menuRef}
                    onMouseEnter={handleMouseEnter}
                    onMouseLeave={handleMouseLeave}
                  >
                    <button
                      type="button"
                      className={styles.staffAvatarBtn}
                      aria-label="Staff options"
                      aria-expanded={open}
                      onClick={() => setOpen((prev) => !prev)}
                    >
                      <i className="bi bi-shield-check" />
                    </button>
                    {open && (
                      <div className={styles.popover}>
                        <div className={styles.popoverHeader}>
                          <div className={`${styles.popoverAvatar} ${styles.popoverAvatarStaff}`}>
                            <i className="bi bi-shield-lock-fill" />
                          </div>
                          <div className={styles.popoverMeta}>
                            <strong>Staff Console</strong>
                            <small className="text-uppercase fw-bold" style={{ color: "#0f766e" }}>
                              Role: {staffRole}
                            </small>
                          </div>
                        </div>
                        <div className={styles.popoverMenu}>
                          <Link
                            to={staffDashboardPath}
                            className={styles.menuItem}
                            onClick={() => setOpen(false)}
                          >
                            <i className="bi bi-speedometer2 me-2 text-primary" />
                            Staff Dashboard
                          </Link>
                          <button
                            type="button"
                            className={styles.menuItemDanger}
                            onClick={handleStaffLogout}
                          >
                            <i className="bi bi-box-arrow-right me-2" />
                            Sign Out
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                </>
              ) : (
                /* 3. GUEST SESSION */
                <div
                  className={styles.indicatorContainer}
                  ref={menuRef}
                  onMouseEnter={handleMouseEnter}
                  onMouseLeave={handleMouseLeave}
                >
                  <button
                    type="button"
                    className={styles.guestBadgeBtn}
                    aria-label="Guest session info"
                    aria-expanded={open}
                    onClick={() => setOpen((prev) => !prev)}
                  >
                    <i className="bi bi-person-fill" />
                    <span className={styles.navActionLabel}>Guest</span>
                  </button>
                  {open && (
                    <div className={styles.popover}>
                      <div className={styles.popoverHeader}>
                        <div className={`${styles.popoverAvatar} ${styles.popoverAvatarGuest}`}>
                          <i className="bi bi-person-fill" />
                        </div>
                        <div className={styles.popoverMeta}>
                          <strong>Guest Driver</strong>
                          <small>Non-login browsing</small>
                        </div>
                      </div>
                      <div className={styles.popoverMenu}>
                        <Link
                          to="/customer/login"
                          className={styles.menuItem}
                          onClick={() => setOpen(false)}
                        >
                          <i className="bi bi-box-arrow-in-right me-2 text-primary" />
                          Customer Login
                        </Link>
                        <Link
                          to="/login"
                          className={styles.menuItem}
                          onClick={() => setOpen(false)}
                        >
                          <i className="bi bi-shield-lock me-2 text-secondary" />
                          Staff Login
                        </Link>
                      </div>
                    </div>
                  )}
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </nav>
  );
}
