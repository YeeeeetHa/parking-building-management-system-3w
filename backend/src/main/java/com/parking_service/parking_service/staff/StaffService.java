package com.parking_service.parking_service.staff;

import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.auth.StaffAuthService;
import com.parking_service.parking_service.common.mail.MailService;
import com.parking_service.parking_service.common.security.LegacyCompatiblePasswordEncoder;
import com.parking_service.parking_service.common.security.RedisSessionService;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff directory management, lifecycle operations, and self-service profile updates.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StaffService {

    private final StaffRepository staffRepository;
    private final StaffMapper staffMapper;
    private final AuditLogService auditLogService;
    private final RedisSessionService sessionService;
    private final LegacyCompatiblePasswordEncoder passwordEncoder;
    private final MailService mailService;
    private final StaffAuthService staffAuthService;

    @Transactional(readOnly = true)
    public Map<String, Object> listStaffDirectory() {
        List<Staff> staffList = staffRepository.findAllByOrderByStaffIdAsc();
        int loginsToday = auditLogService.countLoginsToday();

        int activeCount = 0;
        int lockedCount = 0;
        int deletedCount = 0;
        int adminsCount = 0;
        int managersCount = 0;
        int staffCount = 0;

        for (Staff s : staffList) {
            String st = s.getStatus() != null ? s.getStatus().trim().toLowerCase(Locale.ROOT) : "active";
            if ("active".equals(st)) {
                activeCount++;
            } else if ("deleted".equals(st) || "removed".equals(st)) {
                deletedCount++;
            } else {
                lockedCount++;
            }

            String r = s.getRole() != null ? s.getRole().trim().toLowerCase(Locale.ROOT) : "staff";
            if ("admin".equals(r)) {
                adminsCount++;
            } else if ("manager".equals(r)) {
                managersCount++;
            } else {
                staffCount++;
            }
        }

        Map<String, Object> metrics = ApiResponses.obj(
                "totalStaff", staffList.size(),
                "activeStaff", activeCount,
                "lockedStaff", lockedCount,
                "deletedStaff", deletedCount,
                "loginsToday", loginsToday,
                "adminsCount", adminsCount,
                "managersCount", managersCount,
                "staffCount", staffCount);

        Set<Integer> onlineStaffIds = sessionService.getOnlineStaffIds();
        List<StaffMapper.StaffDirectoryItem> items = staffList.stream()
                .map(s -> staffMapper.toDirectoryItem(s, onlineStaffIds.contains(s.getStaffId())))
                .toList();

        return ApiResponses.ok("metrics", metrics, "staff", items);
    }

    @Transactional
    public void addStaff(
            Integer actorStaffId,
            String name,
            String phone,
            String email,
            String role,
            String password) {
        if (isBlank(name) || isBlank(email) || isBlank(role) || isBlank(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "name, email, role, password are required.");
        }
        String normRole = role.trim().toLowerCase(Locale.ROOT);
        if (!isValidRole(normRole)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid role. Must be admin/manager/staff.");
        }
        String cleanName = name.trim();
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        String cleanPhone = isBlank(phone) ? null : phone.trim();

        if (staffRepository.countByNameIgnoreCaseOrEmailIgnoreCase(cleanName, cleanEmail) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "A staff member with this name or email already exists.");
        }
        if (cleanPhone != null && staffRepository.existsByPhone(cleanPhone)) {
            throw new ApiException(HttpStatus.CONFLICT, "A staff member with this phone number already exists.");
        }

        Staff staff = Staff.builder()
                .name(cleanName)
                .phone(cleanPhone)
                .email(cleanEmail)
                .role(normRole.toUpperCase(Locale.ROOT))
                .passwordHash(passwordEncoder.encode(password.trim()))
                .status("ACTIVE")
                .failedAttempts(0)
                .createdAt(LocalDateTime.now())
                .build();
        staffRepository.save(staff);
        auditLogService.record(actorStaffId, "STAFF_CREATE", "Staff", cleanEmail, "role=" + normRole);
    }

    @Transactional
    public void updateStaff(
            Integer actorStaffId,
            Integer targetStaffId,
            String name,
            String phone,
            String email,
            String role) {
        if (isBlank(name) || isBlank(email)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "staff_id, name and email are required.");
        }
        Staff target = staffRepository.findById(targetStaffId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Staff member was not found."));

        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot modify a deleted staff account.");
        }
        if ("admin".equalsIgnoreCase(target.getRole())
                && (actorStaffId == null || !actorStaffId.equals(targetStaffId))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrators cannot modify peer admin accounts.");
        }
        if (sessionService.isStaffOnline(targetStaffId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Cannot edit profile while staff member has an active online session.");
        }

        String cleanName = name.trim();
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        String cleanPhone = isBlank(phone) ? null : phone.trim();

        if (staffRepository.countByNameOrEmailExcluding(cleanName, cleanEmail, targetStaffId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "A staff member with this name or email already exists.");
        }
        if (cleanPhone != null && staffRepository.existsByPhoneAndStaffIdNot(cleanPhone, targetStaffId)) {
            throw new ApiException(HttpStatus.CONFLICT, "A staff member with this phone number already exists.");
        }

        target.setName(cleanName);
        target.setPhone(cleanPhone);
        target.setEmail(cleanEmail);

        if (!isBlank(role)) {
            String newRole = role.trim().toLowerCase(Locale.ROOT);
            if (!isValidRole(newRole)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid role. Must be admin/manager/staff.");
            }
            if (!newRole.equalsIgnoreCase(target.getRole())) {
                if (actorStaffId != null && actorStaffId.equals(targetStaffId)) {
                    throw new ApiException(HttpStatus.BAD_REQUEST,
                            "You cannot change your own administrator role.");
                }
                target.setRole(newRole.toUpperCase(Locale.ROOT));
                auditLogService.record(actorStaffId, "STAFF_ROLE", "Staff",
                        String.valueOf(targetStaffId), newRole);
            }
        }

        staffRepository.save(target);
        auditLogService.record(actorStaffId, "STAFF_UPDATE", "Staff",
                String.valueOf(targetStaffId), "profile updated");
    }

    @Transactional
    public Map<String, Object> lockOrUnlockStaff(
            Integer actorStaffId,
            Integer targetStaffId,
            String action,
            String reason) {
        if (isBlank(action)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "action is required (lock/unlock).");
        }
        boolean isLock = "lock".equalsIgnoreCase(action.trim());
        boolean isUnlock = "unlock".equalsIgnoreCase(action.trim());
        if (!isLock && !isUnlock) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "action is required (lock/unlock).");
        }
        if (isLock && isBlank(reason)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Reason for account suspension is required.");
        }
        if (actorStaffId != null && actorStaffId.equals(targetStaffId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot lock your own administrator account.");
        }

        Staff target = staffRepository.findById(targetStaffId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Staff member was not found."));
        if ("admin".equalsIgnoreCase(target.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrators cannot lock peer admin accounts.");
        }
        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot modify a deleted staff account.");
        }

        String newStatus = isUnlock ? "ACTIVE" : "INACTIVE";
        target.setStatus(newStatus);
        staffRepository.save(target);

        if (isLock) {
            sessionService.revokeAllStaffSessions(targetStaffId);
            mailService.sendStaffLockNoticeAsync(target.getEmail(), target.getName(), reason.trim());
            auditLogService.record(actorStaffId, "STAFF_LOCK", "Staff",
                    String.valueOf(targetStaffId), "reason=" + reason.trim());
        } else {
            auditLogService.record(actorStaffId, "STAFF_UNLOCK", "Staff",
                    String.valueOf(targetStaffId), "status=active");
        }

        String lowerStatus = newStatus.toLowerCase(Locale.ROOT);
        return ApiResponses.ok(
                "status", lowerStatus,
                "message", "Staff account " + (isLock
                        ? "suspended and notice email delivered."
                        : "unlocked successfully."));
    }

    @Transactional
    public String changeRole(Integer actorStaffId, Integer targetStaffId, String newRole) {
        if (isBlank(newRole)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "staff_id and role required.");
        }
        String cleanRole = newRole.trim().toLowerCase(Locale.ROOT);
        if (!isValidRole(cleanRole)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid role. Must be admin/manager/staff.");
        }
        if (actorStaffId != null && actorStaffId.equals(targetStaffId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot change your own administrator role.");
        }

        Staff target = staffRepository.findById(targetStaffId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Staff member was not found."));
        if ("admin".equalsIgnoreCase(target.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Administrators cannot change roles of peer admin accounts.");
        }
        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot modify a deleted staff account.");
        }

        target.setRole(cleanRole.toUpperCase(Locale.ROOT));
        staffRepository.save(target);
        auditLogService.record(actorStaffId, "STAFF_ROLE", "Staff", String.valueOf(targetStaffId), cleanRole);
        return cleanRole;
    }

    @Transactional
    public void removeStaff(Integer actorStaffId, Integer targetStaffId, String reason) {
        if (isBlank(reason)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Reason for account removal is required.");
        }
        if (actorStaffId != null && actorStaffId.equals(targetStaffId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot remove your own administrator account.");
        }

        Staff target = staffRepository.findById(targetStaffId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Staff member was not found."));
        if ("admin".equalsIgnoreCase(target.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Administrators cannot remove peer admin accounts.");
        }
        if ("deleted".equalsIgnoreCase(target.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This account is already removed.");
        }

        target.setStatus("DELETED");
        staffRepository.save(target);
        sessionService.revokeAllStaffSessions(targetStaffId);
        mailService.sendStaffRemovalNoticeAsync(target.getEmail(), target.getName(), reason.trim());
        auditLogService.record(actorStaffId, "STAFF_REMOVE", "Staff",
                String.valueOf(targetStaffId), "reason=" + reason.trim());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOwnProfile(Integer staffId) {
        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
        String roleStr = staff.getRole() == null ? "" : staff.getRole().toLowerCase(Locale.ROOT);
        return ApiResponses.ok(
                "staff_id", String.valueOf(staff.getStaffId()),
                "name", ApiResponses.str(staff.getName()),
                "role", roleStr,
                "phone", ApiResponses.str(staff.getPhone()),
                "email", ApiResponses.str(staff.getEmail()));
    }

    @Transactional
    public void updateOwnProfile(Integer staffId, String email, String phone) {
        if (isBlank(email)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Email is required.");
        }
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        String cleanPhone = phone == null ? "" : phone.trim();
        if (!InputPatterns.isValidEmail(cleanEmail)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid email format.");
        }
        if (staffRepository.existsByEmailIgnoreCaseAndStaffIdNot(cleanEmail, staffId)) {
            throw new ApiException(HttpStatus.CONFLICT, "This email is already used by another account.");
        }

        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
        staff.setEmail(cleanEmail);
        staff.setPhone(cleanPhone);
        staffRepository.save(staff);
    }

    @Transactional
    public void changeOwnPassword(Integer staffId, String oldPassword, String newPassword, String confirmPassword) {
        if (isBlank(oldPassword) || isBlank(newPassword) || isBlank(confirmPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "All password fields are required.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password and confirmation do not match.");
        }
        if (newPassword.trim().length() < 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New password must be at least 6 characters.");
        }

        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Unauthorized"));
        if (staff.getPasswordHash() == null
                || !passwordEncoder.matches(oldPassword.trim(), staff.getPasswordHash().trim())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Current password is incorrect.");
        }
        if (staffAuthService.isProtectedSuperAdmin(staff.getEmail())) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to change password.");
        }

        staff.setPasswordHash(passwordEncoder.encode(newPassword.trim()));
        staffRepository.save(staff);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static boolean isValidRole(String role) {
        return "admin".equalsIgnoreCase(role)
                || "manager".equalsIgnoreCase(role)
                || "staff".equalsIgnoreCase(role);
    }
}
