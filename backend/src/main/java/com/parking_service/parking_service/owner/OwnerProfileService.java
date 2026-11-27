package com.parking_service.parking_service.owner;

import com.parking_service.parking_service.account.Account;
import com.parking_service.parking_service.account.AccountMapper;
import com.parking_service.parking_service.account.AccountRepository;
import com.parking_service.parking_service.account.AccountType;
import com.parking_service.parking_service.common.validation.InputPatterns;
import com.parking_service.parking_service.common.web.ApiException;
import com.parking_service.parking_service.common.web.ApiResponses;
import com.parking_service.parking_service.owner.dto.OwnerPlotSummary;
import com.parking_service.parking_service.owner.dto.OwnerProfileSetupRequest;
import com.parking_service.parking_service.parkingplot.ParkingPlotRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mandatory owner account setup and summary service ({@code ROLE_PARKING_OWNER}).
 */
@Service
@RequiredArgsConstructor
public class OwnerProfileService {

    private final AccountRepository accountRepository;
    private final AccountMapper accountMapper;
    private final ParkingPlotRepository parkingPlotRepository;

    @Transactional(readOnly = true)
    public Map<String, Object> getOwnerProfile(Integer accountId) {
        Account owner = requireOwnerAccount(accountId);
        List<String> missingFields = computeMissingFields(owner);
        OwnerPlotSummary summary = new OwnerPlotSummary(
                parkingPlotRepository.countByOwnerAccountIdAndStatusNot(accountId, "ARCHIVED"),
                parkingPlotRepository.countByOwnerAccountIdAndStatus(accountId, "PUBLISHED"),
                parkingPlotRepository.countByOwnerAccountIdAndStatus(accountId, "PAUSED"),
                parkingPlotRepository.countByOwnerAccountIdAndStatus(accountId, "DRAFT"),
                parkingPlotRepository.countByOwnerAccountIdAndStatus(accountId, "SUSPENDED"));

        return ApiResponses.ok(
                "account", accountMapper.toSummaryDto(owner),
                "profileCompleted", owner.isProfileCompleted(),
                "missingFields", missingFields,
                "plotSummary", summary);
    }

    @Transactional
    public Map<String, Object> updateOwnerProfile(Integer accountId, OwnerProfileSetupRequest req) {
        Account owner = requireOwnerAccount(accountId);
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        String name = InputPatterns.normalizeSpaces(req != null ? req.name() : null);
        if (!InputPatterns.isValidEnglishVietnameseName(name)) {
            fieldErrors.put("name", "Full name must be 2-100 English or Vietnamese letters.");
        }

        String phone = InputPatterns.normalizePhone(req != null ? req.phone() : null);
        if (!InputPatterns.isValidPhone(phone)) {
            fieldErrors.put("phone", "Enter a valid phone number (8-20 digits).");
        }

        String businessName = req != null && req.businessName() != null ? req.businessName().trim() : "";
        if (businessName.length() < 2 || businessName.length() > 150) {
            fieldErrors.put("businessName", "Business name must be between 2 and 150 characters.");
        }

        String identityCard = req != null && req.identityCard() != null
                ? req.identityCard().trim().toUpperCase(Locale.ROOT)
                : "";
        if (!InputPatterns.isValidIdentityCard(identityCard)) {
            fieldErrors.put("identityCard", "Identity card / passport must be 9-30 alphanumeric characters.");
        }

        String address = req != null && req.address() != null ? req.address().trim() : "";
        if (address.length() < 5 || address.length() > 255) {
            fieldErrors.put("address", "Address must be between 5 and 255 characters.");
        }

        String supportEmail = req != null && req.supportEmail() != null ? req.supportEmail().trim().toLowerCase(Locale.ROOT) : "";
        if (!supportEmail.isEmpty() && !InputPatterns.isValidEmail(supportEmail)) {
            fieldErrors.put("supportEmail", "Enter a valid support email address.");
        }

        String description = req != null && req.description() != null ? req.description().trim() : "";
        if (description.length() > 500) {
            fieldErrors.put("description", "Description must not exceed 500 characters.");
        }

        if (!fieldErrors.isEmpty()) {
            String firstMsg = fieldErrors.values().iterator().next();
            throw ApiException.withErrorKey(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", firstMsg,
                    Map.of("fieldErrors", fieldErrors));
        }

        Account existingId = accountRepository.findFirstByIdentityCard(identityCard).orElse(null);
        if (existingId != null && !existingId.getAccountId().equals(accountId)) {
            throw ApiException.withErrorKey(HttpStatus.CONFLICT, "IDENTITY_CARD_ALREADY_EXISTS",
                    "An account with this Citizen ID / Passport already exists.");
        }

        owner.setName(name);
        owner.setPhone(phone);
        owner.setBusinessName(businessName);
        owner.setIdentityCard(identityCard);
        owner.setAddress(address);
        owner.setSupportEmail(supportEmail.isEmpty() ? null : supportEmail);
        owner.setDescription(description.isEmpty() ? null : description);
        owner.setProfileCompleted(true);
        if (owner.getProfileCompletedAt() == null) {
            owner.setProfileCompletedAt(LocalDateTime.now());
        }
        owner = accountRepository.save(owner);

        return ApiResponses.ok(
                "profileCompleted", Boolean.TRUE,
                "account", accountMapper.toSummaryDto(owner));
    }

    private Account requireOwnerAccount(Integer accountId) {
        if (accountId == null) {
            throw ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required.");
        }
        Account acc = accountRepository.findById(accountId)
                .orElseThrow(() -> ApiException.withErrorKey(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Account not found."));
        if (acc.getAccountType() != AccountType.PARKING_OWNER) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Parking owner account required.");
        }
        if (!"ACTIVE".equalsIgnoreCase(acc.getStatus())) {
            throw ApiException.withErrorKey(HttpStatus.FORBIDDEN, "ACCOUNT_" + acc.getStatus().toUpperCase(Locale.ROOT),
                    "Owner account is not active.");
        }
        return acc;
    }

    private List<String> computeMissingFields(Account owner) {
        List<String> missing = new ArrayList<>();
        if (isBlank(owner.getName())) {
            missing.add("name");
        }
        if (isBlank(owner.getPhone())) {
            missing.add("phone");
        }
        if (isBlank(owner.getBusinessName())) {
            missing.add("businessName");
        }
        if (isBlank(owner.getIdentityCard())) {
            missing.add("identityCard");
        }
        if (isBlank(owner.getAddress())) {
            missing.add("address");
        }
        return missing;
    }

    private static boolean isBlank(String val) {
        return val == null || val.trim().isEmpty();
    }
}
