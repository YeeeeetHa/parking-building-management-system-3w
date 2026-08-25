package dao;

import dto.FeedbackAttachment;
import java.io.Serializable;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for FeedbackAttachment entities.
 * Handles CRUD operations for file attachments linked to customer feedback.
 *
 * @author SmartParking Team
 */
public class FeedbackAttachmentJpaController implements Serializable {

    public FeedbackAttachmentJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    /**
     * Obtains a new EntityManager instance.
     *
     * @return a fresh EntityManager instance
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Core CRUD ──────────────────────────────── */

    /**
     * Persists a new FeedbackAttachment entity.
     *
     * @param attachment the entity to persist
     */
    public void create(FeedbackAttachment attachment) {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            if (attachment.getUploadedAt() == null) {
                attachment.setUploadedAt(new Date());
            }
            em.persist(attachment);
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em != null && em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Finds all attachments linked to a specific feedback entry.
     *
     * @param feedbackId the feedback identifier
     * @return list of attachments, ordered by attachment ID ascending
     */
    public List<FeedbackAttachment> findByFeedbackId(Integer feedbackId) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery<FeedbackAttachment> cq = em.getCriteriaBuilder()
                    .createQuery(FeedbackAttachment.class);
            Root<FeedbackAttachment> root = cq.from(FeedbackAttachment.class);
            cq.select(root)
              .where(em.getCriteriaBuilder().equal(root.get("feedback").get("feedbackId"), feedbackId))
              .orderBy(em.getCriteriaBuilder().asc(root.get("attachmentId")));
            return em.createQuery(cq).getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds attachments for many feedback ids in one query, ordered by feedback then attachment id.
     */
    public List<FeedbackAttachment> findByFeedbackIds(List<Integer> feedbackIds) {
        if (feedbackIds == null || feedbackIds.isEmpty()) {
            return Collections.emptyList();
        }
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT a FROM FeedbackAttachment a WHERE a.feedback.feedbackId IN :ids ORDER BY a.feedback.feedbackId ASC, a.attachmentId ASC",
                    FeedbackAttachment.class)
                    .setParameter("ids", feedbackIds)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Deletes a single attachment by its primary key.
     *
     * @param id the attachment identifier
     */
    public void destroy(Integer id) {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            FeedbackAttachment attachment = em.find(FeedbackAttachment.class, id);
            if (attachment != null) {
                em.remove(attachment);
            }
            em.getTransaction().commit();
        } catch (RuntimeException ex) {
            if (em != null && em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }
}
