/* ── Class Header ───────────────────────── */
/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import java.io.Serializable;
import java.util.Date;
import java.util.List;
import dto.Staff;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import utils.JpaFactory;
import constants.SQLCommands;

/**
 * Controller class for managing Staff entities via JPA.
 * Responsible for overseeing database transactions concerning staff accounts, 
 * authentication verification, roles, profiles, and associated relationships (e.g. audit logs).
 *
 * @author Walter Otter
 */
public class StaffJpaController implements Serializable {

    public StaffJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    /**
     * Initializes a new EntityManager from the factory.
     * Starts the persistence context required for executing JPA operations.
     *
     * @return the newly instantiated EntityManager
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Locates a particular Staff entity via primary key.
     *
     * @param id the unique staff identifier
     * @return the Staff matching the id, or null if omitted
     */
    public Staff findStaff(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Staff.class, id);
        } finally {
            em.close();
        }
    }

    /* ── Specialized Access & Authentication Operations ───────────────────────── */

    /**
     * Finds an active staff account by email for the password-reset workflow.
     * Evaluates a named or native JPQL query configured in {@link SQLCommands#ACTIVE_STAFF_BY_EMAIL}.
     *
     * @param email the email address to find
     * @return the active staff account, or null when not found
     */
    public Staff findActiveStaffByEmail(String email) {
        EntityManager em = getEntityManager();
        try {
            List<Staff> results = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", email)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Finds an active staff account by name and email for the password-reset workflow.
     * Evaluates {@link SQLCommands#ACTIVE_STAFF_BY_NAME_AND_EMAIL}.
     * Incorporates fuzzy fallback matching by stripping spaces for name comparison.
     *
     * @param name  the staff display name to find
     * @param email the email address to find
     * @return the active staff account, or null when not found
     */
    public Staff findActiveStaffByNameAndEmail(String name, String email) {
        if (name == null || email == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            // Match name and email exactly using database query parameters
            List<Staff> results = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_NAME_AND_EMAIL, Staff.class)
                    .setParameter("name", name.trim())
                    .setParameter("email", email.trim())
                    .getResultList();
            if (!results.isEmpty()) {
                return results.get(0);
            }

            // Fallback: match email strictly, and then match name ignoring spaces and case in memory
            List<Staff> allStaff = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", email.trim())
                    .getResultList();
            String nameNoSpaces = name.trim().replace(" ", "").toLowerCase();
            for (Staff s : allStaff) {
                if (s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(nameNoSpaces)) {
                    return s;
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /* ── Staff Management & Account Editing Operations ───────────────────────── */

    /**
     * Returns every staff member ordered by staff identifier.
     * Evaluates {@link SQLCommands#STAFF_LIST_ALL}.
     *
     * @return a list of all {@link Staff} entities
     */
    public List<Staff> getAllStaff() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.STAFF_LIST_ALL, Staff.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Active staff and attendants available for shift assignment dropdowns.
     *
     * @return assignable staff ordered by name
     */
    public List<Staff> listAssignableStaff() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT s FROM Staff s "
                    + "WHERE LOWER(s.status) = 'active' "
                    + "AND LOWER(s.role) IN ('staff', 'attendant') "
                    + "ORDER BY s.name",
                    Staff.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Checks whether a staff member with the given name or email already exists.
     * Evaluates {@link SQLCommands#STAFF_COUNT_BY_NAME_OR_EMAIL}.
     * Helps enforce uniqueness before creating a new account.
     *
     * @param name  the staff name to check
     * @param email the staff email to check
     * @return true if a matching staff record exists
     */
    public boolean staffExistsByNameOrEmail(String name, String email) {
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery(SQLCommands.STAFF_COUNT_BY_NAME_OR_EMAIL, Long.class)
                    .setParameter("name", name)
                    .setParameter("email", email)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    /**
     * Checks whether a different staff member with the given name or email
     * already exists. Evaluates {@link SQLCommands#STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING}.
     * Useful for preventing duplication during account edits.
     *
     * @param name      the staff name to check
     * @param email     the staff email to check
     * @param excludeId the staff identifier to exclude from the check
     * @return true if a matching staff record (other than the excluded one) exists
     */
    public boolean staffExistsByNameOrEmailExcluding(String name, String email, Integer excludeId) {
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery(
                    SQLCommands.STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING, Long.class)
                    .setParameter("name", name)
                    .setParameter("email", email)
                    .setParameter("excludeId", excludeId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    public boolean staffExistsByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return false;
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery("SELECT COUNT(s) FROM Staff s WHERE s.phone = :phone", Long.class)
                    .setParameter("phone", phone.trim())
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    public boolean staffExistsByPhoneExcluding(String phone, Integer excludeId) {
        if (phone == null || phone.trim().isEmpty()) return false;
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery("SELECT COUNT(s) FROM Staff s WHERE s.phone = :phone AND s.staffId <> :excludeId", Long.class)
                    .setParameter("phone", phone.trim())
                    .setParameter("excludeId", excludeId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    /**
     * Adds a new staff member with the given details and hashed password.
     * Inserts directly into the database within an active transaction.
     *
     * @param name           the staff display name
     * @param phone          the staff phone number
     * @param email          the staff email address
     * @param role           the assigned role (admin, manager, staff, attendant)
     * @param hashedPassword the PBKDF2-hashed password
     */
    public void addStaff(String name, String phone, String email, String role, String hashedPassword) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            // Instantiate and map the new entity parameters
            Staff staff = new Staff();
            staff.setName(name);
            staff.setPhone(phone);
            staff.setEmail(email);
            staff.setRole(role);
            staff.setPassword(hashedPassword);
            staff.setStatus("active");
            staff.setCreateAt(new java.util.Date());
            em.persist(staff);
            em.getTransaction().commit();
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Updates a staff member's profile fields (name, phone, email).
     * Secures database writes inside a localized transaction block.
     *
     * @param staffId the staff identifier
     * @param name    the new display name
     * @param phone   the new phone number
     * @param email   the new email address
     * @return the number of rows updated (0 if not found, 1 on success)
     */
    public int updateStaffProfile(Integer staffId, String name, String phone, String email) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setName(name);
            staff.setPhone(phone);
            staff.setEmail(email);
            em.getTransaction().commit();
            return 1;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Sets a staff member's account status (e.g. "active" or "inactive").
     *
     * @param staffId the staff identifier
     * @param status  the new status value
     * @return the number of rows updated (0 if not found, 1 on success)
     */
    public int setStaffStatus(Integer staffId, String status) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setStatus(status);
            em.getTransaction().commit();
            return 1;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Sets a staff member's role.
     *
     * @param staffId the staff identifier
     * @param role    the new role value
     * @return the number of rows updated (0 if not found, 1 on success)
     */
    public int setStaffRole(Integer staffId, String role) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setRole(role);
            em.getTransaction().commit();
            return 1;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /* ── Login & Credential Operations ───────────────────────── */

    /**
     * Verifies credentials against active staff accounts.
     * Evaluates {@link SQLCommands#STAFF_LOGIN_CANDIDATES}.
     * Checks password hash matching via utilities and confirms active status.
     * Accepts phone number, email, or name as the login identifier.
     *
     * @param inputName          the phone number, email, or name entered by the user
     * @param inputPlainPassword the plain text password
     * @return the authenticated {@link Staff} entity if valid and active, or null
     */
    public Staff verifyCredentials(String inputName, String inputPlainPassword) {
        if (inputName == null || inputPlainPassword == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            String cleanInput = inputName.trim();
            // Search exact string matches based on input parameters (phone, email, or name)
            List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                    .setParameter("input", cleanInput)
                    .getResultList();
            
            // Fallback for names containing spaces processed as contiguous blocks
            // (only relevant when input is a name, not phone/email)
            if (candidates.isEmpty()) {
                // Try matching phone number with common formatting variations
                String phoneDigits = cleanInput.replaceAll("[^0-9+]", "");
                if (!phoneDigits.isEmpty() && !phoneDigits.equals(cleanInput)) {
                    candidates = em.createQuery(
                        "SELECT s FROM Staff s WHERE s.phone = :phone", Staff.class)
                        .setParameter("phone", phoneDigits)
                        .getResultList();
                }
                // If still no match, try name fallback
                if (candidates.isEmpty()) {
                    List<Staff> allStaff = em.createQuery(SQLCommands.STAFF_LIST_ALL, Staff.class).getResultList();
                    String inputNoSpaces = cleanInput.replace(" ", "").toLowerCase();
                    for (Staff s : allStaff) {
                        if (s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(inputNoSpaces)) {
                            candidates.add(s);
                        }
                    }
                }
            }
            
            // Validate password for matching candidates
            for (Staff staff : candidates) {
                String stored = staff.getPassword();
                if (stored != null && utils.PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    // Check if account is temporarily locked
                    if (staff.getLockedUntil() != null && staff.getLockedUntil().after(new Date())) {
                        return null; // Account locked — do not authenticate
                    }
                    if ("active".equalsIgnoreCase(staff.getStatus())) {
                        return staff;
                    }
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Returns the account status string only when the supplied password is correct.
     * Evaluates {@link SQLCommands#STAFF_LOGIN_CANDIDATES} to check status separately.
     * Allows system to identify locked or inactive accounts explicitly upon successful credential match.
     * Accepts phone number, email, or name as the login identifier.
     *
     * @param inputName          the phone number, email, or name entered by the user
     * @param inputPlainPassword the plain text password
     * @return the status string if password matches, or null
     */
    public String getStatusForValidCredentials(String inputName, String inputPlainPassword) {
        if (inputName == null || inputPlainPassword == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            String cleanInput = inputName.trim();
            List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                    .setParameter("input", cleanInput)
                    .getResultList();
            if (candidates.isEmpty()) {
                // Try matching phone number with common formatting variations
                String phoneDigits = cleanInput.replaceAll("[^0-9+]", "");
                if (!phoneDigits.isEmpty() && !phoneDigits.equals(cleanInput)) {
                    candidates = em.createQuery(
                        "SELECT s FROM Staff s WHERE s.phone = :phone", Staff.class)
                        .setParameter("phone", phoneDigits)
                        .getResultList();
                }
                // If still no match, try name fallback
                if (candidates.isEmpty()) {
                    List<Staff> allStaff = em.createQuery(SQLCommands.STAFF_LIST_ALL, Staff.class).getResultList();
                    String inputNoSpaces = cleanInput.replace(" ", "").toLowerCase();
                    for (Staff s : allStaff) {
                        if (s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(inputNoSpaces)) {
                            candidates.add(s);
                        }
                    }
                }
            }
            for (Staff staff : candidates) {
                String stored = staff.getPassword();
                if (stored != null && utils.PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    // Check temporary lockout first — takes priority over regular status
                    if (staff.getLockedUntil() != null && staff.getLockedUntil().after(new Date())) {
                        return "locked";
                    }
                    return staff.getStatus() == null ? "" : staff.getStatus().trim();
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Records a failed login attempt against the staff account identified by
     * the supplied login identifier (name, email, or phone).
     *
     * <p>Only acts when exactly one candidate matches the identifier.
     * If the threshold (LOGIN_MAX_FAILED_ATTEMPTS) is reached, sets
     * {@code locked_until} to now + LOGIN_LOCKOUT_MINUTES.</p>
     *
     * @param identifier the login name, email, or phone used in the attempt
     */
    public void recordFailedLoginAttempt(String identifier) {
        if (identifier == null) return;
        EntityManager em = getEntityManager();
        try {
            String cleanInput = identifier.trim();
            List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                    .setParameter("input", cleanInput)
                    .getResultList();
            // Only increment when a single account is uniquely identified
            if (candidates.size() != 1) return;

            Staff staff = candidates.get(0);
            int attempts = (staff.getFailedAttempts() == null ? 0 : staff.getFailedAttempts()) + 1;
            int maxAttempts = getMaxFailedAttempts();

            em.getTransaction().begin();
            staff = em.merge(staff);
            staff.setFailedAttempts(attempts);
            if (attempts >= maxAttempts) {
                long lockoutMs = getLockoutDurationMillis();
                staff.setLockedUntil(new Date(System.currentTimeMillis() + lockoutMs));
            }
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            // Silently swallow — do not let lockout tracking break the login flow
        } finally {
            em.close();
        }
    }

    /**
     * Resets the failed-attempt counter and clears the lockout timer for a
     * staff member who has successfully authenticated.
     *
     * @param staff the authenticated staff entity
     */
    public void resetFailedAttempts(Staff staff) {
        if (staff == null || staff.getStaffId() == null) return;
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff persistent = em.find(Staff.class, staff.getStaffId());
            if (persistent != null) {
                persistent.setFailedAttempts(0);
                persistent.setLockedUntil(null);
            }
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }
    }

    /**
     * Reads LOGIN_MAX_FAILED_ATTEMPTS from System_config, falling back to 5.
     */
    private int getMaxFailedAttempts() {
        try {
            String val = JpaFactory.getSystemConfigController().getValue("LOGIN_MAX_FAILED_ATTEMPTS");
            if (val != null) {
                return Math.max(1, Integer.parseInt(val.trim()));
            }
        } catch (Exception e) { /* fall through to default */ }
        return 5;
    }

    /**
     * Reads LOGIN_LOCKOUT_MINUTES from System_config, falling back to 10 minutes.
     */
    private long getLockoutDurationMillis() {
        try {
            String val = JpaFactory.getSystemConfigController().getValue("LOGIN_LOCKOUT_MINUTES");
            if (val != null) {
                return Math.max(1, Long.parseLong(val.trim())) * 60_000L;
            }
        } catch (Exception e) { /* fall through to default */ }
        return 10L * 60_000L;
    }

    /**
     * Updates the password for an active staff member found by email address.
     * Evaluates {@link SQLCommands#ACTIVE_STAFF_BY_EMAIL}.
     * Restricts manual resets on protected super admin accounts.
     *
     * @param email          the email address of the active staff account
     * @param hashedPassword the new hashed password
     * @return true if an active account was updated successfully
     */
    public boolean updatePasswordByEmail(String email, String hashedPassword) {
        if (email == null || hashedPassword == null) {
            return false;
        }
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            String searchEmail = email.trim();
            // Block password overrides on primary super admin contacts
            if ("quocbaophuong@gmail.com".equalsIgnoreCase(searchEmail) || "quocbaophulong@gmail.com".equalsIgnoreCase(searchEmail)) {
                em.getTransaction().rollback();
                return false;
            }
            
            // Execute the update
            List<Staff> activeStaff = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", searchEmail)
                    .getResultList();
            if (activeStaff.isEmpty()) {
                em.getTransaction().rollback();
                return false;
            }
            Staff staff = activeStaff.get(0);
            staff.setPassword(hashedPassword);
            em.getTransaction().commit();
            return true;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /* ── Profile Modification & Specific Verification Operations ───────────────────────── */

    /**
     * Checks whether an email address is already in use by another staff member.
     * Prevents duplicate emails when a staff member updates their own profile.
     *
     * @param email     the email address to check
     * @param excludeId the ID of the staff member making the request
     * @return true if the email is used by another account
     */
    public boolean isEmailUsedByAnotherStaff(String email, Integer excludeId) {
        if (email == null || excludeId == null) return false;
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery(
                "SELECT COUNT(s) FROM Staff s WHERE s.email = :email AND s.staffId != :excludeId", Long.class)
                .setParameter("email", email.trim())
                .setParameter("excludeId", excludeId)
                .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    /**
     * Updates the contact details (phone and email) for a specific staff member.
     *
     * @param staffId the identifier of the staff
     * @param phone   the new phone number
     * @param email   the new email address
     * @return true if the update committed successfully, false otherwise
     */
    public boolean updateOwnContact(Integer staffId, String phone, String email) {
        if (staffId == null) return false;
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return false;
            }
            if (phone != null) staff.setPhone(phone.trim());
            if (email != null) staff.setEmail(email.trim());
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            return false;
        } finally {
            em.close();
        }
    }

    /**
     * Verifies if a given plain-text password matches the stored hash for a specific staff ID.
     *
     * @param staffId       the staff identifier
     * @param plainPassword the plain-text password to verify
     * @return true if the password matches, false otherwise
     */
    public boolean verifyPasswordByStaffId(Integer staffId, String plainPassword) {
        if (staffId == null || plainPassword == null) return false;
        EntityManager em = getEntityManager();
        try {
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null || staff.getPassword() == null) return false;
            return utils.PasswordUtils.verify(plainPassword, staff.getPassword().trim());
        } finally {
            em.close();
        }
    }

    /**
     * Updates the password for a specific staff member by their staff ID.
     *
     * @param staffId           the staff identifier
     * @param newHashedPassword the new hashed password
     * @return true if the password was successfully updated, false otherwise
     */
    public boolean updatePasswordByStaffId(Integer staffId, String newHashedPassword) {
        if (staffId == null || newHashedPassword == null) return false;
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return false;
            }
            // Block password overrides on primary super admin contacts just in case
            if ("quocbaophuong@gmail.com".equalsIgnoreCase(staff.getEmail()) || "quocbaophulong@gmail.com".equalsIgnoreCase(staff.getEmail())) {
                em.getTransaction().rollback();
                return false;
            }
            staff.setPassword(newHashedPassword);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            return false;
        } finally {
            em.close();
        }
    }
}
