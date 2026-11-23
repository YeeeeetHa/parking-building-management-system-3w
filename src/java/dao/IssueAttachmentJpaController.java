package dao;

import dto.IssueAttachment;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for IssueAttachment entities.
 */
public class IssueAttachmentJpaController extends BaseJpaDao<IssueAttachment, Integer> {

    public IssueAttachmentJpaController(EntityManagerFactory emf) {
        super(emf, IssueAttachment.class);
    }

    public void create(IssueAttachment attachment) {
        inTxVoid(em -> {
            if (attachment.getUploadedAt() == null) {
                attachment.setUploadedAt(new Date());
            }
            em.persist(attachment);
        });
    }

    public List<IssueAttachment> findByIssueId(Integer issueId) {
        return queryList(
                "SELECT a FROM IssueAttachment a WHERE a.issue.customerIssueId = ?1 ORDER BY a.attachmentId ASC",
                IssueAttachment.class, issueId);
    }
}
