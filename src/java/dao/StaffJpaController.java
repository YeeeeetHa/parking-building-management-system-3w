package dao;

import constants.SQLCommands;
import dto.Staff;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import utils.JpaFactory;
import utils.PasswordUtils;

/**
 * Controller class for managing {@link Staff} entities via JPA.
 */
public class StaffJpaController extends BaseJpaDao<Staff, Integer> {

    public StaffJpaController(EntityManagerFactory emf) {
        super(emf, Staff.class);
    }

    public Staff findStaff(Integer id) {
        return findById(id);
    }

    public Staff findActiveStaffByEmail(String email) {
        return withEm(em -> {
            List<Staff> results = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", email).getResultList();
            return results.isEmpty() ? null : results.get(0);
        });
    }

    public Staff findActiveStaffByNameAndEmail(String name, String email) {
        if (name == null || email == null) {
            return null;
        }
        return withEm(em -> {
            List<Staff> results = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_NAME_AND_EMAIL, Staff.class)
                    .setParameter("name", name.trim())
                    .setParameter("email", email.trim())
                    .getResultList();
            if (!results.isEmpty()) {
                return results.get(0);
            }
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
        });
    }

    public List<Staff> getAllStaff() {
        return queryList(SQLCommands.STAFF_LIST_ALL, Staff.class);
    }

    public List<Staff> listAssignableStaff() {
        return queryList(
                "SELECT s FROM Staff s WHERE UPPER(s.status) = 'ACTIVE' "
                + "AND UPPER(s.role) IN ('STAFF', 'ATTENDANT') ORDER BY s.name",
                Staff.class);
    }

    public boolean staffExistsByNameOrEmail(String name, String email) {
        Long count = withEm(em -> em.createQuery(SQLCommands.STAFF_COUNT_BY_NAME_OR_EMAIL, Long.class)
                .setParameter("name", name).setParameter("email", email).getSingleResult());
        return count != null && count > 0;
    }

    public boolean staffExistsByNameOrEmailExcluding(String name, String email, Integer excludeId) {
        Long count = withEm(em -> em.createQuery(SQLCommands.STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING, Long.class)
                .setParameter("name", name).setParameter("email", email)
                .setParameter("excludeId", excludeId).getSingleResult());
        return count != null && count > 0;
    }

    public boolean staffExistsByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return false;
        Long count = querySingle("SELECT COUNT(s) FROM Staff s WHERE s.phone = ?1", Long.class, phone.trim());
        return count != null && count > 0;
    }

    public boolean staffExistsByPhoneExcluding(String phone, Integer excludeId) {
        if (phone == null || phone.trim().isEmpty()) return false;
        Long count = querySingle(
                "SELECT COUNT(s) FROM Staff s WHERE s.phone = ?1 AND s.staffId <> ?2",
                Long.class, phone.trim(), excludeId);
        return count != null && count > 0;
    }

    public void addStaff(String name, String phone, String email, String role, String hashedPassword) {
        Staff staff = new Staff();
        staff.setName(name != null ? name.trim() : "");
        staff.setPhone(phone != null && !phone.trim().isEmpty() ? phone.trim() : null);
        staff.setEmail(normalizeEmail(email));
        staff.setRole(role != null ? role.trim().toUpperCase(Locale.ROOT) : "STAFF");
        staff.setPasswordHash(hashedPassword);
        staff.setStatus("ACTIVE");
        staff.setFailedAttempts(0);
        staff.setCreatedAt(new Date());
        persistEntity(staff);
    }

    public int updateStaffProfile(Integer staffId, String name, String phone, String email) {
        return inTx(em -> {
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setName(name != null ? name.trim() : staff.getName());
            staff.setPhone(phone != null && !phone.trim().isEmpty() ? phone.trim() : null);
            if (email != null) {
                staff.setEmail(normalizeEmail(email));
            }
            return 1;
        });
    }

    public int setStaffStatus(Integer staffId, String status) {
        return inTx(em -> {
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setStatus(status != null ? status.trim().toUpperCase(Locale.ROOT) : "ACTIVE");
            return 1;
        });
    }

    public int setStaffRole(Integer staffId, String role) {
        return inTx(em -> {
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setRole(role != null ? role.trim().toUpperCase(Locale.ROOT) : "STAFF");
            return 1;
        });
    }

    private List<Staff> findLoginCandidates(EntityManager em, String cleanInput) {
        List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                .setParameter("input", cleanInput)
                .getResultList();
        if (candidates.isEmpty()) {
            String phoneDigits = cleanInput.replaceAll("[^0-9+]", "");
            if (!phoneDigits.isEmpty() && !phoneDigits.equals(cleanInput)) {
                candidates = queryList(em, "SELECT s FROM Staff s WHERE s.phone = ?1", Staff.class, phoneDigits);
            }
            if (candidates.isEmpty()) {
                List<Staff> allStaff = em.createQuery(SQLCommands.STAFF_LIST_ALL, Staff.class).getResultList();
                String inputNoSpaces = cleanInput.replace(" ", "").toLowerCase();
                candidates = new ArrayList<Staff>();
                for (Staff s : allStaff) {
                    if (s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(inputNoSpaces)) {
                        candidates.add(s);
                    }
                }
            }
        }
        return candidates;
    }

    public Staff verifyCredentials(String inputName, String inputPlainPassword) {
        if (inputName == null || inputPlainPassword == null) {
            return null;
        }
        return withEm(em -> {
            for (Staff staff : findLoginCandidates(em, inputName.trim())) {
                String stored = staff.getPasswordHash();
                if (stored != null && PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    if (staff.getLockedUntil() != null && staff.getLockedUntil().after(new Date())) {
                        return null;
                    }
                    if ("ACTIVE".equalsIgnoreCase(staff.getStatus())) {
                        return staff;
                    }
                }
            }
            return null;
        });
    }

    public String getStatusForValidCredentials(String inputName, String inputPlainPassword) {
        if (inputName == null || inputPlainPassword == null) {
            return null;
        }
        return withEm(em -> {
            for (Staff staff : findLoginCandidates(em, inputName.trim())) {
                String stored = staff.getPasswordHash();
                if (stored != null && PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    if (staff.getLockedUntil() != null && staff.getLockedUntil().after(new Date())) {
                        return "LOCKED";
                    }
                    return staff.getStatus() == null ? "" : staff.getStatus().trim();
                }
            }
            return null;
        });
    }

    public void recordFailedLoginAttempt(String identifier) {
        if (identifier == null) return;
        try {
            inTxVoid(em -> {
                List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                        .setParameter("input", identifier.trim())
                        .getResultList();
                if (candidates.size() != 1) return;
                Staff staff = em.merge(candidates.get(0));
                int attempts = (staff.getFailedAttempts() == null ? 0 : staff.getFailedAttempts()) + 1;
                staff.setFailedAttempts(attempts);
                if (attempts >= getMaxFailedAttempts()) {
                    staff.setLockedUntil(new Date(System.currentTimeMillis() + getLockoutDurationMillis()));
                }
            });
        } catch (Exception ignored) {
        }
    }

    public void resetFailedAttempts(Staff staff) {
        if (staff == null || staff.getStaffId() == null) return;
        try {
            inTxVoid(em -> {
                Staff persistent = em.find(Staff.class, staff.getStaffId());
                if (persistent != null) {
                    persistent.setFailedAttempts(0);
                    persistent.setLockedUntil(null);
                }
            });
        } catch (Exception ignored) {
        }
    }

    private int getMaxFailedAttempts() {
        try {
            String val = JpaFactory.get(SystemConfigJpaController.class).getValue("LOGIN_MAX_FAILED_ATTEMPTS");
            if (val != null) return Math.max(1, Integer.parseInt(val.trim()));
        } catch (Exception ignored) {
        }
        return 5;
    }

    private long getLockoutDurationMillis() {
        try {
            String val = JpaFactory.get(SystemConfigJpaController.class).getValue("LOGIN_LOCKOUT_MINUTES");
            if (val != null) return Math.max(1, Long.parseLong(val.trim())) * 60_000L;
        } catch (Exception ignored) {
        }
        return 10L * 60_000L;
    }

    private static boolean isProtectedSuperAdmin(String email) {
        return "quocbaophuong@gmail.com".equalsIgnoreCase(email)
                || "quocbaophulong@gmail.com".equalsIgnoreCase(email);
    }

    public boolean updatePasswordByEmail(String email, String hashedPassword) {
        if (email == null || hashedPassword == null) {
            return false;
        }
        String searchEmail = normalizeEmail(email);
        if (isProtectedSuperAdmin(searchEmail)) {
            return false;
        }
        return inTx(em -> {
            List<Staff> activeStaff = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", searchEmail)
                    .getResultList();
            if (activeStaff.isEmpty()) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            activeStaff.get(0).setPasswordHash(hashedPassword);
            return Boolean.TRUE;
        });
    }

    public boolean isEmailUsedByAnotherStaff(String email, Integer excludeId) {
        if (email == null || excludeId == null) return false;
        Long count = querySingle(
                "SELECT COUNT(s) FROM Staff s WHERE LOWER(s.email) = LOWER(?1) AND s.staffId <> ?2",
                Long.class, email.trim(), excludeId);
        return count != null && count > 0;
    }

    public boolean updateOwnContact(Integer staffId, String phone, String email) {
        if (staffId == null) return false;
        try {
            return inTx(em -> {
                Staff staff = em.find(Staff.class, staffId);
                if (staff == null) {
                    em.getTransaction().rollback();
                    return Boolean.FALSE;
                }
                if (phone != null) staff.setPhone(phone.trim());
                if (email != null) staff.setEmail(normalizeEmail(email));
                return Boolean.TRUE;
            });
        } catch (Exception e) {
            return false;
        }
    }

    public boolean verifyPasswordByStaffId(Integer staffId, String plainPassword) {
        if (staffId == null || plainPassword == null) return false;
        Staff staff = findById(staffId);
        return staff != null && staff.getPasswordHash() != null
                && PasswordUtils.verify(plainPassword, staff.getPasswordHash().trim());
    }

    public boolean updatePasswordByStaffId(Integer staffId, String newHashedPassword) {
        if (staffId == null || newHashedPassword == null) return false;
        try {
            return inTx(em -> {
                Staff staff = em.find(Staff.class, staffId);
                if (staff == null || isProtectedSuperAdmin(staff.getEmail())) {
                    em.getTransaction().rollback();
                    return Boolean.FALSE;
                }
                staff.setPasswordHash(newHashedPassword);
                return Boolean.TRUE;
            });
        } catch (Exception e) {
            return false;
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
