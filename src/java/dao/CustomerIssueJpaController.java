package dao;

import dto.Customerissue;
import dto.Staff;
import dto.Ticket;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for the Customer_issue entity.
 */
public class CustomerIssueJpaController extends BaseJpaDao<Customerissue, Integer> {

    public CustomerIssueJpaController(EntityManagerFactory emf) {
        super(emf, Customerissue.class);
    }

    public Integer createIssue(Customerissue issue) {
        Date now = new Date();
        issue.setCreatedAt(now);
        issue.setUpdatedAt(now);
        if (issue.getStatus() == null || issue.getStatus().trim().isEmpty()) {
            issue.setStatus("open");
        }
        if (issue.getPriority() == null || issue.getPriority().trim().isEmpty()) {
            issue.setPriority("medium");
        }
        persistEntity(issue);
        return issue.getCustomerIssueId();
    }

    public Customerissue findIssue(Integer id) {
        return findById(id);
    }

    public List<Customerissue> findAllIssues() {
        return queryList("SELECT i FROM Customerissue i ORDER BY i.customerIssueId ASC", Customerissue.class);
    }

    public List<Customerissue> findIssuesByCustomerId(Integer customerId) {
        return queryList(
                "SELECT i FROM Customerissue i WHERE i.customer.customerId = ?1 "
                + "ORDER BY i.createdAt DESC, i.customerIssueId DESC",
                Customerissue.class, customerId);
    }

    public Ticket findLatestTicketByBookingId(Integer bookingId) {
        return queryFirst("SELECT t FROM Ticket t WHERE t.bookingId = ?1 ORDER BY t.ticketId DESC", Ticket.class, bookingId);
    }

    public Customerissue updateIssue(Integer id, String status, String staffResponse,
            String staffNote, Staff handledBy) {
        return transitionIssue(id, status, null, false, staffResponse, staffNote, handledBy);
    }

    public Customerissue applyAction(Integer id, String status, String staffAction,
            String staffResponse, String staffNote, Staff handledBy) {
        return transitionIssue(id, status, staffAction, true, staffResponse, staffNote, handledBy);
    }

    private Customerissue transitionIssue(Integer id, String status, String staffAction,
            boolean setAction, String staffResponse, String staffNote, Staff handledBy) {
        return inTx(em -> {
            Customerissue issue = em.find(Customerissue.class, id);
            if (issue == null) {
                em.getTransaction().rollback();
                return null;
            }
            if (status != null && !status.trim().isEmpty()) {
                issue.setStatus(status);
            }
            if (setAction) {
                issue.setStaffAction(staffAction);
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
            return issue;
        });
    }
}
