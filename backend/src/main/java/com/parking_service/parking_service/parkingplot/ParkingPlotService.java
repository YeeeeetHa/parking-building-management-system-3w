package com.parking_service.parking_service.parkingplot;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountRepository;
import com.parking_service.parking_service.account.AccountType;
import com.parking_service.parking_service.audit.AuditLogService;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.notification.NotificationService;
import com.parking_service.parking_service.parkingplot.dto.AdminPlotSummary;
import com.parking_service.parking_service.parkingplot.dto.CreateParkingPlotRequest;
import com.parking_service.parking_service.parkingplot.dto.MapPlotSummary;
import com.parking_service.parking_service.parkingplot.dto.OwnerPlotDetail;
import com.parking_service.parking_service.parkingplot.dto.PhotoDto;
import com.parking_service.parking_service.parkingplot.dto.PlotDetail;
import com.parking_service.parking_service.parkingplot.dto.VehicleFeeInput;
import com.parking_service.parking_service.parkingplot.dto.VehicleTypeDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Core domain service for Parking Plot setup, lifecycle state machine, map discovery, and admin moderation.
 */
@Service
@RequiredArgsConstructor
public class ParkingPlotService {

    public static final Set<String> ALLOWED_AMENITIES = Set.of(
            "COVERED", "CCTV", "SECURITY_24_7", "EV_CHARGING",
            "LIGHTING", "WHEELCHAIR_ACCESS", "CAR_WASH", "CASHLESS_PAYMENT");

    private static final Set<String> PRICING_MODELS = Set.of("HOURLY", "FLAT_PER_ENTRY", "DAILY", "FREE");
    private static final BigDecimal LAT_MIN = new BigDecimal("-90.000000");
    private static final BigDecimal LAT_MAX = new BigDecimal("90.000000");
    private static final BigDecimal LNG_MIN = new BigDecimal("-180.000000");
    private static final BigDecimal LNG_MAX = new BigDecimal("180.000000");
    private static final BigDecimal MAX_FEE = new BigDecimal("999999999999");

    private final ParkingPlotRepository parkingPlotRepository;
    private final VehicleTypeRepository vehicleTypeRepository;
    private final AccountRepository accountRepository;
    private final ParkingPlotMapper mapper;
    private final ParkingPlotStorageService storageService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    /* ── Public Read-Only Map Discovery ──────────────────────────── */

    @Transactional(readOnly = true)
    public List<VehicleTypeDto> listActiveVehicleTypes() {
        return vehicleTypeRepository.findByActiveTrueOrderBySortOrderAscVehicleTypeIdAsc().stream()
                .map(mapper::toVehicleTypeDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> searchPublicPlots(
            String q,
            String city,
            Short vehicleTypeId,
            BigDecimal maxBaseFee,
            Boolean open24h,
            String amenitiesCsv,
            BigDecimal minLat,
            BigDecimal maxLat,
            BigDecimal minLng,
            BigDecimal maxLng,
            int page,
            int size) {
        if (vehicleTypeId != null && vehicleTypeId <= 0) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMS",
                    "vehicleTypeId must be positive.");
        }
        if (maxBaseFee != null && maxBaseFee.compareTo(BigDecimal.ZERO) < 0) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMS",
                    "maxBaseFee cannot be negative.");
        }
        if ((minLat != null && maxLat != null && minLat.compareTo(maxLat) > 0)
                || (minLng != null && maxLng != null && minLng.compareTo(maxLng) > 0)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMS",
                    "Invalid coordinate bounds.");
        }
        if (q != null && q.length() > 120) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMS",
                    "Search query q must be 120 characters or fewer.");
        }
        if (city != null && city.length() > 80) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMS",
                    "city must be 80 characters or fewer.");
        }

        List<String> amenities = parseAmenitiesQuery(amenitiesCsv);
        Specification<ParkingPlot> spec = ParkingPlotSpecifications.publicMapFilter(
                trimToNull(q), trimToNull(city), vehicleTypeId, maxBaseFee, open24h,
                amenities, minLat, maxLat, minLng, maxLng);

        int resolvedSize = Math.min(100, Math.max(1, size));
        int resolvedPage = Math.max(0, page);
        Sort sort = Sort.by(Sort.Direction.DESC, "publishedAt").and(Sort.by(Sort.Direction.DESC, "plotId"));
        Page<ParkingPlot> result = parkingPlotRepository.findAll(spec, PageRequest.of(resolvedPage, resolvedSize, sort));

        List<MapPlotSummary> content = result.getContent().stream()
                .map(p -> mapper.toMapSummary(p, vehicleTypeId))
                .toList();

        return ApiResponses.ok(
                "content", content,
                "page", result.getNumber(),
                "size", result.getSize(),
                "totalElements", result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PlotDetail getPublicPlotDetail(Integer plotId) {
        ParkingPlot plot = parkingPlotRepository.findWithOwnerByPlotId(plotId)
                .filter(p -> "PUBLISHED".equalsIgnoreCase(p.getStatus())
                        && p.getOwner() != null
                        && p.getOwner().getAccountType() == AccountType.PARKING_OWNER
                        && "ACTIVE".equalsIgnoreCase(p.getOwner().getStatus())
                        && p.getOwner().isProfileCompleted())
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.NOT_FOUND, "PLOT_NOT_FOUND",
                        "Published parking plot not found."));
        return mapper.toPublicPlotDetail(plot);
    }

    /* ── Owner CRUD & State Machine ──────────────────────────────── */

    @Transactional(readOnly = true)
    public Map<String, Object> listOwnerPlots(Integer ownerAccountId, String statusRaw) {
        requireActiveOwner(ownerAccountId, false);
        List<ParkingPlot> plots;
        if (statusRaw != null && !statusRaw.trim().isEmpty() && !"ALL".equalsIgnoreCase(statusRaw.trim())) {
            String cleanStatus = statusRaw.trim().toUpperCase(Locale.ROOT);
            if (!Set.of("DRAFT", "PUBLISHED", "PAUSED", "SUSPENDED").contains(cleanStatus)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMS",
                        "Invalid status filter. Allowed: DRAFT, PUBLISHED, PAUSED, SUSPENDED.");
            }
            plots = parkingPlotRepository.findByOwnerAccountIdAndStatusOrderByUpdatedAtDescPlotIdDesc(
                    ownerAccountId, cleanStatus);
        } else {
            plots = parkingPlotRepository.findByOwnerAccountIdAndStatusNotOrderByUpdatedAtDescPlotIdDesc(
                    ownerAccountId, "ARCHIVED");
        }
        List<OwnerPlotDetail> dtos = plots.stream().map(mapper::toOwnerPlotDetail).toList();
        return ApiResponses.ok("plots", dtos, "total", dtos.size());
    }

    @Transactional(readOnly = true)
    public OwnerPlotDetail getOwnerPlot(Integer ownerAccountId, Integer plotId) {
        ParkingPlot plot = requireOwnedPlot(ownerAccountId, plotId);
        return mapper.toOwnerPlotDetail(plot);
    }

    @Transactional
    public OwnerPlotDetail createPlot(Integer ownerAccountId, CreateParkingPlotRequest req) {
        Account owner = requireActiveOwner(ownerAccountId, true);
        boolean saveAsDraft = Boolean.TRUE.equals(req != null ? req.saveAsDraft() : null);

        ValidatedPlotPayload validated = validatePlotPayload(req, owner, !saveAsDraft);

        LocalDateTime now = LocalDateTime.now();
        ParkingPlot plot = ParkingPlot.builder()
                .owner(owner)
                .name(validated.name())
                .addressLine(validated.addressLine())
                .wardDistrict(validated.wardDistrict())
                .city(validated.city())
                .latitude(validated.latitude())
                .longitude(validated.longitude())
                .totalCapacity(validated.totalCapacity())
                .open24h(validated.open24h())
                .operatingHours(validated.operatingHours())
                .contactPhone(validated.contactPhone())
                .additionalInfo(validated.additionalInfo())
                .status(saveAsDraft ? "DRAFT" : "PUBLISHED")
                .publishedAt(saveAsDraft ? null : now)
                .createdAt(now)
                .updatedAt(now)
                .build();

        plot = parkingPlotRepository.save(plot);
        applyAmenitiesAndFees(plot, validated.amenities(), validated.fees());
        plot = parkingPlotRepository.save(plot);

        auditLogService.record(ownerAccountId,
                saveAsDraft ? "PLOT_CREATED_DRAFT" : "PLOT_PUBLISHED",
                "PARKING_PLOT", String.valueOf(plot.getPlotId()), plot.getName());
        return mapper.toOwnerPlotDetail(plot);
    }

    @Transactional
    public OwnerPlotDetail updatePlot(Integer ownerAccountId, Integer plotId, CreateParkingPlotRequest req) {
        Account owner = requireActiveOwner(ownerAccountId, true);
        ParkingPlot plot = requireOwnedPlot(ownerAccountId, plotId);

        String currentStatus = plot.getStatus() == null ? "" : plot.getStatus().toUpperCase(Locale.ROOT);
        if ("ARCHIVED".equals(currentStatus)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "PLOT_ARCHIVED_TERMINAL",
                    "Archived parking plots cannot be edited.");
        }
        if ("SUSPENDED".equals(currentStatus)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "PLOT_SUSPENDED_BY_ADMIN",
                    "This parking plot was suspended by an administrator and cannot be modified.");
        }

        boolean publishing = "PUBLISHED".equals(currentStatus)
                || (req != null && Boolean.FALSE.equals(req.saveAsDraft()) && "DRAFT".equals(currentStatus));
        ValidatedPlotPayload validated = validatePlotPayload(req, owner, publishing);

        plot.setName(validated.name());
        plot.setAddressLine(validated.addressLine());
        plot.setWardDistrict(validated.wardDistrict());
        plot.setCity(validated.city());
        plot.setLatitude(validated.latitude());
        plot.setLongitude(validated.longitude());
        plot.setTotalCapacity(validated.totalCapacity());
        plot.setOpen24h(validated.open24h());
        plot.setOperatingHours(validated.operatingHours());
        plot.setContactPhone(validated.contactPhone());
        plot.setAdditionalInfo(validated.additionalInfo());

        if (req != null && req.saveAsDraft() != null) {
            if (Boolean.TRUE.equals(req.saveAsDraft())) {
                plot.setStatus("DRAFT");
            } else if ("DRAFT".equals(currentStatus)) {
                plot.setStatus("PUBLISHED");
                if (plot.getPublishedAt() == null) {
                    plot.setPublishedAt(LocalDateTime.now());
                }
            }
        }

        applyAmenitiesAndFees(plot, validated.amenities(), validated.fees());
        plot = parkingPlotRepository.save(plot);

        auditLogService.record(ownerAccountId, "PLOT_UPDATED",
                "PARKING_PLOT", String.valueOf(plot.getPlotId()), plot.getName());
        return mapper.toOwnerPlotDetail(plot);
    }

    @Transactional
    public Map<String, Object> patchOwnerPlotStatus(Integer ownerAccountId, Integer plotId, String targetStatusRaw) {
        if (targetStatusRaw == null || targetStatusRaw.trim().isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Target status is required.");
        }
        String target = targetStatusRaw.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("DRAFT", "PUBLISHED", "PAUSED").contains(target)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Status must be DRAFT, PUBLISHED, or PAUSED.");
        }

        boolean requiresCompletedProfile = "PUBLISHED".equals(target);
        requireActiveOwner(ownerAccountId, requiresCompletedProfile);
        ParkingPlot plot = requireOwnedPlot(ownerAccountId, plotId);

        String current = plot.getStatus() == null ? "" : plot.getStatus().toUpperCase(Locale.ROOT);
        if ("ARCHIVED".equals(current)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "PLOT_ARCHIVED_TERMINAL",
                    "Archived parking plots cannot change status.");
        }
        if ("SUSPENDED".equals(current)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "PLOT_SUSPENDED_BY_ADMIN",
                    "Only an administrator can restore or dispose of a suspended parking plot.");
        }
        if (current.equals(target)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION",
                    "Parking plot is already " + current + ".");
        }
        if ("DRAFT".equals(current) && "PAUSED".equals(target)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION",
                    "Draft listings cannot be paused before being published.");
        }

        if ("PUBLISHED".equals(target)) {
            boolean hasActiveFee = plot.getVehicleFees().stream().anyMatch(ParkingPlotVehicleFee::isActive);
            if (!hasActiveFee) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "PLOT_MISSING_VEHICLE_FEES",
                        "At least one active vehicle fee schedule is required before publishing.");
            }
            if (plot.getPublishedAt() == null) {
                plot.setPublishedAt(LocalDateTime.now());
            }
        }

        plot.setStatus(target);
        parkingPlotRepository.save(plot);
        auditLogService.record(ownerAccountId, "PLOT_STATUS_" + target,
                "PARKING_PLOT", String.valueOf(plotId), current + " -> " + target);
        return ApiResponses.ok("plotId", plotId, "status", target);
    }

    @Transactional
    public Map<String, Object> archiveOwnerPlot(Integer ownerAccountId, Integer plotId) {
        requireActiveOwner(ownerAccountId, false);
        ParkingPlot plot = requireOwnedPlot(ownerAccountId, plotId);
        String current = plot.getStatus() == null ? "" : plot.getStatus().toUpperCase(Locale.ROOT);
        if ("ARCHIVED".equals(current)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "PLOT_ARCHIVED_TERMINAL",
                    "Parking plot is already archived.");
        }
        if ("SUSPENDED".equals(current)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "PLOT_SUSPENDED_BY_ADMIN",
                    "Suspended parking plots cannot be archived by the owner.");
        }
        plot.setStatus("ARCHIVED");
        parkingPlotRepository.save(plot);
        auditLogService.record(ownerAccountId, "PLOT_ARCHIVED",
                "PARKING_PLOT", String.valueOf(plotId), plot.getName());
        return ApiResponses.ok("plotId", plotId, "status", "ARCHIVED");
    }

    @Transactional
    public List<PhotoDto> uploadPlotPhotos(Integer ownerAccountId, Integer plotId, List<MultipartFile> files) {
        requireActiveOwner(ownerAccountId, true);
        ParkingPlot plot = requireOwnedPlot(ownerAccountId, plotId);
        if ("ARCHIVED".equalsIgnoreCase(plot.getStatus())) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "PLOT_ARCHIVED_TERMINAL",
                    "Cannot upload photos to an archived parking plot.");
        }
        return storageService.storePlotPhotos(plot, files).stream()
                .map(mapper::toPhotoDto)
                .toList();
    }

    @Transactional
    public void deletePlotPhoto(Integer ownerAccountId, Integer plotId, Integer photoId) {
        requireActiveOwner(ownerAccountId, false);
        ParkingPlot plot = requireOwnedPlot(ownerAccountId, plotId);
        storageService.deletePhoto(plot, photoId);
    }

    /* ── Admin Oversight & Moderation ────────────────────────────── */

    @Transactional(readOnly = true)
    public Map<String, Object> listAdminPlots(
            String status,
            String city,
            Integer ownerAccountId,
            String q,
            int page,
            int size) {
        Specification<ParkingPlot> spec = ParkingPlotSpecifications.adminFilter(status, city, ownerAccountId, q);
        int resolvedSize = Math.min(100, Math.max(1, size));
        int resolvedPage = Math.max(0, page);
        Sort sort = Sort.by(Sort.Direction.DESC, "updatedAt").and(Sort.by(Sort.Direction.DESC, "plotId"));
        Page<ParkingPlot> result = parkingPlotRepository.findAll(spec, PageRequest.of(resolvedPage, resolvedSize, sort));
        List<AdminPlotSummary> content = result.getContent().stream().map(mapper::toAdminPlotSummary).toList();
        return ApiResponses.ok(
                "content", content,
                "page", result.getNumber(),
                "size", result.getSize(),
                "totalElements", result.getTotalElements());
    }

    @Transactional
    public AdminPlotSummary moderatePlot(
            Integer adminAccountId,
            Integer plotId,
            String actionRaw,
            String moderationNoteRaw) {
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase(Locale.ROOT);
        if (!"SUSPEND".equals(action) && !"RESTORE".equals(action)) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "action must be SUSPEND or RESTORE.");
        }

        String note = moderationNoteRaw == null ? "" : moderationNoteRaw.trim();
        if (note.isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "MODERATION_NOTE_REQUIRED",
                    "A moderation note is required for both SUSPEND and RESTORE.");
        }
        if (note.length() > 1000) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "moderationNote must be 1000 characters or fewer.");
        }
        if ("SUSPEND".equals(action) && note.length() < 5) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Suspension moderationNote must be at least 5 characters.");
        }

        ParkingPlot plot = parkingPlotRepository.findWithOwnerByPlotId(plotId)
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.NOT_FOUND, "PLOT_NOT_FOUND",
                        "Parking plot not found."));

        String current = plot.getStatus() == null ? "" : plot.getStatus().toUpperCase(Locale.ROOT);
        if ("ARCHIVED".equals(current)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "PLOT_ARCHIVED_TERMINAL",
                    "Archived parking plots cannot be moderated.");
        }

        Account admin = accountRepository.findById(adminAccountId).orElse(null);

        if ("SUSPEND".equals(action)) {
            if (!"PUBLISHED".equals(current) && !"PAUSED".equals(current)) {
                throw ApiException.withErrorKey(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION",
                        "Only PUBLISHED or PAUSED plots can be suspended.");
            }
            plot.setStatus("SUSPENDED");
            plot.setModerationNote(note);
            plot.setModeratedBy(admin);
            plot = parkingPlotRepository.save(plot);

            auditLogService.record(adminAccountId, "SUSPEND_PARKING_PLOT",
                    "PARKING_PLOT", String.valueOf(plotId), note);
            notificationService.notifyAccount(
                    plot.getOwner().getAccountId(),
                    "PLOT_MODERATED",
                    "Parking Plot Suspended",
                    plot.getName() + " was suspended: " + note,
                    "PARKING_PLOT",
                    plotId);
        } else {
            if (!"SUSPENDED".equals(current)) {
                throw ApiException.withErrorKey(HttpStatus.CONFLICT, "INVALID_STATE_TRANSITION",
                        "Only SUSPENDED plots can be restored.");
            }
            Account owner = plot.getOwner();
            boolean ownerEligible = owner != null
                    && "ACTIVE".equalsIgnoreCase(owner.getStatus())
                    && owner.isProfileCompleted();
            boolean hasActiveFee = plot.getVehicleFees().stream().anyMatch(ParkingPlotVehicleFee::isActive);
            if (!ownerEligible || !hasActiveFee) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "PLOT_CANNOT_RESTORE",
                        "Plot cannot be restored because its owner is inactive/incomplete or no active vehicle fee exists.");
            }
            plot.setStatus("PUBLISHED");
            if (plot.getPublishedAt() == null) {
                plot.setPublishedAt(LocalDateTime.now());
            }
            plot.setModerationNote(note);
            plot.setModeratedBy(admin);
            plot = parkingPlotRepository.save(plot);

            auditLogService.record(adminAccountId, "RESTORE_PARKING_PLOT",
                    "PARKING_PLOT", String.valueOf(plotId), note);
            notificationService.notifyAccount(
                    owner.getAccountId(),
                    "PLOT_MODERATED",
                    "Parking Plot Restored",
                    plot.getName() + " was restored to PUBLISHED: " + note,
                    "PARKING_PLOT",
                    plotId);
        }
        return mapper.toAdminPlotSummary(plot);
    }

    /* ── Validation & Ownership Helpers ──────────────────────────── */

    private Account requireActiveOwner(Integer ownerAccountId, boolean requireCompletedProfile) {
        if (ownerAccountId == null) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required.");
        }
        Account owner = accountRepository.findById(ownerAccountId)
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                        "Account not found."));
        if (owner.getAccountType() != AccountType.PARKING_OWNER) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Parking owner account required.");
        }
        if (!"ACTIVE".equalsIgnoreCase(owner.getStatus())) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN,
                    "ACCOUNT_" + owner.getStatus().toUpperCase(Locale.ROOT),
                    "Owner account is not active.");
        }
        if (requireCompletedProfile && !owner.isProfileCompleted()) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "OWNER_PROFILE_INCOMPLETE",
                    "Please complete your owner account information before setting up a parking plot.");
        }
        return owner;
    }

    private ParkingPlot requireOwnedPlot(Integer ownerAccountId, Integer plotId) {
        if (plotId == null || plotId <= 0) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_ID", "Invalid plot ID.");
        }
        ParkingPlot plot = parkingPlotRepository.findWithOwnerByPlotId(plotId)
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.NOT_FOUND, "PLOT_NOT_FOUND",
                        "Parking plot not found."));
        if (plot.getOwner() == null || !plot.getOwner().getAccountId().equals(ownerAccountId)) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "You do not have permission to manage this parking plot.");
        }
        return plot;
    }

    private ValidatedPlotPayload validatePlotPayload(
            CreateParkingPlotRequest req,
            Account owner,
            boolean publishing) {
        if (req == null) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Parking plot request payload is required.");
        }
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        String name = trimToNull(req.name());
        if (name == null || name.length() < 3 || name.length() > 150 || !name.matches(InputPatterns.PLOT_NAME_REGEX)) {
            fieldErrors.put("name", "Plot name must be 3-150 valid English/Vietnamese characters.");
        }

        String addressLine = trimToNull(req.addressLine());
        if (addressLine == null || addressLine.length() < 5 || addressLine.length() > 255) {
            fieldErrors.put("addressLine", "Street address must be between 5 and 255 characters.");
        }

        String wardDistrict = trimToNull(req.wardDistrict());
        if (wardDistrict != null && wardDistrict.length() > 120) {
            fieldErrors.put("wardDistrict", "Ward/district must be 120 characters or fewer.");
        }

        String city = trimToNull(req.city());
        if (city == null || city.length() < 2 || city.length() > 80) {
            fieldErrors.put("city", "City must be between 2 and 80 characters.");
        }

        BigDecimal latitude = req.latitude() == null ? null : req.latitude().setScale(6, RoundingMode.HALF_UP);
        if (latitude == null || latitude.compareTo(LAT_MIN) < 0 || latitude.compareTo(LAT_MAX) > 0) {
            fieldErrors.put("latitude", "Latitude must be between -90.000000 and 90.000000.");
        }

        BigDecimal longitude = req.longitude() == null ? null : req.longitude().setScale(6, RoundingMode.HALF_UP);
        if (longitude == null || longitude.compareTo(LNG_MIN) < 0 || longitude.compareTo(LNG_MAX) > 0) {
            fieldErrors.put("longitude", "Longitude must be between -180.000000 and 180.000000.");
        }

        Integer totalCapacity = req.totalCapacity();
        if (totalCapacity != null && (totalCapacity < 1 || totalCapacity > 100_000)) {
            fieldErrors.put("totalCapacity", "Total capacity must be between 1 and 100000.");
        }

        boolean open24h = Boolean.TRUE.equals(req.isOpen24h());
        String operatingHours = trimToNull(req.operatingHours());
        if (!open24h && (operatingHours == null || operatingHours.length() < 3 || operatingHours.length() > 120)) {
            fieldErrors.put("operatingHours", "Operating hours (3-120 chars) are required when not open 24/7.");
        } else if (open24h && operatingHours == null) {
            operatingHours = "24/7";
        } else if (operatingHours != null && operatingHours.length() > 120) {
            fieldErrors.put("operatingHours", "Operating hours must be 120 characters or fewer.");
        }

        String contactPhone = trimToNull(req.contactPhone());
        if (contactPhone == null) {
            contactPhone = owner.getPhone();
        } else {
            contactPhone = InputPatterns.normalizePhone(contactPhone);
            if (!InputPatterns.isValidPhone(contactPhone)) {
                fieldErrors.put("contactPhone", "Invalid contact phone number.");
            }
        }

        String additionalInfo = trimToNull(req.additionalInfo());
        if (additionalInfo != null && additionalInfo.length() > 2000) {
            fieldErrors.put("additionalInfo", "Additional information must be 2000 characters or fewer.");
        }

        Set<String> normalizedAmenities = new LinkedHashSet<>();
        if (req.amenities() != null) {
            for (String raw : req.amenities()) {
                if (raw == null || raw.trim().isEmpty()) {
                    continue;
                }
                String code = raw.trim().toUpperCase(Locale.ROOT);
                if (!ALLOWED_AMENITIES.contains(code)) {
                    fieldErrors.put("amenities", "Unsupported amenity code: " + code);
                    break;
                }
                normalizedAmenities.add(code);
            }
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    fieldErrors.values().iterator().next(), Map.of("fieldErrors", fieldErrors));
        }

        List<ValidatedFee> validatedFees = validateVehicleFees(req.vehicleFees(), totalCapacity, publishing);
        return new ValidatedPlotPayload(
                name, addressLine, wardDistrict, city, latitude, longitude,
                totalCapacity, open24h, operatingHours, contactPhone, additionalInfo,
                normalizedAmenities, validatedFees);
    }

    private List<ValidatedFee> validateVehicleFees(
            List<VehicleFeeInput> inputs,
            Integer totalCapacity,
            boolean publishing) {
        if (inputs == null || inputs.isEmpty()) {
            if (publishing) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "PLOT_MISSING_VEHICLE_FEES",
                        "At least one active vehicle type and fee schedule is required to publish.");
            }
            return List.of();
        }

        Set<Short> seenTypes = new HashSet<>();
        List<ValidatedFee> validated = new ArrayList<>();
        int activeCount = 0;

        for (int i = 0; i < inputs.size(); i++) {
            VehicleFeeInput fee = inputs.get(i);
            if (fee == null || fee.vehicleTypeId() == null || fee.vehicleTypeId() <= 0) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_VEHICLE_TYPE",
                        "Each vehicle fee entry must reference a valid vehicleTypeId.");
            }
            if (!seenTypes.add(fee.vehicleTypeId())) {
                throw ApiException.withErrorKey(HttpStatus.CONFLICT, "DUPLICATE_VEHICLE_TYPE_IN_PLOT",
                        "Duplicate vehicleTypeId in plot fee list: " + fee.vehicleTypeId());
            }
            VehicleType vt = vehicleTypeRepository.findById(fee.vehicleTypeId())
                    .filter(VehicleType::isActive)
                    .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_VEHICLE_TYPE",
                            "Vehicle type " + fee.vehicleTypeId() + " does not exist or is inactive."));

            String model = fee.pricingModel() == null ? "HOURLY" : fee.pricingModel().trim().toUpperCase(Locale.ROOT);
            if (!PRICING_MODELS.contains(model)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Invalid pricingModel: " + model);
            }

            if (fee.capacity() != null) {
                if (fee.capacity() < 1 || (totalCapacity != null && fee.capacity() > totalCapacity)) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                            "Vehicle slot capacity must be >= 1 and <= totalCapacity.");
                }
            }

            BigDecimal baseFee = scaleZero(fee.baseFee());
            if (baseFee == null || baseFee.compareTo(BigDecimal.ZERO) < 0 || baseFee.compareTo(MAX_FEE) > 0) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "baseFee must be between 0 and 999999999999.");
            }
            if ("FREE".equals(model) && baseFee.compareTo(BigDecimal.ZERO) != 0) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "baseFee must be 0 when pricingModel is FREE.");
            }
            if (!"FREE".equals(model) && baseFee.compareTo(BigDecimal.ZERO) <= 0) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "baseFee must be > 0 for paid pricing models.");
            }

            BigDecimal extraHour = scaleZero(fee.extraHourFee());
            if (extraHour != null && (extraHour.compareTo(BigDecimal.ZERO) < 0 || extraHour.compareTo(MAX_FEE) > 0)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "extraHourFee must be non-negative.");
            }
            if ("FREE".equals(model) && extraHour != null && extraHour.compareTo(BigDecimal.ZERO) != 0) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "extraHourFee must be null or 0 when pricingModel is FREE.");
            }

            BigDecimal dailyMax = scaleZero(fee.dailyMaxFee());
            if (dailyMax != null) {
                if (dailyMax.compareTo(BigDecimal.ZERO) < 0 || dailyMax.compareTo(MAX_FEE) > 0) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                            "dailyMaxFee must be non-negative.");
                }
                if ("HOURLY".equals(model) && dailyMax.compareTo(baseFee) < 0) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                            "dailyMaxFee must be >= baseFee for HOURLY pricing.");
                }
            }

            BigDecimal overnight = scaleZero(fee.overnightFee());
            BigDecimal monthly = scaleZero(fee.monthlyFee());
            if ((overnight != null && (overnight.compareTo(BigDecimal.ZERO) < 0 || overnight.compareTo(MAX_FEE) > 0))
                    || (monthly != null && (monthly.compareTo(BigDecimal.ZERO) < 0 || monthly.compareTo(MAX_FEE) > 0))) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "overnightFee and monthlyFee must be non-negative.");
            }

            String currency = fee.currency() == null || fee.currency().isBlank()
                    ? "VND"
                    : fee.currency().trim().toUpperCase(Locale.ROOT);
            if (!"VND".equals(currency)) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Only VND currency is currently supported.");
            }

            String feeNote = trimToNull(fee.feeNote());
            if (feeNote != null && feeNote.length() > 255) {
                throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "feeNote must be 255 characters or fewer.");
            }

            boolean active = fee.isActive() == null || Boolean.TRUE.equals(fee.isActive());
            if (active) {
                activeCount++;
            }

            validated.add(new ValidatedFee(
                    vt, fee.capacity(), model, baseFee, extraHour, dailyMax, overnight, monthly,
                    currency, feeNote, active));
        }

        if (publishing && activeCount == 0) {
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "PLOT_MISSING_VEHICLE_FEES",
                    "At least one active vehicle fee schedule is required to publish.");
        }
        return validated;
    }

    private void applyAmenitiesAndFees(
            ParkingPlot plot,
            Set<String> amenities,
            List<ValidatedFee> fees) {
        plot.getAmenities().clear();
        for (String code : amenities) {
            plot.getAmenities().add(new ParkingPlotAmenity(plot, code));
        }

        plot.getVehicleFees().clear();
        for (ValidatedFee f : fees) {
            plot.getVehicleFees().add(ParkingPlotVehicleFee.builder()
                    .plot(plot)
                    .vehicleType(f.vehicleType())
                    .capacity(f.capacity())
                    .pricingModel(f.pricingModel())
                    .baseFee(f.baseFee())
                    .extraHourFee(f.extraHourFee())
                    .dailyMaxFee(f.dailyMaxFee())
                    .overnightFee(f.overnightFee())
                    .monthlyFee(f.monthlyFee())
                    .currency(f.currency())
                    .feeNote(f.feeNote())
                    .active(f.active())
                    .build());
        }
    }

    private List<String> parseAmenitiesQuery(String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        for (String token : Arrays.asList(csv.split(","))) {
            String code = token.trim().toUpperCase(Locale.ROOT);
            if (!code.isEmpty()) {
                if (!ALLOWED_AMENITIES.contains(code)) {
                    throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "INVALID_QUERY_PARAMS",
                            "Invalid amenity filter: " + code);
                }
                if (!list.contains(code)) {
                    list.add(code);
                }
            }
        }
        return list;
    }

    private static BigDecimal scaleZero(BigDecimal val) {
        return val == null ? null : val.setScale(0, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String val) {
        return val == null || val.trim().isEmpty() ? null : val.trim();
    }

    private record ValidatedPlotPayload(
            String name,
            String addressLine,
            String wardDistrict,
            String city,
            BigDecimal latitude,
            BigDecimal longitude,
            Integer totalCapacity,
            boolean open24h,
            String operatingHours,
            String contactPhone,
            String additionalInfo,
            Set<String> amenities,
            List<ValidatedFee> fees) {
    }

    private record ValidatedFee(
            VehicleType vehicleType,
            Integer capacity,
            String pricingModel,
            BigDecimal baseFee,
            BigDecimal extraHourFee,
            BigDecimal dailyMaxFee,
            BigDecimal overnightFee,
            BigDecimal monthlyFee,
            String currency,
            String feeNote,
            boolean active) {
    }
}
