package controller;

import dao.StaffJpaController;
import dao.SystemNotificationJpaController;
import dto.Building;
import dto.Floor;
import dto.Parkingarea;
import dto.Parkingslot;
import dto.Pricingrules;
import dto.SystemNotification;
import dto.Vehicletype;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import javax.persistence.Query;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;
import dao.BuildingJpaController;
import dao.AuditlogJpaController;
import dao.FloorJpaController;
import dao.ParkingareaJpaController;
import dao.ParkingslotJpaController;
import dao.PricingrulesJpaController;
import dao.VehicletypeJpaController;

/**
 * Facility management controller responsible for administration of Buildings, Floors,
 * Areas (zones), Individual Parking Slots, and Vehicle Types.
 *
 * Exposes endpoints under /api/v1/admin/facility/* and /api/v1/admin/hierarchy/*:
 *   GET    /buildings
 *   POST   /buildings
 *   PUT    /buildings
 *   DELETE /buildings
 *
 *   GET    /floors
 *   POST   /floors
 *   PUT    /floors
 *   DELETE /floors
 *
 *   GET    /areas
 *   POST   /areas
 *   PUT    /areas
 *   DELETE /areas
 *
 *   GET    /slots
 *   POST   /slots
 *   PUT    /slots
 *   DELETE /slots
 *   POST   /slots/batch - batch operations for multi-select slots
 *
 *   GET    /vehicle-types
 *   POST   /vehicle-types
 *   PUT    /vehicle-types
 *   DELETE /vehicle-types
 */
@WebServlet(name = "FacilityManagementController", urlPatterns = {
    "/api/v1/buildings",
    "/api/v1/buildings/*",
    "/api/v1/floors",
    "/api/v1/floors/*",
    "/api/v1/areas",
    "/api/v1/areas/*",
    "/api/v1/slots",
    "/api/v1/slots/*",
    "/api/v1/vehicle-types",
    "/api/v1/vehicle-types/*"
})
public class FacilityManagementController extends BaseHttpServlet {

    private final BuildingJpaController buildingDao = JpaFactory.get(BuildingJpaController.class);
    private final FloorJpaController floorDao = JpaFactory.get(FloorJpaController.class);
    private final ParkingareaJpaController areaDao = JpaFactory.get(ParkingareaJpaController.class);
    private final ParkingslotJpaController slotDao = JpaFactory.get(ParkingslotJpaController.class);
    private final VehicletypeJpaController vehicleTypeDao = JpaFactory.get(VehicletypeJpaController.class);
    private final PricingrulesJpaController pricingRuleDao = JpaFactory.get(PricingrulesJpaController.class);
    private final AuditlogJpaController auditDao = JpaFactory.get(AuditlogJpaController.class);
    private final SessionManager sessionDao = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, DELETE, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        String servletPath = request.getServletPath();
        String[] segs = pathSegments(request);

        if ("/api/v1/buildings".equals(servletPath) && segs.length == 0) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
            listBuildings(request, response);
        } else if ("/api/v1/floors".equals(servletPath) && segs.length == 0) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
            listFloors(request, response);
        } else if ("/api/v1/areas".equals(servletPath) && segs.length == 0) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
            listAreas(request, response);
        } else if ("/api/v1/vehicle-types".equals(servletPath) && segs.length == 0) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
            listVehicleTypes(response);
        } else if ("/api/v1/slots".equals(servletPath)) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin") == null) return;
            if (segs.length == 0) {
                listSlots(response);
            } else if ((segs.length == 2 && "session".equals(segs[1]))
                    || (segs.length == 1 && "session".equals(segs[0]))) {
                getSlotSession(request, response);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) return;

        String servletPath = request.getServletPath();
        String[] segs = pathSegments(request);
        Map<String, String> body = readFormBody(request);

        try {
            if ("/api/v1/buildings".equals(servletPath) && segs.length == 0) {
                createBuilding(request, response, body);
            } else if ("/api/v1/floors".equals(servletPath) && segs.length == 0) {
                createFloor(request, response, body);
            } else if ("/api/v1/areas".equals(servletPath) && segs.length == 0) {
                createArea(request, response, body);
            } else if ("/api/v1/slots".equals(servletPath)) {
                if (segs.length == 0) {
                    createSlot(request, response, body);
                } else if (segs.length == 1 && ("bulk".equals(segs[0]) || "bulk-create".equals(segs[0]))) {
                    bulkCreateSlots(request, response, body);
                } else if (segs.length == 1 && "batch".equals(segs[0])) {
                    handleSlotsBatchAction(request, response, body);
                } else {
                    JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found: " + apiPath(request));
                }
            } else if ("/api/v1/vehicle-types".equals(servletPath) && segs.length == 0) {
                createVehicleType(request, response, body);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found: " + apiPath(request));
            }
        } catch (Exception e) {
            e.printStackTrace();
            String errMsg = e.getMessage() != null && !e.getMessage().trim().isEmpty() ? e.getMessage() : e.getClass().getSimpleName();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server error: " + errMsg);
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) return;

        String servletPath = request.getServletPath();
        String[] segs = pathSegments(request);
        if (segs.length > 1) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found: " + apiPath(request));
            return;
        }
        Map<String, String> body = readFormBody(request);
        injectPathEntityId(servletPath, segs, body);

        try {
            if ("/api/v1/buildings".equals(servletPath)) {
                updateBuilding(request, response, body);
            } else if ("/api/v1/floors".equals(servletPath)) {
                updateFloor(request, response, body);
            } else if ("/api/v1/areas".equals(servletPath)) {
                updateArea(request, response, body);
            } else if ("/api/v1/slots".equals(servletPath)) {
                updateSlot(request, response, body);
            } else if ("/api/v1/vehicle-types".equals(servletPath)) {
                updateVehicleType(request, response, body);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found: " + apiPath(request));
            }
        } catch (Exception e) {
            e.printStackTrace();
            String errMsg = e.getMessage() != null && !e.getMessage().trim().isEmpty() ? e.getMessage() : e.getClass().getSimpleName();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server error: " + errMsg);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        HelperUtils.setCorsHeaders(response, getAllowedMethods());

        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) return;

        String servletPath = request.getServletPath();
        String[] segs = pathSegments(request);
        if (segs.length > 1) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found: " + apiPath(request));
            return;
        }
        Map<String, String> body = readFormBody(request);
        injectPathEntityId(servletPath, segs, body);

        try {
            if ("/api/v1/buildings".equals(servletPath)) {
                deleteBuilding(request, response, body);
            } else if ("/api/v1/floors".equals(servletPath)) {
                deleteFloor(request, response, body);
            } else if ("/api/v1/areas".equals(servletPath)) {
                deleteArea(request, response, body);
            } else if ("/api/v1/slots".equals(servletPath)) {
                deleteSlot(request, response, body);
            } else if ("/api/v1/vehicle-types".equals(servletPath)) {
                deleteVehicleType(request, response, body);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found: " + apiPath(request));
            }
        } catch (Exception e) {
            e.printStackTrace();
            String errMsg = e.getMessage() != null && !e.getMessage().trim().isEmpty() ? e.getMessage() : e.getClass().getSimpleName();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Server error: " + errMsg);
        }
    }

    private void injectPathEntityId(String servletPath, String[] segs, Map<String, String> body) {
        if (segs == null || segs.length != 1) return;
        String idVal = segs[0];
        if ("/api/v1/buildings".equals(servletPath)) body.putIfAbsent("buildingId", idVal);
        else if ("/api/v1/floors".equals(servletPath)) body.putIfAbsent("floorId", idVal);
        else if ("/api/v1/areas".equals(servletPath)) body.putIfAbsent("areaId", idVal);
        else if ("/api/v1/slots".equals(servletPath)) body.putIfAbsent("slotId", idVal);
        else if ("/api/v1/vehicle-types".equals(servletPath)) body.putIfAbsent("vehicleTypeId", idVal);
    }

    // ---------- Helper: System Notification Broadcast ----------

    /**
     * Broadcasts a facility lifecycle or operational change event as a SystemNotification.
     */
    private void broadcastFacilityNotification(String eventType, String title, String body, String entityType, Integer entityId) {
        try {
            SystemNotification notif = new SystemNotification();
            notif.setEventType(eventType);
            notif.setTitle(title);
            notif.setBody(body);
            notif.setTargetRole("ALL");
            notif.setEntityType(entityType);
            notif.setEntityId(entityId);
            notif.setCreatedAt(new Date());
            notif.setIsRead(false);
            JpaFactory.get(SystemNotificationJpaController.class).create(notif);
        } catch (Exception ignored) {}
    }

    // ---------- Building Handlers ----------

    /** Lists all buildings with aggregated floor, zone, and slot metrics (sorted newest first). */
    private void listBuildings(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String statusFilter = request.getParameter("status");
        List<Building> buildings = new ArrayList<>(buildingDao.findBuildingEntities());
        if (statusFilter != null && !statusFilter.trim().isEmpty()) {
            String targetStatus = statusFilter.trim();
            buildings.removeIf(b -> !(b.getStatus() == null ? "ACTIVE" : b.getStatus().trim()).equalsIgnoreCase(targetStatus));
        }
        buildings.sort((a, b) -> Integer.compare(b.getBuildingId(), a.getBuildingId()));

        List<Floor> allFloors = floorDao.findFloorEntities();
        List<Parkingarea> allAreas = areaDao.findParkingareaEntities();
        List<Parkingslot> allSlots = slotDao.findParkingslotEntities();

        List<Map<String, Object>> items = new ArrayList<>();
        for (Building b : buildings) {
            int bId = b.getBuildingId();

            List<Floor> bFloors = allFloors.stream()
                .filter(f -> f.getBuildingId() != null && bId == f.getBuildingId().getBuildingId() && !"REMOVED".equalsIgnoreCase(f.getStatus()))
                .collect(java.util.stream.Collectors.toList());
            int totalFloors = bFloors.size();

            java.util.Set<Integer> bFloorIds = bFloors.stream().map(Floor::getFloorId).collect(java.util.stream.Collectors.toSet());
            List<Parkingarea> bAreas = allAreas.stream()
                .filter(a -> a.getFloorId() != null && bFloorIds.contains(a.getFloorId().getFloorId()) && !"REMOVED".equalsIgnoreCase(a.getStatus()))
                .collect(java.util.stream.Collectors.toList());
            int totalZones = bAreas.size();

            java.util.Set<Integer> bAreaIds = bAreas.stream().map(Parkingarea::getAreaId).collect(java.util.stream.Collectors.toSet());
            List<Parkingslot> bSlots = allSlots.stream()
                .filter(s -> s.getAreaId() != null && bAreaIds.contains(s.getAreaId().getAreaId()))
                .collect(java.util.stream.Collectors.toList());
            int totalSlots = bSlots.size();

            long occupiedCount = bSlots.stream().filter(s -> "OCCUPIED".equalsIgnoreCase(s.getStatus())).count();
            long availableCount = bSlots.stream().filter(s -> ("AVAILABLE".equalsIgnoreCase(s.getStatus()) || "EMPTY".equalsIgnoreCase(s.getStatus())) && Boolean.TRUE.equals(s.getIsActive())).count();

            items.add(JsonResponse.obj(
                    "buildingId", b.getBuildingId(), "code", JsonResponse.str(b.getCode()),
                    "name", JsonResponse.str(b.getName()), "address", JsonResponse.str(b.getAddress()),
                    "totalFloors", totalFloors, "totalZones", totalZones, "totalSlots", totalSlots,
                    "availableSlots", availableCount, "occupiedSlots", occupiedCount,
                    "status", b.getStatus() == null ? "ACTIVE" : b.getStatus(),
                    "createdAt", HelperUtils.formatIso(b.getCreatedAt())));
        }
        JsonResponse.send(response, items);
    }

    /** Creates a new building entity with default ACTIVE status. */
    private void createBuilding(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "code");
        String name = param(request, body, "name");
        String address = param(request, body, "address");
        if (code == null || code.trim().isEmpty() || name == null || name.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "code and name are required");
            return;
        }
        if (buildingDao.findBuildingByCode(code.trim()) != null) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT, "Building code already exists");
            return;
        }
        Building b = new Building();
        b.setCode(code.trim());
        b.setName(name.trim());
        b.setAddress(address);
        b.setStatus("ACTIVE");
        b.setCreatedAt(new Date());
        buildingDao.create(b);

        broadcastFacilityNotification("FACILITY_CREATED", "New Building Added: " + b.getName(),
                "Building '" + b.getCode() + "' (" + b.getName() + ") has been configured in the system.", "BUILDING", b.getBuildingId());

        JsonResponse.created(response, "buildingId", b.getBuildingId());
    }

    /** Updates an existing building entity or transitions its operational status. */
    private void updateBuilding(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "buildingId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Building b = buildingDao.findBuilding(id);
        if (b == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        String code = param(request, body, "code");
        String name = param(request, body, "name");
        String address = param(request, body, "address");
        String status = param(request, body, "status");

        if (code != null && !code.trim().isEmpty() && !code.trim().equalsIgnoreCase(b.getCode())) {
            Building existingWithCode = buildingDao.findBuildingByCode(code.trim());
            if (existingWithCode != null && !existingWithCode.getBuildingId().equals(id)) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Building code '" + code.trim() + "' already exists.");
                return;
            }
        }

        // Status transition handling
        if (status != null && !status.trim().isEmpty()) {
            String newStatus = status.trim().toUpperCase();
            String oldStatus = b.getStatus() == null ? "ACTIVE" : b.getStatus().trim().toUpperCase();

            if (!newStatus.equals(oldStatus)) {
                List<Floor> allFloors = floorDao.findFloorEntities();
                List<Parkingarea> allAreas = areaDao.findParkingareaEntities();
                List<Parkingslot> allSlots = slotDao.findParkingslotEntities();

                List<Floor> bFloors = allFloors.stream()
                    .filter(f -> f.getBuildingId() != null && id.equals(f.getBuildingId().getBuildingId()))
                    .collect(java.util.stream.Collectors.toList());
                java.util.Set<Integer> bFloorIds = bFloors.stream().map(Floor::getFloorId).collect(java.util.stream.Collectors.toSet());

                List<Parkingarea> bAreas = allAreas.stream()
                    .filter(a -> a.getFloorId() != null && bFloorIds.contains(a.getFloorId().getFloorId()))
                    .collect(java.util.stream.Collectors.toList());
                java.util.Set<Integer> bAreaIds = bAreas.stream().map(Parkingarea::getAreaId).collect(java.util.stream.Collectors.toSet());

                List<Parkingslot> bSlots = allSlots.stream()
                    .filter(s -> s.getAreaId() != null && bAreaIds.contains(s.getAreaId().getAreaId()))
                    .collect(java.util.stream.Collectors.toList());

                if ("INACTIVE".equals(newStatus)) {
                    // Immediate graceful deactivation: preserves active sessions, blocks new bookings
                    for (Floor f : bFloors) {
                        f.setStatus("INACTIVE");
                        floorDao.edit(f);
                    }
                    for (Parkingarea a : bAreas) {
                        a.setStatus("INACTIVE");
                        areaDao.edit(a);
                    }
                    for (Parkingslot s : bSlots) {
                        s.setIsActive(false);
                        slotDao.editNative(s);
                    }
                    b.setStatus("INACTIVE");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Building Deactivated: " + b.getName(),
                            "Building '" + b.getCode() + "' is now INACTIVE. Existing sessions can complete, but new reservations are blocked.", "BUILDING", b.getBuildingId());
                } else if ("REMOVED".equals(newStatus)) {
                    // Check if any slot is currently occupied or has active holds/bookings
                    for (Parkingslot s : bSlots) {
                        if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                                    "Cannot remove building '" + JsonResponse.str(b.getName()) + "' because it still contains occupied or reserved slots. Wait for active customer sessions to complete first.");
                            return;
                        }
                    }
                    for (Floor f : bFloors) {
                        f.setStatus("REMOVED");
                        floorDao.edit(f);
                    }
                    for (Parkingarea a : bAreas) {
                        a.setStatus("REMOVED");
                        areaDao.edit(a);
                    }
                    for (Parkingslot s : bSlots) {
                        s.setStatus("Removed");
                        s.setIsActive(false);
                        slotDao.editNative(s);
                    }
                    b.setStatus("REMOVED");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Building Removed: " + b.getName(),
                            "Building '" + b.getCode() + "' has been transitioned to REMOVED status.", "BUILDING", b.getBuildingId());
                } else if ("ACTIVE".equals(newStatus)) {
                    // Reactivation: safely reactivate hierarchy without reviving REMOVED records
                    // and preserving existing MAINTENANCE / OCCUPIED / RESERVED slot operational states.
                    for (Floor f : bFloors) {
                        if (!"REMOVED".equalsIgnoreCase(f.getStatus())) {
                            f.setStatus("ACTIVE");
                            floorDao.edit(f);
                        }
                    }
                    for (Parkingarea a : bAreas) {
                        if (!"REMOVED".equalsIgnoreCase(a.getStatus())) {
                            a.setStatus("ACTIVE");
                            areaDao.edit(a);
                        }
                    }
                    for (Parkingslot s : bSlots) {
                        String st = s.getStatus() == null ? "AVAILABLE" : s.getStatus().trim().toUpperCase();
                        if (!"REMOVED".equalsIgnoreCase(st)) {
                            s.setIsActive(true);
                            // If status was previously 'INACTIVE' or empty, set to Available.
                            // If MAINTENANCE, OCCUPIED, or RESERVED, preserve exact operational state.
                            if ("INACTIVE".equalsIgnoreCase(st) || s.getStatus() == null || s.getStatus().trim().isEmpty()) {
                                s.setStatus("Available");
                            }
                            slotDao.editNative(s);
                        }
                    }
                    b.setStatus("ACTIVE");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Building Reactivated: " + b.getName(),
                            "Building '" + b.getCode() + "' has been reactivated and is now open for bookings.", "BUILDING", b.getBuildingId());
                }
            }
        }

        // Edit attributes (only permitted when building is ACTIVE)
        if (code != null || name != null || address != null) {
            if ("INACTIVE".equalsIgnoreCase(b.getStatus()) || "REMOVED".equalsIgnoreCase(b.getStatus())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Cannot edit attributes of an inactive or removed building. Reactivate it first.");
                return;
            }
            if (code != null && !code.trim().isEmpty()) b.setCode(code.trim());
            if (name != null && !name.trim().isEmpty()) b.setName(name.trim());
            if (address != null) b.setAddress(address);
        }

        buildingDao.edit(b);
        if (JpaFactory.getEntityManagerFactory() != null) {
            JpaFactory.getEntityManagerFactory().getCache().evict(Building.class);
            JpaFactory.getEntityManagerFactory().getCache().evict(Floor.class);
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingarea.class);
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingslot.class);
        }
        JsonResponse.ok(response);
    }

    /** Handles graceful deactivation or permanent history purge for buildings. */
    private void deleteBuilding(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "buildingId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Building b = buildingDao.findBuilding(id);
        if (b == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        // If not yet REMOVED, graceful shutdown to INACTIVE / REMOVED
        if (!"REMOVED".equalsIgnoreCase(b.getStatus())) {
            Map<String, String> updateMap = new HashMap<>();
            updateMap.put("buildingId", idStr);
            updateMap.put("status", "REMOVED");
            updateBuilding(request, response, updateMap);
            return;
        }

        // If already REMOVED, attempt permanent DB delete
        try {
            buildingDao.destroy(id);
            JsonResponse.ok(response, "message", "Building purged from database successfully.");
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot permanently purge building with historical transaction records. It remains safely archived in REMOVED status.");
        }
    }

    // ---------- Floor Handlers ----------

    /** Lists all floors with zone and slot counts (sorted newest first). */
    /** Lists all floors with zone and slot metrics. */
    private void listFloors(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer buildingIdFilter = parsePositiveInt(request.getParameter("buildingId"));
        String statusFilter = request.getParameter("status");
        List<Floor> floors = new ArrayList<>(floorDao.findFloorEntities());
        if (buildingIdFilter != null) {
            floors.removeIf(f -> f.getBuildingId() == null || !buildingIdFilter.equals(f.getBuildingId().getBuildingId()));
        }
        if (statusFilter != null && !statusFilter.trim().isEmpty()) {
            String targetStatus = statusFilter.trim();
            floors.removeIf(f -> f.getStatus() == null || !f.getStatus().trim().equalsIgnoreCase(targetStatus));
        }
        floors.sort((a, b) -> Integer.compare(b.getFloorId(), a.getFloorId()));

        List<Parkingarea> allAreas = areaDao.findParkingareaEntities();
        List<Parkingslot> allSlots = slotDao.findParkingslotEntities();

        List<Map<String, Object>> items = new ArrayList<>();
        for (Floor f : floors) {
            int fId = f.getFloorId();

            List<Parkingarea> fAreas = allAreas.stream()
                .filter(a -> a.getFloorId() != null && fId == a.getFloorId().getFloorId() && !"REMOVED".equalsIgnoreCase(a.getStatus()))
                .collect(java.util.stream.Collectors.toList());
            int totalZones = fAreas.size();

            java.util.Set<Integer> fAreaIds = fAreas.stream().map(Parkingarea::getAreaId).collect(java.util.stream.Collectors.toSet());
            List<Parkingslot> fSlots = allSlots.stream()
                .filter(s -> s.getAreaId() != null && fAreaIds.contains(s.getAreaId().getAreaId()))
                .collect(java.util.stream.Collectors.toList());
            int totalSlots = fSlots.size();

            long occupiedCount = fSlots.stream().filter(s -> "OCCUPIED".equalsIgnoreCase(s.getStatus())).count();
            long availableCount = fSlots.stream().filter(s -> ("AVAILABLE".equalsIgnoreCase(s.getStatus()) || "EMPTY".equalsIgnoreCase(s.getStatus())) && Boolean.TRUE.equals(s.getIsActive())).count();

            items.add(JsonResponse.obj(
                    "floorId", f.getFloorId(), "floorCode", JsonResponse.str(f.getFloorCode()),
                    "name", JsonResponse.str(f.getName()), "description", JsonResponse.str(f.getDescription()),
                    "buildingId", f.getBuildingId() == null ? null : f.getBuildingId().getBuildingId(),
                    "buildingName", f.getBuildingId() == null ? "" : JsonResponse.str(f.getBuildingId().getName()),
                    "buildingStatus", f.getBuildingId() == null ? "" : (f.getBuildingId().getStatus() == null ? "ACTIVE" : f.getBuildingId().getStatus()),
                    "totalZones", totalZones, "totalSlots", totalSlots,
                    "availableSlots", availableCount, "occupiedSlots", occupiedCount,
                    "status", JsonResponse.str(f.getStatus()),
                    "isActive", "ACTIVE".equalsIgnoreCase(f.getStatus()),
                    "createdAt", HelperUtils.formatIso(f.getCreatedAt())));
        }
        JsonResponse.send(response, items);
    }

    /** Creates a new floor entity under an active building. */
    private void createFloor(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "floorCode");
        String name = param(request, body, "name");
        String desc = param(request, body, "description");
        String buildingIdStr = param(request, body, "buildingId");
        if (code == null || code.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "floorCode is required");
            return;
        }

        Building b = null;
        if (buildingIdStr != null && !buildingIdStr.trim().isEmpty()) {
            b = buildingDao.findBuilding(Integer.valueOf(buildingIdStr.trim()));
            if (b != null && !"ACTIVE".equalsIgnoreCase(b.getStatus())) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Cannot add floor under an inactive or removed building ('" + JsonResponse.str(b.getName()) + "'). Reactivate the building first.");
                return;
            }
        }

        // Uniqueness check: scoped to the same building only
        final Integer buildingIdForCheck = (b != null) ? b.getBuildingId() : null;
        for (Floor existingFloor : floorDao.findFloorEntities()) {
            boolean sameBuildingScope = (buildingIdForCheck == null)
                    || (existingFloor.getBuildingId() != null && buildingIdForCheck.equals(existingFloor.getBuildingId().getBuildingId()));
            if (sameBuildingScope && code.trim().equalsIgnoreCase(existingFloor.getFloorCode())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Floor code '" + code.trim() + "' already exists in this building.");
                return;
            }
        }

        Floor f = new Floor();
        f.setFloorCode(code.trim());
        f.setName(name);
        f.setDescription(desc);
        f.setStatus("ACTIVE");
        f.setCreatedAt(new Date());
        if (b != null) f.setBuildingId(b);
        floorDao.create(f);

        broadcastFacilityNotification("FACILITY_CREATED", "New Floor Added: " + f.getFloorCode(),
                "Floor '" + f.getFloorCode() + "' has been configured" + (b != null ? " under " + b.getName() : "") + ".", "FLOOR", f.getFloorId());

        JsonResponse.created(response, "floorId", f.getFloorId());
    }

    /** Updates an existing floor entity or transitions its operational status. */
    private void updateFloor(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "floorId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Floor f = floorDao.findFloor(id);
        if (f == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        String code = param(request, body, "floorCode");
        String name = param(request, body, "name");
        String desc = param(request, body, "description");
        String status = param(request, body, "status");
        String isActive = param(request, body, "isActive");
        String buildingIdStr = param(request, body, "buildingId");

        // If isActive parameter was sent instead of status string
        if (status == null && isActive != null) {
            status = Boolean.parseBoolean(isActive) ? "ACTIVE" : "INACTIVE";
        }

        if (status != null && !status.trim().isEmpty()) {
            String newStatus = status.trim().toUpperCase();
            String oldStatus = f.getStatus() == null ? "ACTIVE" : f.getStatus().trim().toUpperCase();

            if (!newStatus.equals(oldStatus)) {
                List<Parkingarea> allAreas = areaDao.findParkingareaEntities();
                List<Parkingslot> allSlots = slotDao.findParkingslotEntities();

                List<Parkingarea> fAreas = allAreas.stream()
                    .filter(a -> a.getFloorId() != null && id.equals(a.getFloorId().getFloorId()))
                    .collect(java.util.stream.Collectors.toList());
                java.util.Set<Integer> fAreaIds = fAreas.stream().map(Parkingarea::getAreaId).collect(java.util.stream.Collectors.toSet());

                List<Parkingslot> fSlots = allSlots.stream()
                    .filter(s -> s.getAreaId() != null && fAreaIds.contains(s.getAreaId().getAreaId()))
                    .collect(java.util.stream.Collectors.toList());

                if ("ACTIVE".equals(newStatus)) {
                    Building targetB = f.getBuildingId();
                    if (targetB != null && !"ACTIVE".equalsIgnoreCase(targetB.getStatus())) {
                        JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                                "Cannot activate floor under an inactive building ('" + JsonResponse.str(targetB.getName()) + "'). Reactivate the building first.");
                        return;
                    }
                    for (Parkingarea a : fAreas) {
                        if (!"REMOVED".equalsIgnoreCase(a.getStatus())) {
                            a.setStatus("ACTIVE");
                            areaDao.edit(a);
                        }
                    }
                    for (Parkingslot s : fSlots) {
                        String st = s.getStatus() == null ? "AVAILABLE" : s.getStatus().trim().toUpperCase();
                        if (!"REMOVED".equalsIgnoreCase(st)) {
                            s.setIsActive(true);
                            if ("INACTIVE".equalsIgnoreCase(st) || s.getStatus() == null || s.getStatus().trim().isEmpty()) {
                                s.setStatus("Available");
                            }
                            slotDao.editNative(s);
                        }
                    }
                    f.setStatus("ACTIVE");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Floor Reactivated: " + f.getFloorCode(),
                            "Floor '" + f.getFloorCode() + "' has been reactivated.", "FLOOR", f.getFloorId());
                } else if ("INACTIVE".equals(newStatus)) {
                    // Graceful deactivation: preserves active sessions, blocks new bookings
                    for (Parkingarea a : fAreas) {
                        a.setStatus("INACTIVE");
                        areaDao.edit(a);
                    }
                    for (Parkingslot s : fSlots) {
                        s.setIsActive(false);
                        slotDao.editNative(s);
                    }
                    f.setStatus("INACTIVE");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Floor Deactivated: " + f.getFloorCode(),
                            "Floor '" + f.getFloorCode() + "' is now INACTIVE. Existing sessions can complete naturally.", "FLOOR", f.getFloorId());
                } else if ("REMOVED".equals(newStatus)) {
                    for (Parkingslot s : fSlots) {
                        if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                                    "Cannot remove floor '" + JsonResponse.str(f.getFloorCode()) + "' containing occupied or reserved slots. Wait for active sessions to complete first.");
                            return;
                        }
                    }
                    for (Parkingarea a : fAreas) {
                        a.setStatus("REMOVED");
                        areaDao.edit(a);
                    }
                    for (Parkingslot s : fSlots) {
                        s.setStatus("Removed");
                        s.setIsActive(false);
                        slotDao.editNative(s);
                    }
                    f.setStatus("REMOVED");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Floor Removed: " + f.getFloorCode(),
                            "Floor '" + f.getFloorCode() + "' has been marked as REMOVED.", "FLOOR", f.getFloorId());
                }
            }
        }

        // Edit attributes (only allowed when floor is ACTIVE)
        if (code != null || name != null || desc != null || buildingIdStr != null) {
            if ("INACTIVE".equalsIgnoreCase(f.getStatus()) || "REMOVED".equalsIgnoreCase(f.getStatus())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Cannot edit attributes of an inactive or removed floor. Reactivate it first.");
                return;
            }
            if (code != null && !code.trim().isEmpty() && !code.trim().equalsIgnoreCase(f.getFloorCode())) {
                Integer ownerBuildingId = (f.getBuildingId() != null) ? f.getBuildingId().getBuildingId() : null;
                for (Floor existingFloor : floorDao.findFloorEntities()) {
                    boolean sameBuildingScope = (ownerBuildingId == null)
                            || (existingFloor.getBuildingId() != null && ownerBuildingId.equals(existingFloor.getBuildingId().getBuildingId()));
                    if (!existingFloor.getFloorId().equals(id) && sameBuildingScope && code.trim().equalsIgnoreCase(existingFloor.getFloorCode())) {
                        JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                                "Floor code '" + code.trim() + "' already exists in this building.");
                        return;
                    }
                }
                f.setFloorCode(code.trim());
            }
            if (name != null) f.setName(name);
            if (desc != null) f.setDescription(desc);
            if (buildingIdStr != null && !buildingIdStr.trim().isEmpty()) {
                Building b = buildingDao.findBuilding(Integer.valueOf(buildingIdStr.trim()));
                if (b != null) {
                    if (f.getCreatedAt() != null && b.getCreatedAt() != null && f.getCreatedAt().before(b.getCreatedAt())) {
                        JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                                "Hierarchical constraint violation: Floor '" + JsonResponse.str(f.getFloorCode())
                                + "' was created at " + HelperUtils.formatIso(f.getCreatedAt())
                                + ", which predates the parent building '" + JsonResponse.str(b.getName())
                                + "' (created at " + HelperUtils.formatIso(b.getCreatedAt()) + "). A child floor cannot predate its parent building.");
                        return;
                    }
                    f.setBuildingId(b);
                }
            }
        }

        floorDao.edit(f);
        if (JpaFactory.getEntityManagerFactory() != null) {
            JpaFactory.getEntityManagerFactory().getCache().evict(Floor.class);
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingarea.class);
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingslot.class);
        }
        JsonResponse.ok(response);
    }

    /** Deactivates or permanently purges a floor entity. */
    private void deleteFloor(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "floorId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Floor f = floorDao.findFloor(id);
        if (f == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        if (!"REMOVED".equalsIgnoreCase(f.getStatus())) {
            Map<String, String> updateMap = new HashMap<>();
            updateMap.put("floorId", idStr);
            updateMap.put("status", "REMOVED");
            updateFloor(request, response, updateMap);
            return;
        }

        try {
            floorDao.destroy(id);
            JsonResponse.ok(response, "message", "Floor purged from database successfully.");
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot permanently purge floor with historical booking or ticket records. It remains archived in REMOVED status.");
        }
    }

    // ---------- Area (Zone) Handlers ----------

    /** Lists all parking areas (zones) with breakdown and total slot metrics (sorted newest first). */
    /** Lists all parking areas (zones) with aggregated slot statistics. */
    private void listAreas(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer floorIdFilter = parsePositiveInt(request.getParameter("floorId"));
        String statusFilter = request.getParameter("status");
        List<Parkingarea> areas = new ArrayList<>(areaDao.findParkingareaEntities());
        if (floorIdFilter != null) {
            areas.removeIf(a -> a.getFloorId() == null || !floorIdFilter.equals(a.getFloorId().getFloorId()));
        }
        if (statusFilter != null && !statusFilter.trim().isEmpty()) {
            String targetStatus = statusFilter.trim();
            areas.removeIf(a -> a.getStatus() == null || !a.getStatus().trim().equalsIgnoreCase(targetStatus));
        }
        areas.sort((a, b) -> Integer.compare(b.getAreaId(), a.getAreaId()));

        List<Parkingslot> allSlots = slotDao.findParkingslotEntities();

        List<Map<String, Object>> items = new ArrayList<>();
        for (Parkingarea a : areas) {
            int aId = a.getAreaId();

            List<Parkingslot> aSlots = allSlots.stream()
                .filter(s -> s.getAreaId() != null && aId == s.getAreaId().getAreaId())
                .collect(java.util.stream.Collectors.toList());
            int totalSlots = aSlots.size();

            int availableCount = 0;
            int reservedCount = 0;
            int occupiedCount = 0;
            int maintenanceCount = 0;
            int inactiveCount = 0;

            for (Parkingslot s : aSlots) {
                String st = s.getStatus() == null ? "AVAILABLE" : s.getStatus().trim().toUpperCase();
                if ("OCCUPIED".equals(st)) {
                    occupiedCount++;
                } else if (!Boolean.TRUE.equals(s.getIsActive())) {
                    inactiveCount++;
                } else if ("RESERVED".equals(st)) {
                    reservedCount++;
                } else if ("MAINTENANCE".equals(st)) {
                    maintenanceCount++;
                } else {
                    availableCount++;
                }
            }

            Map<String, Object> slotsByStatus = JsonResponse.obj(
                    "Available", availableCount, "Reserved", reservedCount,
                    "Occupied", occupiedCount, "Maintenance", maintenanceCount, "Inactive", inactiveCount);

            items.add(JsonResponse.obj(
                    "areaId", a.getAreaId(), "areaCode", JsonResponse.str(a.getAreaCode()),
                    "description", JsonResponse.str(a.getDescription()),
                    "vehicleTypeId", a.getVehicleTypeId(),
                    "floorId", a.getFloorId() == null ? null : a.getFloorId().getFloorId(),
                    "floorCode", a.getFloorId() == null ? "" : JsonResponse.str(a.getFloorId().getFloorCode()),
                    "buildingName", a.getFloorId() == null || a.getFloorId().getBuildingId() == null ? "" : JsonResponse.str(a.getFloorId().getBuildingId().getName()),
                    "totalSlots", totalSlots, "availableSlots", availableCount, "occupiedSlots", occupiedCount,
                    "slotsByStatus", slotsByStatus,
                    "status", JsonResponse.str(a.getStatus()),
                    "isActive", "ACTIVE".equalsIgnoreCase(a.getStatus()),
                    "mapLayout", JsonResponse.str(a.getMapLayout()),
                    "createdAt", HelperUtils.formatIso(a.getCreatedAt())));
        }
        JsonResponse.send(response, items);
    }

    /** Creates a new parking area (zone) under an active floor. */
    private void createArea(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "areaCode");
        if (code == null || code.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "areaCode is required");
            return;
        }

        String floorId = param(request, body, "floorId");
        Floor f = null;
        if (floorId != null && !floorId.isEmpty()) {
            f = floorDao.findFloor(Integer.valueOf(floorId));
            if (f != null && (!"ACTIVE".equalsIgnoreCase(f.getStatus()) || (f.getBuildingId() != null && !"ACTIVE".equalsIgnoreCase(f.getBuildingId().getStatus())))) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Cannot add zone under an inactive floor or building. Reactivate parent floor/building first.");
                return;
            }
        }

        // Uniqueness check: scoped to the same floor only
        final Integer floorIdForCheck = (f != null) ? f.getFloorId() : null;
        for (Parkingarea existingArea : areaDao.findParkingareaEntities()) {
            boolean sameFloorScope = (floorIdForCheck == null)
                    || (existingArea.getFloorId() != null && floorIdForCheck.equals(existingArea.getFloorId().getFloorId()));
            if (sameFloorScope && code.trim().equalsIgnoreCase(existingArea.getAreaCode())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Zone code '" + code.trim() + "' already exists on this floor.");
                return;
            }
        }

        Parkingarea a = new Parkingarea();
        a.setAreaCode(code.trim());
        a.setDescription(param(request, body, "description"));
        String vt = param(request, body, "vehicleTypeId");
        if (vt != null && !vt.trim().isEmpty()) {
            a.setVehicleTypeId(Integer.valueOf(vt.trim()));
        } else {
            a.setVehicleTypeId(null);
        }
        if (f != null) a.setFloorId(f);
        String layout = param(request, body, "mapLayout");
        if (layout != null && !layout.isEmpty()) a.setMapLayout(layout);
        a.setStatus("ACTIVE");
        a.setCreatedAt(new Date());
        areaDao.create(a);

        broadcastFacilityNotification("FACILITY_CREATED", "New Zone Added: " + a.getAreaCode(),
                "Zone '" + a.getAreaCode() + "' has been configured" + (f != null ? " on " + f.getFloorCode() : "") + ".", "ZONE", a.getAreaId());

        JsonResponse.created(response, "areaId", a.getAreaId());
    }

    /** Updates an existing parking area (zone) or transitions its operational status. */
    private void updateArea(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "areaId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingarea a = areaDao.findParkingarea(id);
        if (a == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        String code = param(request, body, "areaCode");
        String desc = param(request, body, "description");
        String status = param(request, body, "status");
        String isActive = param(request, body, "isActive");
        String layout = param(request, body, "mapLayout");

        if (status == null && isActive != null) {
            status = Boolean.parseBoolean(isActive) ? "ACTIVE" : "INACTIVE";
        }

        // Status transition handling
        if (status != null && !status.trim().isEmpty()) {
            String newStatus = status.trim().toUpperCase();
            String oldStatus = a.getStatus() == null ? "ACTIVE" : a.getStatus().trim().toUpperCase();

            if (!newStatus.equals(oldStatus)) {
                List<Parkingslot> allSlots = slotDao.findParkingslotEntities();
                List<Parkingslot> aSlots = allSlots.stream()
                    .filter(s -> s.getAreaId() != null && id.equals(s.getAreaId().getAreaId()))
                    .collect(java.util.stream.Collectors.toList());

                if ("ACTIVE".equals(newStatus)) {
                    Floor targetF = a.getFloorId();
                    if (targetF != null && (!"ACTIVE".equalsIgnoreCase(targetF.getStatus()) || (targetF.getBuildingId() != null && !"ACTIVE".equalsIgnoreCase(targetF.getBuildingId().getStatus())))) {
                        JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                                "Cannot activate zone under an inactive floor or building. Reactivate parent floor/building first.");
                        return;
                    }
                    for (Parkingslot s : aSlots) {
                        String st = s.getStatus() == null ? "AVAILABLE" : s.getStatus().trim().toUpperCase();
                        if (!"REMOVED".equalsIgnoreCase(st)) {
                            s.setIsActive(true);
                            if ("INACTIVE".equalsIgnoreCase(st) || s.getStatus() == null || s.getStatus().trim().isEmpty()) {
                                s.setStatus("Available");
                            }
                            slotDao.editNative(s);
                        }
                    }
                    a.setStatus("ACTIVE");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Zone Reactivated: " + a.getAreaCode(),
                            "Zone '" + a.getAreaCode() + "' has been reactivated.", "ZONE", a.getAreaId());
                } else if ("INACTIVE".equals(newStatus)) {
                    // Graceful deactivation: preserves active sessions, blocks new bookings
                    for (Parkingslot s : aSlots) {
                        s.setIsActive(false);
                        slotDao.editNative(s);
                    }
                    a.setStatus("INACTIVE");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Zone Deactivated: " + a.getAreaCode(),
                            "Zone '" + a.getAreaCode() + "' is now INACTIVE. Existing reservations can finish normally.", "ZONE", a.getAreaId());
                } else if ("REMOVED".equals(newStatus)) {
                    for (Parkingslot s : aSlots) {
                        if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                                    "Cannot remove zone '" + JsonResponse.str(a.getAreaCode()) + "' containing occupied or reserved slots. Wait for sessions to complete first.");
                            return;
                        }
                    }
                    for (Parkingslot s : aSlots) {
                        s.setStatus("Removed");
                        s.setIsActive(false);
                        slotDao.editNative(s);
                    }
                    a.setStatus("REMOVED");
                    broadcastFacilityNotification("FACILITY_STATUS_CHANGE", "Zone Removed: " + a.getAreaCode(),
                            "Zone '" + a.getAreaCode() + "' has been marked as REMOVED.", "ZONE", a.getAreaId());
                }
            }
        }

        // Vehicle type update validation & persistence
        if (body.containsKey("vehicleTypeId") || request.getParameter("vehicleTypeId") != null) {
            String vtStr = param(request, body, "vehicleTypeId");
            Integer newVtId = (vtStr != null && !vtStr.trim().isEmpty()) ? Integer.valueOf(vtStr.trim()) : null;
            Integer oldVtId = a.getVehicleTypeId();

            boolean vtChanged = (newVtId == null && oldVtId != null) || (newVtId != null && !newVtId.equals(oldVtId));
            if (vtChanged && a.getParkingslotList() != null) {
                for (Parkingslot s : a.getParkingslotList()) {
                    boolean isOccupied = "OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null;
                    if (isOccupied) {
                        JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                                "Cannot change designated vehicle type of zone '"
                                + JsonResponse.str(a.getAreaCode()) + "' because it contains occupied slots or active bookings. Relocate active sessions first.");
                        return;
                    }
                }

                if (newVtId != null) {
                    Vehicletype newVt = vehicleTypeDao.findVehicletype(newVtId);
                    if (newVt != null) {
                        Pricingrules targetRule = null;
                        List<Pricingrules> allRules = pricingRuleDao.findPricingrulesEntities();
                        for (Pricingrules r : allRules) {
                            if (r.getVehicleTypeId() != null && newVtId.equals(r.getVehicleTypeId().getVehicleTypeId()) && Boolean.TRUE.equals(r.getIsActive())) {
                                targetRule = r; break;
                            }
                        }
                        for (Parkingslot s : a.getParkingslotList()) {
                            s.setVehicleTypeId(newVt);
                            s.setSlotType(newVt.getTypeName());
                            if (targetRule != null) s.setRatePlanId(targetRule);
                            slotDao.editNative(s);
                        }
                    }
                }
            }
            a.setVehicleTypeId(newVtId);
        }

        // Edit attributes (only allowed when zone is ACTIVE)
        if (code != null || desc != null || layout != null) {
            if ("INACTIVE".equalsIgnoreCase(a.getStatus()) || "REMOVED".equalsIgnoreCase(a.getStatus())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Cannot edit attributes of an inactive or removed zone. Reactivate it first.");
                return;
            }
            if (code != null && !code.trim().isEmpty() && !code.trim().equalsIgnoreCase(a.getAreaCode())) {
                Integer ownerFloorId = (a.getFloorId() != null) ? a.getFloorId().getFloorId() : null;
                for (Parkingarea existingArea : areaDao.findParkingareaEntities()) {
                    boolean sameFloorScope = (ownerFloorId == null)
                            || (existingArea.getFloorId() != null && ownerFloorId.equals(existingArea.getFloorId().getFloorId()));
                    if (!existingArea.getAreaId().equals(id) && sameFloorScope && code.trim().equalsIgnoreCase(existingArea.getAreaCode())) {
                        JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                                "Zone code '" + code.trim() + "' already exists on this floor.");
                        return;
                    }
                }
                a.setAreaCode(code.trim());
            }
            if (desc != null) a.setDescription(desc);
            if (layout != null && !layout.isEmpty()) a.setMapLayout(layout);
        }

        String floorId = param(request, body, "floorId");
        if (floorId != null && !floorId.isEmpty()) {
            Floor f = floorDao.findFloor(Integer.valueOf(floorId));
            if (f != null) {
                if (a.getCreatedAt() != null && f.getCreatedAt() != null && a.getCreatedAt().before(f.getCreatedAt())) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Hierarchical constraint violation: Zone '" + JsonResponse.str(a.getAreaCode())
                            + "' was created at " + HelperUtils.formatIso(a.getCreatedAt())
                            + ", which predates the parent floor '" + JsonResponse.str(f.getFloorCode())
                            + "' (created at " + HelperUtils.formatIso(f.getCreatedAt()) + "). A child zone cannot predate its parent floor.");
                    return;
                }
                a.setFloorId(f);
            }
        }

        areaDao.edit(a);
        if (JpaFactory.getEntityManagerFactory() != null) {
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingarea.class);
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingslot.class);
        }
        JsonResponse.ok(response);
    }

    /** Deactivates or permanently purges an area (zone). */
    private void deleteArea(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "areaId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingarea a = areaDao.findParkingarea(id);
        if (a == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        if (!"REMOVED".equalsIgnoreCase(a.getStatus())) {
            Map<String, String> updateMap = new HashMap<>();
            updateMap.put("areaId", idStr);
            updateMap.put("status", "REMOVED");
            updateArea(request, response, updateMap);
            return;
        }

        try {
            areaDao.destroy(id);
            JsonResponse.ok(response, "message", "Zone purged from database successfully.");
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot permanently purge zone with historical booking or ticket records. It remains archived in REMOVED status.");
        }
    }

    /**
     * Validates vehicle type compatibility between a parking slot and its assigned parking area (zone).
     */
    private String validateZoneSlotVehicleTypeCompatibility(Parkingarea area, Integer requestedVehicleTypeId) {
        if (area == null || area.getVehicleTypeId() == null) {
            return null; // Hybrid / unrestricted zone
        }

        Integer zoneVtId = area.getVehicleTypeId();
        Vehicletype zoneVt = vehicleTypeDao.findVehicletype(zoneVtId);

        if (requestedVehicleTypeId != null && !requestedVehicleTypeId.equals(zoneVtId)) {
            Vehicletype slotVt = vehicleTypeDao.findVehicletype(requestedVehicleTypeId);
            String zoneTypeName = zoneVt != null ? zoneVt.getTypeName() : "Type #" + zoneVtId;
            String slotTypeName = slotVt != null ? slotVt.getTypeName() : "Type #" + requestedVehicleTypeId;

            return "Zone '" + JsonResponse.str(area.getAreaCode()) + "' is designated exclusively for "
                    + JsonResponse.str(zoneTypeName) + ". Cannot assign "
                    + JsonResponse.str(slotTypeName) + " slots to this zone.";
        }

        return null;
    }

    /** Helper method checking if a vehicle type name represents a legacy Hybrid row. */
    private boolean isHybridVehicleType(String typeName) {
        if (typeName == null) return false;
        String lower = typeName.toLowerCase();
        return lower.contains("hybrid") || lower.contains("multi-vehicle") || lower.contains("mixed");
    }

    /**
     * Resolves a concrete Vehicletype for a parking slot.
     */
    private Vehicletype resolveConcreteVehicleType(Integer reqVtId, Parkingarea targetArea, String slotType) {
        if (reqVtId != null) {
            Vehicletype vt = vehicleTypeDao.findVehicletype(reqVtId);
            if (vt != null && !isHybridVehicleType(vt.getTypeName())) {
                return vt;
            }
        }
        if (targetArea != null && targetArea.getVehicleTypeId() != null) {
            Vehicletype vt = vehicleTypeDao.findVehicletype(targetArea.getVehicleTypeId());
            if (vt != null && !isHybridVehicleType(vt.getTypeName())) {
                return vt;
            }
        }
        if (slotType != null && !slotType.trim().isEmpty() && !isHybridVehicleType(slotType)) {
            List<Vehicletype> all = vehicleTypeDao.findVehicletypeEntities();
            for (Vehicletype vt : all) {
                if (vt.getTypeName().equalsIgnoreCase(slotType.trim())) {
                    return vt;
                }
            }
        }
        return null;
    }

    /** Lists all parking slots in the facility (sorted newest first), enriched with dynamic Future Reservation Horizon. */
    private void listSlots(HttpServletResponse response) throws IOException {
        List<Parkingslot> slots = slotDao.findParkingslotEntities();
        slots.sort((a, b) -> {
            int zoneCompare = 0;
            if (a.getAreaId() != null && b.getAreaId() != null) {
                zoneCompare = Integer.compare(a.getAreaId().getAreaId(), b.getAreaId().getAreaId());
            }
            if (zoneCompare != 0) return zoneCompare;
            String codeA = a.getSlotCode() != null ? a.getSlotCode() : "";
            String codeB = b.getSlotCode() != null ? b.getSlotCode() : "";
            return codeA.compareToIgnoreCase(codeB);
        });

        java.util.Map<Integer, java.util.Map<String, Object>> radarMap = slotDao.findUpcomingBookingsRadar(720);

        List<Map<String, Object>> items = new ArrayList<>();
        for (Parkingslot s : slots) {
            String rawStatus = s.getStatus() == null ? "AVAILABLE" : s.getStatus().trim().toUpperCase();
            if ("EMPTY".equals(rawStatus)) {
                rawStatus = "AVAILABLE";
            }
            java.util.Map<String, Object> future = radarMap.get(s.getSlotId());

            Map<String, Object> item = JsonResponse.obj(
                    "slotId", s.getSlotId(), "slotCode", JsonResponse.str(s.getSlotCode()),
                    "slotType", JsonResponse.str(s.getSlotType()), "status", rawStatus,
                    "areaId", s.getAreaId() == null ? null : s.getAreaId().getAreaId(),
                    "areaCode", s.getAreaId() == null ? "" : JsonResponse.str(s.getAreaId().getAreaCode()),
                    "vehicleTypeId", s.getVehicleTypeId() == null ? null : s.getVehicleTypeId().getVehicleTypeId(),
                    "vehicleTypeName", s.getVehicleTypeId() == null ? "" : JsonResponse.str(s.getVehicleTypeId().getTypeName()),
                    "ratePlanId", s.getRatePlanId() == null ? null : s.getRatePlanId().getRuleId(),
                    "isActive", s.getIsActive() == null ? Boolean.TRUE : s.getIsActive(),
                    "createdAt", HelperUtils.formatIso(s.getCreatedAt()),
                    "hasFutureBooking", future != null);

            if (future != null) {
                item.put("futureBooking", JsonResponse.obj(
                        "bookingId", future.get("bookingId"),
                        "startTime", future.get("startTime") != null ? future.get("startTime").toString() : null,
                        "endTime", future.get("endTime") != null ? future.get("endTime").toString() : null,
                        "customerName", String.valueOf(future.get("customerName")),
                        "licensePlate", String.valueOf(future.get("licensePlate")),
                        "minutesUntilStart", future.get("minutesUntilStart"),
                        "totalBookings", future.get("totalBookings") != null ? future.get("totalBookings") : 1));
            }
            items.add(item);
        }
        JsonResponse.send(response, items);
    }

    /** Creates a new parking slot with default AVAILABLE status. Supports explicit slot code or dynamic gap-filling auto-sequence generation. */
    private void createSlot(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "slotCode");
        String type = param(request, body, "slotType");
        String areaId = param(request, body, "areaId");
        String vehicleTypeIdStr = param(request, body, "vehicleTypeId");
        String ratePlanIdStr = param(request, body, "ratePlanId");
        String customPrefix = param(request, body, "prefix");

        if (areaId == null || areaId.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "areaId (Target Zone) is required");
            return;
        }
        Integer targetAreaId = Integer.valueOf(areaId.trim());
        Parkingarea targetArea = areaDao.findParkingarea(targetAreaId);
        if (targetArea == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Zone not found");
            return;
        }

        String parentErr = checkParentHierarchyActive(targetArea);
        if (parentErr != null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, parentErr);
            return;
        }

        Integer reqVtId = (vehicleTypeIdStr != null && !vehicleTypeIdStr.trim().isEmpty()) ? Integer.valueOf(vehicleTypeIdStr.trim()) : null;
        String compatErr = validateZoneSlotVehicleTypeCompatibility(targetArea, reqVtId);
        if (compatErr != null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, compatErr);
            return;
        }

        List<Parkingslot> allSlots = slotDao.findParkingslotEntities();
        int existingInArea = 0;
        Set<Integer> usedIndices = new HashSet<>();

        String prefix = (customPrefix != null && !customPrefix.trim().isEmpty())
                ? customPrefix.trim()
                : (targetArea.getAreaCode() + "-");

        for (Parkingslot slotInZone : allSlots) {
            if (slotInZone.getAreaId() != null && targetAreaId.equals(slotInZone.getAreaId().getAreaId())) {
                existingInArea++;
                if (slotInZone.getSlotCode() != null && slotInZone.getSlotCode().startsWith(prefix)) {
                    String suffix = slotInZone.getSlotCode().substring(prefix.length());
                    try {
                        int num = Integer.parseInt(suffix);
                        usedIndices.add(num);
                    } catch (NumberFormatException ignored) {}
                }
                // Uniqueness check scoped to this zone only
                if (code != null && !code.trim().isEmpty() && code.trim().equalsIgnoreCase(slotInZone.getSlotCode())) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "Slot code '" + code.trim() + "' already exists in this zone.");
                    return;
                }
            }
        }

        if (existingInArea >= 999) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Zone capacity limit reached (999 slots max per zone).");
            return;
        }

        String finalSlotCode;
        if (code != null && !code.trim().isEmpty()) {
            finalSlotCode = code.trim();
        } else {
            // Dynamic Lowest-Gap Filling: pick lowest unused positive integer in zone sequence
            int nextNum = 1;
            while (usedIndices.contains(nextNum)) {
                nextNum++;
            }
            finalSlotCode = prefix + String.format("%03d", nextNum);
        }

        Parkingslot s = new Parkingslot();
        s.setSlotCode(finalSlotCode);
        s.setStatus("AVAILABLE");
        s.setIsActive(true);
        s.setAreaId(targetArea);
        s.setCreatedAt(new Date());

        Vehicletype vt = resolveConcreteVehicleType(reqVtId, targetArea, type);
        if (targetArea.getVehicleTypeId() == null && vt == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Zone '" + JsonResponse.str(targetArea.getAreaCode()) + "' is a Hybrid Zone. Please select a specific Vehicle Type for the slot.");
            return;
        }
        if (vt != null) {
            s.setVehicleTypeId(vt);
            s.setSlotType(vt.getTypeName());
        } else {
            s.setSlotType(type == null || type.trim().isEmpty() ? "Standard" : type.trim());
        }

        if (ratePlanIdStr != null && !ratePlanIdStr.trim().isEmpty()) {
            Pricingrules pr = pricingRuleDao.findPricingrules(Integer.valueOf(ratePlanIdStr.trim()));
            if (pr != null) s.setRatePlanId(pr);
        } else if (vt != null) {
            List<Pricingrules> rules = pricingRuleDao.findPricingrulesEntities();
            for (Pricingrules r : rules) {
                if (r.getVehicleTypeId() != null && r.getVehicleTypeId().getVehicleTypeId().equals(vt.getVehicleTypeId()) && Boolean.TRUE.equals(r.getIsActive())) {
                    s.setRatePlanId(r);
                    break;
                }
            }
        }

        slotDao.create(s);
        recordFacilityActivity(request, "SLOT_CREATED", "Parking_slot", s.getSlotId(),
                "slot=" + finalSlotCode + ", status=" + s.getStatus());
        JsonResponse.created(response, "slotCode", JsonResponse.str(finalSlotCode));
    }

    /** Bulk Addition: creates multiple slots sequentially in a zone. */
    private void bulkCreateSlots(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String areaIdStr = param(request, body, "areaId");
        String countStr = param(request, body, "count");
        String slotType = param(request, body, "slotType");
        String customPrefix = param(request, body, "prefix");
        String vehicleTypeIdStr = param(request, body, "vehicleTypeId");
        String ratePlanIdStr = param(request, body, "ratePlanId");

        if (areaIdStr == null || countStr == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "areaId and count are required");
            return;
        }

        Integer areaId = Integer.valueOf(areaIdStr);
        Parkingarea area = areaDao.findParkingarea(areaId);
        if (area == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Zone not found");
            return;
        }

        String parentErr = checkParentHierarchyActive(area);
        if (parentErr != null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, parentErr);
            return;
        }

        Integer reqVtId = (vehicleTypeIdStr != null && !vehicleTypeIdStr.trim().isEmpty()) ? Integer.valueOf(vehicleTypeIdStr.trim()) : null;
        String compatErr = validateZoneSlotVehicleTypeCompatibility(area, reqVtId);
        if (compatErr != null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, compatErr);
            return;
        }
        int requestedCount = Integer.parseInt(countStr);
        boolean wasCapped = requestedCount > 100;
        int count = requestedCount;
        if (count <= 0) count = 1;
        if (count > 100) count = 100;

        Vehicletype vt = resolveConcreteVehicleType(reqVtId, area, slotType);
        if (area.getVehicleTypeId() == null && vt == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Zone '" + JsonResponse.str(area.getAreaCode()) + "' is a Hybrid Zone. Please select a specific Vehicle Type from the dropdown for bulk creation.");
            return;
        }

        Pricingrules pr = null;
        if (ratePlanIdStr != null && !ratePlanIdStr.trim().isEmpty()) {
            pr = pricingRuleDao.findPricingrules(Integer.valueOf(ratePlanIdStr.trim()));
        } else if (vt != null) {
            List<Pricingrules> rules = pricingRuleDao.findPricingrulesEntities();
            for (Pricingrules r : rules) {
                if (r.getVehicleTypeId() != null && r.getVehicleTypeId().getVehicleTypeId().equals(vt.getVehicleTypeId()) && Boolean.TRUE.equals(r.getIsActive())) {
                    pr = r;
                    break;
                }
            }
        }

        String prefix = customPrefix != null && !customPrefix.trim().isEmpty()
                ? customPrefix.trim()
                : (area.getAreaCode() + "-");

        String effectiveSlotType = vt != null ? vt.getTypeName()
                : (slotType != null && !slotType.trim().isEmpty() ? slotType.trim() : "Motorbike");

        List<Parkingslot> existingSlots = slotDao.findParkingslotEntities();
        int existingInArea = 0;
        int maxIndex = 0;

        for (Parkingslot s : existingSlots) {
            if (s.getAreaId() != null && areaId.equals(s.getAreaId().getAreaId())) {
                existingInArea++;
                if (s.getSlotCode() != null && s.getSlotCode().startsWith(prefix)) {
                    String suffix = s.getSlotCode().substring(prefix.length());
                    try {
                        int num = Integer.parseInt(suffix);
                        if (num > maxIndex) maxIndex = num;
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        if (existingInArea + count > 999) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Zone capacity limit exceeded. Adding " + count
                    + " slots would exceed the 999 slots limit for this zone (current: " + existingInArea + ").");
            return;
        }

        int createdCount = 0;
        String startCode = null;
        String endCode = null;

        for (int i = 1; i <= count; i++) {
            int nextNum = maxIndex + i;
            String code = prefix + String.format("%03d", nextNum);
            if (startCode == null) startCode = code;
            endCode = code;

            Parkingslot s = new Parkingslot();
            s.setSlotCode(code);
            s.setSlotType(effectiveSlotType);
            s.setStatus("AVAILABLE");
            s.setIsActive(true);
            s.setAreaId(area);
            s.setCreatedAt(new Date());
            if (vt != null) s.setVehicleTypeId(vt);
            if (pr != null) s.setRatePlanId(pr);
            slotDao.create(s);
            createdCount++;
        }

        Map<String, Object> resp = JsonResponse.obj(
                "success", Boolean.TRUE, "createdCount", createdCount,
                "startCode", JsonResponse.str(startCode), "endCode", JsonResponse.str(endCode));
        if (wasCapped) {
            resp.put("warning", "Batch limit reached: max 100 slots per bulk creation. 100 slots were created.");
        }
        JsonResponse.send(response, HttpServletResponse.SC_CREATED, resp);
    }

    /** Updates an existing parking slot. */
    private void updateSlot(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "slotId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingslot s = slotDao.findParkingslot(id);
        if (s == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }
        String oldStatus = s.getStatus();
        Boolean oldActive = s.getIsActive();

        String areaId = param(request, body, "areaId");
        Parkingarea targetArea = (areaId != null && !areaId.isEmpty()) ? areaDao.findParkingarea(Integer.valueOf(areaId)) : s.getAreaId();
        String vehicleTypeIdStr = param(request, body, "vehicleTypeId");
        Integer reqVtId = (vehicleTypeIdStr != null && !vehicleTypeIdStr.trim().isEmpty())
                ? Integer.valueOf(vehicleTypeIdStr.trim())
                : (s.getVehicleTypeId() != null ? s.getVehicleTypeId().getVehicleTypeId() : null);

        String compatErr = validateZoneSlotVehicleTypeCompatibility(targetArea, reqVtId);
        if (compatErr != null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, compatErr);
            return;
        }

        if (targetArea != null && s.getCreatedAt() != null && targetArea.getCreatedAt() != null && s.getCreatedAt().before(targetArea.getCreatedAt())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Hierarchical constraint violation: Slot '" + JsonResponse.str(s.getSlotCode())
                    + "' was created at " + HelperUtils.formatIso(s.getCreatedAt())
                    + ", which predates the target zone '" + JsonResponse.str(targetArea.getAreaCode())
                    + "' (created at " + HelperUtils.formatIso(targetArea.getCreatedAt()) + "). A child slot cannot predate its parent zone.");
            return;
        }

        if (targetArea != null && s.getAreaId() != null && !targetArea.getAreaId().equals(s.getAreaId().getAreaId())) {
            if ("OCCUPIED".equalsIgnoreCase(s.getStatus())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Cannot reassign slot '" + JsonResponse.str(s.getSlotCode()) + "' to a different zone while a vehicle is actively parked in it.");
                return;
            }
        }

        String code = param(request, body, "slotCode"); if (code != null) s.setSlotCode(code.trim());
        String type = param(request, body, "slotType"); if (type != null) s.setSlotType(type);
        if (targetArea != null) s.setAreaId(targetArea);
        String isActive = param(request, body, "isActive"); if (isActive != null) s.setIsActive(Boolean.valueOf(isActive));
        
        if (isActive != null && "true".equalsIgnoreCase(isActive)) {
            String parentErr = checkParentHierarchyActive(targetArea);
            if (parentErr != null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, parentErr);
                return;
            }
        }

        Vehicletype vt = resolveConcreteVehicleType(reqVtId, targetArea, type);
        if (targetArea != null && targetArea.getVehicleTypeId() == null && vt == null && (vehicleTypeIdStr != null || type != null)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Zone '" + JsonResponse.str(targetArea.getAreaCode()) + "' is a Hybrid Zone. Please select a specific Vehicle Type for the slot.");
            return;
        }
        if (vt != null) {
            s.setVehicleTypeId(vt);
            s.setSlotType(vt.getTypeName());
        }

        String ratePlanIdStr = param(request, body, "ratePlanId");
        if (ratePlanIdStr != null && !ratePlanIdStr.trim().isEmpty()) {
            Pricingrules pr = pricingRuleDao.findPricingrules(Integer.valueOf(ratePlanIdStr.trim()));
            if (pr != null) s.setRatePlanId(pr);
        } else if (vt != null) {
            List<Pricingrules> rules = pricingRuleDao.findPricingrulesEntities();
            for (Pricingrules r : rules) {
                if (r.getVehicleTypeId() != null && r.getVehicleTypeId().getVehicleTypeId().equals(vt.getVehicleTypeId()) && Boolean.TRUE.equals(r.getIsActive())) {
                    s.setRatePlanId(r);
                    break;
                }
            }
        }

        String status = param(request, body, "status");
        if (status != null && !status.trim().isEmpty()) {
            String normStatus = status.trim().toUpperCase();
            if ("OCCUPIED".equals(normStatus) || "RESERVED".equals(normStatus)) {
                // Setting to Occupied/Reserved manually without an active transaction is disallowed
                if (!normStatus.equalsIgnoreCase(s.getStatus()) && slotDao.findLiveBookingBySlot(id) == null) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Manual setting to " + normStatus + " is not permitted. Slots become Occupied upon QR check-in and Reserved upon customer booking.");
                    return;
                }
            } else if ("MAINTENANCE".equals(normStatus)) {
                if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(id) != null) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "Cannot set an occupied or reserved slot to maintenance.");
                    return;
                }
                s.setStatus("Maintenance");
            } else if ("AVAILABLE".equals(normStatus) || "EMPTY".equals(normStatus)) {
                // Guard: cannot release a slot that has a live booking or active session
                if (slotDao.findLiveBookingBySlot(id) != null) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "Cannot release slot '" + JsonResponse.str(s.getSlotCode())
                            + "' to Available while a live booking or active session is attached. Check out the customer first.");
                    return;
                }
                String parentErr = checkParentHierarchyActive(targetArea);
                if (parentErr != null) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, parentErr);
                    return;
                }
                s.setStatus("Available");
                s.setIsActive(true);
            }
        }

        slotDao.editNative(s);
        if (!Objects.equals(oldStatus, s.getStatus()) || !Objects.equals(oldActive, s.getIsActive())) {
            recordFacilityActivity(request, "SLOT_STATUS_UPDATE", "Parking_slot", id,
                    "slot=" + s.getSlotCode() + ", status=" + oldStatus + " -> " + s.getStatus()
                    + ", active=" + oldActive + " -> " + s.getIsActive());
        }
        if (JpaFactory.getEntityManagerFactory() != null) {
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingslot.class);
        }
        JsonResponse.ok(response);
    }

    /**
     * Validates that the entire parent hierarchy (Zone -> Floor -> Building) is ACTIVE
     * before allowing a child parking slot to be activated or marked AVAILABLE.
     *
     * @param targetArea the zone containing the slot
     * @return an error message if inactive, or null if all parents are active
     */
    private String checkParentHierarchyActive(Parkingarea targetArea) {
        if (targetArea == null) {
            return null;
        }
        if (Boolean.FALSE.equals(targetArea.getIsActive())
                || "INACTIVE".equalsIgnoreCase(targetArea.getStatus())
                || "REMOVED".equalsIgnoreCase(targetArea.getStatus())) {
            return "Cannot activate slot under an inactive or removed zone ('" + JsonResponse.str(targetArea.getAreaCode()) + "').";
        }
        Floor fl = targetArea.getFloorId();
        if (fl != null) {
            if (Boolean.FALSE.equals(fl.getIsActive())
                    || "INACTIVE".equalsIgnoreCase(fl.getStatus())
                    || "REMOVED".equalsIgnoreCase(fl.getStatus())) {
                return "Cannot activate slot under an inactive or removed floor ('" + JsonResponse.str(fl.getFloorCode()) + "').";
            }
            Building b = fl.getBuildingId();
            if (b != null && !"ACTIVE".equalsIgnoreCase(b.getStatus())) {
                return "Cannot activate slot under an inactive or removed building ('" + JsonResponse.str(b.getCode()) + "').";
            }
        }
        return null;
    }

    /**
     * Retrieves live session and customer booking details for a specific parking slot.
     * GET /api/v1/admin/facility/slots/session?slotId=123
     */
    private void getSlotSession(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String[] segs = pathSegments(request);
        String slotIdStr = (segs.length == 2 && "session".equals(segs[1])) ? segs[0] : request.getParameter("slotId");
        if (slotIdStr == null || slotIdStr.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "slotId parameter is required");
            return;
        }
        try {
            Integer slotId = Integer.valueOf(slotIdStr.trim());
            Map<String, Object> session = slotDao.findLiveSlotSession(slotId);
            JsonResponse.ok(response, "session", session);
        } catch (NumberFormatException nfe) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid slotId");
        } catch (Exception e) {
            e.printStackTrace();
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load slot session: " + e.getMessage());
        }
    }

    /** Deletes a parking slot if deactivated and not currently occupied or referenced in booking history. */
    private void deleteSlot(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "slotId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingslot s = slotDao.findParkingslot(id);
        if (s != null && ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(id) != null)) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot delete an occupied or reserved slot");
            return;
        }
        if (s != null && Boolean.TRUE.equals(s.getIsActive())) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot delete an active slot. Please deactivate the slot first.");
            return;
        }
        try {
            slotDao.destroy(id);
            recordFacilityActivity(request, "SLOT_REMOVED", "Parking_slot", id,
                    "slot=" + (s == null ? idStr : s.getSlotCode()));
            JsonResponse.ok(response);
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot delete slot with historical booking or ticket records. Please deactivate instead.");
        }
    }

    /** Handles batch multi-slot operations (disable, enable, delete, reassign-area, change-type). */
    private void handleSlotsBatchAction(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String action = param(request, body, "action");
        String idsStr = param(request, body, "slotIds");
        String targetValue = param(request, body, "targetValue");
        if (action == null || idsStr == null || idsStr.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "action and slotIds are required");
            return;
        }

        String[] parts = idsStr.split(",");
        int updatedCount = 0;
        int skippedCount = 0;
        List<String> skipReasons = new ArrayList<>();

        for (String p : parts) {
            p = p.trim();
            if (p.isEmpty()) continue;
            try {
                Integer id = Integer.valueOf(p);
                Parkingslot s = slotDao.findParkingslot(id);
                if (s == null) {
                    skippedCount++;
                    skipReasons.add("Slot #" + p + " not found.");
                    continue;
                }

                boolean isOccupied = "OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(id) != null;

                switch (action.toLowerCase(Locale.ROOT)) {
                    case "maintenance":
                        if (isOccupied) {
                            skippedCount++;
                            skipReasons.add("Slot " + s.getSlotCode() + " is currently occupied or reserved.");
                            continue;
                        }
                        s.setStatus("Maintenance");
                        slotDao.editNative(s);
                        updatedCount++;
                        break;
                    case "available":
                    case "enable":
                        Parkingarea parentArea = s.getAreaId();
                        String parentErr = checkParentHierarchyActive(parentArea);
                        if (parentErr != null && !"REMOVED".equalsIgnoreCase(parentArea.getStatus())) {
                            Floor fl = parentArea.getFloorId();
                            boolean floorActive = fl == null || (!Boolean.FALSE.equals(fl.getIsActive()) && !"INACTIVE".equalsIgnoreCase(fl.getStatus()) && !"REMOVED".equalsIgnoreCase(fl.getStatus()));
                            boolean buildingActive = fl == null || fl.getBuildingId() == null || !"INACTIVE".equalsIgnoreCase(fl.getBuildingId().getStatus());
                            if (floorActive && buildingActive) {
                                parentArea.setStatus("ACTIVE");
                                parentArea.setIsActive(true);
                                areaDao.edit(parentArea);
                                parentErr = null;
                            }
                        }
                        if (parentErr != null) {
                            skippedCount++;
                            skipReasons.add(parentErr);
                            break;
                        }
                        s.setIsActive(true);
                        if (!isOccupied && !"MAINTENANCE".equalsIgnoreCase(s.getStatus())) {
                            s.setStatus("Available");
                        }
                        slotDao.editNative(s);
                        updatedCount++;
                        break;
                    case "disable":
                        s.setIsActive(false);
                        slotDao.editNative(s);
                        updatedCount++;
                        break;
                    case "delete":
                        if (isOccupied) {
                            skippedCount++;
                            skipReasons.add("Slot " + s.getSlotCode() + " is currently occupied or reserved.");
                            continue;
                        }
                        if (Boolean.TRUE.equals(s.getIsActive())) {
                            skippedCount++;
                            skipReasons.add("Slot " + s.getSlotCode() + " is currently active. Deactivate it first before deleting.");
                            continue;
                        }
                        try {
                            slotDao.destroy(id);
                            updatedCount++;
                        } catch (Exception ex) {
                            skippedCount++;
                            skipReasons.add("Slot " + s.getSlotCode() + " has historical booking or ticket records and cannot be permanently deleted.");
                        }
                        break;
                    case "reassign-area":
                        if ("OCCUPIED".equalsIgnoreCase(s.getStatus())) {
                            skippedCount++;
                            skipReasons.add("Slot " + s.getSlotCode() + " is currently occupied by an active parking session and cannot be moved.");
                            break;
                        }
                        if (targetValue != null && !targetValue.isEmpty()) {
                            Parkingarea newArea = areaDao.findParkingarea(Integer.valueOf(targetValue));
                            if (newArea != null) {
                                List<Parkingslot> existingInTarget = slotDao.findParkingslotEntities();
                                long countInTarget = existingInTarget.stream().filter(st -> st.getAreaId() != null && newArea.getAreaId().equals(st.getAreaId().getAreaId())).count();
                                if (countInTarget >= 999) {
                                    skippedCount++;
                                    skipReasons.add("Target zone '" + newArea.getAreaCode() + "' has reached its 999 slot capacity.");
                                    break;
                                }
                                Integer slotVtId = s.getVehicleTypeId() != null ? s.getVehicleTypeId().getVehicleTypeId() : null;
                                String err = validateZoneSlotVehicleTypeCompatibility(newArea, slotVtId);
                                if (err != null) {
                                    skippedCount++;
                                    skipReasons.add(err);
                                    break;
                                }

                                boolean wasReserved = "RESERVED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(id) != null;
                                String originalSlotCode = s.getSlotCode();

                                s.setAreaId(newArea);
                                String renumberMode = param(request, body, "codeRenumberMode");
                                String customPrefixParam = param(request, body, "customPrefix");
                                String updateCodesStr = param(request, body, "updateSlotCodes");

                                boolean shouldKeep = "keep".equalsIgnoreCase(renumberMode)
                                        || ("false".equalsIgnoreCase(updateCodesStr) && (renumberMode == null || renumberMode.trim().isEmpty()));

                                if (shouldKeep) {
                                    // Check that original code doesn't already exist in target zone
                                    final String keptCode = s.getSlotCode();
                                    boolean codeClash = existingInTarget.stream().anyMatch(st ->
                                            st.getAreaId() != null
                                            && newArea.getAreaId().equals(st.getAreaId().getAreaId())
                                            && keptCode.equalsIgnoreCase(st.getSlotCode())
                                            && !st.getSlotId().equals(s.getSlotId()));
                                    if (codeClash) {
                                        skippedCount++;
                                        skipReasons.add("Slot '" + keptCode + "' code already exists in target zone '"
                                                + newArea.getAreaCode() + "'. Use renumber mode to assign a new code.");
                                        break;
                                    }
                                } else {
                                    String prefix;
                                    if ("custom".equalsIgnoreCase(renumberMode) && customPrefixParam != null && !customPrefixParam.trim().isEmpty()) {
                                        prefix = customPrefixParam.trim();
                                    } else {
                                        prefix = newArea.getAreaCode() + "-";
                                    }
                                    int maxIdx = 0;
                                    List<Parkingslot> allSlotsForIndex = slotDao.findParkingslotEntities();
                                    for (Parkingslot st : allSlotsForIndex) {
                                        if (st.getSlotCode() != null && st.getSlotCode().startsWith(prefix)) {
                                            try {
                                                int num = Integer.parseInt(st.getSlotCode().substring(prefix.length()));
                                                if (num > maxIdx) maxIdx = num;
                                            } catch (NumberFormatException ignored) {}
                                        }
                                    }
                                    s.setSlotCode(prefix + String.format("%03d", maxIdx + 1));
                                }
                                slotDao.editNative(s);
                                updatedCount++;
                                if (wasReserved) {
                                    skipReasons.add("Notice: Reserved slot '" + originalSlotCode + "' moved to zone '" + newArea.getAreaCode() + "' (now " + s.getSlotCode() + "). Customer digital booking remains attached to slot ID.");
                                }
                            } else {
                                skippedCount++;
                                skipReasons.add("Target zone ID " + targetValue + " not found.");
                            }
                        }
                        break;
                    case "change-type":
                        if (isOccupied) {
                            skippedCount++;
                            skipReasons.add("Slot " + s.getSlotCode() + " is currently occupied or reserved.");
                            break;
                        }
                        if (targetValue != null && !targetValue.isEmpty()) {
                            String newTypeName = targetValue.trim();
                            List<Vehicletype> vts = vehicleTypeDao.findVehicletypeEntities();
                            Vehicletype matchedVt = null;
                            try {
                                Integer vtId = Integer.valueOf(newTypeName);
                                matchedVt = vehicleTypeDao.findVehicletype(vtId);
                            } catch (NumberFormatException ignored) {}
                            if (matchedVt == null) {
                                for (Vehicletype vtItem : vts) {
                                    if (vtItem.getTypeName().equalsIgnoreCase(newTypeName)) {
                                        matchedVt = vtItem; break;
                                    }
                                }
                            }
                            Integer reqVtId = matchedVt != null ? matchedVt.getVehicleTypeId() : null;
                            String compatErr = validateZoneSlotVehicleTypeCompatibility(s.getAreaId(), reqVtId);
                            if (compatErr != null) {
                                skippedCount++;
                                skipReasons.add(compatErr);
                                break;
                            }
                            if (matchedVt != null) {
                                s.setVehicleTypeId(matchedVt);
                                s.setSlotType(matchedVt.getTypeName());
                                List<Pricingrules> rules = pricingRuleDao.findPricingrulesEntities();
                                for (Pricingrules r : rules) {
                                    if (r.getVehicleTypeId() != null && r.getVehicleTypeId().getVehicleTypeId().equals(matchedVt.getVehicleTypeId()) && Boolean.TRUE.equals(r.getIsActive())) {
                                        s.setRatePlanId(r); break;
                                    }
                                }
                            } else {
                                s.setSlotType(newTypeName);
                            }
                            slotDao.editNative(s);
                            updatedCount++;
                        }
                        break;
                    default:
                        skippedCount++;
                        skipReasons.add("Unknown batch action: " + action);
                }
            } catch (Exception ex) {
                skippedCount++;
                skipReasons.add("Error processing slot #" + p + ": " + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName()));
            }
        }
        if (JpaFactory.getEntityManagerFactory() != null) {
            JpaFactory.getEntityManagerFactory().getCache().evict(Parkingslot.class);
        }
        if (updatedCount > 0) {
            recordFacilityActivity(request, "SLOT_BATCH_" + action.toUpperCase(Locale.ROOT),
                    "Parking_slot", null, "slotIds=" + idsStr + ", updated=" + updatedCount
                    + ", skipped=" + skippedCount);
        }
        Map<String, Object> resp = JsonResponse.obj(
                "success", Boolean.TRUE, "updatedCount", updatedCount, "skippedCount", skippedCount);
        if (skippedCount > 0 && !skipReasons.isEmpty()) {
            resp.put("message", skipReasons.get(0));
        }
        JsonResponse.send(response, resp);
    }

    private void recordFacilityActivity(HttpServletRequest request, String action,
            String targetType, Integer targetId, String detail) {
        try {
            String token = AuthUtils.bearerToken(request);
            String staffId = token == null ? null : sessionDao.getStaffIdByToken(token);
            auditDao.record(staffId == null ? null : Integer.valueOf(staffId), action,
                    targetType, targetId == null ? null : String.valueOf(targetId), detail);
        } catch (RuntimeException ignored) {
            getServletContext().log("Unable to record facility activity " + action, ignored);
        }
    }

    // ---------- Vehicle Type Handlers ----------

    /** Lists all vehicle types with their active pricing rule data. */
    private void listVehicleTypes(HttpServletResponse response) throws IOException {
        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            String sql = "SELECT vt.vehicle_type_id, vt.type_name, vt.description, vt.is_active, "
                       + "       pr.first_hour_price, pr.next_hour_price, pr.max_daily_price, vt.created_at "
                       + "FROM dbo.Vehicle_type vt "
                       + "LEFT JOIN ( "
                       + "    SELECT vehicle_type_id, first_hour_price, next_hour_price, max_daily_price, "
                       + "           ROW_NUMBER() OVER (PARTITION BY vehicle_type_id ORDER BY is_active DESC, rule_id ASC) AS rn "
                       + "    FROM dbo.Pricing_rules "
                       + ") pr ON vt.vehicle_type_id = pr.vehicle_type_id AND pr.rn = 1 "
                       + "ORDER BY vt.vehicle_type_id ASC";

            List<Object[]> rows = em.createNativeQuery(sql).getResultList();
            List<Map<String, Object>> items = new ArrayList<>();
            for (Object[] row : rows) {
                Integer vtId = (Integer) row[0];
                String typeName = row[1] != null ? row[1].toString() : "";
                if (isHybridVehicleType(typeName)) continue;

                String desc = row[2] != null ? row[2].toString() : "";
                Boolean isActive = row[3] != null ? (Boolean.TRUE.equals(row[3]) || "1".equals(row[3].toString()) || "true".equalsIgnoreCase(row[3].toString())) : true;

                BigDecimal firstHp = row[4] != null ? new BigDecimal(row[4].toString()) : BigDecimal.ZERO;
                BigDecimal nextHp = row[5] != null ? new BigDecimal(row[5].toString()) : firstHp;
                BigDecimal maxDp = row[6] != null ? new BigDecimal(row[6].toString()) : BigDecimal.ZERO;
                String createdAtStr = row[7] != null ? row[7].toString() : null;

                items.add(JsonResponse.obj(
                        "vehicleTypeId", vtId, "typeName", typeName,
                        "firstHourPrice", firstHp, "nextHourPrice", nextHp, "maxDailyPrice", maxDp,
                        "description", desc, "isActive", isActive, "createdAt", createdAtStr));
            }
            JsonResponse.send(response, items);
        } finally {
            em.close();
        }
    }

    /** Creates a new vehicle type entity with a single active pricing rule
     *  (first-hour / next-hour / max-daily). Pricing lives only in
     *  Pricing_rules; Vehicle_type is classification-only. */
    private void createVehicleType(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        try {
            String name = param(request, body, "typeName");
            String firstHourStr = param(request, body, "firstHourPrice");
            String nextHourStr  = param(request, body, "nextHourPrice");
            String maxDailyStr  = param(request, body, "maxDailyPrice");

            if (name == null || name.trim().isEmpty()) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "typeName is required");
                return;
            }

            BigDecimal firstHour = parseBigDecimal(firstHourStr);
            if (firstHour == null) firstHour = BigDecimal.ZERO;
            BigDecimal nextHour  = parseBigDecimal(nextHourStr);
            if (nextHour == null) nextHour = BigDecimal.ZERO;
            BigDecimal maxDaily  = parseBigDecimal(maxDailyStr);
            if (maxDaily == null) maxDaily = BigDecimal.ZERO;

            // 1. Create Vehicle_type row (classification only)
            Vehicletype vt = new Vehicletype();
            vt.setTypeName(name.trim());
            vt.setDescription(param(request, body, "description"));
            vt.setIsActive(true);
            vt.setPricingrulesList(new java.util.ArrayList<>());
            vt.setVehicleList(new java.util.ArrayList<>());
            vt.setBookingList(new java.util.ArrayList<>());
            vehicleTypeDao.create(vt);

            // 2. Create ONE active Pricing_rules row for the type
            Calendar cal = Calendar.getInstance();
            java.sql.Date effFrom = new java.sql.Date(cal.getTimeInMillis());
            cal.add(Calendar.YEAR, 10);
            java.sql.Date effTo = new java.sql.Date(cal.getTimeInMillis());

            Pricingrules rule = buildRule(vt, firstHour, nextHour, maxDaily, effFrom, effTo);
            pricingRuleDao.create(rule);

            if (JpaFactory.getEntityManagerFactory() != null) {
                JpaFactory.getEntityManagerFactory().getCache().evictAll();
            }

            JsonResponse.created(response);
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    e.getMessage() != null ? e.getMessage() : "Failed to create vehicle type");
        }
    }

    /** Builds a Pricingrules entity with the given parameters. */
    private Pricingrules buildRule(Vehicletype vt,
            BigDecimal firstHour, BigDecimal nextHour, BigDecimal maxDaily,
            java.sql.Date effFrom, java.sql.Date effTo) {
        Pricingrules r = new Pricingrules();
        r.setVehicleTypeId(vt);
        r.setFirstHourPrice(firstHour);
        r.setNextHourPrice(nextHour);
        r.setMaxDailyPrice(maxDaily);
        r.setIsActive(true);
        r.setEffectiveFrom(effFrom);
        r.setEffectiveTo(effTo);
        r.setRevisionNo(1);
        r.setCreatedAt(new java.util.Date());
        return r;
    }

    /** Updates an existing vehicle type entity and synchronizes its single
     *  active pricing rule through the immutable revision chain. */
    private void updateVehicleType(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "vehicleTypeId");
        if (idStr == null || idStr.trim().isEmpty()) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id;
        try {
            id = Integer.valueOf(idStr.trim());
        } catch (NumberFormatException e) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid vehicle type ID format.");
            return;
        }
        Vehicletype vt = vehicleTypeDao.findVehicletype(id);
        if (vt == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        String name = param(request, body, "typeName");
        String firstHourStr = param(request, body, "firstHourPrice");
        String nextHourStr = param(request, body, "nextHourPrice");
        String maxDailyStr = param(request, body, "maxDailyPrice");
        String desc = param(request, body, "description");
        String isActive = param(request, body, "isActive");

        BigDecimal firstHp = parseBigDecimal(firstHourStr);
        BigDecimal nextHp = parseBigDecimal(nextHourStr);
        BigDecimal maxDp = parseBigDecimal(maxDailyStr);

        boolean activeFlag = vt.getIsActive() == null || vt.getIsActive();
        if (isActive != null && !isActive.trim().isEmpty()) {
            activeFlag = "true".equalsIgnoreCase(isActive.trim()) || "1".equals(isActive.trim());
            if (!activeFlag && Boolean.TRUE.equals(vt.getIsActive())) {
                List<Vehicletype> allTypes = vehicleTypeDao.findVehicletypeEntities();
                long activeCount = allTypes.stream().filter(v -> Boolean.TRUE.equals(v.getIsActive())).count();
                if (activeCount <= 1) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Cannot deactivate. At least one active vehicle type must remain active in the system.");
                    return;
                }
            }
        }

        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();

            // 1. Update Vehicle_type row (classification fields only)
            StringBuilder vtSql = new StringBuilder("UPDATE dbo.Vehicle_type SET ");
            List<Object> params = new ArrayList<>();
            int pIdx = 1;
            if (name != null && !name.trim().isEmpty()) {
                vtSql.append("type_name = ?").append(pIdx++).append(", ");
                params.add(name.trim());
            }
            if (desc != null) {
                vtSql.append("description = ?").append(pIdx++).append(", ");
                params.add(desc);
            }
            if (isActive != null && !isActive.trim().isEmpty()) {
                vtSql.append("is_active = ?").append(pIdx++).append(", ");
                params.add(activeFlag ? 1 : 0);
            }
            if (pIdx > 1) {
                vtSql.setLength(vtSql.length() - 2);
                vtSql.append(" WHERE vehicle_type_id = ?").append(pIdx);
                params.add(id);
                Query q = em.createNativeQuery(vtSql.toString());
                for (int i = 0; i < params.size(); i++) {
                    q.setParameter(i + 1, params.get(i));
                }
                q.executeUpdate();
            }

            // 2. Cascade deactivation / reactivation across the hierarchy
            if (!activeFlag && Boolean.TRUE.equals(vt.getIsActive())) {
                // Deactivate dedicated zones of this vehicle type
                em.createQuery("UPDATE Parkingarea a SET a.status = 'INACTIVE' WHERE a.vehicleTypeId = :vtId")
                  .setParameter("vtId", id)
                  .executeUpdate();
                // Deactivate all slots assigned to this vehicle type (preserving operational status so live sessions complete)
                em.createQuery("UPDATE Parkingslot s SET s.isActive = FALSE WHERE s.vehicleTypeId.vehicleTypeId = :vtId")
                  .setParameter("vtId", id)
                  .executeUpdate();
                // Deactivate associated pricing rules
                em.createQuery("UPDATE Pricingrules p SET p.isActive = FALSE WHERE p.vehicleTypeId.vehicleTypeId = :vtId")
                  .setParameter("vtId", id)
                  .executeUpdate();
            } else if (activeFlag && Boolean.FALSE.equals(vt.getIsActive())) {
                // Reactivate associated pricing rules
                em.createQuery("UPDATE Pricingrules p SET p.isActive = TRUE WHERE p.vehicleTypeId.vehicleTypeId = :vtId")
                  .setParameter("vtId", id)
                  .executeUpdate();

                // Reactivate dedicated zones under active floors & buildings
                em.createQuery("UPDATE Parkingarea a SET a.status = 'ACTIVE' "
                             + "WHERE a.vehicleTypeId = :vtId "
                             + "AND a.status <> 'REMOVED' "
                             + "AND a.floorId.status = 'ACTIVE' "
                             + "AND (a.floorId.buildingId IS NULL OR a.floorId.buildingId.status = 'ACTIVE')")
                  .setParameter("vtId", id)
                  .executeUpdate();

                // Reactivate slots of this vehicle type under active zone hierarchy
                em.createQuery("UPDATE Parkingslot s SET s.isActive = TRUE "
                             + "WHERE s.vehicleTypeId.vehicleTypeId = :vtId "
                             + "AND (s.status IS NULL OR UPPER(TRIM(s.status)) <> 'REMOVED') "
                             + "AND s.areaId.status = 'ACTIVE' "
                             + "AND s.areaId.floorId.status = 'ACTIVE' "
                             + "AND (s.areaId.floorId.buildingId IS NULL OR s.areaId.floorId.buildingId.status = 'ACTIVE')")
                  .setParameter("vtId", id)
                  .executeUpdate();

                // Normalize deactivated status to 'Available' for empty slots without ongoing sessions
                em.createQuery("UPDATE Parkingslot s SET s.status = 'Available' "
                             + "WHERE s.vehicleTypeId.vehicleTypeId = :vtId "
                             + "AND s.isActive = TRUE "
                             + "AND (s.status IS NULL OR UPPER(TRIM(s.status)) IN ('INACTIVE', 'DISABLED'))")
                  .setParameter("vtId", id)
                  .executeUpdate();
            }

            tx.commit();
        } catch (Exception ex) {
            if (tx.isActive()) tx.rollback();
            log("Failed to update vehicle type", ex);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to update vehicle type.");
            return;
        } finally {
            em.close();
        }

        // 3. Synchronize pricing rule details
        try {
            boolean pricingProvided = firstHp != null || nextHp != null || maxDp != null;
            Pricingrules activeRule = null;
            List<Pricingrules> rules = pricingRuleDao.findPricingrulesEntities();
            for (Pricingrules r : rules) {
                if (r.getVehicleTypeId() != null && id.equals(r.getVehicleTypeId().getVehicleTypeId())
                        && (activeRule == null || r.getRuleId() > activeRule.getRuleId())) {
                    activeRule = r;
                }
            }

            if (activeRule != null) {
                if (pricingProvided || isActive != null) {
                    pricingRuleDao.reviseRuleAndVehicleInfo(activeRule.getRuleId(), id,
                            firstHp != null ? firstHp : activeRule.getFirstHourPrice(),
                            nextHp != null ? nextHp : activeRule.getNextHourPrice(),
                            maxDp != null ? maxDp : activeRule.getMaxDailyPrice(),
                            activeFlag, desc);
                }
            }
        } catch (Exception ex) {
            log("Failed to sync pricing rule for vehicle type " + id, ex);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Vehicle type updated but pricing rule sync failed.");
            return;
        }

        if (JpaFactory.getEntityManagerFactory() != null) {
            JpaFactory.getEntityManagerFactory().getCache().evictAll();
        }

        JsonResponse.ok(response);
    }

    private BigDecimal parseBigDecimal(String input) {
        if (input == null) return null;
        String clean = input.replaceAll("[^0-9.]", "").trim();
        if (clean.isEmpty()) return null;
        try {
            return new BigDecimal(clean);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Purges an inactive vehicle type and its pricing rules, with safety checks and FK constraint handling. */
    private void deleteVehicleType(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "vehicleTypeId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id;
        try {
            id = Integer.valueOf(idStr.trim());
        } catch (NumberFormatException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        Vehicletype vt = vehicleTypeDao.findVehicletype(id);
        if (vt == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        // Require deactivation first before permanent removal (matching Building/Floor/Area lifecycle)
        if (Boolean.TRUE.equals(vt.getIsActive())) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot remove an active vehicle type. Please deactivate it first.");
            return;
        }

        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            // 1. Block removal if any slot of this vehicle type currently has active occupancy or reservations
            List<Parkingslot> childSlots = em.createQuery(
                    "SELECT s FROM Parkingslot s WHERE s.vehicleTypeId.vehicleTypeId = :vtId", Parkingslot.class)
                    .setParameter("vtId", id)
                    .getResultList();
            for (Parkingslot s : childSlots) {
                String st = s.getStatus() != null ? s.getStatus().trim().toUpperCase() : "";
                if ("OCCUPIED".equals(st) || "RESERVED".equals(st) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "Cannot remove vehicle type while active or upcoming parking sessions still exist on slot " + s.getSlotCode() + ".");
                    return;
                }
            }

            String fallbackIdStr = param(request, body, "fallbackVehicleTypeId");
            Integer fallbackId = null;
            if (fallbackIdStr != null && !fallbackIdStr.trim().isEmpty()) {
                try {
                    fallbackId = Integer.valueOf(fallbackIdStr.trim());
                } catch (Exception ignored) {}
            }

            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                if (fallbackId != null) {
                    Vehicletype fallbackVt = em.find(Vehicletype.class, fallbackId);
                    if (fallbackVt != null) {
                        em.createQuery("UPDATE Parkingarea a SET a.vehicleTypeId = :fallbackId WHERE a.vehicleTypeId = :oldId")
                          .setParameter("fallbackId", fallbackId).setParameter("oldId", id).executeUpdate();
                        em.createQuery("UPDATE Parkingslot s SET s.vehicleTypeId = :fallbackVt WHERE s.vehicleTypeId.vehicleTypeId = :oldId")
                          .setParameter("fallbackVt", fallbackVt).setParameter("oldId", id).executeUpdate();
                        em.createQuery("UPDATE Vehicle v SET v.vehicleTypeId = :fallbackVt WHERE v.vehicleTypeId.vehicleTypeId = :oldId")
                          .setParameter("fallbackVt", fallbackVt).setParameter("oldId", id).executeUpdate();
                    }
                }

                // Delete pricing rules associated with this vehicle type within transaction
                em.createQuery("DELETE FROM Pricingrules p WHERE p.vehicleTypeId.vehicleTypeId = :vtId")
                  .setParameter("vtId", id)
                  .executeUpdate();

                // Delete vehicle type entity within same transaction
                Vehicletype vtMerged = em.find(Vehicletype.class, id);
                if (vtMerged != null) {
                    em.remove(vtMerged);
                }

                tx.commit();
                JsonResponse.ok(response, "message", "Vehicle type purged successfully.");
            } catch (Exception e) {
                if (tx.isActive()) tx.rollback();
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Cannot remove vehicle type because it is referenced in historical bookings, vehicles, or slot records. Keep it deactivated instead or choose a fallback vehicle type.");
            }
        } finally {
            em.close();
        }
    }

    // ---------- Utility Methods ----------

    /** Extracts parameters from JSON/form request body first, falling back to query parameters. */
    private String param(HttpServletRequest request, Map<String, String> body, String name) {
        if (body != null && body.containsKey(name)) {
            String bVal = body.get(name);
            return bVal == null ? null : bVal.trim();
        }
        String val = request.getParameter(name);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        return null;
    }

    /** Parses either JSON or application/x-www-form-urlencoded body into a flat string map. */
    private Map<String, String> readFormBody(HttpServletRequest request) throws IOException {
        String raw = readBody(request);
        Map<String, String> values = new HashMap<>(parseFormBody(raw));
        JsonObject json = parseJsonObject(raw);
        if (json != null) {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                JsonElement el = entry.getValue();
                if (el != null && !el.isJsonNull()) {
                    values.put(entry.getKey(), el.isJsonPrimitive() ? el.getAsString() : el.toString());
                }
            }
        }
        return values;
    }
}
