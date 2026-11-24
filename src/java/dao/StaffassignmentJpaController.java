package dao;

import dto.Shifttemplate;
import dto.Staff;
import dto.Staffassignment;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * Data access for staff shift assignments ({@code staff_assignment}).
 */
public class StaffassignmentJpaController extends BaseJpaDao<Staffassignment, Integer> {

    public static final String STATUS_SCHEDULED = "SCHEDULED";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private static final String BASE_FETCH =
            "SELECT a FROM Staffassignment a "
            + "JOIN FETCH a.staffId "
            + "JOIN FETCH a.assignedByStaffId "
            + "LEFT JOIN FETCH a.shiftTemplateId ";

    public StaffassignmentJpaController(EntityManagerFactory emf) {
        super(emf, Staffassignment.class);
    }

    public Staffassignment find(Integer id) {
        return id == null ? null : queryFirst(BASE_FETCH + "WHERE a.assignmentId = ?1", Staffassignment.class, id);
    }

    public Staffassignment create(Staff staff, Staff assignedBy,
            String dutyType, Date startAt, Date endAt, String note,
            Shifttemplate template) {
        Integer id = inTx(em -> {
            Date now = new Date();
            Staffassignment assignment = new Staffassignment();
            assignment.setStaffId(em.getReference(Staff.class, staff.getStaffId()));
            assignment.setAssignedByStaffId(em.getReference(Staff.class, assignedBy.getStaffId()));

            if (template != null && template.getShiftTemplateId() != null) {
                assignment.setShiftTemplateId(em.getReference(Shifttemplate.class, template.getShiftTemplateId()));
            }
            assignment.setDutyType(dutyType != null ? dutyType.trim().toUpperCase() : "BOTH");
            assignment.setStartAt(startAt);
            assignment.setEndAt(endAt);
            assignment.setStatus(STATUS_SCHEDULED);
            assignment.setNote(note);
            assignment.setCreatedAt(now);
            assignment.setUpdatedAt(now);
            em.persist(assignment);
            em.flush();
            return assignment.getAssignmentId();
        });
        return find(id);
    }

    public Staffassignment updateScheduled(Integer assignmentId, Staff staff,
            String dutyType, Date startAt, Date endAt, String note) {
        Boolean updated = inTx(em -> {
            Staffassignment assignment = em.find(Staffassignment.class, assignmentId);
            if (assignment == null) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            if (!STATUS_SCHEDULED.equalsIgnoreCase(assignment.getStatus())) {
                em.getTransaction().rollback();
                throw new IllegalStateException("ONLY_SCHEDULED_EDITABLE");
            }
            assignment.setStaffId(em.getReference(Staff.class, staff.getStaffId()));
            assignment.setDutyType(dutyType != null ? dutyType.trim().toUpperCase() : "BOTH");
            assignment.setStartAt(startAt);
            assignment.setEndAt(endAt);
            assignment.setNote(note);
            assignment.setUpdatedAt(new Date());
            em.merge(assignment);
            return Boolean.TRUE;
        });
        return Boolean.TRUE.equals(updated) ? find(assignmentId) : null;
    }

    public Staffassignment transitionStatus(Integer assignmentId, String newStatus) {
        Boolean updated = inTx(em -> {
            Staffassignment assignment = em.find(Staffassignment.class, assignmentId);
            if (assignment == null) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            String current = assignment.getStatus() == null ? "" : assignment.getStatus().trim().toUpperCase();
            String target = newStatus == null ? "" : newStatus.trim().toUpperCase();
            if (STATUS_ACTIVE.equals(target)) {
                if (!STATUS_SCHEDULED.equals(current)) {
                    throw new IllegalStateException("START_REQUIRES_SCHEDULED");
                }
            } else if (STATUS_COMPLETED.equals(target)) {
                if (!STATUS_ACTIVE.equals(current)) {
                    throw new IllegalStateException("COMPLETE_REQUIRES_ACTIVE");
                }
            } else if (STATUS_CANCELLED.equals(target)) {
                if (!STATUS_SCHEDULED.equals(current)) {
                    throw new IllegalStateException("CANCEL_REQUIRES_SCHEDULED");
                }
            } else {
                throw new IllegalStateException("INVALID_STATUS");
            }
            assignment.setStatus(target);
            assignment.setUpdatedAt(new Date());
            em.merge(assignment);
            return Boolean.TRUE;
        });
        return Boolean.TRUE.equals(updated) ? find(assignmentId) : null;
    }

    public List<Staffassignment> list(Date from, Date to, String status, Integer staffId) {
        return withEm(em -> {
            StringBuilder jpql = new StringBuilder(BASE_FETCH.replace("SELECT a ", "SELECT DISTINCT a ") + "WHERE 1=1");
            if (from != null) jpql.append(" AND a.endAt >= :from");
            if (to != null) jpql.append(" AND a.startAt <= :to");
            if (status != null && !status.trim().isEmpty()) jpql.append(" AND UPPER(a.status) = :status");
            if (staffId != null) jpql.append(" AND a.staffId.staffId = :staffId");
            jpql.append(" ORDER BY a.startAt ASC, a.assignmentId ASC");

            TypedQuery<Staffassignment> query = em.createQuery(jpql.toString(), Staffassignment.class);
            if (from != null) query.setParameter("from", from);
            if (to != null) query.setParameter("to", to);
            if (status != null && !status.trim().isEmpty()) query.setParameter("status", status.trim().toUpperCase());
            if (staffId != null) query.setParameter("staffId", staffId);
            return query.getResultList();
        });
    }

    public List<Staffassignment> listByStaffId(Integer staffId, Date from, Date to) {
        return list(from, to, null, staffId);
    }

    public List<Staffassignment> listOnDuty() {
        return list(null, null, STATUS_ACTIVE, null);
    }

    public boolean hasOverlap(Integer staffId, Date startAt, Date endAt, Integer excludeAssignmentId) {
        if (staffId == null || startAt == null || endAt == null) {
            return false;
        }
        return withEm(em -> {
            String jpql = "SELECT COUNT(a) FROM Staffassignment a WHERE a.staffId.staffId = :staffId "
                    + "AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE') AND a.startAt < :endAt AND a.endAt > :startAt"
                    + (excludeAssignmentId != null ? " AND a.assignmentId <> :excludeId" : "");
            TypedQuery<Long> query = em.createQuery(jpql, Long.class)
                    .setParameter("staffId", staffId)
                    .setParameter("startAt", startAt)
                    .setParameter("endAt", endAt);
            if (excludeAssignmentId != null) {
                query.setParameter("excludeId", excludeAssignmentId);
            }
            Long count = query.getSingleResult();
            return count != null && count.longValue() > 0L;
        });
    }

    public Staffassignment findFirstOverlap(Integer staffId, Date startAt, Date endAt) {
        if (staffId == null || startAt == null || endAt == null) {
            return null;
        }
        return queryFirst(
                BASE_FETCH + "WHERE a.staffId.staffId = ?1 AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE') "
                + "AND a.startAt < ?2 AND a.endAt > ?3 ORDER BY a.startAt ASC",
                Staffassignment.class, staffId, endAt, startAt);
    }
}
