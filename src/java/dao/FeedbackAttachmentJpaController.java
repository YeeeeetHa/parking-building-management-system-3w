package dao;

import dto.CaseAttachment;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for {@link CaseAttachment} linked to feedback cases.
 */
public class FeedbackAttachmentJpaController extends BaseJpaDao<CaseAttachment, Integer> {

    public FeedbackAttachmentJpaController(EntityManagerFactory emf) {
        super(emf, CaseAttachment.class);
    }

    public void create(CaseAttachment attachment) {
        inTxVoid(em -> {
            if (attachment.getUploadedAt() == null) {
                attachment.setUploadedAt(new Date());
            }
            em.persist(attachment);
        });
    }

    public List<CaseAttachment> findByFeedbackId(Integer feedbackId) {
        return queryList(
                "SELECT a FROM CaseAttachment a WHERE a.supportCase.caseId = ?1 ORDER BY a.attachmentId ASC",
                CaseAttachment.class, feedbackId);
    }

    /**
     * Finds attachments for many feedback ids in one query, ordered by case then attachment id.
     */
    public List<CaseAttachment> findByFeedbackIds(List<Integer> feedbackIds) {
        if (feedbackIds == null || feedbackIds.isEmpty()) {
            return Collections.emptyList();
        }
        return withEm(em -> em.createQuery(
                "SELECT a FROM CaseAttachment a WHERE a.supportCase.caseId IN :ids "
                + "ORDER BY a.supportCase.caseId ASC, a.attachmentId ASC",
                CaseAttachment.class)
                .setParameter("ids", feedbackIds)
                .getResultList());
    }
}
