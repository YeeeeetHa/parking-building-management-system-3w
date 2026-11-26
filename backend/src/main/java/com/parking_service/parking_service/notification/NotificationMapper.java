package com.parking_service.parking_service.notification;

import com.parking_service.parking_service.common.web.ApiResponses;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ApiResponses.class)
public interface NotificationMapper {

    @Mapping(target = "eventType", expression = "java(ApiResponses.str(n.getEventType()))")
    @Mapping(target = "title", expression = "java(ApiResponses.str(n.getTitle()))")
    @Mapping(target = "body", expression = "java(ApiResponses.str(n.getBody()))")
    @Mapping(target = "targetRole", expression = "java(ApiResponses.str(n.getTargetRole()))")
    @Mapping(target = "createdAt", expression = "java(ApiResponses.fmtUtcIso(n.getCreatedAt()))")
    @Mapping(target = "isRead", expression = "java(Boolean.TRUE.equals(n.getIsRead()))")
    NotificationItemDto toItemDto(SystemNotification n);

    record NotificationItemDto(
            Integer notificationId,
            String eventType,
            String title,
            String body,
            String targetRole,
            String entityType,
            Integer entityId,
            String createdAt,
            Boolean isRead) {
    }
}
