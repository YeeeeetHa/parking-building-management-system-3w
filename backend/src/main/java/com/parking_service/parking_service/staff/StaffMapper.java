package com.parking_service.parking_service.staff;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.parking_service.parking_service.common.web.ApiResponses;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ApiResponses.class)
public interface StaffMapper {

    @Mapping(target = "staffId", source = "staff.staffId")
    @Mapping(target = "name", expression = "java(ApiResponses.str(staff.getName()))")
    @Mapping(target = "phone", expression = "java(ApiResponses.str(staff.getPhone()))")
    @Mapping(target = "email", expression = "java(ApiResponses.str(staff.getEmail()))")
    @Mapping(target = "role", expression = "java(ApiResponses.str(staff.getRole()))")
    @Mapping(target = "status", expression = "java(ApiResponses.str(staff.getStatus()))")
    @Mapping(target = "online", source = "isOnline")
    @Mapping(target = "createdAt", expression = "java(ApiResponses.fmtDirDate(staff.getCreatedAt()))")
    StaffDirectoryItem toDirectoryItem(Staff staff, boolean isOnline);

    record StaffDirectoryItem(
            @JsonProperty("staff_id") Integer staffId,
            String name,
            String phone,
            String email,
            String role,
            String status,
            @JsonProperty("is_online") boolean online,
            @JsonProperty("create_at") String createdAt) {
    }
}
