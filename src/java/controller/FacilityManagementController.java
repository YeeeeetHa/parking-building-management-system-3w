package controller;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dao.StaffJpaController;
import dao.VehicletypeJpaController;
import dto.Vehicletype;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import javax.persistence.Query;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

/**
 * Vehicle type management controller.
 *
 * <p>Exposes endpoints under {@code /api/v1/vehicle-types}:
 * <ul>
 *   <li>GET    /vehicle-types</li>
 *   <li>POST   /vehicle-types</li>
 *   <li>PUT    /vehicle-types</li>
 *   <li>DELETE /vehicle-types</li>
 * </ul>
 */
@WebServlet(name = "FacilityManagementController", urlPatterns = {
    "/api/v1/vehicle-types",
    "/api/v1/vehicle-types/*"
})
public class FacilityManagementController extends BaseHttpServlet {

    private final VehicletypeJpaController vehicleTypeDao = JpaFactory.get(VehicletypeJpaController.class);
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

        if ("/api/v1/vehicle-types".equals(servletPath) && segs.length == 0) {
            if (AuthUtils.requireRole(request, response, sessionDao, "admin", "manager") == null) return;
            listVehicleTypes(response);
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
            if ("/api/v1/vehicle-types".equals(servletPath) && segs.length == 0) {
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
            if ("/api/v1/vehicle-types".equals(servletPath)) {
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
            if ("/api/v1/vehicle-types".equals(servletPath)) {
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
        if ("/api/v1/vehicle-types".equals(servletPath)) body.putIfAbsent("vehicleTypeId", idVal);
    }

    /** Helper method checking if a vehicle type name represents a legacy Hybrid row. */
    private boolean isHybridVehicleType(String typeName) {
        if (typeName == null) return false;
        String lower = typeName.toLowerCase();
        return lower.contains("hybrid") || lower.contains("multi-vehicle") || lower.contains("mixed");
    }

    // ---------- Vehicle Type Handlers ----------

    /** Lists all vehicle types (classification-only; parking is free). */
    private void listVehicleTypes(HttpServletResponse response) throws IOException {
        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            String sql = "SELECT vt.vehicle_type_id, vt.type_name, vt.description, vt.is_active, vt.created_at "
                       + "FROM vehicle_type vt "
                       + "ORDER BY vt.vehicle_type_id ASC";

            List<Object[]> rows = em.createNativeQuery(sql).getResultList();
            List<Map<String, Object>> items = new ArrayList<>();
            for (Object[] row : rows) {
                Integer vtId = (Integer) row[0];
                String typeName = row[1] != null ? row[1].toString() : "";
                if (isHybridVehicleType(typeName)) continue;

                String desc = row[2] != null ? row[2].toString() : "";
                Boolean isActive = row[3] != null ? (Boolean.TRUE.equals(row[3]) || "1".equals(row[3].toString()) || "true".equalsIgnoreCase(row[3].toString())) : true;
                String createdAtStr = row[4] != null ? row[4].toString() : null;

                items.add(JsonResponse.obj(
                        "vehicleTypeId", vtId, "typeName", typeName,
                        "description", desc, "isActive", isActive, "createdAt", createdAtStr));
            }
            JsonResponse.send(response, items);
        } finally {
            em.close();
        }
    }

    /** Creates a new classification-only vehicle type entity. */
    private void createVehicleType(HttpServletRequest request, HttpServletResponse response, Map<String, String> body) throws Exception {
        try {
            String name = param(request, body, "typeName");
            if (name == null || name.trim().isEmpty()) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "typeName is required");
                return;
            }

            Vehicletype vt = new Vehicletype();
            vt.setTypeName(name.trim());
            vt.setDescription(param(request, body, "description"));
            vt.setIsActive(true);
            vt.setVehicleList(new java.util.ArrayList<>());
            vehicleTypeDao.create(vt);

            if (JpaFactory.getEntityManagerFactory() != null) {
                JpaFactory.getEntityManagerFactory().getCache().evictAll();
            }

            JsonResponse.created(response);
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    e.getMessage() != null ? e.getMessage() : "Failed to create vehicle type");
        }
    }

    /** Updates an existing vehicle type entity. */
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
        String desc = param(request, body, "description");
        String isActive = param(request, body, "isActive");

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

            StringBuilder vtSql = new StringBuilder("UPDATE vehicle_type SET ");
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
                params.add(Boolean.valueOf(activeFlag));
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

            tx.commit();
        } catch (Exception ex) {
            if (tx.isActive()) tx.rollback();
            log("Failed to update vehicle type", ex);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to update vehicle type.");
            return;
        } finally {
            em.close();
        }

        if (JpaFactory.getEntityManagerFactory() != null) {
            JpaFactory.getEntityManagerFactory().getCache().evictAll();
        }

        JsonResponse.ok(response);
    }

    /** Purges an inactive vehicle type, with safety checks and FK constraint handling. */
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

        if (Boolean.TRUE.equals(vt.getIsActive())) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "Cannot remove an active vehicle type. Please deactivate it first.");
            return;
        }

        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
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
                        em.createQuery("UPDATE Vehicle v SET v.vehicleTypeId = :fallbackVt WHERE v.vehicleTypeId.vehicleTypeId = :oldId")
                          .setParameter("fallbackVt", fallbackVt).setParameter("oldId", id).executeUpdate();
                    }
                }

                Vehicletype vtMerged = em.find(Vehicletype.class, id);
                if (vtMerged != null) {
                    em.remove(vtMerged);
                }

                tx.commit();
                JsonResponse.ok(response, "message", "Vehicle type purged successfully.");
            } catch (Exception e) {
                if (tx.isActive()) tx.rollback();
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "Cannot remove vehicle type because it is referenced in historical bookings or vehicles. Keep it deactivated instead or choose a fallback vehicle type.");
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
