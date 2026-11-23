package test;

import dao.VehicleJpaController;
import dao.VehicleOwnershipHistoryJpaController;
import dto.Customer;
import dto.OperationalException;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import service.VehicleService;
import utils.InputValidator;
import utils.JpaFactory;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import java.util.Date;
import java.util.List;

/**
 * Unit/Integration test checking license plate normalization, format validation,
 * duplicate plate rules, ownership transfer histories, and manager exception logs.
 */
public class VehicleOwnershipTest {

    public static void main(String[] args) throws Exception {
        System.out.println("=== VehicleOwnershipTest ===");
        
        testPlateNormalization();
        testPlateValidation();
        testResolveVehicleFlows();
        
        System.out.println("VehicleOwnershipTest PASSED");
    }

    private static void testPlateNormalization() {
        System.out.println("Running testPlateNormalization...");
        assert "59A112345".equals(InputValidator.normalizePlate("59-A1 123.45"));
        assert "29C11234".equals(InputValidator.normalizePlate(" 29-C1 - 1234 "));
        assert "".equals(InputValidator.normalizePlate(null));
        System.out.println("testPlateNormalization PASS");
    }

    private static void testPlateValidation() {
        System.out.println("Running testPlateValidation...");
        // Motorbike validation tests
        assert InputValidator.isValidLicensePlate("59-A1 12345", 1);
        assert InputValidator.isValidLicensePlate("59-C1 1234", 1);
        assert InputValidator.isValidLicensePlate("59-C1-123.45", 1);
        assert !InputValidator.isValidLicensePlate("59A-12345", 1); // Car plate in motorbike type

        // Car validation tests
        assert InputValidator.isValidLicensePlate("59A-12345", 2);
        assert InputValidator.isValidLicensePlate("30G-123.45", 2);
        assert !InputValidator.isValidLicensePlate("59-C1 12345", 2); // Motorbike plate in car type

        // Temporary/Universal plate validation tests
        assert InputValidator.isValidLicensePlate("T51-123.45", 1);
        assert InputValidator.isValidLicensePlate("T51-123.45", 2);
        assert InputValidator.isValidLicensePlate("T51-123.45", 3);
        assert InputValidator.isValidLicensePlate("TEMP-MATBIEN", 1);
        assert InputValidator.isValidLicensePlate("TEMP-MATBIEN", 2);
        assert InputValidator.isValidLicensePlate("TEMP-MATBIEN", 3);
        assert InputValidator.isValidLicensePlate("TEMP-0988776655", 2);
        assert InputValidator.isValidLicensePlate("TEMP-0988776655", 3);
        assert !InputValidator.isValidLicensePlate("X51-12345", 2);
        assert !InputValidator.isValidLicensePlate("X51-12345", 3);
        System.out.println("testPlateValidation PASS");
    }

    private static void testResolveVehicleFlows() throws Exception {
        System.out.println("Running testResolveVehicleFlows...");
        EntityManager em = JpaFactory.get(VehicleJpaController.class).getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            
            // Cleanup any previous test data without touching non-test history.
            deleteScopedTestData(em);
            
            // Create test customers
            Customer c1 = new Customer();
            c1.setName("TEST-Customer 1");
            c1.setEmail("test1@example.com");
            c1.setStatus("ACTIVE");
            c1.setCreatedAt(new Date());
            c1.setPasswordHash("hash");
            c1.setIdentityCard("TEST-ID-1");
            System.out.println("c1 fields: name=" + c1.getName() + ", identityCard=" + c1.getIdentityCard() + ", password=" + c1.getPasswordHash() + ", email=" + c1.getEmail());
            em.persist(c1);

            Customer c2 = new Customer();
            c2.setName("TEST-Customer 2");
            c2.setEmail("test2@example.com");
            c2.setStatus("ACTIVE");
            c2.setCreatedAt(new Date());
            c2.setPasswordHash("hash");
            c2.setIdentityCard("TEST-ID-2");
            System.out.println("c2 fields: name=" + c2.getName() + ", identityCard=" + c2.getIdentityCard() + ", password=" + c2.getPasswordHash() + ", email=" + c2.getEmail());
            em.persist(c2);

            tx.commit();
            
            // 1. Create a new vehicle for customer 1
            System.out.println("  1. Creating new vehicle for customer 1");
            Vehicle v1 = VehicleService.getInstance().resolveVehicle("59A-99999", 2, c1);
            assert v1.getVehicleId() > 0;
            assert v1.getCustomerId().getCustomerId().equals(c1.getCustomerId());
            assert v1.getVehicleTypeId().getVehicleTypeId() == 2;
            
            // Check ownership history was written
            List<VehicleOwnershipHistory> hist1 = JpaFactory.get(VehicleOwnershipHistoryJpaController.class).findHistoryByVehicle(v1.getVehicleId());
            assert hist1.size() == 1;
            assert hist1.get(0).getNewCustomer().getCustomerId().equals(c1.getCustomerId());
            assert hist1.get(0).getOldCustomer() == null;

            // 2. Resolve same vehicle for customer 1 (should reuse existing vehicle)
            System.out.println("  2. Resolving same vehicle for customer 1");
            Vehicle v2 = VehicleService.getInstance().resolveVehicle("59a-99999", 2, c1);
            assert v2.getVehicleId().equals(v1.getVehicleId());
            
            // History count should still be 1
            List<VehicleOwnershipHistory> hist2 = JpaFactory.get(VehicleOwnershipHistoryJpaController.class).findHistoryByVehicle(v1.getVehicleId());
            assert hist2.size() == 1;

            // 3. Resolve vehicle with DIFFERENT vehicle type (should throw khac_xe)
            System.out.println("  3. Attempting resolving with different vehicle type");
            try {
                VehicleService.getInstance().resolveVehicle("59A-99999", 3, c1);
                assert false : "Expected khac_xe exception";
            } catch (VehicleService.VehicleException ex) {
                assert "khac_xe".equals(ex.getCode()) : ex.getCode();
            }

            // 4. Resolve vehicle for customer 2 (different customer) -> should throw trung_xe_khac_chu and write to Refundexception
            System.out.println("  4. Attempting resolving with different customer (ownership conflict)");
            try {
                VehicleService.getInstance().resolveVehicle("59A-99999", 2, c2);
                assert false : "Expected trung_xe_khac_chu exception";
            } catch (VehicleService.VehicleException ex) {
                assert "trung_xe_khac_chu".equals(ex.getCode()) : ex.getCode();
            }

            // Verify OperationalException entry exists
            EntityManager em2 = JpaFactory.get(VehicleJpaController.class).getEntityManager();
            List<OperationalException> allConflicts = em2.createQuery(
                "SELECT r FROM OperationalException r WHERE r.exceptionType = 'OWNERSHIP_CONFLICT'", OperationalException.class)
                .getResultList();
            List<OperationalException> exceptions = new java.util.ArrayList<>();
            for (OperationalException oe : allConflicts) {
                if ("59A-99999".equalsIgnoreCase(oe.getLicensePlate())) {
                    exceptions.add(oe);
                }
            }
            assert exceptions.size() == 1;
            assert "PENDING_REVIEW".equalsIgnoreCase(exceptions.get(0).getStatus());
            assert "test2@example.com".equalsIgnoreCase(exceptions.get(0).getCustomerEmail());
            em2.close();

            // 5. Cleanup test data
            System.out.println("  5. Cleaning up test data");
            tx.begin();
            deleteScopedTestData(em);
            tx.commit();
            
            System.out.println("testResolveVehicleFlows PASS");
        } finally {
            if (tx.isActive()) tx.rollback();
            try {
                tx.begin();
                deleteScopedTestData(em);
                tx.commit();
            } catch (RuntimeException cleanupError) {
                if (tx.isActive()) tx.rollback();
                System.err.println("VehicleOwnershipTest cleanup failed: " + cleanupError.getMessage());
            }
            em.close();
        }
    }

    private static void deleteScopedTestData(EntityManager em) {
        List<OperationalException> conflicts = em.createQuery(
                "SELECT r FROM OperationalException r WHERE r.exceptionType = 'OWNERSHIP_CONFLICT'",
                OperationalException.class).getResultList();
        for (OperationalException r : conflicts) {
            if ("59A-99999".equalsIgnoreCase(r.getLicensePlate())) {
                em.remove(r);
            }
        }
        em.createQuery("DELETE FROM VehicleOwnershipHistory h "
                + "WHERE h.vehicle.licensePlate = '59A-99999'").executeUpdate();
        em.createQuery("DELETE FROM MonthlyPass mp WHERE mp.customer.name LIKE 'TEST%'").executeUpdate();
        em.createQuery("DELETE FROM Vehicle v WHERE v.customerId IS NOT NULL "
                + "AND v.customerId.name LIKE 'TEST%'").executeUpdate();
        em.createQuery("DELETE FROM Vehicle v WHERE v.licensePlate = '59A-99999'").executeUpdate();
        em.createQuery("DELETE FROM Customer c WHERE c.name LIKE 'TEST%'").executeUpdate();
    }
}
