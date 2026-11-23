package dao;

import dto.FeedbackAttachment;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for FeedbackAttachment entities.
 */
public class FeedbackAttachmentJpaController extends BaseJpaDao<FeedbackAttachment, Integer> {

    public FeedbackAttachmentJpaController(EntityManagerFactory emf) {
        super(emf, FeedbackAttachment.class);
    }

    public void create(FeedbackAttachment attachment) {
        inTxVoid(em -> {
            if (attachment.getUploadedAt() == null) {
                attachment.setUploadedAt(new Date());
            }
            em.persist(attachment);
        });
    }

    public List<FeedbackAttachment> findByFeedbackId(Integer feedbackId) {
        return queryList(
                "SELECT a FROM FeedbackAttachment a WHERE a.feedback.feedbackId = ?1 ORDER BY a.attachmentId ASC",
                FeedbackAttachment.class, feedbackId);
    }

    /**
     * Finds attachments for many feedback ids in one query, ordered by feedback then attachment id.
     */
    public List<FeedbackAttachment> findByFeedbackIds(List<Integer> feedbackIds) {
        if (feedbackIds == null || feedbackIds.isEmpty()) {
            return Collections.emptyList();
        }
        return withEm(em -> em.createQuery(
                "SELECT a FROM FeedbackAttachment a WHERE a.feedback.feedbackId IN :ids "
                + "ORDER BY a.feedback.feedbackId ASC, a.attachmentId ASC",
                FeedbackAttachment.class)
                .setParameter("ids", feedbackIds)
                .getResultList());
    }
}
