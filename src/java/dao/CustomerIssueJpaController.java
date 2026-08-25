package dao;

import dto.Customerissue;
import dto.Ticket;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for the Customer_issue entity.
 *
 * <p>Owns all persistence operations for the "Report Issue" workflow:
 * customer creation and own-issue listing, plus the staff queue listing and
 * state transitions (reply, resolve, close, escalate).</p>
 */
public class CustomerIssueJpaController implements Serializable {

    private static final long serialVersionUID = 1L;

    private EntityManagerFactory emf = null;

    public CustomerIssueJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Create ─────────────────────────────────────── */

    /**
     * Persists a new customer issue with the workflow's initial state.
     *
     * @param issue the issue to persist
     * @return the generated issue identifier
     */
    public Integer createIssue(Customerissue issue) {
        EntityManager em = getEntityManager();
        try {
            Date now = new Date();
            issue.setCreatedAt(now);
            issue.setUpdatedAt(now);
            if (issue.getStatus() == null || issue.getStatus().trim().isEmpty()) {
                issue.setStatus("open");
            }
            if (issue.getPriority() == null || issue.getPriority().trim().isEmpty()) {
                issue.setPriority("medium");
            }
            em.getTransaction().begin();
            em.persist(issue);
            em.getTransaction().commit();
            return issue.getCustomerIssueId();
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /* ── Read ───────────────────────────────────────── */

    /**
     * Finds a single issue by its primary key.
     *
     * @param id the issue identifier
     * @return the issue, or {@code null} when not found
     */
    public Customerissue findIssue(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Customerissue.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Returns every issue in creation order (issue id ascending). Used as the
     * base list for the staff queue — the UI leaves the list unsorted until
     * the staff member picks a sort option; filters are applied by the
     * controller.
     *
     * @return all customer issues in creation order
     */
    public List<Customerissue> findAllIssues() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery<Customerissue> cq = em.getCriteriaBuilder().createQuery(Customerissue.class);
            Root<Customerissue> root = cq.from(Customerissue.class);
            cq.select(root)
              .orderBy(em.getCriteriaBuilder().asc(root.get("customerIssueId")));
            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Returns the issues reported by one customer, newest first.
     *
     * @param customerId the customer identifier
     * @return that customer's issues, newest first
     */
    public List<Customerissue> findIssuesByCustomerId(Integer customerId) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery<Customerissue> cq = em.getCriteriaBuilder().createQuery(Customerissue.class);
            Root<Customerissue> root = cq.from(Customerissue.class);
            cq.select(root)
              .where(em.getCriteriaBuilder().equal(root.get("customer").get("customerId"), customerId))
              .orderBy(em.getCriteriaBuilder().desc(root.get("createdAt")),
                       em.getCriteriaBuilder().desc(root.get("customerIssueId")));
            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds the most recent ticket for a booking. Used to embed session
     * details (entry time, expected check-out) in the staff issue queue.
     *
     * @param bookingId the booking identifier
     * @return the latest ticket for that booking, or {@code null}
     */
    public Ticket findLatestTicketByBookingId(Integer bookingId) {
        EntityManager em = getEntityManager();
        try {
            TypedQuery<Ticket> query = em.createQuery(
                    "SELECT t FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC",
                    Ticket.class)
                    .setParameter("bookingId", bookingId);
            query.setMaxResults(1);
            List<Ticket> results = query.getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /* ── Update ─────────────────────────────────────── */

    /**
     * Applies a workflow transition to an issue: status, staff response,
     * internal note, and the handling staff member.
     *
     * @param id the issue identifier
     * @param status the target status
     * @param staffResponse the optional customer-visible response
     * @param staffNote the optional internal note
     * @param handledBy the handling staff member, or {@code null}
     * @return the updated issue, or {@code null} when not found
     */
    public Customerissue updateIssue(Integer id, String status, String staffResponse,
            String staffNote, dto.Staff handledBy) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Customerissue issue = em.find(Customerissue.class, id);
            if (issue == null) {
                em.getTransaction().rollback();
                return null;
            }
            if (status != null && !status.trim().isEmpty()) {
                issue.setStatus(status);
            }
            issue.setStaffResponse(staffResponse);
            issue.setStaffNote(staffNote);
            if (handledBy != null) {
                issue.setHandledBy(handledBy);
            }
            issue.setUpdatedAt(new Date());
            if ("resolved".equalsIgnoreCase(status) && issue.getResolvedAt() == null) {
                issue.setResolvedAt(new Date());
            }
            em.getTransaction().commit();
            return issue;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Applies a terminal staff action to an issue: the target status, the
     * action that produced it (relocate / checkout / reject), the optional
     * staff response and note, and the handling staff member.
     *
     * @param id the issue identifier
     * @param status the target status
     * @param staffAction the action that was performed
     * @param staffResponse the optional customer-visible response
     * @param staffNote the optional internal note
     * @param handledBy the handling staff member, or {@code null}
     * @return the updated issue, or {@code null} when not found
     */
    public Customerissue applyAction(Integer id, String status, String staffAction,
            String staffResponse, String staffNote, dto.Staff handledBy) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Customerissue issue = em.find(Customerissue.class, id);
            if (issue == null) {
                em.getTransaction().rollback();
                return null;
            }
            if (status != null && !status.trim().isEmpty()) {
                issue.setStatus(status);
            }
            issue.setStaffAction(staffAction);
            issue.setStaffResponse(staffResponse);
            issue.setStaffNote(staffNote);
            if (handledBy != null) {
                issue.setHandledBy(handledBy);
            }
            issue.setUpdatedAt(new Date());
            if ("resolved".equalsIgnoreCase(status) && issue.getResolvedAt() == null) {
                issue.setResolvedAt(new Date());
            }
            em.getTransaction().commit();
            return issue;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }
}
