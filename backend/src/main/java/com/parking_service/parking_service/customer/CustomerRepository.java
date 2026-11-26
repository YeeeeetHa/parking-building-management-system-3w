package com.parking_service.parking_service.customer;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CustomerRepository extends JpaRepository<Customer, Integer>, JpaSpecificationExecutor<Customer> {

    Optional<Customer> findFirstByEmailIgnoreCase(String email);

    List<Customer> findAllByEmailIgnoreCase(String email);

    Optional<Customer> findFirstByIdentityCard(String identityCard);
}
