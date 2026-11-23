package service;

import dao.VehicleJpaController;
import dto.Customer;
import dto.OperationalException;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import dto.Vehicletype;
import utils.InputValidator;
import utils.JpaFactory;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

/**
 * Service to handle normalized license plate checks, format validation,
 * duplicate plate checks, ownership transfers, and review exception logging.
 */
public class VehicleService {

    private static final VehicleService instance = new VehicleService();

    private VehicleService() {}

    public static VehicleService getInstance() {
        return instance;
    }

    /**
     * Custom vehicle exception thrown when validation, ownership check, or vehicle type check fails.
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
     * Enforces normalization, validation, ownership checks, and updates ownership history.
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

            // Record ownership history if owner is not null
            if (owner != null) {
                VehicleOwnershipHistory history = new VehicleOwnershipHistory();
                history.setVehicle(vehicle);
                history.setOldCustomer(null);
                history.setNewCustomer(owner);
                history.setChangedAt(new Date());
                history.setNotes("First registered ownership during booking/pass purchase");
                em.persist(history);

                // Re-link any guest bookings for this license plate to this registered customer
                em.createNativeQuery(
                        "UPDATE booking b SET customer_id = ?1 FROM vehicle v "
                        + "WHERE b.vehicle_id = v.vehicle_id "
                        + "AND UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate), '-', ''), ' ', ''), '.', '')) = ?2 "
                        + "AND EXISTS (SELECT 1 FROM customer gc WHERE gc.customer_id = b.customer_id AND gc.account_type = 'GUEST')")
                  .setParameter(1, owner.getCustomerId())
                  .setParameter(2, normalizedPlate)
                  .executeUpdate();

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
            // Vehicle has no owner (e.g. walk-in). Claim ownership if owner is not null.
            vehicle.setCustomerId(owner);
            em.merge(vehicle);

            if (owner != null) {
                VehicleOwnershipHistory history = new VehicleOwnershipHistory();
                history.setVehicle(vehicle);
                history.setOldCustomer(null);
                history.setNewCustomer(owner);
                history.setChangedAt(new Date());
                history.setNotes("Claimed ownership of unowned vehicle");
                em.persist(history);

                em.createNativeQuery(
                        "UPDATE booking b SET customer_id = ?1 FROM vehicle v "
                        + "WHERE b.vehicle_id = v.vehicle_id "
                        + "AND UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate), '-', ''), ' ', ''), '.', '')) = ?2 "
                        + "AND EXISTS (SELECT 1 FROM customer gc WHERE gc.customer_id = b.customer_id AND gc.account_type = 'GUEST')")
                  .setParameter(1, owner.getCustomerId())
                  .setParameter(2, normalizedPlate)
                  .executeUpdate();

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

        // Same plate, but belongs to a DIFFERENT owner!
        if (owner != null) {
            boolean alreadyPending = false;
            try {
                List<OperationalException> pending = em.createQuery(
                    "SELECT r FROM OperationalException r WHERE UPPER(r.status) = 'PENDING_REVIEW' AND r.exceptionType IN ('OWNERSHIP_CONFLICT', 'PLATE_APPROVAL')",
                    OperationalException.class)
                    .getResultList();
                for (OperationalException r : pending) {
                    if (r.getLicensePlate() != null && InputValidator.normalizePlate(r.getLicensePlate()).equals(normalizedPlate)) {
                        alreadyPending = true;
                        break;
                    }
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }
            if (alreadyPending) {
                throw new VehicleException("verification_already_pending", "A verification or dispute request for license plate " + licensePlate
                    + " is already pending manager approval. Please wait for it to be processed.");
            }

            // Log the ownership dispute for manager review
            logOwnershipConflict(em, licensePlate, owner, tempDocId);
        }

        return vehicle;
    }

    private void logOwnershipConflict(EntityManager em, String licensePlate, Customer owner, String tempDocId) {
        List<Vehicle> existingList = em.createNativeQuery(
            "SELECT * FROM vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(BTRIM(license_plate), '-', ''), ' ', ''), '.', '')) = ?1", Vehicle.class)
            .setParameter(1, InputValidator.normalizePlate(licensePlate))
            .getResultList();
        Customer currentOwner = existingList.isEmpty() ? null : existingList.get(0).getCustomerId();
        String currentOwnerInfo = currentOwner != null
            ? "customer ID: " + currentOwner.getCustomerId() + " (" + currentOwner.getName() + ")"
            : "unknown owner";

        List<OperationalException> existingDisputes = em.createQuery(
            "SELECT r FROM OperationalException r WHERE r.exceptionType = 'OWNERSHIP_CONFLICT' AND UPPER(r.status) = 'PENDING_REVIEW'",
            OperationalException.class)
            .getResultList();

        String normalizedInput = InputValidator.normalizePlate(licensePlate);
        for (OperationalException r : existingDisputes) {
            if (r.getLicensePlate() != null && owner.getEmail() != null
                    && owner.getEmail().equalsIgnoreCase(r.getCustomerEmail())) {
                String norm = InputValidator.normalizePlate(r.getLicensePlate());
                if (norm.equals(normalizedInput)) {
                    return;
                }
            }
        }

        OperationalException ex = new OperationalException();
        ex.setCustomerName(owner.getName());
        ex.setCustomerEmail(owner.getEmail());
        ex.setLicensePlate(licensePlate);
        ex.setOriginalAmount(BigDecimal.ZERO);
        ex.setRefundAmount(BigDecimal.ZERO);
        ex.setExceptionType("OWNERSHIP_CONFLICT");
        ex.setExceptionCategory("PARKING_EDGE");
        ex.setStatus("PENDING_REVIEW");
        ex.setPriority("MEDIUM");
        ex.setCreatedAt(new Date());
        ex.setUpdatedAt(new Date());
        ex.setBooking(null);
        ex.setTitle("Vehicle Plate Ownership Dispute: " + licensePlate);

        String desc = "Customer " + owner.getName() + " (ID: " + owner.getCustomerId()
            + ", email: " + (owner.getEmail() != null ? owner.getEmail() : "")
            + ") claimed ownership of plate " + licensePlate + ", which is registered to "
            + currentOwnerInfo + ".";
        if (tempDocId != null && !tempDocId.trim().isEmpty()) {
            desc += " Provided proof of ownership: " + tempDocId.trim();
        }
        ex.setDescription(desc);
        em.persist(ex);

        final String finalDisputerEmail = owner.getEmail();
        final String finalDisputerName = owner.getName();
        final String finalLicensePlate = licensePlate;
        final String finalOriginalOwnerEmail = currentOwner != null ? currentOwner.getEmail() : null;
        final String finalOriginalOwnerName = currentOwner != null ? currentOwner.getName() : null;

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    if (finalDisputerEmail != null && !finalDisputerEmail.trim().isEmpty()) {
                        utils.GmailNotifier.sendDisputeStartDisputer(finalDisputerEmail, finalDisputerName, finalLicensePlate);
                    }
                    if (finalOriginalOwnerEmail != null && !finalOriginalOwnerEmail.trim().isEmpty()) {
                        utils.GmailNotifier.sendDisputeStartOriginalOwner(finalOriginalOwnerEmail, finalOriginalOwnerName, finalLicensePlate);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }

    private void createPlateApprovalRequest(EntityManager em, String licensePlate, Customer owner, String tempDocId) {
        if (!isTemporaryPlateFormat(licensePlate)) return;

        boolean alreadyPending = false;
        try {
            List<OperationalException> pending = em.createQuery(
                "SELECT r FROM OperationalException r WHERE UPPER(r.status) = 'PENDING_REVIEW' AND r.exceptionType IN ('OWNERSHIP_CONFLICT', 'PLATE_APPROVAL')",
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
        ex.setOriginalAmount(BigDecimal.ZERO);
        ex.setRefundAmount(BigDecimal.ZERO);
        ex.setExceptionType("PLATE_APPROVAL");
        ex.setExceptionCategory("PARKING_EDGE");
        ex.setStatus("PENDING_REVIEW");
        ex.setPriority("MEDIUM");
        ex.setCreatedAt(new Date());
        ex.setUpdatedAt(new Date());
        ex.setBooking(null);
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
     * Enforces normalization, validation, ownership checks, and updates ownership history.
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
