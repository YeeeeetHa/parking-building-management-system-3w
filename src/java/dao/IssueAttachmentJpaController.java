package dao;

import dto.CaseAttachment;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for {@link CaseAttachment} linked to customer issue cases.
 */
public class IssueAttachmentJpaController extends BaseJpaDao<CaseAttachment, Integer> {

    public IssueAttachmentJpaController(EntityManagerFactory emf) {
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

    public List<CaseAttachment> findByIssueId(Integer issueId) {
        return queryList(
                "SELECT a FROM CaseAttachment a WHERE a.supportCase.caseId = ?1 ORDER BY a.attachmentId ASC",
                CaseAttachment.class, issueId);
    }
}
