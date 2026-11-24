package service;

import dao.VehicleJpaController;
import dto.Customer;
import dto.OperationalException;
import dto.Vehicle;
import dto.Vehicletype;
import utils.InputValidator;
import utils.JpaFactory;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import java.util.Date;
import java.util.List;

/**
 * Service to handle normalized license plate checks, format validation,
 * duplicate plate checks, and temporary plate approval logging.
 */
public class VehicleService {

    private static final VehicleService instance = new VehicleService();

    private VehicleService() {}

    public static VehicleService getInstance() {
        return instance;
    }

    /**
     * Custom vehicle exception thrown when validation or vehicle type check fails.
     */
    public static class VehicleException extends RuntimeException {
        private final String code;

        public VehicleException(String code, String message) {
            super(message);
            this.code = code;
        }

        public String getCode() {
            return code;
        }
    }

    /**
     * Resolves a vehicle within an existing JPA EntityManager transaction context.
     * Enforces normalization, validation, and duplicate-owner checks.
     */
    public Vehicle resolveVehicle(EntityManager em, String licensePlate, Integer vehicleTypeId, Customer owner, String tempDocId) throws VehicleException {
        // 1. Normalize plate
        String normalizedPlate = InputValidator.normalizePlate(licensePlate);
        if (normalizedPlate.isEmpty()) {
            throw new VehicleException("sai_format", "License plate is empty.");
        }

        // 2. Validate plate format
        if (!InputValidator.isValidLicensePlate(licensePlate, vehicleTypeId)) {
            throw new VehicleException("sai_format", "License plate format is invalid for the selected vehicle type.");
        }

        // 3. Query existing vehicle by normalized plate
        List<Vehicle> existingList = em.createNativeQuery(
            "SELECT * FROM vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(BTRIM(license_plate), '-', ''), ' ', ''), '.', '')) = ?1", Vehicle.class)
            .setParameter(1, normalizedPlate)
            .getResultList();

        Vehicle vehicle = existingList.isEmpty() ? null : existingList.get(0);

        if (vehicle == null) {
            // If it doesn't exist, create it!
            vehicle = new Vehicle();
            vehicle.setLicensePlate(licensePlate.trim().toUpperCase());
            vehicle.setVehicleTypeId(em.getReference(Vehicletype.class, vehicleTypeId));
            vehicle.setCustomerId(owner);
            vehicle.setCreatedAt(new Date());
            em.persist(vehicle);

            if (owner != null) {
                createPlateApprovalRequest(em, licensePlate, owner, tempDocId);
            }
            return vehicle;
        }

        // If it exists:
        // Check vehicle type mismatch
        if (!vehicle.getVehicleTypeId().getVehicleTypeId().equals(vehicleTypeId)) {
            throw new VehicleException("khac_xe", "The vehicle is already registered with a different vehicle type: "
                + vehicle.getVehicleTypeId().getTypeName() + ".");
        }

        Customer currentOwner = vehicle.getCustomerId();

        if (currentOwner == null) {
            // Vehicle has no owner. Claim if owner is not null.
            vehicle.setCustomerId(owner);
            em.merge(vehicle);

            if (owner != null) {
                createPlateApprovalRequest(em, licensePlate, owner, tempDocId);
            }
            return vehicle;
        }

        // Vehicle has an owner
        if (owner != null && currentOwner.getCustomerId().equals(owner.getCustomerId())) {
            // Same owner, reuse vehicle
            createPlateApprovalRequest(em, licensePlate, owner, tempDocId);
            return vehicle;
        }

        // Same plate, belongs to a DIFFERENT owner
        if (owner != null) {
            throw new VehicleException("duplicate_plate",
                    "This license plate is already registered to another customer account.");
        }

        return vehicle;
    }

    private void createPlateApprovalRequest(EntityManager em, String licensePlate, Customer owner, String tempDocId) {
        if (!isTemporaryPlateFormat(licensePlate)) return;

        boolean alreadyPending = false;
        try {
            List<OperationalException> pending = em.createQuery(
                "SELECT r FROM OperationalException r WHERE UPPER(r.status) = 'PENDING_REVIEW' AND r.exceptionType = 'PLATE_APPROVAL'",
                OperationalException.class)
                .getResultList();
            String normalizedInput = InputValidator.normalizePlate(licensePlate);
            for (OperationalException r : pending) {
                if (r.getLicensePlate() != null && InputValidator.normalizePlate(r.getLicensePlate()).equals(normalizedInput)) {
                    alreadyPending = true;
                    break;
                }
            }
        } catch (Exception ex) {
            // ignore
        }

        if (alreadyPending) {
            return;
        }

        OperationalException ex = new OperationalException();
        ex.setCustomerName(owner.getName());
        ex.setCustomerEmail(owner.getEmail());
        ex.setLicensePlate(licensePlate);
        ex.setExceptionType("PLATE_APPROVAL");
        ex.setExceptionCategory("PARKING_EDGE");
        ex.setStatus("PENDING_REVIEW");
        ex.setPriority("MEDIUM");
        ex.setCreatedAt(new Date());
        ex.setUpdatedAt(new Date());
        ex.setTitle("Special Temporary Plate Approval: " + licensePlate);
        ex.setDescription("Customer " + owner.getName() + " (ID: " + owner.getCustomerId()
            + ", email: " + (owner.getEmail() != null ? owner.getEmail() : "")
            + ") registered a special temporary plate " + licensePlate
            + (tempDocId != null && !tempDocId.trim().isEmpty() ? " with Document/Contract ID: " + tempDocId.trim() : "")
            + ". Requires Manager review and approval.");
        em.persist(ex);
    }

    /**
     * Identifies whether a license plate matches a special temporary registration format
     * (e.g., plates starting with 'TEMP-' or temporary transit series like 'T51-123.45').
     * Standard Vietnamese civilian license plates (e.g., 51T-1234, 29A-5678) return false.
     *
     * @param licensePlate License plate string to evaluate.
     * @return True if the plate matches a temporary registration pattern, false otherwise.
     */
    public static boolean isTemporaryPlateFormat(String licensePlate) {
        if (licensePlate == null || licensePlate.trim().isEmpty()) {
            return false;
        }
        String upper = licensePlate.trim().toUpperCase();
        if (upper.startsWith("TEMP-") || upper.startsWith("TEMP_")) {
            return true;
        }
        // Temporary transit format: 'T' followed by digits, a dash, and numbers/decimals (e.g., T51-123.45)
        return upper.matches("^T\\d{2}-\\d{3}\\.\\d{2}$") || upper.matches("^T\\d{2}-\\d{4,5}$");
    }

    /**
     * Resolves a vehicle by opening a new transaction context.
     * Enforces normalization, validation, and duplicate-owner checks.
     */
    public Vehicle resolveVehicle(String licensePlate, Integer vehicleTypeId, Customer owner) throws VehicleException {
        return resolveVehicle(licensePlate, vehicleTypeId, owner, null);
    }

    public Vehicle resolveVehicle(String licensePlate, Integer vehicleTypeId, Customer owner, String tempDocId) throws VehicleException {
        EntityManager em = JpaFactory.get(VehicleJpaController.class).getEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Vehicle vehicle = resolveVehicle(em, licensePlate, vehicleTypeId, owner, tempDocId);
            tx.commit();
            return vehicle;
        } catch (VehicleException ve) {
            if (tx.isActive()) tx.rollback();
            throw ve;
        } catch (Exception e) {
            if (tx.isActive()) tx.rollback();
            throw new RuntimeException("Error resolving vehicle", e);
        } finally {
            em.close();
        }
    }

    /**
     * Checks if a license plate is approved for use.
     * Standard plates are approved automatically.
     * Temporary plates must have an approved/resolved PLATE_APPROVAL request.
     */
    public boolean isPlateApproved(String licensePlate) {
        if (licensePlate == null || licensePlate.trim().isEmpty()) {
            return false;
        }

        // Check temporary plate format approvals
        if (!isTemporaryPlateFormat(licensePlate)) {
            return true; // Standard plates don't require approval
        }

        EntityManager em = JpaFactory.get(VehicleJpaController.class).getEntityManager();
        try {
            String normalizedTarget = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
            List<OperationalException> list = em.createQuery(
                "SELECT r FROM OperationalException r WHERE r.exceptionType = 'PLATE_APPROVAL'",
                OperationalException.class)
                .getResultList();
            for (OperationalException r : list) {
                if (r.getLicensePlate() != null) {
                    String norm = r.getLicensePlate().trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
                    if (norm.equals(normalizedTarget)) {
                        return "APPROVED".equalsIgnoreCase(r.getStatus()) || "RESOLVED".equalsIgnoreCase(r.getStatus());
                    }
                }
            }
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        } finally {
            em.close();
        }
    }
}
