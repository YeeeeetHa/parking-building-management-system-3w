package dao;

import dto.Building;
import dto.Floor;
import dto.Parkingarea;
import dto.Shifttemplate;
import dto.Staff;
import dto.Staffassignment;
import java.io.Serializable;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * Data access for staff shift assignments ({@code Staff_assignment}).
 */
public class StaffassignmentJpaController implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_SCHEDULED = "SCHEDULED";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    private final EntityManagerFactory emf;

    public StaffassignmentJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public Staffassignment find(Integer id) {
        if (id == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            TypedQuery<Staffassignment> query = em.createQuery(
                    "SELECT a FROM Staffassignment a "
                    + "JOIN FETCH a.staffId "
                    + "JOIN FETCH a.assignedByStaffId "
                    + "JOIN FETCH a.buildingId "
                    + "LEFT JOIN FETCH a.floorId "
                    + "LEFT JOIN FETCH a.areaId "
                    + "LEFT JOIN FETCH a.shiftTemplateId "
                    + "WHERE a.assignmentId = :id",
                    Staffassignment.class);
            query.setParameter("id", id);
            List<Staffassignment> rows = query.getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    public Staffassignment create(Staff staff, Staff assignedBy, Building building,
            Floor floor, Parkingarea area, String dutyType, Date startAt, Date endAt, String note) {
        return create(staff, assignedBy, building, floor, area, dutyType, startAt, endAt, note, null);
    }

    public Staffassignment create(Staff staff, Staff assignedBy, Building building,
            Floor floor, Parkingarea area, String dutyType, Date startAt, Date endAt, String note,
            Shifttemplate template) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Date now = new Date();
            Staffassignment assignment = new Staffassignment();
            assignment.setStaffId(em.getReference(Staff.class, staff.getStaffId()));
            assignment.setAssignedByStaffId(em.getReference(Staff.class, assignedBy.getStaffId()));
            assignment.setBuildingId(em.getReference(Building.class, building.getBuildingId()));
            if (floor != null) {
                assignment.setFloorId(em.getReference(Floor.class, floor.getFloorId()));
            }
            if (area != null) {
                assignment.setAreaId(em.getReference(Parkingarea.class, area.getAreaId()));
            }
            if (template != null && template.getShiftTemplateId() != null) {
                assignment.setShiftTemplateId(
                        em.getReference(Shifttemplate.class, template.getShiftTemplateId()));
            }
            assignment.setDutyType(dutyType);
            assignment.setStartAt(startAt);
            assignment.setEndAt(endAt);
            assignment.setStatus(STATUS_SCHEDULED);
            assignment.setNote(note);
            assignment.setCreatedAt(now);
            assignment.setUpdatedAt(now);
            em.persist(assignment);
            em.getTransaction().commit();
            return find(assignment.getAssignmentId());
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    /**
     * Updates a SCHEDULED assignment. Returns null if not found or not editable.
     */
    public Staffassignment updateScheduled(Integer assignmentId, Staff staff, Building building,
            Floor floor, Parkingarea area, String dutyType, Date startAt, Date endAt, String note) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staffassignment assignment = em.find(Staffassignment.class, assignmentId);
            if (assignment == null) {
                em.getTransaction().rollback();
                return null;
            }
            if (!STATUS_SCHEDULED.equalsIgnoreCase(assignment.getStatus())) {
                em.getTransaction().rollback();
                throw new IllegalStateException("ONLY_SCHEDULED_EDITABLE");
            }
            assignment.setStaffId(em.getReference(Staff.class, staff.getStaffId()));
            assignment.setBuildingId(em.getReference(Building.class, building.getBuildingId()));
            assignment.setFloorId(floor == null ? null : em.getReference(Floor.class, floor.getFloorId()));
            assignment.setAreaId(area == null ? null : em.getReference(Parkingarea.class, area.getAreaId()));
            assignment.setDutyType(dutyType);
            assignment.setStartAt(startAt);
            assignment.setEndAt(endAt);
            assignment.setNote(note);
            assignment.setUpdatedAt(new Date());
            em.merge(assignment);
            em.getTransaction().commit();
            return find(assignmentId);
        } catch (IllegalStateException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    public Staffassignment transitionStatus(Integer assignmentId, String newStatus) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staffassignment assignment = em.find(Staffassignment.class, assignmentId);
            if (assignment == null) {
                em.getTransaction().rollback();
                return null;
            }
            String current = assignment.getStatus() == null ? "" : assignment.getStatus().trim().toUpperCase();
            String target = newStatus == null ? "" : newStatus.trim().toUpperCase();
            if (STATUS_ACTIVE.equals(target)) {
                if (!STATUS_SCHEDULED.equals(current)) {
                    em.getTransaction().rollback();
                    throw new IllegalStateException("START_REQUIRES_SCHEDULED");
                }
            } else if (STATUS_COMPLETED.equals(target)) {
                if (!STATUS_ACTIVE.equals(current)) {
                    em.getTransaction().rollback();
                    throw new IllegalStateException("COMPLETE_REQUIRES_ACTIVE");
                }
            } else if (STATUS_CANCELLED.equals(target)) {
                if (!STATUS_SCHEDULED.equals(current)) {
                    em.getTransaction().rollback();
                    throw new IllegalStateException("CANCEL_REQUIRES_SCHEDULED");
                }
            } else {
                em.getTransaction().rollback();
                throw new IllegalStateException("INVALID_STATUS");
            }
            assignment.setStatus(target);
            assignment.setUpdatedAt(new Date());
            em.merge(assignment);
            em.getTransaction().commit();
            return find(assignmentId);
        } catch (IllegalStateException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    public List<Staffassignment> list(Date from, Date to, Integer buildingId, String status, Integer staffId) {
        EntityManager em = getEntityManager();
        try {
            StringBuilder jpql = new StringBuilder(
                    "SELECT DISTINCT a FROM Staffassignment a "
                    + "JOIN FETCH a.staffId "
                    + "JOIN FETCH a.assignedByStaffId "
                    + "JOIN FETCH a.buildingId "
                    + "LEFT JOIN FETCH a.floorId "
                    + "LEFT JOIN FETCH a.areaId "
                    + "LEFT JOIN FETCH a.shiftTemplateId "
                    + "WHERE 1=1");
            if (from != null) {
                jpql.append(" AND a.endAt >= :from");
            }
            if (to != null) {
                jpql.append(" AND a.startAt <= :to");
            }
            if (buildingId != null) {
                jpql.append(" AND a.buildingId.buildingId = :buildingId");
            }
            if (status != null && !status.trim().isEmpty()) {
                jpql.append(" AND UPPER(a.status) = :status");
            }
            if (staffId != null) {
                jpql.append(" AND a.staffId.staffId = :staffId");
            }
            jpql.append(" ORDER BY a.startAt ASC, a.assignmentId ASC");

            TypedQuery<Staffassignment> query = em.createQuery(jpql.toString(), Staffassignment.class);
            if (from != null) {
                query.setParameter("from", from);
            }
            if (to != null) {
                query.setParameter("to", to);
            }
            if (buildingId != null) {
                query.setParameter("buildingId", buildingId);
            }
            if (status != null && !status.trim().isEmpty()) {
                query.setParameter("status", status.trim().toUpperCase());
            }
            if (staffId != null) {
                query.setParameter("staffId", staffId);
            }
            return query.getResultList();
        } finally {
            em.close();
        }
    }

    public List<Staffassignment> listByStaffId(Integer staffId, Date from, Date to) {
        return list(from, to, null, null, staffId);
    }

    public List<Staffassignment> listOnDuty(Integer buildingId) {
        return list(null, null, buildingId, STATUS_ACTIVE, null);
    }

    /**
     * Returns true when another SCHEDULED or ACTIVE assignment for the same staff
     * overlaps the given time window. Overlap rule: existing.start &lt; end AND existing.end &gt; start.
     */
    public boolean hasOverlap(Integer staffId, Date startAt, Date endAt, Integer excludeAssignmentId) {
        if (staffId == null || startAt == null || endAt == null) {
            return false;
        }
        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT COUNT(a) FROM Staffassignment a "
                    + "WHERE a.staffId.staffId = :staffId "
                    + "AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE') "
                    + "AND a.startAt < :endAt AND a.endAt > :startAt";
            if (excludeAssignmentId != null) {
                jpql += " AND a.assignmentId <> :excludeId";
            }
            TypedQuery<Long> query = em.createQuery(jpql, Long.class);
            query.setParameter("staffId", staffId);
            query.setParameter("startAt", startAt);
            query.setParameter("endAt", endAt);
            if (excludeAssignmentId != null) {
                query.setParameter("excludeId", excludeAssignmentId);
            }
            Long count = query.getSingleResult();
            return count != null && count.longValue() > 0L;
        } finally {
            em.close();
        }
    }

    /**
     * True when another SCHEDULED or ACTIVE assignment already occupies this
     * coverage post. A post is one board cell: building + floor + shift
     * template + the calendar day the shift starts. Time-window overlap with a
     * different template (for example Night 12:00–05:00 vs Morning 06:00–14:00)
     * does not fill this cell; staff double-booking is still blocked by
     * {@link #hasOverlap}.
     */
    public boolean isPostFilled(Integer buildingId, Integer floorId, Date startAt, Date endAt,
            Integer excludeAssignmentId) {
        return isPostFilled(buildingId, floorId, startAt, endAt, excludeAssignmentId, null);
    }

    public boolean isPostFilled(Integer buildingId, Integer floorId, Date startAt, Date endAt,
            Integer excludeAssignmentId, Integer shiftTemplateId) {
        return countPostAssignments(buildingId, floorId, startAt, endAt, excludeAssignmentId,
                shiftTemplateId) > 0L;
    }

    public long countPostAssignments(Integer buildingId, Integer floorId, Date startAt, Date endAt,
            Integer excludeAssignmentId) {
        return countPostAssignments(buildingId, floorId, startAt, endAt, excludeAssignmentId, null);
    }

    public long countPostAssignments(Integer buildingId, Integer floorId, Date startAt, Date endAt,
            Integer excludeAssignmentId, Integer shiftTemplateId) {
        if (buildingId == null || floorId == null || startAt == null || endAt == null) {
            return 0L;
        }
        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT COUNT(a) FROM Staffassignment a "
                    + "WHERE a.buildingId.buildingId = :buildingId "
                    + "AND a.floorId.floorId = :floorId "
                    + "AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE') ";
            if (excludeAssignmentId != null) {
                jpql += " AND a.assignmentId <> :excludeId";
            }
            if (shiftTemplateId != null) {
                jpql += " AND ((a.shiftTemplateId IS NOT NULL "
                        + "AND a.shiftTemplateId.shiftTemplateId = :templateId "
                        + "AND a.startAt >= :dayStart AND a.startAt < :nextDay) "
                        + "OR (a.shiftTemplateId IS NULL "
                        + "AND a.startAt < :endAt AND a.endAt > :startAt))";
            } else {
                jpql += " AND a.startAt < :endAt AND a.endAt > :startAt";
            }
            TypedQuery<Long> query = em.createQuery(jpql, Long.class);
            query.setParameter("buildingId", buildingId);
            query.setParameter("floorId", floorId);
            if (excludeAssignmentId != null) {
                query.setParameter("excludeId", excludeAssignmentId);
            }
            if (shiftTemplateId != null) {
                Date dayStart = startOfDay(startAt);
                query.setParameter("templateId", shiftTemplateId);
                query.setParameter("dayStart", dayStart);
                query.setParameter("nextDay", addDays(dayStart, 1));
                query.setParameter("startAt", startAt);
                query.setParameter("endAt", endAt);
            } else {
                query.setParameter("startAt", startAt);
                query.setParameter("endAt", endAt);
            }
            Long count = query.getSingleResult();
            return count == null ? 0L : count.longValue();
        } finally {
            em.close();
        }
    }

    public Staffassignment findFirstOverlap(Integer staffId, Date startAt, Date endAt) {
        if (staffId == null || startAt == null || endAt == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            TypedQuery<Staffassignment> query = em.createQuery(
                    "SELECT a FROM Staffassignment a "
                    + "JOIN FETCH a.staffId "
                    + "JOIN FETCH a.assignedByStaffId "
                    + "JOIN FETCH a.buildingId "
                    + "LEFT JOIN FETCH a.floorId "
                    + "LEFT JOIN FETCH a.areaId "
                    + "LEFT JOIN FETCH a.shiftTemplateId "
                    + "WHERE a.staffId.staffId = :staffId "
                    + "AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE') "
                    + "AND a.startAt < :endAt AND a.endAt > :startAt "
                    + "ORDER BY a.startAt ASC",
                    Staffassignment.class);
            query.setParameter("staffId", staffId);
            query.setParameter("startAt", startAt);
            query.setParameter("endAt", endAt);
            query.setMaxResults(1);
            List<Staffassignment> rows = query.getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    public Staffassignment findPostAssignmentForStaff(Integer staffId, Integer buildingId, Integer floorId,
            Date startAt, Date endAt) {
        return findPostAssignmentForStaff(staffId, buildingId, floorId, startAt, endAt, null);
    }

    public Staffassignment findPostAssignmentForStaff(Integer staffId, Integer buildingId, Integer floorId,
            Date startAt, Date endAt, Integer shiftTemplateId) {
        if (staffId == null || buildingId == null || floorId == null || startAt == null || endAt == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT a FROM Staffassignment a "
                    + "JOIN FETCH a.staffId "
                    + "JOIN FETCH a.assignedByStaffId "
                    + "JOIN FETCH a.buildingId "
                    + "LEFT JOIN FETCH a.floorId "
                    + "LEFT JOIN FETCH a.areaId "
                    + "LEFT JOIN FETCH a.shiftTemplateId "
                    + "WHERE a.staffId.staffId = :staffId "
                    + "AND a.buildingId.buildingId = :buildingId "
                    + "AND a.floorId.floorId = :floorId "
                    + "AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE') ";
            if (shiftTemplateId != null) {
                jpql += "AND ((a.shiftTemplateId IS NOT NULL "
                        + "AND a.shiftTemplateId.shiftTemplateId = :templateId "
                        + "AND a.startAt >= :dayStart AND a.startAt < :nextDay) "
                        + "OR (a.shiftTemplateId IS NULL "
                        + "AND a.startAt < :endAt AND a.endAt > :startAt)) ";
            } else {
                jpql += "AND a.startAt < :endAt AND a.endAt > :startAt ";
            }
            jpql += "ORDER BY a.startAt ASC";
            TypedQuery<Staffassignment> query = em.createQuery(jpql, Staffassignment.class);
            query.setParameter("staffId", staffId);
            query.setParameter("buildingId", buildingId);
            query.setParameter("floorId", floorId);
            if (shiftTemplateId != null) {
                Date dayStart = startOfDay(startAt);
                query.setParameter("templateId", shiftTemplateId);
                query.setParameter("dayStart", dayStart);
                query.setParameter("nextDay", addDays(dayStart, 1));
                query.setParameter("startAt", startAt);
                query.setParameter("endAt", endAt);
            } else {
                query.setParameter("startAt", startAt);
                query.setParameter("endAt", endAt);
            }
            query.setMaxResults(1);
            List<Staffassignment> rows = query.getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    /** Loads a floor with its building eagerly for hierarchy checks. */
    public Floor findFloorWithBuilding(Integer floorId) {
        if (floorId == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            TypedQuery<Floor> query = em.createQuery(
                    "SELECT f FROM Floor f LEFT JOIN FETCH f.buildingId WHERE f.floorId = :id",
                    Floor.class);
            query.setParameter("id", floorId);
            List<Floor> rows = query.getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    /** Loads a parking area with floor and building eagerly for hierarchy checks. */
    public Parkingarea findAreaWithHierarchy(Integer areaId) {
        if (areaId == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            TypedQuery<Parkingarea> query = em.createQuery(
                    "SELECT a FROM Parkingarea a "
                    + "LEFT JOIN FETCH a.floorId f "
                    + "LEFT JOIN FETCH f.buildingId "
                    + "WHERE a.areaId = :id",
                    Parkingarea.class);
            query.setParameter("id", areaId);
            List<Parkingarea> rows = query.getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    /** Active floors of a building, ordered by floor code. */
    public List<Floor> listActiveFloorsByBuilding(Integer buildingId) {
        if (buildingId == null) {
            return java.util.Collections.emptyList();
        }
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT f FROM Floor f LEFT JOIN FETCH f.buildingId "
                    + "WHERE f.buildingId.buildingId = :buildingId "
                    + "AND (f.isActive = true OR UPPER(f.status) = 'ACTIVE') "
                    + "ORDER BY f.floorCode",
                    Floor.class)
                    .setParameter("buildingId", buildingId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /** Active parking areas of a floor, ordered by area code. */
    public List<Parkingarea> listActiveAreasByFloor(Integer floorId) {
        if (floorId == null) {
            return java.util.Collections.emptyList();
        }
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT a FROM Parkingarea a LEFT JOIN FETCH a.floorId "
                    + "WHERE a.floorId.floorId = :floorId "
                    + "AND (a.isActive = true OR UPPER(a.status) = 'ACTIVE') "
                    + "ORDER BY a.areaCode",
                    Parkingarea.class)
                    .setParameter("floorId", floorId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    private static Date startOfDay(Date value) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(value);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    private static Date addDays(Date value, int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(value);
        calendar.add(Calendar.DATE, days);
        return calendar.getTime();
    }
}
