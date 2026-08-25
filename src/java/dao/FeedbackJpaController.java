/* ── Class Header ───────────────────────── */
/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Feedback;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

/**
 * Controller class for managing Feedback entities via JPA.
 * Responsible for all database operations related to user feedback,
 * including creation, updates, and lifecycle management within the database.
 * Ensures data consistency and transaction management.
 *
 * @author Walter Otter
 */
public class FeedbackJpaController implements Serializable {

    public FeedbackJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    /**
     * Obtains a new EntityManager instance.
     * Starts a new JPA session for executing queries or transactions.
     *
     * @return a fresh EntityManager instance
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Core CRUD Operations ───────────────────────── */

    /**
     * Persists a new Feedback entity into the database.
     * Manages the transaction lifecycle, rolling back if an error occurs.
     *
     * @param feedback the entity to persist
     * @throws PreexistingEntityException if the entity already exists in the database
     * @throws Exception if a database error occurs during the transaction
     */
    public void create(Feedback feedback) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            // Initialize the database transaction
            em = getEntityManager();
            em.getTransaction().begin();
            // Persist the entity
            em.persist(feedback);
            // Finalize the transaction
            em.getTransaction().commit();
        } catch (Exception ex) {
            // Check if entity already exists to throw a specific exception
            if (findFeedback(feedback.getFeedbackId()) != null) {
                throw new PreexistingEntityException("Feedback " + feedback + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing Feedback entity in the database.
     * Synchronizes the provided entity state with the database.
     *
     * @param feedback the entity containing updated fields
     * @throws NonexistentEntityException if the entity does not exist
     * @throws Exception if an error occurs during the update process
     */
    public void edit(Feedback feedback) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            // Begin the merge transaction
            em = getEntityManager();
            em.getTransaction().begin();
            // Merge the updated state into the persistence context
            feedback = em.merge(feedback);
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = feedback.getFeedbackId();
                if (findFeedback(id) == null) {
                    throw new NonexistentEntityException("The feedback with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Removes a Feedback entity from the database by its identifier.
     *
     * @param id the unique identifier of the entity to remove
     * @throws NonexistentEntityException if no entity is found with the given id
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Feedback feedback;
            try {
                // Obtain a reference to the entity before attempting removal
                feedback = em.getReference(Feedback.class, id);
                feedback.getFeedbackId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The feedback with id " + id + " no longer exists.", enfe);
            }
            // Execute the delete operation
            em.remove(feedback);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Retrieval Operations ───────────────────────── */

    /**
     * Retrieves all Feedback entities from the database.
     *
     * @return a list containing all Feedback records
     */
    public List<Feedback> findFeedbackEntities() {
        return findFeedbackEntities(true, -1, -1);
    }

    /**
     * Retrieves a paginated list of Feedback entities.
     *
     * @param maxResults the maximum number of results to return
     * @param firstResult the starting position of the first result
     * @return a paginated list of Feedback records
     */
    public List<Feedback> findFeedbackEntities(int maxResults, int firstResult) {
        return findFeedbackEntities(false, maxResults, firstResult);
    }

    /**
     * Internal helper method for retrieving Feedback entities.
     * Constructs a CriteriaQuery to select the entities, optionally applying pagination.
     *
     * @param all true if all results should be fetched, false for paginated results
     * @param maxResults the maximum number of results to return
     * @param firstResult the starting position
     * @return the list of matched entities
     */
    private List<Feedback> findFeedbackEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            // Build the criteria query for selecting Feedback entities
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Feedback> rt = cq.from(Feedback.class);
            cq.select(rt);
            cq.orderBy(em.getCriteriaBuilder().desc(rt.get("createdAt")));
            Query q = em.createQuery(cq);
            if (!all) {
                q.setMaxResults(maxResults);
                q.setFirstResult(firstResult);
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds a single Feedback entity by its primary key.
     *
     * @param id the unique identifier
     * @return the matching Feedback entity, or null if not found
     */
    public Feedback findFeedback(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Feedback.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Counts the total number of Feedback entities in the database.
     * Evaluates a count query using the Criteria API.
     *
     * @return the total count of Feedback records
     */
    public int getFeedbackCount() {
        EntityManager em = getEntityManager();
        try {
            // Set up count query
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Feedback> rt = cq.from(Feedback.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Filter payload for the admin feedback directory. Null/empty fields are ignored.
     */
    public static class FeedbackFilter {
        public String status;
        public String type;
        public Date startDate;
        public Date endExclusive;
        public String sort;
    }

    /**
     * Counts feedback matching the directory filter (same predicates as {@link #findDirectoryPage}).
     */
    public int countDirectory(FeedbackFilter filter) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<Feedback> feedback = cq.from(Feedback.class);
            cq.select(cb.count(feedback));
            List<Predicate> predicates = directoryPredicates(cb, feedback, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Returns one page of feedback matching the directory filter.
     */
    public List<Feedback> findDirectoryPage(FeedbackFilter filter, int firstResult, int maxResults) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Feedback> cq = cb.createQuery(Feedback.class);
            Root<Feedback> feedback = cq.from(Feedback.class);
            cq.select(feedback);
            List<Predicate> predicates = directoryPredicates(cb, feedback, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            applySort(cb, cq, feedback, filter == null ? null : filter.sort);
            Query query = em.createQuery(cq);
            query.setFirstResult(Math.max(0, firstResult));
            query.setMaxResults(Math.max(1, maxResults));
            @SuppressWarnings("unchecked")
            List<Feedback> results = query.getResultList();
            return results;
        } finally {
            em.close();
        }
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<Feedback> feedback, FeedbackFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }

        List<String> statusAliases = statusAliases(filter.status);
        if (!statusAliases.isEmpty()) {
            Expression<String> statusExpr = cb.lower(cb.coalesce(feedback.<String>get("status"), cb.literal("")));
            predicates.add(statusExpr.in(statusAliases));
        }

        if (filter.type != null && !filter.type.trim().isEmpty()) {
            String pattern = "%" + escapeLike(filter.type.trim().toLowerCase(Locale.ROOT)) + "%";
            Expression<String> typeExpr = cb.lower(cb.coalesce(feedback.<String>get("feedbackType"), cb.literal("")));
            predicates.add(cb.like(typeExpr, pattern, '\\'));
        }

        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(feedback.<Date>get("createdAt"), filter.startDate));
        }
        if (filter.endExclusive != null) {
            predicates.add(cb.lessThan(feedback.<Date>get("createdAt"), filter.endExclusive));
        }
        return predicates;
    }

    private void applySort(CriteriaBuilder cb, CriteriaQuery<Feedback> cq, Root<Feedback> feedback, String sort) {
        String normalized = sort == null ? "id" : sort.trim().toLowerCase(Locale.ROOT);
        if ("newest".equals(normalized)) {
            cq.orderBy(cb.desc(feedback.get("createdAt")), cb.desc(feedback.get("feedbackId")));
        } else if ("oldest".equals(normalized)) {
            cq.orderBy(cb.asc(feedback.get("createdAt")), cb.asc(feedback.get("feedbackId")));
        } else {
            cq.orderBy(cb.asc(feedback.get("feedbackId")));
        }
    }

    private static List<String> statusAliases(String status) {
        if (status == null) return new ArrayList<String>();
        String target = status.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        if (target.isEmpty() || "all".equals(target)) {
            return new ArrayList<String>();
        }
        Set<String> aliases = new LinkedHashSet<String>();
        aliases.add(target);
        aliases.add(target.replace('_', '-'));
        if ("open".equals(target) || "pending".equals(target)) {
            aliases.addAll(Arrays.asList("open", "new", "pending"));
        } else if ("processing".equals(target) || "in_progress".equals(target)) {
            aliases.addAll(Arrays.asList("processing", "in_progress", "in-progress"));
        } else if ("confirmed".equals(target) || "resolved".equals(target)) {
            aliases.addAll(Arrays.asList("confirmed", "resolved", "closed", "completed"));
        } else if ("rejected".equals(target)) {
            aliases.add("rejected");
        }
        return new ArrayList<String>(aliases);
    }

    private static String escapeLike(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * Finds Feedback entities belonging to a specific customer.
     *
     * @param customerId the customer's unique identifier
     * @return a list of Feedback records for that customer, newest first
     */
    public List<Feedback> findFeedbackByCustomerId(Integer customerId) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery<Feedback> cq = em.getCriteriaBuilder().createQuery(Feedback.class);
            Root<Feedback> root = cq.from(Feedback.class);
            cq.select(root)
              .where(em.getCriteriaBuilder().equal(root.get("customer").get("customerId"), customerId))
              .orderBy(em.getCriteriaBuilder().desc(root.get("createdAt")),
                       em.getCriteriaBuilder().desc(root.get("feedbackId")));
            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }

    /* ── Business Logic Operations ───────────────────────── */

    /**
     * Creates a feedback item with the workflow's initial Open state.
     * Initializes creation date and status before persisting the entity.
     *
     * @param feedback the feedback to persist
     * @return the generated feedback identifier
     */
    public Integer createFeedback(Feedback feedback) {
        EntityManager em = getEntityManager();
        try {
            // Set initial workflow variables
            feedback.setCreatedAt(new Date());
            feedback.setStatus("Open");
            
            // Execute insertion
            em.getTransaction().begin();
            em.persist(feedback);
            em.getTransaction().commit();
            return feedback.getFeedbackId();
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Updates a feedback item's status, staff note, severity, and assigned staff member.
     * Modifies existing records and commits changes to the persistence context.
     *
     * @param feedbackId the feedback identifier
     * @param status the target workflow status
     * @param staffNote the optional staff response
     * @param severity optional severity level (Low, Medium, High, Critical)
     * @param handledBy staff member handling the resolution
     * @return the updated feedback, or null when not found
     */
    public Feedback updateFeedbackStatus(Integer feedbackId, String status, String staffNote, String severity, dto.Staff handledBy) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            // Locate the entity
            Feedback feedback = em.find(Feedback.class, feedbackId);
            if (feedback == null) {
                // Abort update if the entity is missing
                em.getTransaction().rollback();
                return null;
            }
            // Apply updates
            feedback.setStatus(status);
            feedback.setStaffNote(staffNote);
            if (severity != null && !severity.trim().isEmpty()) {
                feedback.setSeverity(severity.trim());
            }
            if (handledBy != null) {
                feedback.setHandledBy(handledBy);
            }
            feedback.setUpdatedAt(new Date());
            if (("Confirmed".equalsIgnoreCase(status) || "Rejected".equalsIgnoreCase(status))
                    && feedback.getResolvedAt() == null) {
                feedback.setResolvedAt(new Date());
            }
            em.getTransaction().commit();
            return feedback;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    public Feedback updateFeedbackStatus(Integer feedbackId, String status, String staffNote) {
        return updateFeedbackStatus(feedbackId, status, staffNote, null, null);
    }

}
