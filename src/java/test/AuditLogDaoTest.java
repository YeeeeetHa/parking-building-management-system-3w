package test;

import dao.AuditlogJpaController;
import dto.Auditlog;
import utils.JpaFactory;
import java.util.List;

/**
 * Post-migration test for AuditlogJpaController (JPA via EclipseLink).
 * Validates record() and listForTarget() after migrating from AuditLogDAO.
 *
 * <p>Prerequisites: MainParkingDB must be running on localhost:1433.</p>
 */
public class AuditLogDaoTest {

    private static final String TEST_TARGET_TYPE = "TEST_MIGRATION";
    private static final String TEST_TARGET_ID = "99999";
    private static final String TEST_ACTION = "MIGRATION_TEST";
    private static final String TEST_DETAIL = "Pre-migration audit log test";

    public static void main(String[] args) throws Exception {
        System.out.println("=== AuditlogJpaController Post-Migration Test ===\n");

        AuditlogJpaController dao = JpaFactory.get(AuditlogJpaController.class);

        // ── Test 1: record() ─────────────────────────────────────────────
        System.out.println("Test 1: record()");
        System.out.println("  Input:  staffId=1, action='" + TEST_ACTION + "', targetType='" 
                + TEST_TARGET_TYPE + "', targetId='" + TEST_TARGET_ID + "', detail='" + TEST_DETAIL + "'");
        dao.record(1, TEST_ACTION, TEST_TARGET_TYPE, TEST_TARGET_ID, TEST_DETAIL);
        System.out.println("  Status: record() completed without exception");
        System.out.println("  PASS\n");

        // ── Test 2: listForTarget() — should find the entry we just wrote ─
        System.out.println("Test 2: listForTarget()");
        System.out.println("  Input:  targetType='" + TEST_TARGET_TYPE + "', targetId='" + TEST_TARGET_ID + "'");
        List<Auditlog> entries = dao.listForTarget(TEST_TARGET_TYPE, TEST_TARGET_ID);
        System.out.println("  Return: " + entries.size() + " entries found");

        if (entries.isEmpty()) {
            System.out.println("  FAIL — no entries found after record()");
            System.exit(1);
        }

        Auditlog found = null;
        for (Auditlog e : entries) {
            if (TEST_ACTION.equals(e.getAction())) {
                found = e;
                break;
            }
        }
        if (found == null) {
            System.out.println("  FAIL — recorded entry not found in listForTarget results");
            System.exit(1);
        }

        System.out.println("  Found entry: audit_id=" + found.getAuditId() 
                + ", action=" + found.getAction() 
                + ", detail=" + found.getDetail());
        System.out.println("  PASS\n");

        // ── Test 3: listForTarget() with non-existent target ──────────────
        System.out.println("Test 3: listForTarget() — non-existent target");
        System.out.println("  Input:  targetType='NONEXISTENT', targetId='0'");
        List<Auditlog> empty = dao.listForTarget("NONEXISTENT", "0");
        System.out.println("  Return: " + empty.size() + " entries");
        if (!empty.isEmpty()) {
            System.out.println("  FAIL — expected empty list for non-existent target");
            System.exit(1);
        }
        System.out.println("  PASS\n");

        // ── Test 4: record() with null staffId ────────────────────────────
        System.out.println("Test 4: record() with null staffId");
        System.out.println("  Input:  staffId=null, action='NULL_STAFF_TEST', targetType='" 
                + TEST_TARGET_TYPE + "', targetId='" + TEST_TARGET_ID + "'");
        dao.record(null, "NULL_STAFF_TEST", TEST_TARGET_TYPE, TEST_TARGET_ID, "null staff test");
        System.out.println("  Status: record(null) completed without exception");
        System.out.println("  PASS\n");

        // ── Cleanup ──────────────────────────────────────────────────────
        cleanup();
        System.out.println("=== AuditlogJpaController Post-Migration Test: ALL PASSED ===");
    }

    private static void cleanup() {
        javax.persistence.EntityManager em = utils.JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("DELETE FROM dbo.Audit_log WHERE target_type = ? AND target_id = ?")
                    .setParameter(1, TEST_TARGET_TYPE)
                    .setParameter(2, TEST_TARGET_ID)
                    .executeUpdate();
            em.getTransaction().commit();
            System.out.println("  Cleanup: deleted test rows\n");
        } catch (Exception e) {
            System.err.println("  Cleanup failed: " + e.getMessage());
        } finally {
            em.close();
        }
    }
}
