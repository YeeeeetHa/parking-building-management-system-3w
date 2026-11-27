package com.parking_service.parking_service.operationalexception;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.parking_service.parking_service.common.web.ApiResponses;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ApiResponses.class)
public interface OperationalExceptionMapper {

    @Mapping(target = "refundExceptionId", source = "exceptionId")
    @Mapping(target = "customerName", expression = "java(item.deriveCustomerName())")
    @Mapping(target = "customerEmail", expression = "java(item.deriveCustomerEmail())")
    @Mapping(target = "licensePlate", expression = "java(item.deriveLicensePlate())")
    @Mapping(target = "createdBy", expression = "java(item.getCreatedByAccount() != null ? item.getCreatedByAccount().getAccountId() : null)")
    @Mapping(target = "handledBy", expression = "java(item.getHandledByAccount() != null ? item.getHandledByAccount().getAccountId() : null)")
    @Mapping(target = "createdAt", expression = "java(item.getCreatedAt() != null ? ApiResponses.fmtDirDate(item.getCreatedAt()) : null)")
    @Mapping(target = "updatedAt", expression = "java(item.getUpdatedAt() != null ? ApiResponses.fmtDirDate(item.getUpdatedAt()) : null)")
    @Mapping(target = "resolvedAt", expression = "java(item.getResolvedAt() != null ? ApiResponses.fmtDirDate(item.getResolvedAt()) : null)")
    ExceptionItemDto toItemDto(OperationalException item);

    record ExceptionItemDto(
            @JsonProperty("refund_exception_id") Integer refundExceptionId,
            @JsonProperty("customer_name") String customerName,
            @JsonProperty("customer_email") String customerEmail,
            @JsonProperty("license_plate") String licensePlate,
            @JsonProperty("exception_type") String exceptionType,
            @JsonProperty("exception_category") String exceptionCategory,
            String title,
            String description,
            String priority,
            String status,
            @JsonProperty("retry_count") Integer retryCount,
            @JsonProperty("staff_note") String staffNote,
            @JsonProperty("created_by") Integer createdBy,
            @JsonProperty("handled_by") Integer handledBy,
            @JsonProperty("created_at") String createdAt,
            @JsonProperty("updated_at") String updatedAt,
            @JsonProperty("resolved_at") String resolvedAt) {
    }
}
