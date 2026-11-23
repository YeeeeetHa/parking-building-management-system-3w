package dao;

import dto.SystemNotification;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * JPA controller for the {@link SystemNotification} entity.
 * Enforces {@code CK_sn_target}: user-targeted rows use {@code target_role = 'USER'},
 * while broadcast rows ({@code ALL}, {@code STAFF}, {@code MANAGER}, {@code ADMIN}) have {@code is_read = FALSE}.
 */
public class SystemNotificationJpaController extends BaseJpaDao<SystemNotification, Integer> {

    public SystemNotificationJpaController(EntityManagerFactory emf) {
        super(emf, SystemNotification.class);
    }

    public void create(SystemNotification notification) {
        if (notification.getCreatedAt() == null) {
            notification.setCreatedAt(new Date());
        }
        if (notification.getCustomer() != null) {
            notification.setStaff(null);
            notification.setTargetRole("USER");
            if (notification.getIsRead() == null) {
                notification.setIsRead(Boolean.FALSE);
            }
        } else if (notification.getStaff() != null) {
            notification.setCustomer(null);
            notification.setTargetRole("USER");
            if (notification.getIsRead() == null) {
                notification.setIsRead(Boolean.FALSE);
            }
        } else {
            String role = notification.getTargetRole() == null ? "ALL" : notification.getTargetRole().trim().toUpperCase(Locale.ROOT);
            if ("STAFF_ALL".equals(role)) {
                role = "STAFF";
            } else if (!"ALL".equals(role) && !"STAFF".equals(role) && !"MANAGER".equals(role) && !"ADMIN".equals(role)) {
                role = "ALL";
            }
            notification.setTargetRole(role);
            notification.setIsRead(Boolean.FALSE);
        }
        persistEntity(notification);
    }

    public List<SystemNotification> findNotificationsForUser(String role, Integer customerId, int limit) {
        return withEm(em -> {
            String roleUpper = role == null ? "CUSTOMER" : role.trim().toUpperCase(Locale.ROOT);
            TypedQuery<SystemNotification> query;
            if ("CUSTOMER".equals(roleUpper) || "USER".equals(roleUpper)) {
                if (customerId != null) {
                    query = em.createQuery(
                            "SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' "
                            + "OR (s.targetRole = 'USER' AND s.customer.customerId = :customerId) ORDER BY s.createdAt DESC",
                            SystemNotification.class).setParameter("customerId", customerId);
                } else {
                    query = em.createQuery(
                            "SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' ORDER BY s.createdAt DESC",
                            SystemNotification.class);
                }
            } else if ("ADMIN".equals(roleUpper)) {
                query = em.createQuery(
                        "SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'ADMIN') ORDER BY s.createdAt DESC",
                        SystemNotification.class);
            } else {
                query = em.createQuery(
                        "SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'STAFF', 'MANAGER') ORDER BY s.createdAt DESC",
                        SystemNotification.class);
            }
            return query.setMaxResults(limit > 0 ? limit : 50).getResultList();
        });
    }

    public boolean markAsRead(Integer notificationId) {
        return inTx(em -> {
            SystemNotification notif = em.find(SystemNotification.class, notificationId);
            if (notif == null) {
                return false;
            }
            if ("USER".equalsIgnoreCase(notif.getTargetRole())) {
                notif.setIsRead(Boolean.TRUE);
            }
            return true;
        });
    }

    public void markAllAsRead(String role, Integer customerId) {
        List<SystemNotification> list = findNotificationsForUser(role, customerId, 100);
        inTxVoid(em -> {
            for (SystemNotification s : list) {
                if ("USER".equalsIgnoreCase(s.getTargetRole()) && !Boolean.TRUE.equals(s.getIsRead())) {
                    SystemNotification managed = em.find(SystemNotification.class, s.getNotificationId());
                    if (managed != null && "USER".equalsIgnoreCase(managed.getTargetRole())) {
                        managed.setIsRead(Boolean.TRUE);
                    }
                }
            }
        });
    }
}
