package com.parking_service.parking_service.account;

import com.parking_service.parking_service.common.web.ApiResponses;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ApiResponses.class)
public interface AccountMapper {

    @Mapping(target = "accountType", expression = "java(account.getAccountType() != null ? account.getAccountType().name() : \"\")")
    @Mapping(target = "name", expression = "java(ApiResponses.str(account.getName()))")
    @Mapping(target = "email", expression = "java(ApiResponses.str(account.getEmail()))")
    @Mapping(target = "phone", expression = "java(ApiResponses.str(account.getPhone()))")
    @Mapping(target = "identityCard", expression = "java(ApiResponses.str(account.getIdentityCard()))")
    @Mapping(target = "address", expression = "java(ApiResponses.str(account.getAddress()))")
    @Mapping(target = "businessName", expression = "java(ApiResponses.str(account.getBusinessName()))")
    @Mapping(target = "supportEmail", expression = "java(ApiResponses.str(account.getSupportEmail()))")
    @Mapping(target = "profilePicture", expression = "java(ApiResponses.str(account.getProfilePicture()))")
    @Mapping(target = "description", expression = "java(ApiResponses.str(account.getDescription()))")
    @Mapping(target = "status", expression = "java(ApiResponses.str(account.getStatus()))")
    @Mapping(target = "createdAt", expression = "java(ApiResponses.fmtDirDate(account.getCreatedAt()))")
    AccountSummaryDto toSummaryDto(Account account);

    @Mapping(target = "accountType", expression = "java(account.getAccountType() != null ? account.getAccountType().name() : \"\")")
    @Mapping(target = "name", expression = "java(ApiResponses.str(account.getName()))")
    @Mapping(target = "email", expression = "java(ApiResponses.str(account.getEmail()))")
    @Mapping(target = "phone", expression = "java(ApiResponses.str(account.getPhone()))")
    @Mapping(target = "identityCard", expression = "java(ApiResponses.str(account.getIdentityCard()))")
    @Mapping(target = "address", expression = "java(ApiResponses.str(account.getAddress()))")
    @Mapping(target = "businessName", expression = "java(ApiResponses.str(account.getBusinessName()))")
    @Mapping(target = "supportEmail", expression = "java(ApiResponses.str(account.getSupportEmail()))")
    @Mapping(target = "profilePicture", expression = "java(ApiResponses.str(account.getProfilePicture()))")
    @Mapping(target = "description", expression = "java(ApiResponses.str(account.getDescription()))")
    @Mapping(target = "status", expression = "java(ApiResponses.str(account.getStatus()))")
    @Mapping(target = "online", source = "isOnline")
    @Mapping(target = "createdAt", expression = "java(ApiResponses.fmtDirDate(account.getCreatedAt()))")
    AccountDirectoryItemDto toDirectoryItem(Account account, boolean isOnline);

    record AccountSummaryDto(
            Integer accountId,
            String accountType,
            String name,
            String email,
            String phone,
            String identityCard,
            String address,
            String businessName,
            String supportEmail,
            String profilePicture,
            String description,
            boolean profileCompleted,
            String status,
            String createdAt) {
    }

    record AccountDirectoryItemDto(
            Integer accountId,
            String accountType,
            String name,
            String email,
            String phone,
            String identityCard,
            String address,
            String businessName,
            String supportEmail,
            String profilePicture,
            String description,
            boolean profileCompleted,
            String status,
            boolean online,
            String createdAt) {
    }
}
