package dao;

import dto.Staff;
import dto.SupportCase;
import dto.Ticket;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for customer issue cases stored in {@link SupportCase} ({@code case_category = 'ISSUE'}).
 */
public class CustomerIssueJpaController extends BaseJpaDao<SupportCase, Integer> {

    public CustomerIssueJpaController(EntityManagerFactory emf) {
        super(emf, SupportCase.class);
    }

    public Integer createIssue(SupportCase issue) {
        Date now = new Date();
        issue.setCaseCategory("ISSUE");
        issue.setCreatedAt(now);
        issue.setUpdatedAt(now);
        issue.setStatus(FeedbackJpaController.normalizeStatus(issue.getStatus()));
        issue.setPriority(FeedbackJpaController.normalizePriority(issue.getPriority()));
        // Enforce CK_sc_issue_anchor: keep only one anchor (ticket > booking > pass)
        if (issue.getTicket() != null) {
            issue.setBooking(null);
            issue.setPass(null);
        } else if (issue.getBooking() != null) {
            issue.setPass(null);
        }
        persistEntity(issue);
        return issue.getCaseId();
    }

    public SupportCase findIssue(Integer id) {
        SupportCase sc = findById(id);
        return sc != null && "ISSUE".equalsIgnoreCase(sc.getCaseCategory()) ? sc : null;
    }

    public List<SupportCase> findAllIssues() {
        return queryList(
                "SELECT i FROM SupportCase i WHERE i.caseCategory = 'ISSUE' ORDER BY i.caseId ASC",
                SupportCase.class);
    }

    public List<SupportCase> findIssuesByCustomerId(Integer customerId) {
        return queryList(
                "SELECT i FROM SupportCase i WHERE i.caseCategory = 'ISSUE' AND i.customer.customerId = ?1 "
                + "ORDER BY i.createdAt DESC, i.caseId DESC",
                SupportCase.class, customerId);
    }

    public Ticket findLatestTicketByBookingId(Integer bookingId) {
        return queryFirst("SELECT t FROM Ticket t WHERE t.booking.bookingId = ?1 ORDER BY t.ticketId DESC",
                Ticket.class, bookingId);
    }

    public SupportCase updateIssue(Integer id, String status, String staffResponse,
            String staffNote, Staff handledBy) {
        return transitionIssue(id, status, null, false, staffResponse, staffNote, handledBy);
    }

    public SupportCase applyAction(Integer id, String status, String staffAction,
            String staffResponse, String staffNote, Staff handledBy) {
        return transitionIssue(id, status, staffAction, true, staffResponse, staffNote, handledBy);
    }

    private SupportCase transitionIssue(Integer id, String status, String staffAction,
            boolean setAction, String staffResponse, String staffNote, Staff handledBy) {
        return inTx(em -> {
            SupportCase issue = em.find(SupportCase.class, id);
            if (issue == null || !"ISSUE".equalsIgnoreCase(issue.getCaseCategory())) {
                em.getTransaction().rollback();
                return null;
            }
            String normalizedStatus = null;
            if (status != null && !status.trim().isEmpty()) {
                normalizedStatus = FeedbackJpaController.normalizeStatus(status);
                issue.setStatus(normalizedStatus);
            }
            if (setAction) {
                issue.setStaffAction(staffAction != null ? staffAction.trim().toUpperCase(Locale.ROOT) : null);
            }
            issue.setStaffResponse(staffResponse);
            issue.setStaffNote(staffNote);
            if (handledBy != null && handledBy.getStaffId() != null) {
                issue.setHandledByStaff(em.getReference(Staff.class, handledBy.getStaffId()));
            }
            issue.setUpdatedAt(new Date());
            if (("RESOLVED".equalsIgnoreCase(normalizedStatus) || "REJECTED".equalsIgnoreCase(normalizedStatus)
                    || "CLOSED".equalsIgnoreCase(normalizedStatus)) && issue.getResolvedAt() == null) {
                issue.setResolvedAt(new Date());
            }
            return issue;
        });
    }
}
