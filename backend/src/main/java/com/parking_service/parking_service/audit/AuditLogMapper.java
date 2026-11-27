package com.parking_service.parking_service.audit;

import com.parking_service.parking_service.common.web.ApiResponses;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ApiResponses.class)
public interface AuditLogMapper {

    @Mapping(target = "action", expression = "java(ApiResponses.str(entry.getAction()))")
    @Mapping(target = "targetType", expression = "java(ApiResponses.str(entry.getTargetType()))")
    @Mapping(target = "targetId", expression = "java(ApiResponses.str(entry.getTargetId()))")
    @Mapping(target = "detail", expression = "java(ApiResponses.str(entry.getDetail()))")
    @Mapping(target = "createdAt", expression = "java(ApiResponses.fmtDirDate(entry.getCreatedAt()))")
    @Mapping(target = "staffName", expression = "java(entry.getAccount() != null ? ApiResponses.str(entry.getAccount().getName()) : \"\")")
    @Mapping(target = "staffEmail", expression = "java(entry.getAccount() != null ? ApiResponses.str(entry.getAccount().getEmail()) : \"\")")
    AuditLogItemDto toDirectoryItem(AuditLog entry);

    record AuditLogItemDto(
            Integer auditId,
            String action,
            String targetType,
            String targetId,
            String detail,
            String createdAt,
            String staffName,
            String staffEmail) {
    }
}
