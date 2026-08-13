package controller;

import dto.Building;
import dto.Floor;
import dto.Parkingarea;
import dto.Parkingslot;
import dto.Pricingrules;
import dto.Vehicletype;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.sql.Time;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;
import dao.BuildingJpaController;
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
@WebServlet(name = "FacilityManagementController", urlPatterns = { "/api/v1/admin/facility/*", "/api/v1/admin/hierarchy/*" })
public class FacilityManagementController extends HttpServlet {

    private final BuildingJpaController buildingDao = JpaFactory.getBuildingController();
    private final FloorJpaController floorDao = JpaFactory.getFloorController();
    private final ParkingareaJpaController areaDao = JpaFactory.getParkingareaController();
    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();
    private final VehicletypeJpaController vehicleTypeDao = JpaFactory.getVehicletypeController();
    private final PricingrulesJpaController pricingRuleDao = JpaFactory.getPricingrulesController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) return;

        String path = request.getPathInfo();
        if (path == null || "/".equals(path)) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        switch (path) {
            case "/buildings":
                listBuildings(response);
                break;
            case "/floors":
                listFloors(response);
                break;
            case "/areas":
                listAreas(response);
                break;
            case "/slots":
                listSlots(response);
                break;
            case "/vehicle-types":
                listVehicleTypes(response);
                break;
            default:
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) return;

        String path = request.getPathInfo();
        if (path == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        Map<String, String> body = readFormBody(request);

        try {
            switch (path) {
                case "/buildings":
                    createBuilding(request, response, body);
                    break;
                case "/floors":
                    createFloor(request, response, body);
                    break;
                case "/areas":
                    createArea(request, response, body);
                    break;
                case "/slots":
                    createSlot(request, response, body);
                    break;
                case "/slots/bulk-create":
                    bulkCreateSlots(request, response, body);
                    break;
                case "/slots/batch":
                    handleSlotsBatchAction(request, response, body);
                    break;
                case "/vehicle-types":
                    createVehicleType(request, response, body);
                    break;
                default:
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error\"}");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) return;

        String path = request.getPathInfo();
        if (path == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        Map<String, String> body = readFormBody(request);

        try {
            switch (path) {
                case "/buildings":
                    updateBuilding(request, response, body);
                    break;
                case "/floors":
                    updateFloor(request, response, body);
                    break;
                case "/areas":
                    updateArea(request, response, body);
                    break;
                case "/slots":
                    updateSlot(request, response, body);
                    break;
                case "/vehicle-types":
                    updateVehicleType(request, response, body);
                    break;
                default:
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error\"}");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "admin");
        if (token == null) return;

        String path = request.getPathInfo();
        if (path == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        Map<String, String> body = readFormBody(request);

        try {
            switch (path) {
                case "/buildings":
                    deleteBuilding(request, response, body);
                    break;
                case "/floors":
                    deleteFloor(request, response, body);
                    break;
                case "/areas":
                    deleteArea(request, response, body);
                    break;
                case "/slots":
                    deleteSlot(request, response, body);
                    break;
                case "/vehicle-types":
                    deleteVehicleType(request, response, body);
                    break;
                default:
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Server error\"}");
        }
    }

    // ---------- Building Handlers ----------

    /** Lists all buildings in the facility system. */
    private void listBuildings(HttpServletResponse response) throws IOException {
        List<Building> buildings = buildingDao.findBuildingEntities();
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        PrintWriter out = response.getWriter();
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Building b : buildings) {
            if (!first) sb.append(','); first = false;
            sb.append('{')
              .append("\"buildingId\":").append(b.getBuildingId()).append(',')
              .append("\"code\":\"").append(escapeJson(b.getCode())).append("\",")
              .append("\"name\":\"").append(escapeJson(b.getName())).append("\",")
              .append("\"address\":\"").append(escapeJson(b.getAddress())).append("\",")
              .append("\"status\":\"").append(escapeJson(b.getStatus() == null ? "ACTIVE" : b.getStatus())).append("\"")
              .append('}');
        }
        sb.append(']');
        out.write(sb.toString());
    }

    /** Creates a new building entity. */
    private void createBuilding(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "code");
        String name = param(request, body, "name");
        String address = param(request, body, "address");
        if (code == null || code.trim().isEmpty() || name == null || name.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"code and name are required\"}");
            return;
        }
        if (buildingDao.findBuildingByCode(code.trim()) != null) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().write("{\"success\":false,\"message\":\"Building code already exists\"}");
            return;
        }
        Building b = new Building();
        b.setCode(code.trim());
        b.setName(name.trim());
        b.setAddress(address);
        b.setStatus("ACTIVE");
        buildingDao.create(b);
        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true}");
    }

    /** Updates an existing building entity. */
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
        if (code != null && !code.trim().isEmpty()) b.setCode(code.trim());
        if (name != null && !name.trim().isEmpty()) b.setName(name.trim());
        if (address != null) b.setAddress(address);
        if (status != null && !status.trim().isEmpty()) {
            String newStatus = status.trim();
            if ("INACTIVE".equalsIgnoreCase(newStatus) && !"INACTIVE".equalsIgnoreCase(b.getStatus())) {
                boolean hasOccupied = false;
                if (b.getFloorList() != null) {
                    List<Parkingarea> allAreas = areaDao.findParkingareaEntities();
                    for (Floor f : b.getFloorList()) {
                        List<Parkingarea> floorAreas = allAreas.stream().filter(a -> a.getFloorId() != null && a.getFloorId().getFloorId().equals(f.getFloorId())).collect(java.util.stream.Collectors.toList());
                        for (Parkingarea a : floorAreas) {
                            if (a.getParkingslotList() != null) {
                                for (Parkingslot s : a.getParkingslotList()) {
                                    if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                                        hasOccupied = true; break;
                                    }
                                }
                            }
                            if (hasOccupied) break;
                        }
                        if (hasOccupied) break;
                    }
                }
                if (hasOccupied) {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    response.getWriter().write("{\"success\":false,\"message\":\"Cannot deactivate building containing occupied slots.\"}");
                    return;
                }
                if (b.getFloorList() != null) {
                    List<Parkingarea> allAreas = areaDao.findParkingareaEntities();
                    for (Floor f : b.getFloorList()) {
                        f.setIsActive(false);
                        floorDao.edit(f);
                        List<Parkingarea> floorAreas = allAreas.stream().filter(a -> a.getFloorId() != null && a.getFloorId().getFloorId().equals(f.getFloorId())).collect(java.util.stream.Collectors.toList());
                        for (Parkingarea a : floorAreas) {
                            a.setIsActive(false);
                            areaDao.edit(a);
                            if (a.getParkingslotList() != null) {
                                for (Parkingslot s : a.getParkingslotList()) {
                                    s.setIsActive(false);
                                    slotDao.edit(s);
                                }
                            }
                        }
                    }
                }
            }
            b.setStatus(newStatus);
        }
        buildingDao.edit(b);
        response.getWriter().write("{\"success\":true}");
    }

    /** Deletes a building entity if no floors are attached. */
    private void deleteBuilding(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "buildingId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        try {
            buildingDao.destroy(id);
            response.getWriter().write("{\"success\":true}");
        } catch (IllegalStateException ise) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete building with assigned floors. Please deactivate instead.\"}");
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write("{\"success\":false,\"message\":\"Deletion error\"}");
        }
    }

    // ---------- Floor Handlers ----------

    /** Lists all floors in the system. */
    private void listFloors(HttpServletResponse response) throws IOException {
        List<Floor> floors = floorDao.findFloorEntities();
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        PrintWriter out = response.getWriter();
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Floor f : floors) {
            if (!first) sb.append(','); first = false;
            sb.append('{')
              .append("\"floorId\":").append(f.getFloorId()).append(',')
              .append("\"floorCode\":\"").append(escapeJson(f.getFloorCode())).append("\",")
              .append("\"name\":\"").append(escapeJson(f.getName())).append("\",")
              .append("\"description\":\"").append(escapeJson(f.getDescription())).append("\",")
              .append("\"buildingId\":").append(f.getBuildingId() == null ? "null" : f.getBuildingId().getBuildingId()).append(',')
              .append("\"buildingName\":\"").append(escapeJson(f.getBuildingId() == null ? "" : f.getBuildingId().getName())).append("\",")
              .append("\"isActive\":").append(f.getIsActive() == null ? true : f.getIsActive())
              .append('}');
        }
        sb.append(']');
        out.write(sb.toString());
    }

    /** Creates a new floor entity. */
    private void createFloor(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "floorCode");
        String name = param(request, body, "name");
        String desc = param(request, body, "description");
        String buildingIdStr = param(request, body, "buildingId");
        if (code == null || code.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"floorCode is required\"}");
            return;
        }
        Floor f = new Floor();
        f.setFloorCode(code.trim());
        f.setName(name);
        f.setDescription(desc);
        if (buildingIdStr != null && !buildingIdStr.trim().isEmpty()) {
            Building b = buildingDao.findBuilding(Integer.valueOf(buildingIdStr.trim()));
            if (b != null) f.setBuildingId(b);
        }
        floorDao.create(f);
        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true}");
    }

    /** Updates an existing floor entity. */
    private void updateFloor(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "floorId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Floor f = floorDao.findFloor(id);
        if (f == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }
        String code = param(request, body, "floorCode");
        String name = param(request, body, "name");
        String desc = param(request, body, "description");
        String isActive = param(request, body, "isActive");
        String buildingIdStr = param(request, body, "buildingId");
        if (code != null) f.setFloorCode(code.trim());
        if (name != null) f.setName(name);
        if (desc != null) f.setDescription(desc);
        if (isActive != null) {
            boolean active = Boolean.parseBoolean(isActive);
            Building targetB = (buildingIdStr != null && !buildingIdStr.trim().isEmpty())
                    ? buildingDao.findBuilding(Integer.valueOf(buildingIdStr.trim()))
                    : f.getBuildingId();
            if (active && targetB != null && "INACTIVE".equalsIgnoreCase(targetB.getStatus())) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"success\":false,\"message\":\"Cannot activate floor under an inactive building ('" + escapeJson(targetB.getName()) + "'). Activate the building first.\"}");
                return;
            }
            if (!active && (f.getIsActive() == null || f.getIsActive())) {
                boolean hasOccupied = false;
                List<Parkingarea> floorAreas = areaDao.findParkingareaEntities().stream().filter(a -> a.getFloorId() != null && a.getFloorId().getFloorId().equals(f.getFloorId())).collect(java.util.stream.Collectors.toList());
                for (Parkingarea a : floorAreas) {
                    if (a.getParkingslotList() != null) {
                        for (Parkingslot s : a.getParkingslotList()) {
                            if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                                hasOccupied = true; break;
                            }
                        }
                    }
                    if (hasOccupied) break;
                }
                if (hasOccupied) {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    response.getWriter().write("{\"success\":false,\"message\":\"Cannot deactivate floor containing occupied slots.\"}");
                    return;
                }
                for (Parkingarea a : floorAreas) {
                    a.setIsActive(false);
                    areaDao.edit(a);
                    if (a.getParkingslotList() != null) {
                        for (Parkingslot s : a.getParkingslotList()) {
                            s.setIsActive(false);
                            slotDao.edit(s);
                        }
                    }
                }
            }
            f.setIsActive(active);
        }
        if (buildingIdStr != null && !buildingIdStr.trim().isEmpty()) {
            Building b = buildingDao.findBuilding(Integer.valueOf(buildingIdStr.trim()));
            if (b != null) f.setBuildingId(b);
        }
        floorDao.edit(f);
        response.getWriter().write("{\"success\":true}");
    }

    /** Deletes a floor entity and its unreferenced child zones/slots if no active or historical bookings exist. */
    private void deleteFloor(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "floorId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Floor f = floorDao.findFloor(id);
        if (f == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        List<Parkingarea> floorAreas = areaDao.findParkingareaEntities().stream()
                .filter(a -> a.getFloorId() != null && a.getFloorId().getFloorId().equals(id))
                .collect(java.util.stream.Collectors.toList());

        // Check if any slot under this floor is OCCUPIED or reserved
        for (Parkingarea a : floorAreas) {
            if (a.getParkingslotList() != null) {
                for (Parkingslot s : a.getParkingslotList()) {
                    if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                        response.setStatus(HttpServletResponse.SC_CONFLICT);
                        response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete floor '" + escapeJson(f.getFloorCode()) + "' containing occupied or reserved slots.\"}");
                        return;
                    }
                }
            }
        }

        try {
            // Delete child slots and child areas if unreferenced by historical records
            for (Parkingarea a : floorAreas) {
                if (a.getParkingslotList() != null) {
                    for (Parkingslot s : new java.util.ArrayList<>(a.getParkingslotList())) {
                        slotDao.destroy(s.getSlotId());
                    }
                }
                areaDao.destroy(a.getAreaId());
            }
            floorDao.destroy(id);
            response.getWriter().write("{\"success\":true}");
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete floor '" + escapeJson(f.getFloorCode()) + "' because it contains slots or zones with historical booking or ticket records. Please deactivate the floor instead.\"}");
        }
    }

    // ---------- Area Handlers ----------

    /** Lists all parking areas (zones). */
    private void listAreas(HttpServletResponse response) throws IOException {
        List<Parkingarea> areas = areaDao.findParkingareaEntities();
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        PrintWriter out = response.getWriter();
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Parkingarea a : areas) {
            if (!first) sb.append(','); first = false;
            sb.append('{')
              .append("\"areaId\":").append(a.getAreaId()).append(',')
              .append("\"areaCode\":\"").append(escapeJson(a.getAreaCode())).append("\",")
              .append("\"description\":\"").append(escapeJson(a.getDescription())).append("\",")
              .append("\"vehicleTypeId\":").append(a.getVehicleTypeId() == null ? "null" : a.getVehicleTypeId()).append(',')
              .append("\"floorId\":").append(a.getFloorId() == null ? "null" : a.getFloorId().getFloorId()).append(',')
              .append("\"isActive\":").append(a.getIsActive() == null ? true : a.getIsActive()).append(',')
              .append("\"mapLayout\":\"").append(escapeJson(a.getMapLayout())).append("\"")
              .append('}');
        }
        sb.append(']');
        out.write(sb.toString());
    }

    /** Creates a new parking area (zone). */
    private void createArea(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "areaCode");
        if (code == null || code.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"areaCode is required\"}");
            return;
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
        String floorId = param(request, body, "floorId");
        if (floorId != null && !floorId.isEmpty()) {
            a.setFloorId(floorDao.findFloor(Integer.valueOf(floorId)));
        }
        String layout = param(request, body, "mapLayout");
        if (layout != null && !layout.isEmpty()) a.setMapLayout(layout);
        a.setIsActive(true);
        areaDao.create(a);
        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true}");
    }

    /** Updates an existing parking area (zone). */
    private void updateArea(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "areaId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingarea a = areaDao.findParkingarea(id);
        if (a == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }
        String code = param(request, body, "areaCode");
        if (code != null) a.setAreaCode(code.trim());
        String desc = param(request, body, "description"); if (desc != null) a.setDescription(desc);

        // Vehicle type update validation & persistence
        if (body.containsKey("vehicleTypeId") || request.getParameter("vehicleTypeId") != null) {
            String vtStr = param(request, body, "vehicleTypeId");
            Integer newVtId = (vtStr != null && !vtStr.trim().isEmpty()) ? Integer.valueOf(vtStr.trim()) : null;
            Integer oldVtId = a.getVehicleTypeId();

            boolean vtChanged = (newVtId == null && oldVtId != null) || (newVtId != null && !newVtId.equals(oldVtId));
            if (vtChanged && a.getParkingslotList() != null) {
                // Reject vehicle type changes if the zone contains occupied slots or active bookings
                for (Parkingslot s : a.getParkingslotList()) {
                    boolean isOccupied = "OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null;
                    if (isOccupied) {
                        response.setStatus(HttpServletResponse.SC_CONFLICT);
                        response.getWriter().write("{\"success\":false,\"message\":\"Cannot change designated vehicle type of zone '" + 
                                escapeJson(a.getAreaCode()) + "' because it contains occupied slots or active bookings. Relocate active sessions first.\"}");
                        return;
                    }
                }

                // All slots are unoccupied -> cascade update child slots when transitioning to a dedicated vehicle type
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
                            slotDao.edit(s);
                        }
                    }
                }
            }
            a.setVehicleTypeId(newVtId);
        }
        String floorId = param(request, body, "floorId");
        if (floorId != null && !floorId.isEmpty()) a.setFloorId(floorDao.findFloor(Integer.valueOf(floorId)));
        String isActive = param(request, body, "isActive"); 
        if (isActive != null) {
            boolean active = Boolean.parseBoolean(isActive);
            Floor targetF = a.getFloorId();
            if (active && targetF != null) {
                if (Boolean.FALSE.equals(targetF.getIsActive()) || (targetF.getBuildingId() != null && "INACTIVE".equalsIgnoreCase(targetF.getBuildingId().getStatus()))) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().write("{\"success\":false,\"message\":\"Cannot activate zone under an inactive floor or building. Activate the parent floor/building first.\"}");
                    return;
                }
            }
            if (!active && (a.getIsActive() == null || a.getIsActive())) {
                boolean hasOccupied = false;
                if (a.getParkingslotList() != null) {
                    for (Parkingslot s : a.getParkingslotList()) {
                        if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                            hasOccupied = true; break;
                        }
                    }
                }
                if (hasOccupied) {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    response.getWriter().write("{\"success\":false,\"message\":\"Cannot deactivate zone containing occupied slots.\"}");
                    return;
                }
                if (a.getParkingslotList() != null) {
                    for (Parkingslot s : a.getParkingslotList()) {
                        s.setIsActive(false);
                        slotDao.edit(s);
                    }
                }
            }
            a.setIsActive(active);
        }
        String layout = param(request, body, "mapLayout"); if (layout != null && !layout.isEmpty()) a.setMapLayout(layout);
        areaDao.edit(a);
        response.getWriter().write("{\"success\":true}");
    }

    /** Deletes an area (zone) and its unreferenced child slots if no active or historical bookings exist. */
    private void deleteArea(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "areaId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingarea a = areaDao.findParkingarea(id);
        if (a == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        if (a.getParkingslotList() != null) {
            for (Parkingslot s : a.getParkingslotList()) {
                if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(s.getSlotId()) != null) {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete zone '" + escapeJson(a.getAreaCode()) + "' containing occupied or reserved slots.\"}");
                    return;
                }
            }
        }

        try {
            if (a.getParkingslotList() != null) {
                for (Parkingslot s : new java.util.ArrayList<>(a.getParkingslotList())) {
                    slotDao.destroy(s.getSlotId());
                }
            }
            areaDao.destroy(id);
            response.getWriter().write("{\"success\":true}");
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete zone '" + escapeJson(a.getAreaCode()) + "' because it contains slots with historical booking or ticket records. Please deactivate the zone instead.\"}");
        }
    }

    /**
     * Validates vehicle type compatibility between a parking slot and its assigned parking area (zone).
     * 
     * Business Rules:
     * 1. Dedicated Zones: If a zone is configured for a specific vehicle type (e.g. Motorbike, Sedan, SUV),
     *    only slots matching that exact vehicle type can be created, updated, or assigned inside the zone.
     * 2. Hybrid Zones: If a zone's vehicle type is 'Hybrid / Multi-Vehicle' (or NULL),
     *    slots of any vehicle type can be freely accommodated inside the zone.
     *
     * @param area The target parking area (zone).
     * @param requestedVehicleTypeId The vehicle type ID requested for the slot (or NULL).
     * @return Detailed error message string if invalid, or NULL if valid.
     */
    private String validateZoneSlotVehicleTypeCompatibility(Parkingarea area, Integer requestedVehicleTypeId) {
        if (area == null || area.getVehicleTypeId() == null) {
            return null; // Hybrid / unrestricted zone (vehicleTypeId == null)
        }

        Integer zoneVtId = area.getVehicleTypeId();
        Vehicletype zoneVt = vehicleTypeDao.findVehicletype(zoneVtId);

        // If zone is dedicated and slot specifies a different vehicle type, reject
        if (requestedVehicleTypeId != null && !requestedVehicleTypeId.equals(zoneVtId)) {
            Vehicletype slotVt = vehicleTypeDao.findVehicletype(requestedVehicleTypeId);
            String zoneTypeName = zoneVt != null ? zoneVt.getTypeName() : "Type #" + zoneVtId;
            String slotTypeName = slotVt != null ? slotVt.getTypeName() : "Type #" + requestedVehicleTypeId;

            return "Zone '" + escapeJson(area.getAreaCode()) + "' is designated exclusively for " + escapeJson(zoneTypeName) + 
                   ". Cannot assign " + escapeJson(slotTypeName) + " slots to this zone. " +
                   "To allow mixed vehicle types, update the zone's vehicle type to '-- Hybrid / Multi-Vehicle (Mixed Vehicles) --'.";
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
            Vehicletype zoneVt = vehicleTypeDao.findVehicletype(targetArea.getVehicleTypeId());
            if (zoneVt != null && !isHybridVehicleType(zoneVt.getTypeName())) {
                return zoneVt;
            }
        }

        if (slotType != null && !slotType.trim().isEmpty() && !isHybridVehicleType(slotType)) {
            List<Vehicletype> allVts = vehicleTypeDao.findVehicletypeEntities();
            for (Vehicletype vt : allVts) {
                if (!isHybridVehicleType(vt.getTypeName()) && vt.getTypeName().equalsIgnoreCase(slotType.trim())) {
                    return vt;
                }
            }
            for (Vehicletype vt : allVts) {
                if (!isHybridVehicleType(vt.getTypeName()) && (vt.getTypeName().toLowerCase().contains(slotType.trim().toLowerCase()) || slotType.trim().toLowerCase().contains(vt.getTypeName().toLowerCase()))) {
                    return vt;
                }
            }
        }

        List<Vehicletype> allVts = vehicleTypeDao.findVehicletypeEntities();
        for (Vehicletype vt : allVts) {
            if (!isHybridVehicleType(vt.getTypeName())) {
                return vt;
            }
        }
        return null;
    }

    // ---------- Slot Handlers ----------

    /** Lists all parking slots with vehicle type and rate plan mapping. */
    private void listSlots(HttpServletResponse response) throws IOException {
        List<Parkingslot> slots = slotDao.findParkingslotEntities();
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        PrintWriter out = response.getWriter();
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Parkingslot s : slots) {
            if (!first) sb.append(','); first = false;
            sb.append('{')
              .append("\"slotId\":").append(s.getSlotId()).append(',')
              .append("\"slotCode\":\"").append(escapeJson(s.getSlotCode())).append("\",")
              .append("\"slotType\":\"").append(escapeJson(s.getSlotType())).append("\",")
              .append("\"status\":\"").append(escapeJson(s.getStatus() == null ? "AVAILABLE" : s.getStatus())).append("\",")
              .append("\"areaId\":").append(s.getAreaId() == null ? "null" : s.getAreaId().getAreaId()).append(',')
              .append("\"vehicleTypeId\":").append(s.getVehicleTypeId() == null ? "null" : s.getVehicleTypeId().getVehicleTypeId()).append(',')
              .append("\"vehicleTypeName\":\"").append(escapeJson(s.getVehicleTypeId() == null ? "" : s.getVehicleTypeId().getTypeName())).append("\",")
              .append("\"ratePlanId\":").append(s.getRatePlanId() == null ? "null" : s.getRatePlanId().getRuleId()).append(',')
              .append("\"isActive\":").append(s.getIsActive() == null ? true : s.getIsActive())
              .append('}');
        }
        sb.append(']');
        out.write(sb.toString());
    }

    /** Creates a new parking slot with default AVAILABLE status. Supports explicit slot code or auto-sequence generation. */
    private void createSlot(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String code = param(request, body, "slotCode");
        String type = param(request, body, "slotType");
        String areaId = param(request, body, "areaId");
        String vehicleTypeIdStr = param(request, body, "vehicleTypeId");
        String ratePlanIdStr = param(request, body, "ratePlanId");
        String customPrefix = param(request, body, "prefix");

        if (areaId == null || areaId.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"areaId (Target Zone) is required\"}");
            return;
        }
        Integer targetAreaId = Integer.valueOf(areaId.trim());
        Parkingarea targetArea = areaDao.findParkingarea(targetAreaId);
        if (targetArea == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().write("{\"success\":false,\"message\":\"Zone not found\"}");
            return;
        }

        Integer reqVtId = (vehicleTypeIdStr != null && !vehicleTypeIdStr.trim().isEmpty()) ? Integer.valueOf(vehicleTypeIdStr.trim()) : null;
        String compatErr = validateZoneSlotVehicleTypeCompatibility(targetArea, reqVtId);
        if (compatErr != null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"" + compatErr + "\"}");
            return;
        }

        List<Parkingslot> allSlots = slotDao.findParkingslotEntities();
        int existingInArea = 0;
        int maxIndex = 0;

        String prefix = (customPrefix != null && !customPrefix.trim().isEmpty())
                ? customPrefix.trim()
                : (targetArea.getAreaCode() + "-");

        for (Parkingslot slotInZone : allSlots) {
            if (slotInZone.getAreaId() != null && targetAreaId.equals(slotInZone.getAreaId().getAreaId())) {
                existingInArea++;
            }
            if (code != null && !code.trim().isEmpty() && code.trim().equalsIgnoreCase(slotInZone.getSlotCode())) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"message\":\"Slot code '" + escapeJson(code.trim()) + "' already exists.\"}");
                return;
            }
            if (slotInZone.getSlotCode() != null && slotInZone.getSlotCode().startsWith(prefix)) {
                String suffix = slotInZone.getSlotCode().substring(prefix.length());
                try {
                    int num = Integer.parseInt(suffix);
                    if (num > maxIndex) maxIndex = num;
                } catch (NumberFormatException ignored) {}
            }
        }

        if (existingInArea >= 999) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"Zone capacity limit reached (999 slots max per zone).\"}");
            return;
        }

        String finalSlotCode;
        if (code != null && !code.trim().isEmpty()) {
            finalSlotCode = code.trim();
        } else {
            int nextNum = maxIndex + 1;
            finalSlotCode = prefix + String.format("%03d", nextNum);
        }

        Parkingslot s = new Parkingslot();
        s.setSlotCode(finalSlotCode);
        s.setStatus("AVAILABLE");
        s.setIsActive(true);
        s.setAreaId(targetArea);

        Vehicletype vt = resolveConcreteVehicleType(reqVtId, targetArea, type);
        if (vt != null) {
            s.setVehicleTypeId(vt);
            s.setSlotType(vt.getTypeName());
        } else {
            s.setSlotType(type == null || type.trim().isEmpty() ? "Motorbike" : type.trim());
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
        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"slotCode\":\"" + escapeJson(finalSlotCode) + "\"}");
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
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"areaId and count are required\"}");
            return;
        }

        Integer areaId = Integer.valueOf(areaIdStr);
        Parkingarea area = areaDao.findParkingarea(areaId);
        if (area == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            response.getWriter().write("{\"success\":false,\"message\":\"Zone not found\"}");
            return;
        }

        Integer reqVtId = (vehicleTypeIdStr != null && !vehicleTypeIdStr.trim().isEmpty()) ? Integer.valueOf(vehicleTypeIdStr.trim()) : null;
        String compatErr = validateZoneSlotVehicleTypeCompatibility(area, reqVtId);
        if (compatErr != null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"" + compatErr + "\"}");
            return;
        }
        int count = Integer.parseInt(countStr);
        if (count <= 0) count = 1;
        if (count > 100) count = 100;

        Vehicletype vt = resolveConcreteVehicleType(reqVtId, area, slotType);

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
            }
            if (s.getSlotCode() != null && s.getSlotCode().startsWith(prefix)) {
                String suffix = s.getSlotCode().substring(prefix.length());
                try {
                    int num = Integer.parseInt(suffix);
                    if (num > maxIndex) maxIndex = num;
                } catch (NumberFormatException ignored) {}
            }
        }

        if (existingInArea + count > 999) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"Zone capacity limit exceeded. Adding " + count
                    + " slots would exceed the 999 slots limit for this zone (current: " + existingInArea + ").\"}");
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
            if (vt != null) s.setVehicleTypeId(vt);
            if (pr != null) s.setRatePlanId(pr);
            slotDao.create(s);
            createdCount++;
        }

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true,\"createdCount\":" + createdCount
                + ",\"startCode\":\"" + escapeJson(startCode)
                + "\",\"endCode\":\"" + escapeJson(endCode) + "\"}");
    }

    /** Updates an existing parking slot. */
    private void updateSlot(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "slotId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingslot s = slotDao.findParkingslot(id);
        if (s == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        String areaId = param(request, body, "areaId");
        Parkingarea targetArea = (areaId != null && !areaId.isEmpty()) ? areaDao.findParkingarea(Integer.valueOf(areaId)) : s.getAreaId();
        String vehicleTypeIdStr = param(request, body, "vehicleTypeId");
        Integer reqVtId = (vehicleTypeIdStr != null && !vehicleTypeIdStr.trim().isEmpty())
                ? Integer.valueOf(vehicleTypeIdStr.trim())
                : (s.getVehicleTypeId() != null ? s.getVehicleTypeId().getVehicleTypeId() : null);

        String compatErr = validateZoneSlotVehicleTypeCompatibility(targetArea, reqVtId);
        if (compatErr != null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"" + compatErr + "\"}");
            return;
        }

        String code = param(request, body, "slotCode"); if (code != null) s.setSlotCode(code.trim());
        String type = param(request, body, "slotType"); if (type != null) s.setSlotType(type);
        if (targetArea != null) s.setAreaId(targetArea);
        String isActive = param(request, body, "isActive"); if (isActive != null) s.setIsActive(Boolean.valueOf(isActive));
        
        if (isActive != null && "true".equalsIgnoreCase(isActive)) {
            if (targetArea != null) {
                Floor fl = targetArea.getFloorId();
                if (Boolean.FALSE.equals(targetArea.getIsActive()) || (fl != null && (Boolean.FALSE.equals(fl.getIsActive()) || (fl.getBuildingId() != null && "INACTIVE".equalsIgnoreCase(fl.getBuildingId().getStatus()))))) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.getWriter().write("{\"success\":false,\"message\":\"Cannot activate slot under an inactive zone, floor, or building.\"}");
                    return;
                }
            }
        }

        Vehicletype vt = resolveConcreteVehicleType(reqVtId, targetArea, type);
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

        // Block disabling an occupied slot
        if (isActive != null && "false".equalsIgnoreCase(isActive)) {
            if ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(id) != null) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"message\":\"Cannot disable an occupied or reserved slot\"}");
                return;
            }
        }
        slotDao.edit(s);
        response.getWriter().write("{\"success\":true}");
    }

    /** Deletes a parking slot if not currently occupied or referenced in booking history. */
    private void deleteSlot(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "slotId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);
        Parkingslot s = slotDao.findParkingslot(id);
        if (s != null && ("OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(id) != null)) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete an occupied or reserved slot\"}");
            return;
        }
        try {
            slotDao.destroy(id);
            response.getWriter().write("{\"success\":true}");
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete slot with historical booking or ticket records. Please deactivate instead.\"}");
        }
    }

    /** Handles batch multi-slot operations (disable, enable, delete, reassign-area, change-type). */
    private void handleSlotsBatchAction(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String action = param(request, body, "action");
        String idsStr = param(request, body, "slotIds");
        String targetValue = param(request, body, "targetValue");
        if (action == null || idsStr == null || idsStr.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"action and slotIds are required\"}");
            return;
        }

        String[] parts = idsStr.split(",");
        int updatedCount = 0;
        int skippedCount = 0;

        for (String p : parts) {
            p = p.trim();
            if (p.isEmpty()) continue;
            try {
                Integer id = Integer.valueOf(p);
                Parkingslot s = slotDao.findParkingslot(id);
                if (s == null) { skippedCount++; continue; }

                boolean isOccupied = "OCCUPIED".equalsIgnoreCase(s.getStatus()) || slotDao.findLiveBookingBySlot(id) != null;

                switch (action.toLowerCase(Locale.ROOT)) {
                    case "disable":
                        if (isOccupied) { skippedCount++; continue; }
                        s.setIsActive(false);
                        slotDao.edit(s);
                        updatedCount++;
                        break;
                    case "enable":
                        Parkingarea parentArea = s.getAreaId();
                        if (parentArea != null) {
                            Floor fl = parentArea.getFloorId();
                            if (Boolean.FALSE.equals(parentArea.getIsActive()) || (fl != null && (Boolean.FALSE.equals(fl.getIsActive()) || (fl.getBuildingId() != null && "INACTIVE".equalsIgnoreCase(fl.getBuildingId().getStatus()))))) {
                                skippedCount++; break;
                            }
                        }
                        s.setIsActive(true);
                        slotDao.edit(s);
                        updatedCount++;
                        break;
                    case "delete":
                        if (isOccupied) { skippedCount++; continue; }
                        try {
                            slotDao.destroy(id);
                            updatedCount++;
                        } catch (Exception ex) {
                            skippedCount++;
                        }
                        break;
                    case "reassign-area":
                        if (isOccupied) { skippedCount++; break; }
                        if (targetValue != null && !targetValue.isEmpty()) {
                            Parkingarea newArea = areaDao.findParkingarea(Integer.valueOf(targetValue));
                            if (newArea != null) {
                                List<Parkingslot> existingInTarget = slotDao.findParkingslotEntities();
                                long countInTarget = existingInTarget.stream().filter(st -> st.getAreaId() != null && newArea.getAreaId().equals(st.getAreaId().getAreaId())).count();
                                if (countInTarget >= 999) { skippedCount++; break; }
                                Integer slotVtId = s.getVehicleTypeId() != null ? s.getVehicleTypeId().getVehicleTypeId() : null;
                                String err = validateZoneSlotVehicleTypeCompatibility(newArea, slotVtId);
                                if (err == null) {
                                    s.setAreaId(newArea);
                                    String renumberMode = param(request, body, "codeRenumberMode");
                                    String customPrefixParam = param(request, body, "customPrefix");
                                    String updateCodesStr = param(request, body, "updateSlotCodes");

                                    boolean shouldKeep = "keep".equalsIgnoreCase(renumberMode)
                                            || ("false".equalsIgnoreCase(updateCodesStr) && (renumberMode == null || renumberMode.trim().isEmpty()));

                                    if (!shouldKeep) {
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
                                    slotDao.edit(s);
                                    updatedCount++;
                                } else { skippedCount++; }
                            } else { skippedCount++; }
                        }
                        break;
                    case "change-type":
                        if (isOccupied) { skippedCount++; break; }
                        if (targetValue != null && !targetValue.isEmpty()) {
                            String newTypeName = targetValue.trim();
                            List<Vehicletype> vts = vehicleTypeDao.findVehicletypeEntities();
                            Vehicletype matchedVt = null;
                            for (Vehicletype vtItem : vts) {
                                if (vtItem.getTypeName().equalsIgnoreCase(newTypeName)) {
                                    matchedVt = vtItem; break;
                                }
                            }
                            Integer reqVtId = matchedVt != null ? matchedVt.getVehicleTypeId() : null;
                            String compatErr = validateZoneSlotVehicleTypeCompatibility(s.getAreaId(), reqVtId);
                            if (compatErr != null) { skippedCount++; break; }
                            s.setSlotType(newTypeName);
                            if (matchedVt != null) {
                                s.setVehicleTypeId(matchedVt);
                                List<Pricingrules> rules = pricingRuleDao.findPricingrulesEntities();
                                for (Pricingrules r : rules) {
                                    if (r.getVehicleTypeId() != null && r.getVehicleTypeId().getVehicleTypeId().equals(matchedVt.getVehicleTypeId()) && Boolean.TRUE.equals(r.getIsActive())) {
                                        s.setRatePlanId(r); break;
                                    }
                                }
                            }
                            slotDao.edit(s);
                            updatedCount++;
                        }
                        break;
                    default:
                        skippedCount++;
                }
            } catch (Exception ex) {
                skippedCount++;
            }
        }
        response.getWriter().write("{\"success\":true,\"updatedCount\":" + updatedCount + ",\"skippedCount\":" + skippedCount + "}");
    }

    // ---------- Vehicle Type Handlers ----------

    /** Lists all vehicle types with their active pricing rule data. */
    private void listVehicleTypes(HttpServletResponse response) throws IOException {
        List<Vehicletype> types = vehicleTypeDao.findVehicletypeEntities();
        List<Pricingrules> rules = pricingRuleDao.listActive();
        Map<Integer, Pricingrules> ruleMap = new HashMap<>();
        for (Pricingrules r : rules) {
            if (r.getVehicleTypeId() != null) {
                ruleMap.putIfAbsent(r.getVehicleTypeId().getVehicleTypeId(), r);
            }
        }

        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
        PrintWriter out = response.getWriter();
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Vehicletype v : types) {
            if (isHybridVehicleType(v.getTypeName())) continue;
            if (!first) sb.append(','); first = false;
            Pricingrules pr = ruleMap.get(v.getVehicleTypeId());
            sb.append('{')
              .append("\"vehicleTypeId\":").append(v.getVehicleTypeId()).append(',')
              .append("\"typeName\":\"").append(escapeJson(v.getTypeName())).append("\",")
              .append("\"pricePerHour\":").append(v.getPricePerHour() == null ? 0 : v.getPricePerHour()).append(',')
              .append("\"pricePerDay\":").append(v.getPricePerDay() == null ? 0 : v.getPricePerDay()).append(',')
              .append("\"firstHourPrice\":").append(pr != null && pr.getFirstHourPrice() != null ? pr.getFirstHourPrice() : 0).append(',')
              .append("\"nextHourPrice\":").append(pr != null && pr.getNextHourPrice() != null ? pr.getNextHourPrice() : 0).append(',')
              .append("\"maxDailyPrice\":").append(pr != null && pr.getMaxDailyPrice() != null ? pr.getMaxDailyPrice() : 0).append(',')
              .append("\"description\":\"").append(escapeJson(v.getDescription())).append("\",")
              .append("\"isActive\":").append(v.getIsActive())
              .append('}');
        }
        sb.append(']');
        out.write(sb.toString());
    }

    /** Creates a new vehicle type entity and three default pricing rules
     *  (Weekday daytime, Weekday overnight, Weekend) as in the seed data. */
    private void createVehicleType(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String name = param(request, body, "typeName");
        String firstHourStr = param(request, body, "firstHourPrice");
        String nextHourStr  = param(request, body, "nextHourPrice");
        String maxDailyStr  = param(request, body, "maxDailyPrice");
        // Legacy fields — fall back to them if new fields not provided
        String hourPriceStr = param(request, body, "pricePerHour");
        String dayPriceStr  = param(request, body, "pricePerDay");

        if (name == null || name.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"typeName is required\"}");
            return;
        }

        BigDecimal firstHour = firstHourStr != null ? new BigDecimal(firstHourStr.trim())
                : (hourPriceStr != null ? new BigDecimal(hourPriceStr.trim()) : BigDecimal.ZERO);
        BigDecimal nextHour  = nextHourStr  != null ? new BigDecimal(nextHourStr.trim())
                : (hourPriceStr != null ? new BigDecimal(hourPriceStr.trim()) : BigDecimal.ZERO);
        BigDecimal maxDaily  = maxDailyStr  != null ? new BigDecimal(maxDailyStr.trim())
                : (dayPriceStr  != null ? new BigDecimal(dayPriceStr.trim())  : BigDecimal.ZERO);

        // 1. Create Vehicle_type row (denormalize for backward compat)
        Vehicletype vt = new Vehicletype();
        vt.setTypeName(name.trim());
        vt.setPricePerHour(firstHour);
        vt.setPricePerDay(maxDaily);
        vt.setDescription(param(request, body, "description"));
        vt.setIsActive(true);
        vehicleTypeDao.create(vt);

        // 2. Create 3 default Pricing_rules rows matching seed data pattern:
        //    - Weekday daytime (06:00–21:59)
        //    - Weekday overnight (22:00–05:59)
        //    - Weekend all day  (00:00–23:59)
        Calendar cal = Calendar.getInstance();
        java.sql.Date effFrom = new java.sql.Date(cal.getTimeInMillis());
        cal.add(Calendar.YEAR, 10);
        java.sql.Date effTo = new java.sql.Date(cal.getTimeInMillis());

        Pricingrules rule1 = buildRule(vt, "Weekday", "06:00:00", "21:59:59",
                firstHour, nextHour, maxDaily, effFrom, effTo);
        Pricingrules rule2 = buildRule(vt, "Weekday", "22:00:00", "05:59:59",
                firstHour, nextHour, maxDaily, effFrom, effTo);
        Pricingrules rule3 = buildRule(vt, "Weekend", "00:00:00", "23:59:59",
                firstHour, nextHour, maxDaily, effFrom, effTo);

        pricingRuleDao.create(rule1);
        pricingRuleDao.create(rule2);
        pricingRuleDao.create(rule3);

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write("{\"success\":true}");
    }

    /** Builds a Pricingrules entity with the given parameters. */
    private Pricingrules buildRule(Vehicletype vt, String dayType, String start, String end,
            BigDecimal firstHour, BigDecimal nextHour, BigDecimal maxDaily,
            java.sql.Date effFrom, java.sql.Date effTo) {
        Pricingrules r = new Pricingrules();
        r.setVehicleTypeId(vt);
        r.setDayType(dayType);
        r.setStartTime(Time.valueOf(start));
        r.setEndTime(Time.valueOf(end));
        r.setFirstHourPrice(firstHour);
        r.setNextHourPrice(nextHour);
        r.setMaxDailyPrice(maxDaily);
        r.setIsActive(true);
        r.setEffectiveFrom(effFrom);
        r.setEffectiveTo(effTo);
        return r;
    }

    /** Updates an existing vehicle type entity. */
    private void updateVehicleType(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "vehicleTypeId");
        if (idStr == null || idStr.trim().isEmpty()) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id;
        try {
            id = Integer.valueOf(idStr.trim());
        } catch (NumberFormatException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"Invalid vehicle type ID format.\"}");
            return;
        }
        Vehicletype vt = vehicleTypeDao.findVehicletype(id);
        if (vt == null) { response.setStatus(HttpServletResponse.SC_NOT_FOUND); return; }

        String name = param(request, body, "typeName");
        String hourPriceStr = param(request, body, "pricePerHour");
        String dayPriceStr = param(request, body, "pricePerDay");
        String desc = param(request, body, "description");
        String isActive = param(request, body, "isActive");

        if (name != null && !name.trim().isEmpty()) vt.setTypeName(name.trim());
        if (hourPriceStr != null && !hourPriceStr.trim().isEmpty()) {
            BigDecimal hp = parseBigDecimal(hourPriceStr);
            if (hp != null) vt.setPricePerHour(hp);
        }
        if (dayPriceStr != null && !dayPriceStr.trim().isEmpty()) {
            BigDecimal dp = parseBigDecimal(dayPriceStr);
            if (dp != null) vt.setPricePerDay(dp);
        }
        if (desc != null) vt.setDescription(desc);
        if (isActive != null) vt.setIsActive("true".equalsIgnoreCase(isActive.trim()) || "1".equals(isActive.trim()));

        vehicleTypeDao.edit(vt);

        // Keep pricing rules engine in sync with updated vehicle type tariff prices
        try {
            dao.PricingrulesJpaController pricingDao = utils.JpaFactory.getPricingrulesController();
            List<dto.Pricingrules> rules = pricingDao.findPricingrulesEntities();
            for (dto.Pricingrules r : rules) {
                if (r.getVehicleTypeId() != null && vt.getVehicleTypeId().equals(r.getVehicleTypeId().getVehicleTypeId())) {
                    if (vt.getPricePerHour() != null) {
                        r.setFirstHourPrice(vt.getPricePerHour());
                        r.setNextHourPrice(vt.getPricePerHour());
                    }
                    if (vt.getPricePerDay() != null) {
                        r.setMaxDailyPrice(vt.getPricePerDay());
                    }
                    pricingDao.edit(r);
                }
            }
        } catch (Exception ignored) {}

        response.getWriter().write("{\"success\":true}");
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

    /** Deletes a vehicle type and its pricing rules, with minimum active count check and area reassignment. */
    private void deleteVehicleType(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        String idStr = param(request, body, "vehicleTypeId");
        if (idStr == null) { response.setStatus(HttpServletResponse.SC_BAD_REQUEST); return; }
        Integer id = Integer.valueOf(idStr);

        List<Vehicletype> allTypes = vehicleTypeDao.findVehicletypeEntities();
        long activeCount = allTypes.stream().filter(v -> Boolean.TRUE.equals(v.getIsActive())).count();
        Vehicletype target = allTypes.stream().filter(v -> id.equals(v.getVehicleTypeId())).findFirst().orElse(null);
        if (target != null && Boolean.TRUE.equals(target.getIsActive()) && activeCount <= 1) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"success\":false,\"message\":\"Cannot delete. At least one active vehicle type must remain in the system.\"}");
            return;
        }

        String fallbackIdStr = param(request, body, "fallbackVehicleTypeId");
        if (fallbackIdStr != null && !fallbackIdStr.isEmpty()) {
            Integer fallbackId = Integer.valueOf(fallbackIdStr);
            List<Parkingarea> areas = areaDao.findParkingareaEntities();
            for (Parkingarea a : areas) {
                if (id.equals(a.getVehicleTypeId())) {
                    a.setVehicleTypeId(fallbackId);
                    areaDao.edit(a);
                }
            }
        }

        // 1. Delete all pricing rules associated with this vehicle type
        List<Pricingrules> rules = pricingRuleDao.findPricingrulesEntities();
        for (Pricingrules r : rules) {
            if (r.getVehicleTypeId() != null && id.equals(r.getVehicleTypeId().getVehicleTypeId())) {
                pricingRuleDao.destroy(r.getRuleId());
            }
        }

        // 2. Hard-delete the vehicle type
        vehicleTypeDao.destroy(id);
        response.getWriter().write("{\"success\":true}");
    }

    // ---------- Utility Methods ----------

    /** Extracts form parameters from either URL query string or URL-encoded request body. */
    private String param(HttpServletRequest request, Map<String, String> body, String name) {
        String val = request.getParameter(name);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        if (body != null && body.containsKey(name)) {
            String bVal = body.get(name);
            return bVal == null ? null : bVal.trim();
        }
        return null;
    }

    /** Parses application/x-www-form-urlencoded body from HTTP request. */
    private Map<String, String> readFormBody(HttpServletRequest request) throws IOException {
        Map<String, String> values = new HashMap<String, String>();
        String contentType = request.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded")) {
            return values;
        }
        StringBuilder body = new StringBuilder();
        char[] buffer = new char[1024];
        int read;
        while ((read = request.getReader().read(buffer)) != -1) {
            body.append(buffer, 0, read);
        }
        for (String pair : body.toString().split("&")) {
            if (pair.isEmpty()) continue;
            String[] parts = pair.split("=", 2);
            String key = decode(parts[0]);
            String value = parts.length > 1 ? decode(parts[1]) : "";
            values.put(key, value);
        }
        return values;
    }

    private String decode(String value) throws IOException {
        return URLDecoder.decode(value, "UTF-8");
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }
}
