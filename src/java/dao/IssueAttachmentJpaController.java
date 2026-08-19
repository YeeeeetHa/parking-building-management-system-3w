package dao;

import dto.IssueAttachment;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for IssueAttachment entities.
 * Handles CRUD operations for file attachments linked to customer-reported issues.
 *
 * @author SmartParking Team
 */
public class IssueAttachmentJpaController implements Serializable {

    private static final long serialVersionUID = 1L;

    private EntityManagerFactory emf = null;

    public IssueAttachmentJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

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
     * Persists a new IssueAttachment entity.
     *
     * @param attachment the entity to persist
     */
    public void create(IssueAttachment attachment) {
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
     * Finds all attachments linked to a specific customer issue.
     *
     * @param issueId the customer issue identifier
     * @return list of attachments, ordered by attachment ID ascending
     */
    public List<IssueAttachment> findByIssueId(Integer issueId) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery<IssueAttachment> cq = em.getCriteriaBuilder()
                    .createQuery(IssueAttachment.class);
            Root<IssueAttachment> root = cq.from(IssueAttachment.class);
            cq.select(root)
              .where(em.getCriteriaBuilder().equal(root.get("issue").get("customerIssueId"), issueId))
              .orderBy(em.getCriteriaBuilder().asc(root.get("attachmentId")));
            return em.createQuery(cq).getResultList();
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
            IssueAttachment attachment = em.find(IssueAttachment.class, id);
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
