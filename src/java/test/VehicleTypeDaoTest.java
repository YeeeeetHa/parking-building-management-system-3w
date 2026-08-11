package test;

import dao.VehicletypeJpaController;
import dto.Vehicletype;
import utils.JpaFactory;
import java.util.List;

/**
 * Post-migration test for VehicletypeJpaController (JPA via EclipseLink).
 * Validates findVehicletypeEntities() after migrating from VehicleTypeDAO.
 *
 * <p>Prerequisites: MainParkingDB must be running on localhost:1433.</p>
 */
public class VehicleTypeDaoTest {

    public static void main(String[] args) throws Exception {
        System.out.println("=== VehicletypeJpaController Post-Migration Test ===\n");

        VehicletypeJpaController dao = JpaFactory.getVehicletypeController();

        // ── Test 1: findVehicletypeEntities() ─────────────────────────────
        System.out.println("Test 1: findVehicletypeEntities()");
        System.out.println("  Input:  (none)");
        List<Vehicletype> types = dao.findVehicletypeEntities();
        System.out.println("  Return: " + types.size() + " vehicle types");

        if (types.isEmpty()) {
            System.out.println("  FAIL — no vehicle types returned (database may not be seeded)");
            System.exit(1);
        }

        for (Vehicletype vt : types) {
            System.out.println("    vehicleTypeId=" + vt.getVehicleTypeId() 
                    + ", typeName='" + vt.getTypeName() + "'"
                    + ", pricePerHour=" + vt.getPricePerHour() 
                    + ", pricePerDay=" + vt.getPricePerDay()
                    + ", description='" + vt.getDescription() + "'");
        }

        // Validate field types
        Vehicletype first = types.get(0);
        if (first.getVehicleTypeId() <= 0) {
            System.out.println("  FAIL — invalid vehicle_type_id");
            System.exit(1);
        }
        if (first.getTypeName() == null || first.getTypeName().trim().isEmpty()) {
            System.out.println("  FAIL — type_name is null or empty");
            System.exit(1);
        }

        System.out.println("  PASS\n");

        // ── Test 2: Data integrity — all types have valid IDs ─────────────
        System.out.println("Test 2: Data integrity check");
        System.out.println("  Input:  (derived from findVehicletypeEntities())");
        boolean allValid = true;
        for (Vehicletype vt : types) {
            if (vt.getVehicleTypeId() <= 0) {
                System.out.println("    FAIL — vehicle type with invalid ID: " + vt.getTypeName());
                allValid = false;
            }
            if (vt.getTypeName() == null || vt.getTypeName().trim().isEmpty()) {
                System.out.println("    FAIL — vehicle type " + vt.getVehicleTypeId() + " has empty name");
                allValid = false;
            }
        }
        if (!allValid) {
            System.exit(1);
        }
        System.out.println("  All " + types.size() + " vehicle types have valid IDs and names");
        System.out.println("  PASS\n");

        System.out.println("=== VehicletypeJpaController Post-Migration Test: ALL PASSED ===");
    }
}
