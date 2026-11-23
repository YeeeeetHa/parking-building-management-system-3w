package dao;

import dto.Building;
import dto.Floor;
import dto.Parkingarea;
import dto.Shifttemplate;
import dto.Staff;
import dto.Staffassignment;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * Data access for staff shift assignments ({@code staff_assignment}).
 * Enforces exclusive-arc spatial target (building XOR floor XOR area).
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
            + "LEFT JOIN FETCH a.buildingId "
            + "LEFT JOIN FETCH a.floorId f "
            + "LEFT JOIN FETCH f.buildingId "
            + "LEFT JOIN FETCH a.areaId ar "
            + "LEFT JOIN FETCH ar.floorId af "
            + "LEFT JOIN FETCH af.buildingId "
            + "LEFT JOIN FETCH a.shiftTemplateId ";

    public StaffassignmentJpaController(EntityManagerFactory emf) {
        super(emf, Staffassignment.class);
    }

    public Staffassignment find(Integer id) {
        return id == null ? null : queryFirst(BASE_FETCH + "WHERE a.assignmentId = ?1", Staffassignment.class, id);
    }

    public Staffassignment create(Staff staff, Staff assignedBy, Building building,
            Floor floor, Parkingarea area, String dutyType, Date startAt, Date endAt, String note,
            Shifttemplate template) {
        Integer id = inTx(em -> {
            Date now = new Date();
            Staffassignment assignment = new Staffassignment();
            assignment.setStaffId(em.getReference(Staff.class, staff.getStaffId()));
            assignment.setAssignedByStaffId(em.getReference(Staff.class, assignedBy.getStaffId()));

            // Exclusive-arc spatial scope: deepest target only (area > floor > building)
            if (area != null && area.getAreaId() != null) {
                assignment.setAreaId(em.getReference(Parkingarea.class, area.getAreaId()));
            } else if (floor != null && floor.getFloorId() != null) {
                assignment.setFloorId(em.getReference(Floor.class, floor.getFloorId()));
            } else if (building != null && building.getBuildingId() != null) {
                assignment.setBuildingId(em.getReference(Building.class, building.getBuildingId()));
            }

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

    public Staffassignment updateScheduled(Integer assignmentId, Staff staff, Building building,
            Floor floor, Parkingarea area, String dutyType, Date startAt, Date endAt, String note) {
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
            if (area != null && area.getAreaId() != null) {
                assignment.setBuildingId(null);
                assignment.setFloorId(null);
                assignment.setAreaId(em.getReference(Parkingarea.class, area.getAreaId()));
            } else if (floor != null && floor.getFloorId() != null) {
                assignment.setBuildingId(null);
                assignment.setFloorId(em.getReference(Floor.class, floor.getFloorId()));
                assignment.setAreaId(null);
            } else if (building != null && building.getBuildingId() != null) {
                assignment.setBuildingId(em.getReference(Building.class, building.getBuildingId()));
                assignment.setFloorId(null);
                assignment.setAreaId(null);
            }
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

    public List<Staffassignment> list(Date from, Date to, Integer buildingId, String status, Integer staffId) {
        return withEm(em -> {
            StringBuilder jpql = new StringBuilder(BASE_FETCH.replace("SELECT a ", "SELECT DISTINCT a ") + "WHERE 1=1");
            if (from != null) jpql.append(" AND a.endAt >= :from");
            if (to != null) jpql.append(" AND a.startAt <= :to");
            if (buildingId != null) {
                jpql.append(" AND (a.buildingId.buildingId = :buildingId"
                        + " OR a.floorId.buildingId.buildingId = :buildingId"
                        + " OR a.areaId.floorId.buildingId.buildingId = :buildingId)");
            }
            if (status != null && !status.trim().isEmpty()) jpql.append(" AND UPPER(a.status) = :status");
            if (staffId != null) jpql.append(" AND a.staffId.staffId = :staffId");
            jpql.append(" ORDER BY a.startAt ASC, a.assignmentId ASC");

            TypedQuery<Staffassignment> query = em.createQuery(jpql.toString(), Staffassignment.class);
            if (from != null) query.setParameter("from", from);
            if (to != null) query.setParameter("to", to);
            if (buildingId != null) query.setParameter("buildingId", buildingId);
            if (status != null && !status.trim().isEmpty()) query.setParameter("status", status.trim().toUpperCase());
            if (staffId != null) query.setParameter("staffId", staffId);
            return query.getResultList();
        });
    }

    public List<Staffassignment> listByStaffId(Integer staffId, Date from, Date to) {
        return list(from, to, null, null, staffId);
    }

    public List<Staffassignment> listOnDuty(Integer buildingId) {
        return list(null, null, buildingId, STATUS_ACTIVE, null);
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

    public boolean isPostFilled(Integer buildingId, Integer floorId, Date startAt, Date endAt,
            Integer excludeAssignmentId, Integer shiftTemplateId) {
        return countPostAssignments(buildingId, floorId, startAt, endAt, excludeAssignmentId, shiftTemplateId) > 0L;
    }

    public long countPostAssignments(Integer buildingId, Integer floorId, Date startAt, Date endAt,
            Integer excludeAssignmentId, Integer shiftTemplateId) {
        if (buildingId == null || floorId == null || startAt == null || endAt == null) {
            return 0L;
        }
        return withEm(em -> {
            String jpql = "SELECT COUNT(a) FROM Staffassignment a LEFT JOIN a.floorId f LEFT JOIN a.areaId ar LEFT JOIN ar.floorId af "
                    + "WHERE (f.floorId = :floorId OR af.floorId = :floorId) "
                    + "AND (f.buildingId.buildingId = :buildingId OR af.buildingId.buildingId = :buildingId) "
                    + "AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE')"
                    + (excludeAssignmentId != null ? " AND a.assignmentId <> :excludeId" : "")
                    + postWindowPredicate(shiftTemplateId);
            TypedQuery<Long> query = em.createQuery(jpql, Long.class)
                    .setParameter("buildingId", buildingId)
                    .setParameter("floorId", floorId);
            bindPostWindowParams(query, startAt, endAt, excludeAssignmentId, shiftTemplateId);
            Long count = query.getSingleResult();
            return count == null ? 0L : count.longValue();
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

    public Staffassignment findPostAssignmentForStaff(Integer staffId, Integer buildingId, Integer floorId,
            Date startAt, Date endAt, Integer shiftTemplateId) {
        if (staffId == null || buildingId == null || floorId == null || startAt == null || endAt == null) {
            return null;
        }
        return withEm(em -> {
            String jpql = BASE_FETCH + "WHERE a.staffId.staffId = :staffId "
                    + "AND (a.floorId.floorId = :floorId OR a.areaId.floorId.floorId = :floorId) "
                    + "AND (a.floorId.buildingId.buildingId = :buildingId OR a.areaId.floorId.buildingId.buildingId = :buildingId) "
                    + "AND UPPER(a.status) IN ('SCHEDULED', 'ACTIVE')"
                    + postWindowPredicate(shiftTemplateId) + " ORDER BY a.startAt ASC";
            TypedQuery<Staffassignment> query = em.createQuery(jpql, Staffassignment.class)
                    .setParameter("staffId", staffId)
                    .setParameter("buildingId", buildingId)
                    .setParameter("floorId", floorId);
            bindPostWindowParams(query, startAt, endAt, null, shiftTemplateId);
            List<Staffassignment> rows = query.setMaxResults(1).getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        });
    }

    private static String postWindowPredicate(Integer shiftTemplateId) {
        if (shiftTemplateId != null) {
            return " AND ((a.shiftTemplateId IS NOT NULL AND a.shiftTemplateId.shiftTemplateId = :templateId "
                    + "AND a.startAt >= :dayStart AND a.startAt < :nextDay) "
                    + "OR (a.shiftTemplateId IS NULL AND a.startAt < :endAt AND a.endAt > :startAt))";
        }
        return " AND a.startAt < :endAt AND a.endAt > :startAt";
    }

    private static void bindPostWindowParams(TypedQuery<?> query, Date startAt, Date endAt,
            Integer excludeAssignmentId, Integer shiftTemplateId) {
        if (excludeAssignmentId != null) {
            query.setParameter("excludeId", excludeAssignmentId);
        }
        if (shiftTemplateId != null) {
            Date dayStart = startOfDay(startAt);
            query.setParameter("templateId", shiftTemplateId);
            query.setParameter("dayStart", dayStart);
            query.setParameter("nextDay", addDays(dayStart, 1));
        }
        query.setParameter("startAt", startAt);
        query.setParameter("endAt", endAt);
    }

    public Floor findFloorWithBuilding(Integer floorId) {
        return floorId == null ? null : queryFirst(
                "SELECT f FROM Floor f LEFT JOIN FETCH f.buildingId WHERE f.floorId = ?1",
                Floor.class, floorId);
    }

    public Parkingarea findAreaWithHierarchy(Integer areaId) {
        return areaId == null ? null : queryFirst(
                "SELECT a FROM Parkingarea a LEFT JOIN FETCH a.floorId f LEFT JOIN FETCH f.buildingId WHERE a.areaId = ?1",
                Parkingarea.class, areaId);
    }

    public List<Floor> listActiveFloorsByBuilding(Integer buildingId) {
        return buildingId == null ? Collections.emptyList() : queryList(
                "SELECT f FROM Floor f LEFT JOIN FETCH f.buildingId WHERE f.buildingId.buildingId = ?1 "
                + "AND UPPER(f.status) = 'ACTIVE' ORDER BY f.floorCode",
                Floor.class, buildingId);
    }

    public List<Parkingarea> listActiveAreasByFloor(Integer floorId) {
        return floorId == null ? Collections.emptyList() : queryList(
                "SELECT a FROM Parkingarea a LEFT JOIN FETCH a.floorId WHERE a.floorId.floorId = ?1 "
                + "AND UPPER(a.status) = 'ACTIVE' ORDER BY a.areaCode",
                Parkingarea.class, floorId);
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
