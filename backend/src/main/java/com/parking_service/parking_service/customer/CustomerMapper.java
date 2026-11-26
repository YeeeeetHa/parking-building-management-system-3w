package com.parking_service.parking_service.customer;

import com.parking_service.parking_service.common.web.ApiResponses;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", imports = ApiResponses.class)
public interface CustomerMapper {

    @Mapping(target = "name", expression = "java(ApiResponses.str(customer.getName()))")
    @Mapping(target = "email", expression = "java(ApiResponses.str(customer.getEmail()))")
    @Mapping(target = "identityCard", expression = "java(ApiResponses.str(customer.getIdentityCard()))")
    @Mapping(target = "address", expression = "java(ApiResponses.str(customer.getAddress()))")
    @Mapping(target = "status", expression = "java(ApiResponses.str(customer.getStatus()))")
    CustomerProfileDto toProfileDto(Customer customer);

    @Mapping(target = "name", expression = "java(ApiResponses.str(customer.getName()))")
    @Mapping(target = "email", expression = "java(ApiResponses.str(customer.getEmail()))")
    @Mapping(target = "identityCard", expression = "java(ApiResponses.str(customer.getIdentityCard()))")
    @Mapping(target = "address", expression = "java(ApiResponses.str(customer.getAddress()))")
    @Mapping(target = "status", expression = "java(ApiResponses.str(customer.getStatus()))")
    @Mapping(target = "createdAt", expression = "java(ApiResponses.fmtDirDate(customer.getCreatedAt()))")
    CustomerDetailDto toDetailDto(Customer customer);

    record CustomerProfileDto(
            Integer customerId,
            String name,
            String email,
            String identityCard,
            String address,
            String status) {
    }

    record CustomerDetailDto(
            Integer customerId,
            String name,
            String email,
            String identityCard,
            String address,
            String status,
            String createdAt) {
    }
}
