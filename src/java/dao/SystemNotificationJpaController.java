package dao;

import dto.SystemNotification;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * JPA controller for the SystemNotification entity.
 * Handles system notification persistence, role/customer query filtering, and read status updates.
 */
public class SystemNotificationJpaController implements Serializable {

    private static final long serialVersionUID = 1L;

    private EntityManagerFactory emf = null;

    public SystemNotificationJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Persists a new system notification.
     *
     * @param notification the notification entity to create
     */
    public void create(SystemNotification notification) {
        EntityManager em = getEntityManager();
        try {
            if (notification.getCreatedAt() == null) {
                notification.setCreatedAt(new Date());
            }
            if (notification.getIsRead() == null) {
                notification.setIsRead(false);
            }
            em.getTransaction().begin();
            em.persist(notification);
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    /**
     * Finds recent notifications visible to a specific user role or customer.
     *
     * @param role user role (ADMIN, MANAGER, STAFF, CUSTOMER)
     * @param customerId optional customer ID if role is CUSTOMER
     * @param limit maximum records to return
     * @return list of matching notifications sorted newest first
     */
    public List<SystemNotification> findNotificationsForUser(String role, Integer customerId, int limit) {
        EntityManager em = getEntityManager();
        try {
            String roleUpper = (role == null ? "CUSTOMER" : role.trim().toUpperCase());
            TypedQuery<SystemNotification> query;
            if ("CUSTOMER".equals(roleUpper)) {
                if (customerId != null) {
                    query = em.createQuery(
                        "SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' OR (s.targetRole = 'CUSTOMER' AND s.customer.customerId = :customerId) ORDER BY s.createdAt DESC",
                        SystemNotification.class
                    );
                    query.setParameter("customerId", customerId);
                } else {
                    query = em.createQuery(
                        "SELECT s FROM SystemNotification s WHERE s.targetRole = 'ALL' ORDER BY s.createdAt DESC",
                        SystemNotification.class
                    );
                }
            } else if ("ADMIN".equals(roleUpper)) {
                query = em.createQuery(
                    "SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'STAFF_ALL', 'ADMIN') ORDER BY s.createdAt DESC",
                    SystemNotification.class
                );
            } else { // STAFF / MANAGER
                query = em.createQuery(
                    "SELECT s FROM SystemNotification s WHERE s.targetRole IN ('ALL', 'STAFF_ALL', 'STAFF', 'MANAGER') ORDER BY s.createdAt DESC",
                    SystemNotification.class
                );
            }
            query.setMaxResults(limit > 0 ? limit : 50);
            return query.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Marks a specific notification as read.
     *
     * @param notificationId ID of notification to mark read
     * @return true if updated, false if not found
     */
    public boolean markAsRead(Integer notificationId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            SystemNotification notif = em.find(SystemNotification.class, notificationId);
            if (notif != null) {
                notif.setIsRead(true);
                em.getTransaction().commit();
                return true;
            }
            em.getTransaction().rollback();
            return false;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    /**
     * Marks all visible notifications as read for a given target role / customer.
     *
     * @param role user role
     * @param customerId optional customer ID
     */
    public void markAllAsRead(String role, Integer customerId) {
        EntityManager em = getEntityManager();
        try {
            List<SystemNotification> list = findNotificationsForUser(role, customerId, 100);
            em.getTransaction().begin();
            for (SystemNotification s : list) {
                if (!Boolean.TRUE.equals(s.getIsRead())) {
                    SystemNotification managed = em.find(SystemNotification.class, s.getNotificationId());
                    if (managed != null) {
                        managed.setIsRead(true);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }
}
