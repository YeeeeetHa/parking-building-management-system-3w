package test;

import dao.SystemConfigJpaController;
import utils.JpaFactory;
import java.util.Map;

/**
 * Post-migration test for SystemConfigJpaController (JPA via EclipseLink).
 * Validates getAllValues(), getValue(), and updateValue() after migrating
 * from SystemConfigDAO.
 *
 * <p>Prerequisites: MainParkingDB must be running on localhost:1433.</p>
 */
public class SystemConfigDaoTest {

    private static final String TEST_KEY = "MIGRATION_TEST_KEY";
    private static final String TEST_VALUE_1 = "test_value_1";
    private static final String TEST_VALUE_2 = "test_value_2_updated";

    public static void main(String[] args) throws Exception {
        System.out.println("=== SystemConfigJpaController Post-Migration Test ===\n");

        SystemConfigJpaController dao = JpaFactory.getSystemConfigController();

        // ── Test 1: getAllValues() — baseline ─────────────────────────────
        System.out.println("Test 1: getAllValues() — baseline");
        System.out.println("  Input:  (none)");
        Map<String, String> baseline = dao.getAllValues();
        System.out.println("  Return: " + baseline.size() + " config entries");
        System.out.println("  Sample keys: " + (baseline.size() > 0 
                ? baseline.keySet().stream().limit(5).reduce((a,b) -> a + ", " + b).orElse("none") 
                : "none"));
        System.out.println("  PASS\n");

        // ── Test 2: getValue() — known key ────────────────────────────────
        System.out.println("Test 2: getValue() — known key 'LOGIN_MAX_FAILED_ATTEMPTS'");
        System.out.println("  Input:  key='LOGIN_MAX_FAILED_ATTEMPTS'");
        String loginAttempts = dao.getValue("LOGIN_MAX_FAILED_ATTEMPTS");
        System.out.println("  Return: " + loginAttempts);
        if (loginAttempts == null) {
            System.out.println("  WARN — key not found (may not be seeded)");
        }
        System.out.println("  PASS\n");

        // ── Test 3: updateValue() + getValue() — write and read back ──────
        System.out.println("Test 3: updateValue() + getValue() — write/read cycle");
        System.out.println("  Input:  key='" + TEST_KEY + "', value='" + TEST_VALUE_1 + "'");
        boolean updated = dao.updateValue(TEST_KEY, TEST_VALUE_1);
        System.out.println("  updateValue() returned: " + updated);

        String readBack = dao.getValue(TEST_KEY);
        System.out.println("  getValue() returned: " + readBack);
        if (!TEST_VALUE_1.equals(readBack)) {
            System.out.println("  FAIL — getValue() did not return the updated value");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 4: updateValue() — overwrite existing ────────────────────
        System.out.println("Test 4: updateValue() — overwrite existing key");
        System.out.println("  Input:  key='" + TEST_KEY + "', value='" + TEST_VALUE_2 + "'");
        boolean updated2 = dao.updateValue(TEST_KEY, TEST_VALUE_2);
        System.out.println("  updateValue() returned: " + updated2);

        String readBack2 = dao.getValue(TEST_KEY);
        System.out.println("  getValue() returned: " + readBack2);
        if (!TEST_VALUE_2.equals(readBack2)) {
            System.out.println("  FAIL — overwrite did not persist");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 5: getValue() — non-existent key ─────────────────────────
        System.out.println("Test 5: getValue() — non-existent key");
        System.out.println("  Input:  key='NONEXISTENT_KEY_XYZ_999'");
        String nonexistent = dao.getValue("NONEXISTENT_KEY_XYZ_999");
        System.out.println("  Return: " + nonexistent);
        if (nonexistent != null) {
            System.out.println("  FAIL — expected null for non-existent key");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 6: getAllValues() — includes our test key ────────────────
        System.out.println("Test 6: getAllValues() — includes test key");
        System.out.println("  Input:  (none)");
        Map<String, String> afterInsert = dao.getAllValues();
        System.out.println("  Return: " + afterInsert.size() + " entries");
        if (!afterInsert.containsKey(TEST_KEY)) {
            System.out.println("  FAIL — test key not found in getAllValues()");
            System.exit(1);
        }
        System.out.println("  Value for '" + TEST_KEY + "': " + afterInsert.get(TEST_KEY));
        System.out.println("  PASS\n");

        // ── Cleanup ──────────────────────────────────────────────────────
        cleanup(dao);
        System.out.println("=== SystemConfigJpaController Post-Migration Test: ALL PASSED ===");
    }

    private static void cleanup(SystemConfigJpaController dao) {
        try {
            dao.destroy(TEST_KEY);
            System.out.println("  Cleanup: destroyed test key '" + TEST_KEY + "'\n");
        } catch (Exception e) {
            System.err.println("  Cleanup warning: " + e.getMessage());
        }
    }
}
