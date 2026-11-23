package dao;

import dto.SystemNotification;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * JPA controller for the SystemNotification entity.
 */
public class SystemNotificationJpaController extends BaseJpaDao<SystemNotification, Integer> {

    public SystemNotificationJpaController(EntityManagerFactory emf) {
        super(emf, SystemNotification.class);
    }

    public void create(SystemNotification notification) {
        if (notification.getCreatedAt() == null) {
            notification.setCreatedAt(new Date());
        }
        if (notification.getIsRead() == null) {
            notification.setIsRead(false);
        }
        persistEntity(notification);
    }

    public List<SystemNotification> findNotificationsForUser(String role, Integer customerId, int limit) {
        return withEm(em -> {
            String roleUpper = role == null ? "CUSTOMER" : role.trim().toUpperCase();
            TypedQuery<SystemNotification> query;
            if ("CUSTOMER".equals(roleUpper)) {
                if (customerId != null) {
                    query = em.createQuery(
                            "SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' "
                            + "OR (s.targetRole = 'CUSTOMER' AND s.customer.customerId = :customerId) ORDER BY s.createdAt DESC",
                            SystemNotification.class).setParameter("customerId", customerId);
                } else {
                    query = em.createQuery(
                            "SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' ORDER BY s.createdAt DESC",
                            SystemNotification.class);
                }
            } else if ("ADMIN".equals(roleUpper)) {
                query = em.createQuery(
                        "SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'STAFF_ALL', 'ADMIN') ORDER BY s.createdAt DESC",
                        SystemNotification.class);
            } else {
                query = em.createQuery(
                        "SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'STAFF_ALL', 'STAFF', 'MANAGER') ORDER BY s.createdAt DESC",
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
            notif.setIsRead(true);
            return true;
        });
    }

    public void markAllAsRead(String role, Integer customerId) {
        List<SystemNotification> list = findNotificationsForUser(role, customerId, 100);
        inTxVoid(em -> {
            for (SystemNotification s : list) {
                if (!Boolean.TRUE.equals(s.getIsRead())) {
                    SystemNotification managed = em.find(SystemNotification.class, s.getNotificationId());
                    if (managed != null) {
                        managed.setIsRead(true);
                    }
                }
            }
        });
    }
}
